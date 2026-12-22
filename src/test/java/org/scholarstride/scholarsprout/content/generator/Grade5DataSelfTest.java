package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
 * Self-test for the Grade 5 data skills and number patterns (docs#60): for every skill and difficulty 1,000 items, and
 * for every atom at every difficulty 200 more. Each item is solved again from its stem and its picture's alt text by
 * solvers written apart from the generators, and checked against the Maths Mela 5 cards (content
 * {@code chapters/maths/NCERT.MM5.C15} and {@code C04} O5): up to 6 categories, totals up to 100, icons for 2, 3, 5 or
 * 10 with half icons only for an even scale, single bars on whole steps, whole numbers to 99,999. The Grade 2 limits of
 * {@code M.DATA.PICTO} and {@code M.ALG.GROW} stay in {@link ChapterGeneratorSelfTest}.
 */
class Grade5DataSelfTest {

    static final Set<String> SKILLS = Set.of("M.DATA.PICTO", "M.DATA.BAR", "M.DATA.INTERPRET", "M.ALG.GROW");
    /** The skills only this test checks. */
    static final Set<String> OWN_SKILLS = Set.of("M.DATA.BAR", "M.DATA.INTERPRET");
    static final Set<String> CHOICE_ATOMS = Set.of("choose-scale", "check-bars", "most-least", "true-statement");

    static final Pattern ENTRY = Pattern.compile("([A-Za-z][A-Za-z0-9 ]*?): (\\d+)");
    static final Pattern ICONS = Pattern.compile("([A-Za-z][A-Za-z0-9 ]*?): (half a circle|(\\d+)( and a half)? circles?)");
    static final Pattern NUMBER = Pattern.compile("\\d{1,3}(?:,\\d{3})+|\\d+");
    static final Pattern EQUATION = Pattern.compile(
        "((?:[\\d,]*\\d) (?:[+−×÷] [\\d,]*\\d ?)+)= ([\\d,]*\\d)");

    record Case(ChapterGenerator gen, String skill) {

        int grade() {
            return gen.grades(skill).isEmpty() ? 0 : 5;
        }

        Map<String, String> params(String atom) {
            Map<String, String> p = new HashMap<>();
            if (grade() == 5) {
                p.put("grade", "5");
            }
            if (atom != null) {
                p.put("atom", atom);
            }
            return p;
        }

        @Override
        public String toString() {
            return gen.id() + " " + skill;
        }
    }

    static List<Case> skillCases() {
        return GeneratorRegistry.CHAPTER_GENERATORS.stream().flatMap(g -> g.skills().stream().filter(SKILLS::contains)
            .map(s -> new Case(g, s))).toList();
    }

    static Stream<Arguments> cases() {
        return skillCases().stream().flatMap(c -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(c, d)));
    }

    static Stream<Arguments> atomCases() {
        return skillCases().stream().flatMap(c -> c.gen().atoms(c.skill(), c.grade()).stream()
            .flatMap(a -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(c, a, d))));
    }

    @Test
    void everySkillIsServed() {
        assertThat(skillCases().stream().map(Case::skill)).containsExactlyInAnyOrderElementsOf(SKILLS);
    }

    @ParameterizedTest(name = "{0} difficulty {1}")
    @MethodSource("cases")
    void thousandItemsAreValidAndInScope(Case c, int difficulty) {
        // The data of a graph question is in its picture, so the picture counts as part of the question.
        Set<String> questions = new HashSet<>();
        for (long seed = 0; seed < 1000; seed++) {
            GeneratedItem item = check(c, new GenRequest(seed * 7919 + difficulty, c.skill(), difficulty,
                c.params(null)));
            questions.add(item.stem() + (item.diagram() == null ? "" : item.diagram().alt()));
        }
        assertThat(questions).as("variety").hasSizeGreaterThan(100);
    }

    @ParameterizedTest(name = "{0} atom {1} difficulty {2}")
    @MethodSource("atomCases")
    void everyAtomWorksAtEveryDifficulty(Case c, String atom, int difficulty) {
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = check(c, new GenRequest(seed * 104729 + difficulty, c.skill(), difficulty,
                c.params(atom)));
            assertThat(item.atom()).isEqualTo(atom);
        }
    }

    /** A Grade 5 child gets the Grade 5 limits; a stored item without {@code grade} still rebuilds as Grade 2's. */
    @Test
    void theGradeDecidesTheLimitsOfASharedSkill() {
        for (Case c : skillCases()) {
            if (c.grade() == 0) {
                continue;
            }
            assertThat(c.gen().paramsFor(c.skill(), 5)).isEqualTo(Map.of("grade", "5"));
            assertThat(c.gen().paramsFor(c.skill(), 4)).isEmpty();
            assertThat(c.gen().paramsFor(c.skill(), 2)).isEmpty();
            assertThat(c.gen().atoms(c.skill(), 2)).doesNotContainAnyElementsOf(c.gen().atoms(c.skill(), 5));
            for (long seed = 0; seed < 200; seed++) {
                assertThat(c.gen().atoms(c.skill(), 2)).contains(
                    c.gen().generate(new GenRequest(seed, c.skill(), 5)).atom());
            }
        }
    }

    private static GeneratedItem check(Case c, GenRequest req) {
        ChapterGenerator gen = c.gen();
        GeneratedItem item = gen.generate(req);
        int d = req.difficulty();
        String where = c + " seed " + req.seed() + ": " + item;

        assertThat(item.skill()).as(where).isEqualTo(req.skill());
        assertThat(item.difficulty()).as(where).isEqualTo(d);
        assertThat(item.generator().params()).as(where).isEqualTo(req.params());
        assertThat(gen.generate(req)).as("deterministic: " + where).isEqualTo(item);
        assertThat(gen.atoms(req.skill(), c.grade())).as(where).contains(item.atom());
        for (String text : List.of(item.stem(), item.hint(), item.explanation())) {
            assertThat(text).as(where).isNotBlank().doesNotContain("..").doesNotContain("{").doesNotContain("  ");
            assertThat(text).as("no negative or decimal numbers: " + where)
                .doesNotContainPattern("(^|[^\\d\\p{L}])-\\d|\\d\\.\\d");
            assertThat(text).as("big numbers grouped: " + where).doesNotContainPattern("(?<![\\d,])\\d{4,}");
            assertThat(text).as("out of scope: " + where).doesNotContainPattern("(?i)\\b(mean|average|median|pie|line graph)\\b");
            for (int number : ints(text)) {
                assertThat(number).as(where).isBetween(0, 99_999);
            }
        }

        boolean choice = CHOICE_ATOMS.contains(item.atom());
        List<String> options = item.body() instanceof Mcq mcq ? mcq.options().stream().map(Option::text).toList()
            : List.of();
        String answer = solve(item, options, where);
        assertThat(revealed(item.hint(), answer)).as("hint gives away answer: " + where).isFalse();
        assertThat(revealed(item.explanation(), answer)).as("explanation reaches the answer: " + where).isTrue();
        checkEquations(item.explanation(), where);

        switch (item.body()) {
            case Mcq mcq -> {
                int expected = d == 1 ? 3 : 4;
                if (choice) {
                    assertThat(mcq.options().size()).as(where).isBetween(3, expected);
                } else {
                    assertThat(d).as(where).isLessThanOrEqualTo(2);
                    assertThat(mcq.options()).as(where).hasSize(expected);
                }
                assertThat(mcq.options().stream().filter(Option::correct).map(Option::text)).as(where)
                    .containsExactly(answer);
                assertThat(options).as("distinct options: " + where).doesNotHaveDuplicates();
                for (Option o : mcq.options()) {
                    if (!o.correct()) {
                        assertThat(o.errorTag()).as("distractor tagged: " + where).isIn(ErrorTags.ALL);
                    }
                }
            }
            case NumberAnswer num -> {
                assertThat(choice).as("choice atoms are always MCQ: " + where).isFalse();
                assertThat(d).as(where).isGreaterThanOrEqualTo(3);
                assertThat((long) num.answer()).as(where).isEqualTo(ints(answer).get(0).longValue());
                assertThat(num.errorTags()).as(where).doesNotContainKey(Integer.toString(num.answer()));
                assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
            }
            default -> throw new AssertionError("unexpected body " + where);
        }
        return item;
    }

    // Solvers

    /** Category to value, from the table in the stem or, without one, from the picture's alt text. */
    private static Map<String, Integer> data(GeneratedItem item, String where) {
        Map<String, Integer> data = item.stem().contains("The table shows ") ? table(item.stem())
            : picture(item, where);
        checkData(data, where);
        return data;
    }

    private static void checkData(Map<String, Integer> data, String where) {
        assertThat(data.size()).as("3 to 6 categories: " + where).isBetween(3, 6);
        assertThat(sum(data)).as("totals up to 100: " + where).isLessThanOrEqualTo(100);
        assertThat(data.values()).as("no ties: " + where).doesNotHaveDuplicates().allMatch(v -> v > 0);
    }

    private static Map<String, Integer> table(String stem) {
        String text = stem.substring(stem.indexOf("The table shows ") + 16);
        return entries(text.substring(0, text.indexOf('.')));
    }

    private static Map<String, Integer> entries(String text) {
        Map<String, Integer> data = new LinkedHashMap<>();
        Matcher m = ENTRY.matcher(text);
        while (m.find()) {
            data.put(m.group(1).replaceFirst("^and ", ""), Integer.parseInt(m.group(2)));
        }
        return data;
    }

    /** The full word for a graph label: Mon is Monday, the rest are the same. */
    private static String word(String label) {
        return List.of("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday").stream()
            .filter(day -> label.length() == 3 && day.startsWith(label)).findFirst().orElse(label);
    }

    private static Map<String, Integer> picture(GeneratedItem item, String where) {
        assertThat(item.diagram()).as("a picture: " + where).isNotNull();
        String alt = item.diagram().alt();
        Map<String, Integer> data = new LinkedHashMap<>();
        if (alt.startsWith("A bar graph")) {
            Matcher axis = Pattern.compile("in steps of (\\d+), from 0 to (\\d+)\\. (.*)\\.$").matcher(alt);
            assertThat(axis.find()).as(alt).isTrue();
            int step = Integer.parseInt(axis.group(1));
            entries(axis.group(3).replace(" and ", ", ")).forEach((k, v) -> data.put(word(k), v));
            assertThat(data.values()).as("bars end on a line: " + where).allMatch(v -> v % step == 0)
                .allMatch(v -> v < Integer.parseInt(axis.group(2)));
            return data;
        }
        Matcher key = Pattern.compile("^A pictograph where each circle stands for (\\d+) [^.]+\\. (.*)\\.$").matcher(alt);
        assertThat(key.find()).as(alt).isTrue();
        int scale = Integer.parseInt(key.group(1));
        assertThat(scale).as(where).isIn(2, 3, 5, 10);
        String rows = key.group(2).replaceAll("(circles?) and (?=[A-Za-z0-9 ]+:)", "$1, ");
        Matcher m = ICONS.matcher(rows);
        while (m.find()) {
            boolean half = m.group(3) == null || m.group(4) != null;
            int whole = m.group(3) == null ? 0 : Integer.parseInt(m.group(3));
            assertThat(half && scale % 2 != 0).as("half icons only for an even scale: " + where).isFalse();
            data.put(word(m.group(1)), whole * scale + (half ? scale / 2 : 0));
        }
        return data;
    }

    /** The last sentence but for a closing remark: the question itself. */
    private static String question(String stem) {
        String[] sentences = stem.split("(?<=[.?]) ");
        return sentences[sentences.length - 1];
    }

    /** The categories named in {@code text}, in order. */
    private static List<String> named(Map<String, Integer> data, String text) {
        return data.keySet().stream().filter(k -> at(text, k) >= 0)
            .sorted((a, b) -> Integer.compare(at(text, a), at(text, b))).toList();
    }

    private static int at(String text, String word) {
        Matcher m = Pattern.compile("\\b" + Pattern.quote(word) + "\\b").matcher(text);
        return m.find() ? m.start() : -1;
    }

    private static int sum(Map<String, Integer> data) {
        return data.values().stream().mapToInt(Integer::intValue).sum();
    }

    private static String solve(GeneratedItem item, List<String> options, String where) {
        String s = item.stem();
        String q = question(s);
        return switch (item.atom()) {
            case "read-bar", "read-scaled-icon", "half-icon" -> {
                Map<String, Integer> data = data(item, where);
                assertThat(q).as(where).startsWith("How many ");
                assertThat(named(data, q)).as(where).hasSize(1);
                if (item.atom().equals("half-icon")) {
                    assertThat(item.explanation()).as(where).contains("and a half circles");
                }
                yield str(data.get(named(data, q).get(0)));
            }
            case "draw-bar", "icons-needed" -> {
                List<Integer> n = ints(s.replace("with 1 icon for", "with an icon for"));
                assertThat(n).as(where).hasSize(2);
                assertThat(n.get(1) % n.get(0)).as(where).isZero();
                if (item.atom().equals("icons-needed")) {
                    assertThat(n.get(0)).as(where).isIn(2, 3, 5, 10);
                }
                assertThat(n.get(1)).as(where).isLessThanOrEqualTo(100);
                yield str(n.get(1) / n.get(0));
            }
            case "check-bars" -> {
                Map<String, Integer> table = data(item, where);
                Map<String, Integer> bars = picture(item, where);
                assertThat(bars.keySet()).as(where).isEqualTo(table.keySet());
                List<String> off = table.keySet().stream().filter(k -> !table.get(k).equals(bars.get(k))).toList();
                assertThat(off).as("exactly one wrong bar: " + where).hasSize(1);
                yield off.get(0);
            }
            case "bar-to-pictograph" -> {
                Map<String, Integer> data = data(item, where);
                Matcher m = Pattern.compile("with 1 icon for (\\d+) ").matcher(s);
                assertThat(m.find()).as(where).isTrue();
                int scale = Integer.parseInt(m.group(1));
                assertThat(data.values()).as("whole icons: " + where).allMatch(v -> v % scale == 0);
                yield str(data.get(named(data, q).get(0)) / scale);
            }
            case "most-least" -> {
                Map<String, Integer> data = data(item, where);
                int best = q.contains(" most ") ? Collections.max(data.values()) : Collections.min(data.values());
                assertThat(q).as(where).containsPattern(" (most|fewest|least) ");
                yield data.keySet().stream().filter(k -> data.get(k) == best).findFirst().orElseThrow();
            }
            case "total" -> {
                Map<String, Integer> data = data(item, where);
                List<String> two = named(data, q);
                assertThat(two.size()).as(where).isIn(0, 2);
                yield str(two.isEmpty() ? sum(data) : data.get(two.get(0)) + data.get(two.get(1)));
            }
            case "difference", "scaled-difference" -> {
                Map<String, Integer> data = data(item, where);
                assertThat(q).as(where).startsWith("How many more ").contains(" than ");
                List<String> two = named(data, q);
                assertThat(two).as(where).hasSize(2);
                int gap = data.get(two.get(0)) - data.get(two.get(1));
                assertThat(gap).as(where).isPositive();
                yield str(gap);
            }
            case "calculate-from-graph" -> {
                Map<String, Integer> data = data(item, where);
                String tail = s.substring(s.indexOf("shows what they found. ") + 23);
                List<String> named = named(data, tail);
                assertThat(named).as(where).hasSize(1);
                // The number that is not part of the category's name (Class 3) or the "1 kg" it is for.
                List<Integer> n = ints(tail.replace(named.get(0), "").replace("1 kg of food could", ""));
                assertThat(n).as(where).hasSize(1);
                yield str(data.get(named.get(0)) * n.get(0));
            }
            case "more-or-less-than" -> {
                Matcher ask = Pattern.compile(" (more|less|fewer) than (\\d+) (hours?|books?)\\?$").matcher(s);
                assertThat(ask.find()).as(where).isTrue();
                int cut = Integer.parseInt(ask.group(2));
                Matcher m = Pattern.compile("(\\d+) (?:hours?|books?): (\\d+)").matcher(s);
                int answer = 0;
                int groups = 0;
                int used = 0;
                while (m.find()) {
                    int hours = Integer.parseInt(m.group(1));
                    groups++;
                    if (ask.group(1).equals("more") ? hours > cut : hours < cut) {
                        answer += Integer.parseInt(m.group(2));
                        used++;
                    }
                }
                assertThat(groups).as(where).isBetween(3, 6);
                assertThat(used).as("at least two groups to add: " + where).isGreaterThanOrEqualTo(2);
                yield str(answer);
            }
            case "true-statement" -> {
                Map<String, Integer> data = data(item, where);
                List<String> right = options.stream().filter(o -> isTrue(o, data, where)).toList();
                assertThat(right).as("exactly one true sentence: " + where).hasSize(1);
                yield right.get(0);
            }
            case "count-features" -> countFeatures(s, where);
            case "choose-scale" -> {
                Map<String, Integer> data = data(item, where);
                int best = Stream.of(10, 5, 3, 2).filter(k -> data.values().stream().allMatch(v -> v % k == 0))
                    .findFirst().orElseThrow();
                yield options.stream().filter(o -> o.startsWith("1 icon for " + best + " ")).findFirst().orElseThrow();
            }
            case "consecutive-next-sum" -> {
                Matcher m = Pattern.compile("([\\d,+ ]+) = (\\?|[\\d,]*\\d)").matcher(s);
                List<List<Integer>> sums = new ArrayList<>();
                while (m.find()) {
                    List<Integer> terms = ints(m.group(1));
                    checkConsecutive(terms, where);
                    if (!m.group(2).equals("?")) {
                        assertThat(ints(m.group(2)).get(0)).as(where).isEqualTo(add(terms));
                    }
                    sums.add(terms);
                }
                assertThat(sums).as(where).hasSize(3);
                assertThat(sums.get(1).get(0) - sums.get(0).get(0)).as(where).isEqualTo(1);
                assertThat(sums.get(2).get(0) - sums.get(1).get(0)).as(where).isEqualTo(1);
                yield str(add(sums.get(2)));
            }
            case "consecutive-sum" -> {
                List<Integer> terms = ints(q);
                checkConsecutive(terms, where);
                yield str(add(terms));
            }
            case "consecutive-middle" -> {
                int count = s.contains(" three numbers ") ? 3 : 5;
                assertThat(s).as(where).contains(count == 3 ? " three numbers " : " five numbers ");
                int total = ints(s).get(0);
                List<Integer> middles = IntStream.rangeClosed(1, total).filter(x ->
                    IntStream.rangeClosed(x - count / 2, x + count / 2).sum() == total).boxed().toList();
                assertThat(middles).as(where).hasSize(1);
                yield str(middles.get(0));
            }
            default -> throw new AssertionError("no solver for " + where);
        };
    }

    private static boolean isTrue(String sentence, Map<String, Integer> data, String where) {
        List<String> named = named(data, sentence);
        int first = data.get(named.get(0));
        if (sentence.startsWith("More ")) {
            assertThat(named).as(where).hasSize(2);
            return first > data.get(named.get(1));
        }
        int number = ints(sentence).get(0);
        if (sentence.contains(" more ")) {
            assertThat(named).as(where).hasSize(2);
            return first - data.get(named.get(1)) == number;
        }
        assertThat(named).as(where).hasSize(1);
        return first == number;
    }

    private static String countFeatures(String s, String where) {
        Matcher ask = Pattern.compile("How many children have (both )?(a cap|glasses|a book)(?: (and|but not) "
            + "(a cap|glasses|a book))?\\?$").matcher(s);
        assertThat(ask.find()).as(where).isTrue();
        Matcher child = Pattern.compile("([A-Z][a-z]+) has ([^.]+)\\.").matcher(s);
        int children = 0;
        int answer = 0;
        while (child.find()) {
            children++;
            boolean has = child.group(2).contains(ask.group(2));
            boolean other = ask.group(4) != null && child.group(2).contains(ask.group(4));
            answer += has && (ask.group(3) == null || other == ask.group(3).equals("and")) ? 1 : 0;
        }
        assertThat(children).as(where).isEqualTo(6);
        return str(answer);
    }

    private static void checkConsecutive(List<Integer> terms, String where) {
        assertThat(terms.size()).as(where).isBetween(3, 5);
        for (int i = 1; i < terms.size(); i++) {
            assertThat(terms.get(i) - terms.get(i - 1)).as("one after another: " + where).isEqualTo(1);
        }
    }

    /** Every sum, difference, product or quotient written in an explanation is right. */
    private static void checkEquations(String text, String where) {
        Matcher m = EQUATION.matcher(text);
        while (m.find()) {
            String[] parts = m.group(1).trim().split(" ");
            long value = ints(parts[0]).get(0);
            for (int i = 1; i < parts.length; i += 2) {
                long next = ints(parts[i + 1]).get(0);
                switch (parts[i]) {
                    case "+" -> value += next;
                    case "−" -> value -= next;
                    case "×" -> value *= next;
                    default -> {
                        assertThat(value % next).as(where).isZero();
                        value /= next;
                    }
                }
            }
            assertThat((long) ints(m.group(2)).get(0)).as("explanation adds up: " + where).isEqualTo(value);
        }
    }

    private static int add(List<Integer> terms) {
        return terms.stream().mapToInt(Integer::intValue).sum();
    }

    private static List<Integer> ints(String text) {
        return NUMBER.matcher(text).results().map(r -> Integer.parseInt(r.group().replace(",", "")))
            .collect(Collectors.toList());
    }

    private static String str(int n) {
        return String.format(java.util.Locale.ROOT, "%,d", n);
    }

    private static boolean revealed(String text, String answer) {
        return Pattern.compile("(^|[^\\p{L}\\p{N},])" + Pattern.quote(answer.toLowerCase())
            + "($|[^\\p{L}\\p{N},]|,(?!\\d))").matcher(text.toLowerCase()).find();
    }
}
