package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.NumberAnswer;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * Self-test for the Exam Prep chapter-skill generators (docs#59): for every generator, skill and difficulty,
 * 1,000 items; for every atom at every difficulty, 200 more. Each item is solved again from its stem by a solver
 * written apart from the generators, and checked against its chapter card's scope (content {@code chapters/maths/}):
 * every number shown stays in the chapter's range, and the regrouping and jump rules hold.
 */
class ChapterGeneratorSelfTest {

    /** The Grade 2 number-strand skills of docs#59 (drafts/exam-prep-skills-without-questions.md). */
    static final Set<String> NUMBER_STRAND = Set.of("M.NUM.PV100", "M.NUM.COMPARE100", "M.NUM.ORDINAL",
        "M.NUM.SKIP", "M.ADD.MENTAL", "M.ADD.2D", "M.ADD.2D.CARRY", "M.SUB.2D", "M.SUB.2D.BORROW",
        "M.ADDSUB.MISSING", "M.ADDSUB.WORD1", "M.MONEY.COUNT", "M.MONEY.BILLS");

    /** The Grade 2 multiply/divide, time and measurement skills of docs#59. */
    static final Set<String> MUL_TIME_MEASURE = Set.of("M.MUL.CONCEPT", "M.DIV.CONCEPT", "M.TIME.CALENDAR",
        "M.TIME.DURATION", "M.TIME.HOUR", "M.MEAS.COMPARE", "M.MEAS.NONSTD", "M.MEAS.CAPNONSTD");

    /** Atoms whose answer is one of the options shown rather than a number to work out. */
    static final Set<String> CHOICE_ATOMS = Set.of("compare-tens", "compare-ones", "order-descending",
        "position-word", "name-position", "after-position", "will-land", "fact-family", "times-sign",
        "month-order", "day-order", "date-to-day", "choose-unit", "end-time", "read-clock", "hand-points",
        "longest-path", "heavier-balance", "heaviest-of-three", "bigger-unit", "holds-more", "holds-most",
        "bigger-cup", "shape-pattern", "letter-pattern", "letter-sequence", "turning-pattern",
        "match-object", "name-solid", "face-shape", "odd-one-out",
        "name-shape", "face-of-object", "curved-no-corner", "straight-vs-curved", "vertical", "horizontal", "slanting",
        "left-right", "compass-directions", "which-table", "read-most", "read-least", "compare-two");

    /** The Grade 2 shapes, patterns, directions and data skills of docs#59. */
    static final Set<String> SHAPES_PATTERNS_DATA = Set.of("M.ALG.GROW", "M.ALG.REPEAT", "M.GEO.SHAPES3D",
        "M.GEO.SHAPES2D", "M.GEO.LINES", "M.GEO.DIRECTIONS", "M.DATA.SORT", "M.DATA.PICTO");

    /**
     * Atoms whose picture is the data itself: a pattern with its shapes, labelled lines, a plan with its things, a
     * pictograph with its rows. Their alt text must name what the picture shows, the answer among it, so only the
     * hint is checked for giving the answer away.
     */
    static final Set<String> PICTURE_IS_THE_DATA = Set.of("shape-pattern", "turning-pattern", "straight-vs-curved", "vertical",
        "horizontal", "slanting", "compass-directions", "read-count", "read-most", "read-least", "compare-two",
        "how-many-more");

    // The test's own answer key for the calendar and for choosing a unit of time.
    static final List<String> MONTHS = List.of("January", "February", "March", "April", "May", "June", "July",
        "August", "September", "October", "November", "December");
    static final List<Integer> MONTH_DAYS = List.of(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31);
    static final List<String> DAYS = List.of("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday",
        "Saturday");
    static final Map<String, String> TAKES = Map.ofEntries(
        Map.entry("The family cooks a big festival meal.", "hours"),
        Map.entry("Winter slowly changes into summer.", "months"),
        Map.entry("You sleep at night.", "hours"), Map.entry("You spend the day at school.", "hours"),
        Map.entry("You watch a film at the cinema.", "hours"),
        Map.entry("You go on a long bus ride to another town.", "hours"),
        Map.entry("A seed sprouts into a small plant.", "days"), Map.entry("A green banana turns yellow.", "days"),
        Map.entry("A small cut on your knee heals.", "days"),
        Map.entry("You visit your grandparents for a short holiday.", "days"),
        Map.entry("A puppy grows into a big dog.", "months"), Map.entry("A kitten grows into a cat.", "months"),
        Map.entry("A baby grows its first teeth.", "months"),
        Map.entry("A banana plant grows its first bunch of bananas.", "months"));

    static final Set<Integer> JUMPS = Set.of(1, 2, 3, 5, 7, 10);
    static final Pattern NUMBER = Pattern.compile("\\d+");
    static final Pattern RUPEES = Pattern.compile("₹(\\d+)");

    /**
     * Skills this test checks, with their default (lowest) grade's limits. The Grade 5 number strand (docs#60) has
     * its own test, {@link Grade5NumberSelfTest}, which also checks every other grade of a skill.
     */
    static Stream<String> skillsHere(ChapterGenerator g) {
        return g.skills().stream().filter(s -> !Grade5NumberSelfTest.OWN_SKILLS.contains(s)
            && !Grade5MeasureTimeSelfTest.SKILLS.contains(s) && !Grade5MulDivSelfTest.SKILLS.contains(s)
            && !Grade5FractionSelfTest.SKILLS.contains(s) && !Grade5DataSelfTest.OWN_SKILLS.contains(s)
            && !Grade5TurnsMapsSelfTest.SKILLS.contains(s) && !Grade5ShapesSelfTest.OWN_SKILLS.contains(s)
            && !DecimalPercentSelfTest.SKILLS.contains(s) && !LargeMeasureSelfTest.SKILLS.contains(s)
            && !HcfFractionSumsSelfTest.SKILLS.contains(s) && !OrderOfOperationsSelfTest.SKILL.equals(s)
            && !s.equals(NumberSentenceGenerator.SKILL));
    }

    static List<String> defaultAtoms(ChapterGenerator g, String skill) {
        List<Integer> grades = g.grades(skill);
        return grades.isEmpty() ? g.atoms(skill) : g.atoms(skill, grades.get(0));
    }

    static Stream<Arguments> cases() {
        return GeneratorRegistry.CHAPTER_GENERATORS.stream().flatMap(g -> skillsHere(g).flatMap(s ->
            IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(g, s, d))));
    }

    static Stream<Arguments> atomCases() {
        return GeneratorRegistry.CHAPTER_GENERATORS.stream().flatMap(g -> skillsHere(g).flatMap(s ->
            defaultAtoms(g, s).stream().flatMap(a -> IntStream.rangeClosed(1, 5)
                .mapToObj(d -> Arguments.of(g, s, a, d)))));
    }

    @ParameterizedTest(name = "{0} {1} difficulty {2}")
    @MethodSource("cases")
    void thousandItemsAreValidAndInScope(ChapterGenerator gen, String skill, int difficulty) {
        for (long seed = 0; seed < 1000; seed++) {
            check(gen, new GenRequest(seed * 7919 + difficulty, skill, difficulty));
        }
    }

    @ParameterizedTest(name = "{0} {1} atom {2} difficulty {3}")
    @MethodSource("atomCases")
    void everyAtomWorksAtEveryDifficulty(ChapterGenerator gen, String skill, String atom, int difficulty) {
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = check(gen, new GenRequest(seed * 104729 + difficulty, skill, difficulty,
                Map.of("atom", atom)));
            assertThat(item.atom()).isEqualTo(atom);
        }
    }

    private static GeneratedItem check(ChapterGenerator gen, GenRequest req) {
        GeneratedItem item = gen.generate(req);
        String skill = req.skill();
        int d = req.difficulty();
        String where = gen.id() + " seed " + req.seed() + ": " + item;

        assertThat(item.skill()).as(where).isEqualTo(skill);
        assertThat(item.difficulty()).as(where).isEqualTo(d);
        assertThat(item.stem()).as(where).isNotBlank();
        assertThat(item.hint()).as(where).isNotBlank();
        assertThat(item.explanation()).as(where).isNotBlank();
        assertThat(item.generator().id()).isEqualTo(gen.id());
        assertThat(item.generator().version()).isEqualTo(gen.version());
        assertThat(item.generator().seed()).isEqualTo(req.seed());
        assertThat(gen.generate(req)).as("deterministic: " + where).isEqualTo(item);
        assertThat(defaultAtoms(gen, skill)).as(where).contains(item.atom());

        boolean choice = CHOICE_ATOMS.contains(item.atom());
        String answer = choice && item.atom().equals("fact-family") ? correctOption(item) : solve(skill, item);
        assertThat(revealed(item.hint(), answer)).as("hint gives away answer: " + where).isFalse();
        if (item.diagram() != null && !PICTURE_IS_THE_DATA.contains(item.atom())) {
            assertThat(revealed(item.diagram().alt(), answer)).as("picture gives away answer: " + where).isFalse();
        }

        List<String> shown = new ArrayList<>();
        switch (item.body()) {
            case Mcq mcq -> {
                int expected = d == 1 ? ListedChoicesTest.atDifficulty1(item.atom()) : 4;
                if (choice) {
                    assertThat(mcq.options().size()).as(where).isBetween(3, expected);
                } else {
                    assertThat(mcq.options()).as(where).hasSize(expected);
                }
                assertThat(mcq.options().stream().filter(Option::correct).map(Option::text)).as(where)
                    .containsExactly(answer);
                Set<String> texts = new HashSet<>();
                for (Option o : mcq.options()) {
                    assertThat(texts.add(o.text())).as("distinct options: " + where).isTrue();
                    if (!o.correct()) {
                        assertThat(o.errorTag()).as("distractor tagged: " + where).isIn(ErrorTags.ALL);
                    }
                    shown.add(o.text());
                }
                if (item.atom().equals("fact-family")) {
                    checkFactFamily(item, mcq, where);
                }
            }
            case NumberAnswer num -> {
                assertThat(choice).as("choice atoms are always MCQ: " + where).isFalse();
                assertThat(d).as(where).isGreaterThanOrEqualTo(3);
                assertThat(Integer.toString(num.answer())).as(where).isEqualTo(answer);
                assertThat(num.errorTags()).as(where).doesNotContainKey(answer);
                assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
                shown.add(answer);
                shown.addAll(num.errorTags().keySet());
            }
            default -> throw new AssertionError("unexpected body " + where);
        }
        if (!choice) {
            assertThat(item.type()).as(where).isEqualTo(d <= 2 ? "MCQ" : "NUMBER");
        }
        checkScope(skill, item, shown, where);
        return item;
    }

    // Scope: the chapter cards' limits.

    private static void checkScope(String skill, GeneratedItem item, List<String> shown, String where) {
        int max = maxNumber(skill, item.atom());
        List<String> texts = new ArrayList<>(shown);
        texts.add(item.stem());
        texts.add(item.hint());
        texts.add(item.explanation());
        for (String text : texts) {
            assertThat(text).as("no negative numbers: " + where).doesNotContainPattern("(^|[^\\d\\p{L}])-\\d");
            Matcher m = NUMBER.matcher(text);
            while (m.find()) {
                assertThat(Integer.parseInt(m.group())).as("number in range: " + where).isBetween(0, max);
            }
        }
        Matcher sum = Pattern.compile("^(\\d+) ([+−]) (\\d+) = \\?$").matcher(item.stem());
        switch (skill) {
            case "M.ADD.2D" -> {
                assertThat(sum.matches()).as(where).isTrue();
                int a = Integer.parseInt(sum.group(1));
                int b = Integer.parseInt(sum.group(3));
                assertThat(a % 10 + b % 10).as("no regrouping: " + where).isLessThan(10);
                assertThat(a + b).as(where).isLessThanOrEqualTo(99);
            }
            case "M.ADD.2D.CARRY" -> {
                assertThat(sum.matches()).as(where).isTrue();
                int a = Integer.parseInt(sum.group(1));
                int b = Integer.parseInt(sum.group(3));
                assertThat(a % 10 + b % 10).as("one regrouping: " + where).isGreaterThanOrEqualTo(10);
                assertThat(a).isLessThanOrEqualTo(99);
                assertThat(b).isLessThanOrEqualTo(99);
                if (item.atom().equals("carry-past-100")) {
                    assertThat(a + b).as(where).isBetween(100, 110);
                } else {
                    assertThat(a + b).as(where).isLessThanOrEqualTo(99);
                }
            }
            case "M.SUB.2D" -> {
                assertThat(sum.matches()).as(where).isTrue();
                int a = Integer.parseInt(sum.group(1));
                int b = Integer.parseInt(sum.group(3));
                assertThat(a).as(where).isGreaterThanOrEqualTo(b).isLessThanOrEqualTo(99);
                assertThat(a % 10).as("no regrouping: " + where).isGreaterThanOrEqualTo(b % 10);
            }
            case "M.SUB.2D.BORROW" -> {
                assertThat(sum.matches()).as(where).isTrue();
                int a = Integer.parseInt(sum.group(1));
                int b = Integer.parseInt(sum.group(3));
                assertThat(a).as(where).isGreaterThan(b).isLessThanOrEqualTo(99);
                assertThat(a % 10).as("opens a ten: " + where).isLessThan(b % 10);
            }
            case "M.ADD.MENTAL", "M.ADDSUB.WORD1", "M.ADDSUB.MISSING" ->
                NUMBER.matcher(item.stem()).results().forEach(r ->
                    assertThat(Integer.parseInt(r.group())).as(where).isLessThanOrEqualTo(99));
            case "M.NUM.ORDINAL" -> {
                Matcher line = Pattern.compile("order: (.+?)\\. ").matcher(item.stem());
                if (line.find()) {
                    assertThat(line.group(1).split(", ")).as("first to tenth: " + where).hasSizeLessThanOrEqualTo(10);
                }
            }
            case "M.MONEY.COUNT", "M.MONEY.BILLS" -> {
                if (item.stem().contains("paise")) {
                    assertThat(RUPEES.matcher(item.stem()).results().map(r -> r.group(1)).toList())
                        .as("paise only to make ₹1: " + where).containsOnly("1");
                }
            }
            case "M.MUL.CONCEPT", "M.DIV.CONCEPT" -> {
                for (String text : texts) {
                    assertThat(text).as("no ÷ sign in Grade 2: " + where).doesNotContain("÷");
                }
                if (!item.atom().equals("build-table") && !item.atom().equals("swap-order")) {
                    // Group sizes come only from tables the chapter builds in full (2, 3, 4 from two 2s, 5, 10);
                    // swap-order shows the swapped fact on purpose (O3: 4 × 3 and 3 × 4 are both 12).
                    Matcher groups = Pattern.compile("(\\d+) groups of (\\d+)|(\\d+) × (\\d+)").matcher(
                        item.stem() + " " + item.explanation());
                    boolean of54 = item.atom().equals("how-many-groups") && item.stem().startsWith("54 ");
                    while (groups.find()) {
                        String size = groups.group(2) != null ? groups.group(2) : groups.group(4);
                        assertThat(Integer.parseInt(size)).as("group size from a table built in full: " + where)
                            .isIn(of54 ? List.of(6) : List.of(2, 3, 4, 5, 10));
                    }
                }
                if (item.atom().equals("how-many-groups")) {
                    for (String text : texts) {
                        assertThat(ints(text)).as("54 is the only total past 50: " + where)
                            .allMatch(x -> x <= 50 || x == 54);
                    }
                }
                if (item.atom().equals("balance-swap") || item.atom().equals("recipe-scale")) {
                    assertThat(NUMBER.matcher(item.stem()).results().map(r -> Integer.parseInt(r.group())).toList())
                        .as("C07 multiplies by 2 or 3 only: " + where).anyMatch(x -> x == 2 || x == 3);
                }
            }
            case "M.MEAS.COMPARE", "M.MEAS.NONSTD", "M.MEAS.CAPNONSTD" -> {
                for (String text : texts) {
                    assertThat(text.toLowerCase()).as("non-standard units only: " + where).doesNotContainPattern(
                        "\\b(cm|m|km|mm|kg|g|l|ml|metres?|meters?|grams?|kilograms?|litres?|liters?)\\b");
                }
            }
            case "M.TIME.CALENDAR", "M.TIME.DURATION", "M.TIME.HOUR" -> {
                for (String text : texts) {
                    assertThat(text.toLowerCase()).as("o'clock and whole hours only: " + where)
                        .doesNotContainPattern("half past|quarter|\\bminutes?\\b(?! hand)|\\b(am|pm|a\\.m\\.|p\\.m\\.)\\b");
                    if (!item.atom().equals("month-order")) {
                        assertThat(text).as("February's length needs leap years (out of scope): " + where)
                            .doesNotContain("February");
                    }
                    Matcher clock = Pattern.compile("(\\d+) o'clock").matcher(text);
                    while (clock.find()) {
                        assertThat(Integer.parseInt(clock.group(1))).as("an hour from 1 to 12: " + where)
                            .isBetween(1, 12);
                    }
                }
            }
            case "M.ALG.GROW" -> {
                if (item.atom().equals("block-pattern")) {
                    List<Integer> towers = ints(item.diagram().alt().replaceFirst("^3 stacks", ""));
                    assertThat(towers).as("3 towers: " + where).hasSize(3);
                    assertThat(towers.get(1) - towers.get(0)).as("grows by 1 to 3 blocks: " + where).isBetween(1, 3);
                    break;
                }
                int step = growStep(item.stem());
                switch (item.atom()) {
                    case "add-same" -> assertThat(step).as("C04 adds the same number: " + where).isBetween(2, 10);
                    case "chart-pattern" -> assertThat(step).as("C03 jumps on the chart: " + where).isIn(3, 5, 7, 10);
                    default -> assertThat(step).as("C03 counts back: " + where).isIn(-1, -2, -3, -5, -10);
                }
            }
            case "M.ALG.REPEAT" -> {
                switch (item.atom()) {
                    case "growing-shape-pattern" -> assertThat(shapeRows(item)).as("3 rows: " + where).hasSize(3);
                    case "letter-sequence" -> {
                        assertThat(patternTokens(item)).as("letter pairs: " + where).hasSizeBetween(4, 5)
                            .allMatch(t -> t.matches("[A-Z]{2}|\\?")).doesNotContain("HI", "NO");
                        assertThat(solve(skill, item)).as("read aloud as a word: " + where).isNotIn("HI", "NO");
                    }
                    default -> {
                        List<String> seq = patternTokens(item);
                        assertThat(seq.size()).as(where).isLessThanOrEqualTo(Diagrams.MAX_SHAPES);
                        if (item.atom().equals("turning-pattern")) {
                            assertThat(period(seq)).as("quarter turns repeat after 4: " + where).isEqualTo(4);
                        } else {
                            assertThat(period(seq)).as("a unit of up to 3: " + where).isBetween(2, 3);
                        }
                    }
                }
            }
            case "M.GEO.SHAPES3D" -> {
                for (String text : texts) {
                    assertThat(text.toLowerCase()).as("faces, edges and corners only: " + where)
                        .doesNotContainPattern("vertex|vertices|prism|pyramid|net\\b");
                }
            }
            case "M.GEO.SHAPES2D", "M.DATA.SORT" -> {
                for (String text : texts) {
                    assertThat(text.toLowerCase()).as("circle, triangle, square, rectangle only: " + where)
                        .doesNotContainPattern("pentagon|hexagon|oval|semicircle|polygon");
                }
                if (skill.equals("M.DATA.SORT") && !item.atom().equals("count-in-picture")) {
                    Matcher list = Pattern.compile("said: (.+?)\\. (How many|Which table)").matcher(item.stem());
                    assertThat(list.find()).as(where).isTrue();
                    Map<String, Long> groups = Stream.of(list.group(1).split(", "))
                        .collect(Collectors.groupingBy(w -> w, Collectors.counting()));
                    assertThat(groups.size()).as("up to 5 groups: " + where).isLessThanOrEqualTo(5);
                    assertThat(groups.values()).as("about 15 in a group: " + where).allMatch(c -> c <= 15);
                }
            }
            case "M.GEO.LINES" -> {
                for (String text : texts) {
                    assertThat(text.toLowerCase()).as("no angles or parallel lines: " + where)
                        .doesNotContainPattern("angle|parallel|perpendicular");
                }
            }
            case "M.GEO.DIRECTIONS" -> {
                for (String text : texts) {
                    assertThat(text.toLowerCase()).as("four main directions only: " + where)
                        .doesNotContainPattern("(north|south)[- ]?(east|west)");
                }
            }
            case "M.DATA.PICTO" -> {
                Map<String, Integer> rows = pictograph(item);
                assertThat(rows.size()).as("up to 5 rows: " + where).isBetween(3, 5);
                assertThat(rows.values()).as("about 15 in a row: " + where).allMatch(c -> c <= 15);
                assertThat(item.diagram().alt()).as("one circle for one: " + where)
                    .startsWith("A pictograph where each circle stands for 1. ");
            }
            default -> {
            }
        }
    }

    /** The largest number any text of the item may show, from its chapter card. */
    private static int maxNumber(String skill, String atom) {
        return switch (skill) {
            case "M.MUL.CONCEPT" -> atom.equals("balance-swap") || atom.equals("recipe-scale") ? 20
                : atom.equals("build-table") ? 80 : 50;
            case "M.DIV.CONCEPT" -> atom.equals("how-many-groups") ? 54 : 50;
            case "M.MEAS.COMPARE", "M.MEAS.NONSTD", "M.MEAS.CAPNONSTD" -> 20;
            case "M.TIME.HOUR" -> 12;
            case "M.TIME.DURATION" -> 31;
            case "M.TIME.CALENDAR" -> 62;
            case "M.ALG.GROW" -> atom.equals("add-same") ? 50 : atom.equals("block-pattern") ? 20 : 100;
            case "M.ALG.REPEAT" -> atom.equals("growing-shape-pattern") ? 20 : 0;
            case "M.GEO.SHAPES3D", "M.GEO.SHAPES2D" -> 12;
            case "M.GEO.LINES", "M.GEO.DIRECTIONS" -> 0;
            case "M.DATA.SORT" -> 15;
            case "M.DATA.PICTO" -> 30;
            default -> atom.equals("carry-past-100") ? 110 : 100;
        };
    }

    // Independent solver: works each answer out from the stem alone.

    private static String solve(String skill, GeneratedItem item) {
        String s = item.stem();
        String atom = item.atom();
        List<Integer> n = NUMBER.matcher(s).results().map(r -> Integer.parseInt(r.group())).toList();
        Matcher m;
        return switch (skill) {
            case "M.NUM.PV100" -> {
                if (s.matches("^\\d tens? and \\d ones? make which number\\?$")) {
                    yield str(10 * n.get(0) + n.get(1));
                }
                if (s.matches("^How many tens are in \\d+\\?$")) {
                    yield str(n.get(0) / 10);
                }
                if (s.matches("^How many ones are in \\d+\\?$")) {
                    yield str(n.get(0) % 10);
                }
                if (s.matches("^\\d+ = (\\d+ \\+ \\?|\\? \\+ \\d+)$")) {
                    yield str(n.get(0) - n.get(1));
                }
                if (s.matches("^\\d tens? and how many more tens make 100\\?$")) {
                    yield str(10 - n.get(0));
                }
                if (s.matches("^There are \\d+ \\w+\\. How many full bags of 10 can you fill\\?$")) {
                    yield str(n.get(0) / 10);
                }
                assertThat(s).matches("^There are \\d+ \\w+\\. You fill bags of 10\\. How many are left over\\?$");
                yield str(n.get(0) % 10);
            }
            case "M.NUM.COMPARE100" -> {
                if ((m = Pattern.compile("^Which number is the (largest|smallest): (.+)\\?$").matcher(s)).matches()) {
                    List<Integer> list = ints(m.group(2));
                    yield str(m.group(1).equals("largest") ? list.stream().max(Integer::compare).orElseThrow()
                        : list.stream().min(Integer::compare).orElseThrow());
                }
                if (s.matches("^Which number comes just after \\d+\\?$")) {
                    yield str(n.get(0) + 1);
                }
                if (s.matches("^Which number comes just before \\d+\\?$")) {
                    yield str(n.get(0) - 1);
                }
                if (s.matches("^Which number comes between \\d+ and \\d+\\?$")) {
                    assertThat(n.get(1) - n.get(0)).as(s).isEqualTo(2);
                    yield str(n.get(0) + 1);
                }
                if ((m = Pattern.compile("^Use the digits (\\d) and (\\d) once each\\. What is the (largest|smallest) "
                    + "2-digit number you can make\\?$").matcher(s)).matches()) {
                    int hi = Math.max(n.get(0), n.get(1));
                    int lo = Math.min(n.get(0), n.get(1));
                    yield str(m.group(3).equals("largest") ? 10 * hi + lo : 10 * lo + hi);
                }
                m = Pattern.compile("^Put (.+) in order from largest to smallest\\. Which list is right\\?$").matcher(s);
                assertThat(m.matches()).as(s).isTrue();
                yield ints(m.group(1)).stream().sorted(Comparator.reverseOrder()).map(String::valueOf)
                    .collect(Collectors.joining(", "));
            }
            case "M.NUM.ORDINAL" -> {
                if ((m = Pattern.compile("^Which place comes just after (\\w+)\\?$").matcher(s)).matches()) {
                    yield OrdinalGenerator.ORDINALS.get(OrdinalGenerator.ORDINALS.indexOf(m.group(1)) + 1);
                }
                m = Pattern.compile("^Boats finish a race in this order: (.+)\\. (Which boat came (\\w+)|In which place "
                    + "did the (\\w+) boat finish)\\?$").matcher(s);
                assertThat(m.matches()).as(s).isTrue();
                List<String> boats = List.of(m.group(1).split(", "));
                yield m.group(3) != null ? boats.get(OrdinalGenerator.ORDINALS.indexOf(m.group(3)))
                    : OrdinalGenerator.ORDINALS.get(boats.indexOf(m.group(4)));
            }
            case "M.NUM.SKIP" -> {
                if ((m = Pattern.compile("^What comes next\\? (.+), \\?$").matcher(s)).matches()) {
                    List<Integer> seq = ints(m.group(1));
                    int step = seq.get(1) - seq.get(0);
                    for (int i = 2; i < seq.size(); i++) {
                        assertThat(seq.get(i) - seq.get(i - 1)).as("same jump: " + s).isEqualTo(step);
                    }
                    assertThat(JUMPS).as("chapter jumps: " + s).contains(Math.abs(step));
                    assertThat(atom.equals("count-back") ? -step : step).as("atom names the jump: " + s)
                        .isEqualTo(atom.equals("count-back") ? Math.abs(step) : Integer.parseInt(atom.substring(5)));
                    yield str(seq.get(seq.size() - 1) + step);
                }
                m = Pattern.compile("^Start at (\\d+) and jump on (\\d+) each time\\. Which of these numbers will you land "
                    + "on: (.+)\\?$").matcher(s);
                assertThat(m.matches()).as(s).isTrue();
                int start = Integer.parseInt(m.group(1));
                int k = Integer.parseInt(m.group(2));
                assertThat(JUMPS).contains(k);
                List<Integer> landed = ints(m.group(3)).stream().filter(x -> x > start && (x - start) % k == 0).toList();
                assertThat(landed).as("exactly one landing number: " + s).hasSize(1);
                yield str(landed.get(0));
            }
            case "M.ADD.MENTAL" -> {
                if (s.matches("^What is 10 more than \\d+\\?$")) {
                    yield str(n.get(1) + 10);
                }
                if (s.matches("^What is 10 less than \\d+\\?$")) {
                    yield str(n.get(1) - 10);
                }
                if (s.matches("^Start at \\d+\\. Jump on \\d tens?, then \\d ones?\\. Where do you land\\?$")) {
                    yield str(n.get(0) + 10 * n.get(1) + n.get(2));
                }
                assertThat(s).matches("^Start at \\d+\\. Jump back \\d tens?, then \\d ones?\\. Where do you land\\?$");
                yield str(n.get(0) - 10 * n.get(1) - n.get(2));
            }
            case "M.ADD.2D", "M.ADD.2D.CARRY", "M.SUB.2D", "M.SUB.2D.BORROW" -> {
                m = Pattern.compile("^(\\d+) ([+−]) (\\d+) = \\?$").matcher(s);
                assertThat(m.matches()).as(s).isTrue();
                int a = Integer.parseInt(m.group(1));
                int b = Integer.parseInt(m.group(3));
                yield str(m.group(2).equals("+") ? a + b : a - b);
            }
            case "M.ADDSUB.MISSING" -> {
                if (s.matches("^\\d+ \\+ \\? = \\d+$")
                    || s.matches("^You have \\d+ beads\\. How many more beads do you need to make \\d+\\?$")) {
                    yield str(n.get(1) - n.get(0));
                }
                assertThat(s).matches("^\\d+ − \\? = \\d+$");
                yield str(n.get(0) - n.get(1));
            }
            case "M.ADDSUB.WORD1" -> {
                assertThat(n).as(s).hasSize(2);
                yield str(atom.equals("story-add") ? n.get(0) + n.get(1) : n.get(0) - n.get(1));
            }
            case "M.MONEY.COUNT" -> {
                if (s.equals("How many paise make ₹1?")) {
                    yield "100";
                }
                if ((m = Pattern.compile("^How many (\\d+) paise coins make ₹1\\?$").matcher(s)).matches()) {
                    yield str(100 / Integer.parseInt(m.group(1)));
                }
                assertThat(s).startsWith("A purse has ");
                Matcher piece = Pattern.compile("(a|two|three|four|five) ₹(\\d+) (coin|note)s?").matcher(s);
                int total = 0;
                List<String> counts = List.of("", "a", "two", "three", "four", "five");
                while (piece.find()) {
                    total += counts.indexOf(piece.group(1)) * Integer.parseInt(piece.group(2));
                }
                yield str(total);
            }
            case "M.MONEY.BILLS" -> {
                List<Integer> rupees = RUPEES.matcher(s).results().map(r -> Integer.parseInt(r.group(1))).toList();
                if ((m = Pattern.compile("^One .+ costs ₹(\\d+)\\. How much do (\\d) .+ cost\\?$").matcher(s)).matches()) {
                    yield str(Integer.parseInt(m.group(1)) * Integer.parseInt(m.group(2)));
                }
                if (s.endsWith("What is the total cost?")) {
                    yield str(rupees.stream().mapToInt(Integer::intValue).sum());
                }
                assertThat(rupees).as(s).hasSize(2);
                yield str(rupees.get(0) - rupees.get(1));
            }
            case "M.MUL.CONCEPT" -> {
                if ((m = Pattern.compile("^(\\d+) groups of (\\d+) make how many\\?$").matcher(s)).matches()) {
                    yield str(n.get(0) * n.get(1));
                }
                if (s.matches("^(\\d+)( \\+ \\1)+ = \\?$")) {
                    yield str(n.stream().mapToInt(Integer::intValue).sum());
                }
                if ((m = Pattern.compile("^Which is the same as (.+)\\?$").matcher(s)).matches()) {
                    List<Integer> added = ints(m.group(1));
                    assertThat(m.group(1)).as(s).matches("^(\\d+)( \\+ \\1)+$");
                    yield added.size() + " × " + added.get(0);
                }
                if ((m = Pattern.compile("^(\\d+) × (\\d+) is the same as (\\d+) × what number\\?$").matcher(s))
                    .matches()) {
                    assertThat(m.group(3)).as(s).isEqualTo(m.group(2));
                    yield m.group(1);
                }
                if ((m = Pattern.compile("^(\\d+) × (\\d+) = (\\d+) and \\1 × (\\d+) = (\\d+)\\. What is \\1 × (\\d+)\\?$")
                    .matcher(s)).matches()) {
                    int g = Integer.parseInt(m.group(1));
                    int a = Integer.parseInt(m.group(2));
                    int b = Integer.parseInt(m.group(4));
                    int c = Integer.parseInt(m.group(6));
                    assertThat(Integer.parseInt(m.group(3))).as(s).isEqualTo(g * a);
                    assertThat(Integer.parseInt(m.group(5))).as(s).isEqualTo(g * b);
                    assertThat(c).as("the new table is the sum of the two: " + s).isEqualTo(a + b);
                    yield str(g * c);
                }
                if (atom.equals("balance-swap")) {
                    assertThat(s).matches("^1 \\w+ weighs as much as \\d \\w+\\. How many \\w+ weigh as much as \\d+ \\w+\\?$");
                    assertThat(item.diagram().alt()).as(s).endsWith("The two sides are level.");
                }
                // Stories, balance swaps and recipes: the product of the numbers (a leading "1 coconut" changes nothing).
                assertThat(n).as(s).hasSizeBetween(2, 3);
                yield str(n.stream().reduce(1, (a, b) -> a * b));
            }
            case "M.DIV.CONCEPT" -> {
                assertThat(n).as(s).hasSize(2);
                assertThat(n.get(0) % n.get(1)).as("no remainder: " + s).isZero();
                yield str(n.get(0) / n.get(1));
            }
            case "M.TIME.CALENDAR" -> {
                if ((m = Pattern.compile("^Which month comes just (after|before) (\\w+)\\?$").matcher(s)).matches()) {
                    yield MONTHS.get(Math.floorMod(MONTHS.indexOf(m.group(2)) + (m.group(1).equals("after") ? 1 : -1), 12));
                }
                if ((m = Pattern.compile("^Today is (\\w+)\\. (What day will it be tomorrow|What day was it yesterday|"
                    + "What day will it be in (\\d) days|What day was it (\\d) days ago)\\?$").matcher(s)).matches()) {
                    int step = m.group(2).contains("tomorrow") ? 1 : m.group(2).contains("yesterday") ? -1
                        : m.group(3) != null ? Integer.parseInt(m.group(3)) : -Integer.parseInt(m.group(4));
                    yield DAYS.get(Math.floorMod(DAYS.indexOf(m.group(1)) + step, 7));
                }
                if ((m = Pattern.compile("^How many days are there in (\\d) weeks?\\?$").matcher(s)).matches()) {
                    yield str(7 * Integer.parseInt(m.group(1)));
                }
                if ((m = Pattern.compile("^How many days are there in (\\w+)\\?$").matcher(s)).matches()) {
                    yield str(MONTH_DAYS.get(MONTHS.indexOf(m.group(1))));
                }
                if ((m = Pattern.compile("^How many days are there in (\\w+) and (\\w+) together\\?$").matcher(s))
                    .matches()) {
                    int a = MONTHS.indexOf(m.group(1));
                    int b = MONTHS.indexOf(m.group(2));
                    assertThat(b).as("months next to each other: " + s).isEqualTo((a + 1) % 12);
                    yield str(MONTH_DAYS.get(a) + MONTH_DAYS.get(b));
                }
                if ((m = Pattern.compile("^In this month, the (\\d+)(\\w\\w) is a (\\w+)\\. What day is the (\\d+)(\\w\\w)\\?$")
                    .matcher(s)).matches()) {
                    int a = Integer.parseInt(m.group(1));
                    int b = Integer.parseInt(m.group(4));
                    assertThat(m.group(2)).as(s).isEqualTo(suffix(a));
                    assertThat(m.group(5)).as(s).isEqualTo(suffix(b));
                    assertThat(b).as("in one 30-day month: " + s).isGreaterThan(a).isLessThanOrEqualTo(30);
                    yield DAYS.get(Math.floorMod(DAYS.indexOf(m.group(3)) + b - a, 7));
                }
                m = Pattern.compile("^A month has (30|31) days\\. The 1st is a (\\w+)\\. How many (\\w+)s are in the month\\?$")
                    .matcher(s);
                assertThat(m.matches()).as(s).isTrue();
                int first = DAYS.indexOf(m.group(2));
                int asked = DAYS.indexOf(m.group(3));
                yield str((int) IntStream.rangeClosed(1, Integer.parseInt(m.group(1)))
                    .filter(date -> (first + date - 1) % 7 == asked).count());
            }
            case "M.TIME.DURATION" -> {
                if ((m = Pattern.compile("^(.+) Does it take a few hours, days or months\\?$").matcher(s))
                    .matches()) {
                    assertThat(TAKES).as(s).containsKey(m.group(1));
                    yield TAKES.get(m.group(1));
                }
                if ((m = Pattern.compile("at (\\d+) o'clock and \\w+ (?:\\w+ )*?at (\\d+) o'clock\\. How many hours")
                    .matcher(s)).find()) {
                    yield str(Integer.parseInt(m.group(2)) - Integer.parseInt(m.group(1)));
                }
                if ((m = Pattern.compile("starts at (\\d+) o'clock and lasts (\\d+) hours?\\. At what time does it end\\?$")
                    .matcher(s)).find()) {
                    yield (Integer.parseInt(m.group(1)) + Integer.parseInt(m.group(2))) + " o'clock";
                }
                if ((m = Pattern.compile("^A seed is planted on the (\\d+)\\w\\w of (\\w+)\\. It sprouts (\\d+) days later\\. "
                    + "On what date of the month does it sprout\\?$").matcher(s)).matches()) {
                    int date = Integer.parseInt(m.group(1)) + Integer.parseInt(m.group(3));
                    assertThat(date).as("a date in " + m.group(2) + ": " + s)
                        .isLessThanOrEqualTo(MONTH_DAYS.get(MONTHS.indexOf(m.group(2))));
                    yield str(date);
                }
                m = Pattern.compile("^Today is the (\\d+)\\w\\w\\. A festival is on the (\\d+)\\w\\w of the same month\\. "
                    + "In how many days is the festival\\?$").matcher(s);
                assertThat(m.matches()).as(s).isTrue();
                yield str(Integer.parseInt(m.group(2)) - Integer.parseInt(m.group(1)));
            }
            case "M.TIME.HOUR" -> {
                if ((m = Pattern.compile("^At (\\d+) o'clock, which number does the (hour|minute) hand point to\\?$")
                    .matcher(s)).matches()) {
                    yield m.group(2).equals("hour") ? m.group(1) : "12";
                }
                assertThat(s).endsWith(" at the time on this clock. What time is it?");
                m = Pattern.compile("The short hour hand points to (\\d+) and the long minute hand points to 12\\.$")
                    .matcher(item.diagram().alt());
                assertThat(m.find()).as("the clock shows an o'clock time: " + item.diagram().alt()).isTrue();
                yield m.group(1) + " o'clock";
            }
            case "M.MEAS.COMPARE" -> {
                if (atom.equals("longest-path")) {
                    Map<String, Integer> paths = new java.util.LinkedHashMap<>();
                    Matcher p = Pattern.compile("the (\\w+) path is (\\d+) steps", Pattern.CASE_INSENSITIVE).matcher(s);
                    while (p.find()) {
                        paths.put(p.group(1), Integer.parseInt(p.group(2)));
                    }
                    boolean longest = s.endsWith("Which path is the longest?");
                    assertThat(longest || s.endsWith("Which path is the shortest?")).as(s).isTrue();
                    assertThat(new HashSet<>(paths.values())).as("no tie: " + s).hasSameSizeAs(paths.values());
                    yield "the " + paths.entrySet().stream().max(Comparator.comparingInt(
                        e -> longest ? e.getValue() : -e.getValue())).orElseThrow().getKey() + " path";
                }
                if (atom.equals("heavier-balance")) {
                    m = Pattern.compile("^A (\\w+ bag) and a (\\w+ bag) are on a balance\\. Which bag is (heavier|lighter)\\?$")
                        .matcher(s);
                    assertThat(m.matches()).as(s).isTrue();
                    String alt = item.diagram().alt();
                    assertThat(alt).as(s).startsWith("A balance with " + m.group(1) + " on the left pan and " + m.group(2)
                        + " on the right pan.");
                    if (alt.endsWith("The two sides are level.")) {
                        yield "they weigh the same";
                    }
                    boolean leftDown = alt.endsWith("The left side is lower.");
                    assertThat(leftDown || alt.endsWith("The right side is lower.")).as(alt).isTrue();
                    boolean wantLeft = leftDown == m.group(3).equals("heavier");
                    yield "the " + (wantLeft ? m.group(1) : m.group(2));
                }
                Matcher clue = Pattern.compile("The (\\w+) bag is (heavier|lighter) than the (\\w+) bag\\.").matcher(s);
                Set<String> bags = new HashSet<>();
                Set<String> lighterThanSome = new HashSet<>();
                Set<String> heavierThanSome = new HashSet<>();
                while (clue.find()) {
                    String heavy = clue.group(2).equals("heavier") ? clue.group(1) : clue.group(3);
                    String light = clue.group(2).equals("heavier") ? clue.group(3) : clue.group(1);
                    bags.add(heavy);
                    bags.add(light);
                    lighterThanSome.add(light);
                    heavierThanSome.add(heavy);
                }
                assertThat(bags).as(s).hasSize(3);
                boolean heaviest = s.endsWith("Which bag is the heaviest?");
                List<String> found = bags.stream().filter(b -> !(heaviest ? lighterThanSome : heavierThanSome)
                    .contains(b)).toList();
                assertThat(found).as("one answer from the clues: " + s).hasSize(1);
                yield "the " + found.get(0) + " bag";
            }
            case "M.MEAS.NONSTD" -> {
                if (atom.equals("taller-by")) {
                    Matcher q = Pattern.compile("How many blocks taller is the (\\w+) than the (\\w+)\\?$").matcher(s);
                    assertThat(q.find()).as(s).isTrue();
                    Matcher stack = Pattern.compile("(\\d+) blocks? \\((\\w+)\\)").matcher(item.diagram().alt());
                    Map<String, Integer> heights = new java.util.HashMap<>();
                    while (stack.find()) {
                        heights.put(stack.group(2), Integer.parseInt(stack.group(1)));
                    }
                    int diff = heights.get(q.group(1)) - heights.get(q.group(2));
                    assertThat(diff).as(s).isPositive();
                    yield str(diff);
                }
                if (atom.equals("bigger-unit")) {
                    m = Pattern.compile("^A (girl|boy) and (her|his) ([\\w ]+?) measure the same \\w+ in (\\w+)\\. (Her|His) "
                        + "([\\w ]+?)'s (hand|foot) is bigger\\. Who counts (more|fewer) \\4\\?$").matcher(s);
                    assertThat(m.matches()).as(s).isTrue();
                    assertThat(m.group(6)).as(s).isEqualTo(m.group(3));
                    yield m.group(8).equals("more") ? "the " + m.group(1) : m.group(2) + " " + m.group(3);
                }
                assertThat(n).as(s).hasSize(2);
                yield str(atom.equals("join-lengths") ? n.get(0) + n.get(1) : n.get(0) - n.get(1));
            }
            case "M.MEAS.CAPNONSTD" -> {
                if (atom.equals("holds-more")) {
                    m = Pattern.compile("^A (\\w+) fills (\\d+) glasses with water\\. A (\\w+) fills (\\d+) glasses\\. "
                        + "Which holds (more|less)\\?$").matcher(s);
                    assertThat(m.matches()).as(s).isTrue();
                    int a = Integer.parseInt(m.group(2));
                    int b = Integer.parseInt(m.group(4));
                    if (a == b) {
                        yield "they hold the same";
                    }
                    yield "the " + ((a > b) == m.group(5).equals("more") ? m.group(1) : m.group(3));
                }
                if (atom.equals("holds-most")) {
                    Map<String, Integer> cups = new java.util.LinkedHashMap<>();
                    Matcher c = Pattern.compile("[Aa] (\\w+) fills (\\d+) cups").matcher(s);
                    while (c.find()) {
                        cups.put(c.group(1), Integer.parseInt(c.group(2)));
                    }
                    assertThat(cups).as(s).hasSize(3);
                    assertThat(new HashSet<>(cups.values())).as("no tie: " + s).hasSize(3);
                    boolean most = s.endsWith("Which holds the most?");
                    yield "the " + cups.entrySet().stream().max(Comparator.comparingInt(
                        e -> most ? e.getValue() : -e.getValue())).orElseThrow().getKey();
                }
                if (atom.equals("bigger-cup")) {
                    m = Pattern.compile("measured once with (.+?) and once with (.+?)\\. Which do you need (more|fewer) of\\?$")
                        .matcher(s);
                    assertThat(m.find()).as(s).isTrue();
                    String small = m.group(1).matches("spoons|small cups") ? m.group(1) : m.group(2);
                    String big = small.equals(m.group(1)) ? m.group(2) : m.group(1);
                    assertThat(big).as(s).matches("big glasses|big mugs");
                    yield m.group(3).equals("more") ? small : big;
                }
                assertThat(n).as(s).hasSize(2);
                yield str(n.get(0) - n.get(1));
            }
            case "M.ALG.GROW" -> {
                if (atom.equals("block-pattern")) {
                    assertThat(s).endsWith("How many blocks will the next tower have?");
                    List<Integer> t = ints(item.diagram().alt().replaceFirst("^3 stacks", ""));
                    assertThat(t.get(2) - t.get(1)).as("towers grow evenly: " + s).isEqualTo(t.get(1) - t.get(0));
                    yield str(2 * t.get(2) - t.get(1));
                }
                String[] parts = growTerms(s);
                int hidden = List.of(parts).indexOf("?");
                assertThat(s.contains("What number comes next?")).as(s).isEqualTo(hidden == parts.length - 1);
                yield str(Integer.parseInt(parts[hidden - 1]) + growStep(s));
            }
            case "M.ALG.REPEAT" -> {
                if (atom.equals("growing-shape-pattern")) {
                    List<Integer> rows = shapeRows(item);
                    int step = rows.get(1) - rows.get(0);
                    assertThat(step).as("the rows grow: " + s).isPositive();
                    assertThat(rows.get(2) - rows.get(1)).as("by the same each time: " + s).isEqualTo(step);
                    yield str(rows.get(2) + step);
                }
                List<String> seq = patternTokens(item);
                if (atom.equals("letter-sequence")) {
                    int at = seq.indexOf("?");
                    int start = (at == 0 ? seq.get(1).charAt(0) - 1 : seq.get(0).charAt(0));
                    for (int i = 0; i < seq.size(); i++) {
                        if (i != at) {
                            assertThat(seq.get(i)).as("one letter on: " + s)
                                .isEqualTo("" + (char) (start + i) + (char) (start + i + 1));
                        }
                    }
                    yield "" + (char) (start + at) + (char) (start + at + 1);
                }
                if (atom.equals("turning-pattern")) {
                    List<String> ways = List.of("up", "right", "down", "left");
                    int turn = Math.floorMod(ways.indexOf(seq.get(1)) - ways.indexOf(seq.get(0)), 4);
                    assertThat(turn).as("a quarter turn: " + s).isIn(1, 3);
                    assertThat(Math.floorMod(ways.indexOf(seq.get(2)) - ways.indexOf(seq.get(1)), 4)).as(s)
                        .isEqualTo(turn);
                }
                int p = period(seq);
                int hidden = seq.indexOf("?");
                for (int i = hidden % p; i < seq.size(); i += p) {
                    if (i != hidden) {
                        yield seq.get(i);
                    }
                }
                throw new AssertionError("no shown item in the hidden place's position of the unit: " + s);
            }
            case "M.GEO.SHAPES3D" -> switch (atom) {
                case "match-object" -> {
                    m = Pattern.compile("^(.+) looks like which solid shape\\?$").matcher(s);
                    assertThat(m.matches()).as(s).isTrue();
                    String object = m.group(1).substring(0, 1).toLowerCase() + m.group(1).substring(1);
                    yield solidOf(object);
                }
                case "name-solid" -> {
                    if (s.contains("every face is a square")) {
                        yield "cube";
                    }
                    if (s.contains("long rectangles")) {
                        yield "cuboid";
                    }
                    if (s.contains("2 flat round faces")) {
                        yield "cylinder";
                    }
                    if (s.contains("just 1 corner")) {
                        yield "cone";
                    }
                    assertThat(s).as(s).contains("curved all over");
                    yield "sphere";
                }
                case "face-shape" -> {
                    m = Pattern.compile(" puts (.+) on paper and traces round it\\.").matcher(s);
                    assertThat(m.find()).as(s).isTrue();
                    yield switch (m.group(1)) {
                        case "a cube" -> "square";
                        case "the long side of a cuboid" -> "rectangle";
                        case "the end of a cylinder", "the flat bottom of a cone" -> "circle";
                        default -> throw new AssertionError("unknown face: " + s);
                    };
                }
                case "odd-one-out" -> {
                    List<String> options = ((Mcq) item.body()).options().stream().map(Option::text).toList();
                    Map<String, Long> solids = options.stream().collect(Collectors.groupingBy(
                        ChapterGeneratorSelfTest::solidOf, Collectors.counting()));
                    assertThat(solids).as("one odd solid: " + options).hasSize(2).containsValue(1L);
                    yield options.stream().filter(o -> solids.get(solidOf(o)) == 1).findFirst().orElseThrow();
                }
                case "count-faces" -> "6";
                case "count-edges" -> "12";
                default -> {
                    m = Pattern.compile("(?:does a|shaped like a) (cube|cuboid|cylinder|cone|sphere)\\b").matcher(s);
                    assertThat(m.find()).as(s).isTrue();
                    yield switch (m.group(1)) {
                        case "cone" -> "1";
                        case "cylinder", "sphere" -> "0";
                        default -> "8";
                    };
                }
            };
            case "M.GEO.SHAPES2D" -> switch (atom) {
                case "name-shape" -> shapeFromWords(item.diagram().alt());
                case "face-of-object" -> {
                    m = Pattern.compile(" traces round (.+) on paper\\.").matcher(s);
                    assertThat(m.find()).as(s).isTrue();
                    yield TRACED.get(m.group(1));
                }
                case "curved-no-corner" -> "circle";
                default -> {
                    m = Pattern.compile("^How many corners does a (\\w+) have\\?$").matcher(s);
                    if (m.matches()) {
                        yield str(CORNERS.get(m.group(1)));
                    }
                    m = Pattern.compile(" draws (?:2 (\\w+)s|a (\\w+) and a (\\w+))\\. How many corners are there in all\\?$")
                        .matcher(s);
                    assertThat(m.find()).as(s).isTrue();
                    yield str(m.group(1) != null ? 2 * CORNERS.get(m.group(1))
                        : CORNERS.get(m.group(2)) + CORNERS.get(m.group(3)));
                }
            };
            case "M.GEO.LINES" -> {
                if (s.equals("What kind of line is this?")) {
                    yield kindWord(lineKind(item.diagram().alt()));
                }
                if ((m = Pattern.compile("^What kind of line does (.+) make\\?$").matcher(s)).matches()) {
                    yield kindWord(EVERYDAY_LINES.get(m.group(1)));
                }
                m = Pattern.compile(" Which line is (straight|curved|standing \\(vertical\\)|sleeping \\(horizontal\\)"
                    + "|slanting)\\?$").matcher(s);
                assertThat(m.find()).as(s).isTrue();
                String asked = m.group(1);
                Matcher line = Pattern.compile("Line ([A-D]) is (.+?)\\.").matcher(item.diagram().alt());
                List<String> found = new ArrayList<>();
                while (line.find()) {
                    String kind = kindWord(lineKind(line.group(2)));
                    if (asked.equals("straight") ? !kind.equals("curved") : kind.equals(asked)) {
                        found.add("Line " + line.group(1));
                    }
                }
                assertThat(found).as("exactly one line of the kind: " + item.diagram().alt()).hasSize(1);
                yield found.get(0);
            }
            case "M.GEO.DIRECTIONS" -> solveDirections(item);
            case "M.DATA.SORT" -> switch (atom) {
                case "count-in-list" -> {
                    m = Pattern.compile("said: (.+)\\. How many children chose (.+)\\?$").matcher(s);
                    assertThat(m.find()).as(s).isTrue();
                    String asked = m.group(2);
                    yield str((int) Stream.of(m.group(1).split(", ")).filter(asked::equals).count());
                }
                case "count-in-picture" -> {
                    m = Pattern.compile("How many (\\w+)s are there\\?$").matcher(s);
                    assertThat(m.find()).as(s).isTrue();
                    String asked = m.group(1);
                    yield str((int) patternTokens(item).stream().filter(asked::equals).count());
                }
                default -> {
                    m = Pattern.compile("said: (.+)\\. Which table is right\\?$").matcher(s);
                    assertThat(m.find()).as(s).isTrue();
                    Map<String, Long> counts = Stream.of(m.group(1).split(", "))
                        .collect(Collectors.groupingBy(w -> w, Collectors.counting()));
                    List<String> right = ((Mcq) item.body()).options().stream().map(Option::text).filter(t -> {
                        Map<String, Long> table = new java.util.HashMap<>();
                        for (String row : t.split(" \\| ")) {
                            String[] kv = row.split(": ");
                            table.put(kv[0], Long.parseLong(kv[1]));
                        }
                        return table.equals(counts);
                    }).toList();
                    assertThat(right).as("exactly one right table: " + s).hasSize(1);
                    yield right.get(0);
                }
            };
            case "M.DATA.PICTO" -> {
                Map<String, Integer> rows = pictograph(item);
                if ((m = Pattern.compile("How many children chose (.+)\\?$").matcher(s)).find()
                    && !s.contains("How many more")) {
                    yield str(rows.get(m.group(1)));
                }
                if ((m = Pattern.compile("Which did the (most|fewest) children choose\\?$").matcher(s)).find()) {
                    boolean most = m.group(1).equals("most");
                    int best = most ? java.util.Collections.max(rows.values()) : java.util.Collections.min(rows.values());
                    List<String> top = rows.entrySet().stream().filter(e -> e.getValue() == best).map(Map.Entry::getKey)
                        .toList();
                    assertThat(top).as("no tie: " + rows).hasSize(1);
                    yield top.get(0);
                }
                if ((m = Pattern.compile("Did more children choose (.+) or (.+), or the same number\\?$").matcher(s))
                    .find()) {
                    int a = rows.get(m.group(1));
                    int b = rows.get(m.group(2));
                    yield a == b ? "the same number" : a > b ? m.group(1) : m.group(2);
                }
                m = Pattern.compile("How many more children chose (.+) than (.+)\\?$").matcher(s);
                assertThat(m.find()).as(s).isTrue();
                int diff = rows.get(m.group(1)) - rows.get(m.group(2));
                assertThat(diff).as(s).isPositive();
                yield str(diff);
            }
            default -> throw new AssertionError("no solver for " + skill);
        };
    }

    /** A number pattern's terms as shown, "?" for the hidden one. */
    private static String[] growTerms(String stem) {
        Matcher m = Pattern.compile("(What number comes next|Which number is missing)\\? ([\\d?, ]+)$").matcher(stem);
        assertThat(m.find()).as(stem).isTrue();
        return m.group(2).split(", ");
    }

    /** The change from one term to the next, the same between every two shown neighbours. */
    private static int growStep(String stem) {
        String[] parts = growTerms(stem);
        Integer step = null;
        for (int i = 1; i < parts.length; i++) {
            if (!parts[i].equals("?") && !parts[i - 1].equals("?")) {
                int d = Integer.parseInt(parts[i]) - Integer.parseInt(parts[i - 1]);
                assertThat(step == null || step == d).as("the same change each time: " + stem).isTrue();
                step = d;
            }
        }
        assertThat(step).as("two shown neighbours: " + stem).isNotNull();
        return step;
    }

    // The test's own answer keys for the shapes and lines questions.

    static final Map<String, String> SOLID_OF = Map.ofEntries(
        Map.entry("a dice", "cube"), Map.entry("an ice cube", "cube"), Map.entry("a cube of paneer", "cube"),
        Map.entry("a sugar cube", "cube"), Map.entry("a matchbox", "cuboid"), Map.entry("a brick", "cuboid"),
        Map.entry("a thick book", "cuboid"), Map.entry("a chalk box", "cuboid"), Map.entry("a drum", "cylinder"),
        Map.entry("a candle", "cylinder"), Map.entry("a round tin", "cylinder"), Map.entry("a pipe", "cylinder"),
        Map.entry("an ice-cream cone", "cone"), Map.entry("a birthday cap", "cone"),
        Map.entry("a mehendi cone", "cone"), Map.entry("a clown's hat", "cone"), Map.entry("a ball", "sphere"),
        Map.entry("an orange", "sphere"), Map.entry("a laddoo", "sphere"), Map.entry("a marble", "sphere"));

    static final Map<String, String> TRACED = Map.ofEntries(
        Map.entry("a bottle cap", "circle"), Map.entry("a coin", "circle"), Map.entry("a bangle", "circle"),
        Map.entry("a postcard", "rectangle"), Map.entry("the top of a matchbox", "rectangle"),
        Map.entry("a ruler", "rectangle"), Map.entry("a carrom board", "square"),
        Map.entry("a square paper napkin", "square"), Map.entry("a samosa", "triangle"),
        Map.entry("half of a sandwich cut from corner to corner", "triangle"));

    static final Map<String, Integer> CORNERS = Map.of("circle", 0, "triangle", 3, "square", 4, "rectangle", 4);

    static final Map<String, String> EVERYDAY_LINES = Map.ofEntries(
        Map.entry("a flagpole", "vertical"), Map.entry("a coconut tree that grows straight up", "vertical"),
        Map.entry("the edge of an open door", "vertical"), Map.entry("the floor of a room", "horizontal"),
        Map.entry("the top of a table", "horizontal"), Map.entry("a ruled line in a notebook", "horizontal"),
        Map.entry("a slide in a park", "slanting"), Map.entry("a ladder leaning on a wall", "slanting"),
        Map.entry("the roof of a tent", "slanting"));

    private static String solidOf(String object) {
        String solid = SOLID_OF.get(object);
        assertThat(solid).as("known object: " + object).isNotNull();
        return solid;
    }

    private static String shapeFromWords(String alt) {
        if (alt.contains("one curved edge and no corners")) {
            return "circle";
        }
        if (alt.contains("3 straight sides")) {
            return "triangle";
        }
        if (alt.contains("all the same length")) {
            return "square";
        }
        assertThat(alt).contains("2 long and 2 short");
        return "rectangle";
    }

    /** A line's kind from its alt text: vertical, horizontal, slanting or curved. */
    private static String lineKind(String words) {
        String w = words.toLowerCase();
        if (w.contains("straight up and down")) {
            return "vertical";
        }
        if (w.contains("flat from side to side")) {
            return "horizontal";
        }
        if (w.contains("leans to one side")) {
            return "slanting";
        }
        assertThat(w).contains("bends");
        return "curved";
    }

    private static String kindWord(String kind) {
        return switch (kind) {
            case "vertical" -> "standing (vertical)";
            case "horizontal" -> "sleeping (horizontal)";
            default -> kind;
        };
    }

    /** A pattern's items in order, "?" for the hidden one: from the picture for shapes, the stem for letters. */
    private static List<String> patternTokens(GeneratedItem item) {
        String list;
        if (item.diagram() != null) {
            Matcher m = Pattern.compile("^(?:Shapes|Which way each triangle points,) (?:in two rows, )?from left to right"
                + "(?: and top to bottom)?: (.+)\\.$").matcher(item.diagram().alt());
            assertThat(m.matches()).as(item.diagram().alt()).isTrue();
            list = m.group(1);
        } else {
            list = item.stem().substring(item.stem().lastIndexOf("? ") + 2);
        }
        return Stream.of(list.replace(" and ", ", ").split(", ")).map(t -> t.equals("a question mark") ? "?" : t)
            .toList();
    }

    /** The number of shapes in each row of a growing pattern's picture. */
    private static List<Integer> shapeRows(GeneratedItem item) {
        assertThat(item.diagram().alt()).startsWith("Rows of ");
        return ints(item.diagram().alt());
    }

    /** The shortest repeating unit (1–4) that fits every shown item; fails if none does. */
    private static int period(List<String> seq) {
        for (int p = 1; p <= 4; p++) {
            boolean fits = true;
            for (int i = p; i < seq.size() && fits; i++) {
                String a = seq.get(i);
                String b = seq.get(i - p);
                fits = a.equals("?") || b.equals("?") || a.equals(b);
            }
            if (fits) {
                return p;
            }
        }
        throw new AssertionError("no repeating unit of up to 4 in " + seq);
    }

    /** Pictograph rows from the alt text: label to number of circles. */
    private static Map<String, Integer> pictograph(GeneratedItem item) {
        String alt = item.diagram().alt();
        String prefix = "A pictograph where each circle stands for 1. ";
        assertThat(alt).startsWith(prefix);
        Map<String, Integer> rows = new java.util.LinkedHashMap<>();
        for (String row : alt.substring(prefix.length(), alt.length() - 1).replace(" and ", ", ").split(", ")) {
            Matcher m = Pattern.compile("^(.+): (\\d+) circles?$").matcher(row);
            assertThat(m.matches()).as(row).isTrue();
            rows.put(m.group(1), Integer.parseInt(m.group(2)));
        }
        return rows;
    }

    static final List<String> SIDES = List.of("in front of you", "on your right", "behind you", "on your left");
    static final List<String> COMPASS = List.of("north", "east", "south", "west");

    private static String solveDirections(GeneratedItem item) {
        String s = item.stem();
        Matcher m = Pattern.compile("^You stand in your classroom\\. (.+?) is in front of you, (.+?) is on your right, "
            + "(.+?) is behind you and (.+?) is on your left\\. (.+?) What is (.+?) now\\?$").matcher(s);
        if (m.matches()) {
            List<String> around = List.of(m.group(1).substring(0, 1).toLowerCase() + m.group(1).substring(1),
                m.group(2), m.group(3), m.group(4));
            int turn = switch (m.group(5)) {
                case "You turn to your right." -> 1;
                case "You turn to your left." -> 3;
                case "You turn around to face the other way.", "You turn to your right, and then to your right again.",
                     "You turn to your left, and then to your left again." -> 2;
                default -> throw new AssertionError("unknown turn: " + s);
            };
            // Turning right by a quarter brings what was on your right to the front, and so on round.
            return around.get((SIDES.indexOf(m.group(6)) + turn) % 4);
        }
        m = Pattern.compile("^(\\w+) and (\\w+) stand face to face\\. \\1 holds a flag in the (right|left) hand\\. Where "
            + "is the flag, as \\2 sees it\\?$").matcher(s);
        if (m.matches()) {
            return "on " + m.group(2) + "'s " + (m.group(3).equals("right") ? "left" : "right") + " side";
        }
        m = Pattern.compile("^(\\w+) stands facing (\\w+)\\. Which direction is (on \\1's right|behind \\1|on \\1's left)\\?$")
            .matcher(s);
        if (m.matches()) {
            int faces = COMPASS.indexOf(m.group(2));
            int side = m.group(3).endsWith("right") ? 1 : m.group(3).startsWith("behind") ? 2 : 3;
            return COMPASS.get((faces + side) % 4);
        }
        List<String> cells = new ArrayList<>();
        Matcher row = Pattern.compile("(?:Top|Middle|Bottom) row: ([^.]+)\\.").matcher(item.diagram().alt());
        while (row.find()) {
            cells.addAll(List.of(row.group(1).split(", ")));
        }
        assertThat(cells).hasSize(9);
        assertThat(item.diagram().alt()).contains("north at the top, south at the bottom, west on the left and east on "
            + "the right");
        if ((m = Pattern.compile("What is just (north|east|south|west) of the (.+)\\?$").matcher(s)).find()) {
            int from = cells.indexOf(m.group(2));
            int dir = COMPASS.indexOf(m.group(1));
            int r = from / 3 + (dir == 0 ? -1 : dir == 2 ? 1 : 0);
            int c = from % 3 + (dir == 1 ? 1 : dir == 3 ? -1 : 0);
            String there = cells.get(r * 3 + c);
            assertThat(there).as(s).isNotEqualTo("empty");
            return "the " + there;
        }
        m = Pattern.compile("In which direction is the (.+) from the (.+)\\?$").matcher(s);
        assertThat(m.find()).as(s).isTrue();
        int to = cells.indexOf(m.group(1));
        int from = cells.indexOf(m.group(2));
        int dr = to / 3 - from / 3;
        int dc = to % 3 - from % 3;
        assertThat(Math.abs(dr) + Math.abs(dc)).as("next squares: " + s).isEqualTo(1);
        return dr == -1 ? "north" : dr == 1 ? "south" : dc == 1 ? "east" : "west";
    }

    /** The one option that is a true fact using the same three numbers as the given fact. */
    private static String correctOption(GeneratedItem item) {
        return ((Mcq) item.body()).options().stream().filter(Option::correct).findFirst().orElseThrow().text();
    }

    private static void checkFactFamily(GeneratedItem item, Mcq mcq, String where) {
        Matcher given = Pattern.compile("^(\\d+) \\+ (\\d+) = (\\d+)\\. Which fact is in the same family\\?$")
            .matcher(item.stem());
        assertThat(given.matches()).as(where).isTrue();
        List<Integer> family = List.of(Integer.parseInt(given.group(1)), Integer.parseInt(given.group(2)),
            Integer.parseInt(given.group(3)));
        assertThat(family.get(0) + family.get(1)).isEqualTo(family.get(2));
        List<String> inFamily = mcq.options().stream().map(Option::text).filter(t -> {
            Matcher f = Pattern.compile("^(\\d+) ([+−]) (\\d+) = (\\d+)$").matcher(t);
            assertThat(f.matches()).as(where).isTrue();
            int a = Integer.parseInt(f.group(1));
            int b = Integer.parseInt(f.group(3));
            int c = Integer.parseInt(f.group(4));
            boolean holds = f.group(2).equals("+") ? a + b == c : a - b == c;
            List<Integer> used = new ArrayList<>(List.of(a, b, c));
            List<Integer> want = new ArrayList<>(family);
            used.sort(null);
            want.sort(null);
            return holds && used.equals(want);
        }).toList();
        assertThat(inFamily).as("exactly one family fact: " + where).containsExactly(correctOption(item));
    }

    private static List<Integer> ints(String list) {
        return NUMBER.matcher(list).results().map(r -> Integer.parseInt(r.group())).toList();
    }

    /** st, nd, rd or th after a date. */
    private static String suffix(int n) {
        if (n % 100 >= 11 && n % 100 <= 13) {
            return "th";
        }
        return n % 10 == 1 ? "st" : n % 10 == 2 ? "nd" : n % 10 == 3 ? "rd" : "th";
    }

    private static String str(int n) {
        return Integer.toString(n);
    }

    private static boolean revealed(String text, String answer) {
        return Pattern.compile("(^|[^\\p{L}\\p{N}])" + Pattern.quote(answer.toLowerCase()) + "($|[^\\p{L}\\p{N}])")
            .matcher(text.toLowerCase()).find();
    }

    // Wiring and edge cases.

    @Test
    void registryServesEveryNumberStrandSkill() {
        GeneratorRegistry registry = new GeneratorRegistry(null, null);
        for (String skill : NUMBER_STRAND) {
            assertThat(registry.forSkill(skill)).as(skill).isPresent();
        }
        Set<String> served = GeneratorRegistry.CHAPTER_GENERATORS.stream().flatMap(g -> g.skills().stream())
            .collect(Collectors.toSet());
        Set<String> expected = new HashSet<>(NUMBER_STRAND);
        expected.addAll(MUL_TIME_MEASURE);
        expected.addAll(SHAPES_PATTERNS_DATA);
        expected.addAll(Grade5NumberSelfTest.SKILLS);
        expected.addAll(Grade5MeasureTimeSelfTest.SKILLS);
        expected.addAll(Grade5MulDivSelfTest.SKILLS);
        expected.addAll(Grade5FractionSelfTest.SKILLS);
        expected.addAll(Grade5DataSelfTest.SKILLS);
        expected.addAll(Grade5TurnsMapsSelfTest.SKILLS);
        expected.addAll(Grade5ShapesSelfTest.SKILLS);
        expected.addAll(DecimalPercentSelfTest.SKILLS);
        expected.addAll(LargeMeasureSelfTest.SKILLS);
        expected.addAll(HcfFractionSumsSelfTest.SKILLS);
        expected.add(OrderOfOperationsSelfTest.SKILL);
        expected.add(NumberSentenceGenerator.SKILL);
        assertThat(served).isEqualTo(expected);
        for (String skill : MUL_TIME_MEASURE) {
            assertThat(registry.forSkill(skill)).as(skill).isPresent();
        }
    }

    @Test
    void everyAtomHasPlainWords() {
        for (ChapterGenerator gen : GeneratorRegistry.CHAPTER_GENERATORS) {
            for (String skill : gen.skills()) {
                for (String atom : gen.atoms(skill)) {
                    String label = gen.label(atom);
                    assertThat(label).as(atom).isNotBlank().isNotEqualTo(atom).matches("[a-z0-9 ,'-]+")
                        .doesNotContain("2d");
                    assertThat(GeneratorRegistry.atomLabel(skill, atom)).contains(label);
                }
            }
        }
        assertThat(GeneratorRegistry.atomLabel("M.MUL.FACTS.6-9", "7x8")).isEmpty();
    }

    @Test
    void easySkipCountingComesWithANumberLine() {
        SkipCountGenerator gen = new SkipCountGenerator();
        long withLine = IntStream.range(0, 200).filter(s -> gen.generate(new GenRequest(s, SkipCountGenerator.SKILL, 1,
            Map.of("atom", "skip-2"))).diagram() != null).count();
        assertThat(withLine).as("all but starts near 100, where the answer would end the line").isGreaterThan(180);
        GeneratedItem item = gen.generate(new GenRequest(3, SkipCountGenerator.SKILL, 1, Map.of("atom", "skip-3")));
        assertThat(item.diagram().alt()).startsWith("A number line from ").contains("Dots are at")
            .doesNotContain("question mark");
        assertThat(gen.generate(new GenRequest(3, SkipCountGenerator.SKILL, 4, Map.of("atom", "skip-2"))).diagram())
            .as("no picture once the child types answers at difficulty 4").isNull();
    }

    @Test
    void clocksAndBalancesComeWithTheirPictures() {
        TimeGenerator time = new TimeGenerator();
        for (long seed = 0; seed < 50; seed++) {
            GeneratedItem clock = time.generate(new GenRequest(seed, TimeGenerator.HOUR, 3, Map.of("atom", "read-clock")));
            assertThat(clock.diagram()).isNotNull();
            assertThat(clock.diagram().alt()).startsWith("A clock face with the numbers 1 to 12.");
            MeasureGenerator measure = new MeasureGenerator();
            assertThat(measure.generate(new GenRequest(seed, MeasureGenerator.COMPARE, 2,
                Map.of("atom", "heavier-balance"))).diagram().alt()).startsWith("A balance with ");
            assertThat(measure.generate(new GenRequest(seed, MeasureGenerator.NONSTD, 4,
                Map.of("atom", "taller-by"))).diagram().alt()).startsWith("2 stacks of blocks");
        }
    }

    @Test
    void shapesLinesPlansAndPictographsComeWithTheirPictures() {
        for (long seed = 0; seed < 50; seed++) {
            assertThat(new PatternGenerator().generate(new GenRequest(seed, PatternGenerator.REPEAT, 2,
                Map.of("atom", "shape-pattern"))).diagram().alt()).startsWith("Shapes ").contains("a question mark");
            assertThat(new FlatShapesGenerator().generate(new GenRequest(seed, FlatShapesGenerator.SHAPES, 1,
                Map.of("atom", "name-shape"))).diagram().alt()).startsWith("A flat shape with ");
            assertThat(new FlatShapesGenerator().generate(new GenRequest(seed, FlatShapesGenerator.LINES, 2,
                Map.of("atom", "slanting"))).diagram().alt()).startsWith("4 lines labelled A, B, C and D.");
            assertThat(new DataGenerator().generate(new GenRequest(seed, DataGenerator.PICTO, 1,
                Map.of("atom", "read-most"))).diagram().alt()).startsWith("A pictograph where each circle stands for 1.");
            assertThat(new DirectionsGenerator().generate(new GenRequest(seed, DirectionsGenerator.SKILL, 1,
                Map.of("atom", "compass-directions"))).diagram().alt()).startsWith("A plan of a room seen from above");
        }
    }

    /** The corrected C04 and C08 cards: each new kind and each wider limit is really served. */
    @Test
    void correctedCardLimitsAreUsed() {
        Set<String> kinds = new HashSet<>();
        int longest = 0;
        boolean table = false;
        boolean of54 = false;
        for (long seed = 0; seed < 2000; seed++) {
            kinds.add(new PatternGenerator().generate(new GenRequest(seed, PatternGenerator.REPEAT, 3)).atom());
            List<Integer> same = ints(new PatternGenerator().generate(new GenRequest(seed, PatternGenerator.GROW, 3,
                Map.of("atom", "add-same"))).stem());
            longest = Math.max(longest, same.stream().max(Integer::compare).orElseThrow());
            table |= ((NumberAnswer) new MulDivConceptGenerator().generate(new GenRequest(seed,
                MulDivConceptGenerator.MUL, 4, Map.of("atom", "build-table"))).body()).answer() == 80;
            of54 |= new MulDivConceptGenerator().generate(new GenRequest(seed, MulDivConceptGenerator.DIV, 4,
                Map.of("atom", "how-many-groups"))).stem().startsWith("54 ");
        }
        assertThat(kinds).containsExactlyInAnyOrder("shape-pattern", "letter-pattern", "growing-shape-pattern",
            "letter-sequence", "turning-pattern");
        assertThat(longest).as("number patterns past the old limit of 30").isGreaterThan(30);
        assertThat(table).as("10 × 8 = 80").isTrue();
        assertThat(of54).as("54 in groups of 6").isTrue();
    }

    @Test
    void solidsAreNeverNamedByTheirObject() {
        SolidsGenerator gen = new SolidsGenerator();
        for (long seed = 0; seed < 300; seed++) {
            String stem = gen.generate(new GenRequest(seed, SolidsGenerator.SKILL, 1, Map.of("atom", "match-object")))
                .stem();
            String object = stem.substring(0, stem.indexOf(" looks like"));
            assertThat(object.toLowerCase()).as(stem).doesNotContainPattern("cube|cuboid|cylinder|cone|sphere");
        }
    }

    @Test
    void timesFactsAreReadAloudAsTimes() {
        GeneratedItem item = new MulDivConceptGenerator().generate(new GenRequest(4, MulDivConceptGenerator.MUL, 4,
            Map.of("atom", "swap-order")));
        assertThat(item.stemAudio()).contains(" times ").doesNotContain("×");
    }

    @Test
    void atomsKeepTheirOwnNumberRules() {
        TwoDigitAddSubGenerator gen = new TwoDigitAddSubGenerator();
        assertThat(gen.generate(new GenRequest(5, TwoDigitAddSubGenerator.SUB, 2, Map.of("atom", "n-minus-n")))
            .stem()).matches("^(\\d+) − \\1 = \\?$");
        assertThat(gen.generate(new GenRequest(5, TwoDigitAddSubGenerator.SUB, 2, Map.of("atom", "minus-zero")))
            .stem()).matches("^\\d+ − 0 = \\?$");
        GeneratedItem borrow = gen.generate(new GenRequest(9, TwoDigitAddSubGenerator.BORROW, 3,
            Map.of("atom", "open-ten-2d-2d")));
        assertThat(((NumberAnswer) borrow.body()).errorTags()).containsValues(ErrorTags.SMALLER_FROM_LARGER,
            ErrorTags.FORGOT_BORROW);
    }

    @Test
    void rejectsUnknownAtomAndWrongSkill() {
        assertThatThrownBy(() -> new PlaceValue100Generator().generate(new GenRequest(1, PlaceValue100Generator.SKILL, 1,
            Map.of("atom", "7x8")))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PlaceValue100Generator().generate(new GenRequest(1, "M.NUM.SKIP", 1)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void differentSeedsGiveVariety() {
        for (ChapterGenerator gen : GeneratorRegistry.CHAPTER_GENERATORS) {
            for (String skill : skillsHere(gen).toList()) {
                Set<String> stems = new HashSet<>();
                for (long s = 0; s < 200; s++) {
                    stems.add(gen.generate(new GenRequest(s, skill, 3)).stem());
                }
                assertThat(stems).as(gen.id() + " " + skill).hasSizeGreaterThan(20);
            }
        }
    }
}
