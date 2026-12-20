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

    /** Atoms whose answer is one of the options shown rather than a number to work out. */
    static final Set<String> CHOICE_ATOMS = Set.of("compare-tens", "compare-ones", "order-descending",
        "position-word", "name-position", "after-position", "will-land", "fact-family");

    static final Set<Integer> JUMPS = Set.of(1, 2, 3, 5, 7, 10);
    static final Pattern NUMBER = Pattern.compile("\\d+");
    static final Pattern RUPEES = Pattern.compile("₹(\\d+)");

    static Stream<Arguments> cases() {
        return GeneratorRegistry.CHAPTER_GENERATORS.stream().flatMap(g -> g.skills().stream().flatMap(s ->
            IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(g, s, d))));
    }

    static Stream<Arguments> atomCases() {
        return GeneratorRegistry.CHAPTER_GENERATORS.stream().flatMap(g -> g.skills().stream().flatMap(s ->
            g.atoms(s).stream().flatMap(a -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(g, s, a, d)))));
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
        assertThat(gen.atoms(skill)).as(where).contains(item.atom());

        boolean choice = CHOICE_ATOMS.contains(item.atom());
        String answer = choice && item.atom().equals("fact-family") ? correctOption(item) : solve(skill, item);
        assertThat(revealed(item.hint(), answer)).as("hint gives away answer: " + where).isFalse();
        if (item.diagram() != null) {
            assertThat(revealed(item.diagram().alt(), answer)).as("picture gives away answer: " + where).isFalse();
        }

        List<String> shown = new ArrayList<>();
        switch (item.body()) {
            case Mcq mcq -> {
                int expected = d == 1 ? 3 : 4;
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
        int max = item.atom().equals("carry-past-100") ? 110 : 100;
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
            default -> {
            }
        }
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
            default -> throw new AssertionError("no solver for " + skill);
        };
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
        assertThat(served).isEqualTo(NUMBER_STRAND);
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
            for (String skill : gen.skills()) {
                Set<String> stems = new HashSet<>();
                for (long s = 0; s < 200; s++) {
                    stems.add(gen.generate(new GenRequest(s, skill, 3)).stem());
                }
                assertThat(stems).as(gen.id() + " " + skill).hasSizeGreaterThan(20);
            }
        }
    }
}
