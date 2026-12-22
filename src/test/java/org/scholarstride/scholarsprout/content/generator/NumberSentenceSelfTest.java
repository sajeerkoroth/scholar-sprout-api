package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntBinaryOperator;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
 * Self-test for {@code M.ALG.MISSING} (docs#60) at both its grades: 1,000 items per difficulty and 200 more per atom.
 * Each item is solved again from its stem by trying every whole number, not by the generator's arithmetic, and
 * checked against the Maths Mela 5 card NCERT.MM5.C09 (+ − × ÷, whole numbers to 100, one missing number) or the
 * small Grade 2 version (+ and −, to 20).
 */
class NumberSentenceSelfTest {

    static final String SKILL = NumberSentenceGenerator.SKILL;
    static final NumberSentenceGenerator GEN = new NumberSentenceGenerator();
    static final Pattern SENTENCE = Pattern.compile("(\\d+|\\?) ([+−×÷]) (\\d+|\\?) = (\\d+|\\?) ([+−×÷]) (\\d+|\\?)");
    static final Pattern STEP = Pattern.compile("(\\d+) ([+−×÷]) (\\d+) = (\\d+)");
    static final Pattern INT = Pattern.compile("\\d+");
    static final List<String> THREE = List.of("Always true", "Sometimes true", "Never true");
    /** Numbers a statement is tried with: enough to pass every number a statement names. */
    static final int TRIED = 120;

    static Stream<Arguments> cases() {
        return Stream.of(2, 5).flatMap(g -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(g, d)));
    }

    static Stream<Arguments> atomCases() {
        return Stream.of(2, 5).flatMap(g -> GEN.atoms(SKILL, g).stream()
            .flatMap(a -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(g, a, d))));
    }

    static Map<String, String> params(int grade, String atom) {
        Map<String, String> p = new HashMap<>(GEN.paramsFor(SKILL, grade));
        if (atom != null) {
            p.put("atom", atom);
        }
        return p;
    }

    @ParameterizedTest(name = "grade {0} difficulty {1}")
    @MethodSource("cases")
    void thousandItemsAreValidAndInScope(int grade, int d) {
        for (long seed = 0; seed < 1000; seed++) {
            check(grade, new GenRequest(seed * 7919 + d, SKILL, d, params(grade, null)));
        }
    }

    @ParameterizedTest(name = "grade {0} atom {1} difficulty {2}")
    @MethodSource("atomCases")
    void everyAtomWorksAtEveryDifficulty(int grade, String atom, int d) {
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = check(grade, new GenRequest(seed * 104729 + d, SKILL, d, params(grade, atom)));
            assertThat(item.atom()).isEqualTo(atom);
        }
    }

    private static GeneratedItem check(int grade, GenRequest req) {
        GeneratedItem item = GEN.generate(req);
        int d = req.difficulty();
        String where = "grade " + grade + " seed " + req.seed() + ": " + item;
        assertThat(item.skill()).as(where).isEqualTo(SKILL);
        assertThat(item.difficulty()).as(where).isEqualTo(d);
        assertThat(item.hint()).as(where).isNotBlank();
        assertThat(item.explanation()).as(where).isNotBlank();
        assertThat(item.diagram()).as(where).isNull();
        assertThat(item.generator().params()).as(where).isEqualTo(req.params());
        assertThat(GEN.generate(req)).as("deterministic: " + where).isEqualTo(item);
        assertThat(GEN.atoms(SKILL, grade)).as(where).contains(item.atom());

        List<String> options = item.body() instanceof Mcq mcq ? mcq.options().stream().map(Option::text).toList()
            : List.of();
        String answer = solve(item, options, where);
        assertThat(Pattern.compile("(?i)(^|[^\\p{L}\\p{N}])" + Pattern.quote(answer) + "($|[^\\p{L}\\p{N}])")
            .matcher(item.hint()).find()).as("hint gives away answer: " + where).isFalse();

        boolean number = item.atom().startsWith("balance-");
        List<String> texts = new ArrayList<>(options);
        switch (item.body()) {
            case Mcq mcq -> {
                assertThat(number && d >= 3).as("typed from difficulty 3: " + where).isFalse();
                boolean threeWays = item.stem().startsWith("Is this number sentence true? ")
                    || item.atom().equals("always-sometimes-never");
                assertThat(options).as(where).hasSize(d == 1 || threeWays ? 3 : 4).doesNotHaveDuplicates();
                assertThat(mcq.options().stream().filter(Option::correct).map(Option::text)).as(where)
                    .containsExactly(answer);
                for (Option o : mcq.options()) {
                    if (!o.correct()) {
                        assertThat(o.errorTag()).as("distractor tagged: " + where).isIn(ErrorTags.ALL);
                    }
                }
            }
            case NumberAnswer num -> {
                assertThat(number && d >= 3).as(where).isTrue();
                assertThat(Integer.toString(num.answer())).as(where).isEqualTo(answer);
                assertThat(num.errorTags()).as(where).doesNotContainKey(answer);
                assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
                texts.addAll(num.errorTags().keySet());
            }
            default -> throw new AssertionError("unexpected body " + where);
        }
        texts.addAll(List.of(item.stem(), item.hint(), item.explanation()));
        checkScope(grade, texts, where);
        checkWorking(item.explanation(), where);
        checkAudio(item, where);
        return item;
    }

    private static void checkScope(int grade, List<String> texts, String where) {
        for (String text : texts) {
            assertThat(text).as("no negative numbers: " + where).doesNotContainPattern("(^|[^\\d ] ?)[-−]\\d");
            assertThat(text).as("no decimals: " + where).doesNotContainPattern("\\d\\.\\d");
            assertThat(text).as(where).doesNotContain("..").doesNotContain("  ");
            if (grade == 2) {
                assertThat(text).as("+ and − only in Grade 2: " + where).doesNotContainPattern("[×÷]");
            }
            INT.matcher(text).results().map(r -> Integer.parseInt(r.group()))
                .forEach(x -> assertThat(x).as("number in range: " + where).isBetween(0, grade == 2 ? 20 : 100));
        }
    }

    /** Every step written in an explanation is true and every division exact. */
    private static void checkWorking(String explanation, String where) {
        Matcher m = STEP.matcher(explanation);
        while (m.find()) {
            assertThat(calc(Integer.parseInt(m.group(1)), m.group(2), Integer.parseInt(m.group(3))))
                .as("step " + m.group() + ": " + where).isEqualTo(Integer.parseInt(m.group(4)));
        }
    }

    private static void checkAudio(GeneratedItem item, String where) {
        assertThat(item.stemAudio()).as(where).startsWith("tts:").doesNotContainPattern("[+−×÷=]");
        if (item.atom().startsWith("balance-")) {
            assertThat(item.stemAudio()).as(where).contains("what number").contains(" equals ").doesNotContain("?");
        }
    }

    // Independent solvers.

    /** The value, or null when it is not a whole number of 0 or more. */
    private static Integer calc(int a, String op, int b) {
        return switch (op) {
            case "+" -> a + b;
            case "−" -> a >= b ? a - b : null;
            case "×" -> a * b;
            default -> b != 0 && a % b == 0 ? a / b : null;
        };
    }

    /** Left and right values of a sentence with {@code x} in place of the question mark; null if one has none. */
    private static int[] sides(Matcher m, int x) {
        int[] n = new int[4];
        int[] groups = {1, 3, 4, 6};
        for (int i = 0; i < 4; i++) {
            n[i] = m.group(groups[i]).equals("?") ? x : Integer.parseInt(m.group(groups[i]));
        }
        Integer left = calc(n[0], m.group(2), n[1]);
        Integer right = calc(n[2], m.group(5), n[3]);
        return left == null || right == null ? null : new int[] {left, right};
    }

    private static int[] whole(String sentence, String where) {
        Matcher m = SENTENCE.matcher(sentence);
        assertThat(m.matches() && !sentence.contains("?")).as(where).isTrue();
        int[] s = sides(m, 0);
        assertThat(s).as("whole numbers and exact divisions: " + sentence + " in " + where).isNotNull();
        assertThat(Math.max(s[0], s[1])).as("both sides to 100: " + where).isLessThanOrEqualTo(100);
        return s;
    }

    private static String solve(GeneratedItem item, List<String> options, String where) {
        String s = item.stem();
        String judge = "Is this number sentence true? ";
        String missing = "Make both sides equal: ";
        if (s.startsWith(judge)) {
            int[] v = whole(s.substring(judge.length()), where);
            assertThat(options).as(where).containsExactlyInAnyOrder("True", "Not true: the left side is more",
                "Not true: the right side is more");
            return v[0] == v[1] ? "True" : "Not true: the " + (v[0] > v[1] ? "left" : "right") + " side is more";
        }
        if (s.equals("Which number sentence is true?")) {
            List<String> equal = options.stream().filter(o -> {
                int[] v = whole(o, where);
                return v[0] == v[1];
            }).toList();
            assertThat(equal).as("one true sentence: " + where).hasSize(1);
            return equal.get(0);
        }
        if (s.startsWith(missing)) {
            String sentence = s.substring(missing.length());
            Matcher m = SENTENCE.matcher(sentence);
            assertThat(m.matches()).as("a calculation on both sides: " + where).isTrue();
            assertThat(sentence.chars().filter(ch -> ch == '?').count()).as("one missing number: " + where).isOne();
            List<Integer> fits = IntStream.rangeClosed(0, 1000).filter(x -> {
                int[] v = sides(m, x);
                return v != null && v[0] == v[1];
            }).boxed().toList();
            assertThat(fits).as("one number fits: " + where).hasSize(1);
            assertThat(fits.get(0)).as(where).isBetween(1, 100);
            whole(sentence.replace("?", fits.get(0).toString()), where);
            return fits.get(0).toString();
        }
        String ask = "Numbers here are 0, 1, 2, 3 and so on. Is this always, sometimes or never true? ";
        assertThat(s).as(where).startsWith(ask);
        assertThat(options).as("all three choices: " + where).containsExactlyInAnyOrderElementsOf(THREE);
        return judge(s.substring(ask.length()), where);
    }

    /** Tries a statement with every number (or pair of numbers) from 0. */
    static String judge(String statement, String where) {
        Matcher one = Pattern.compile("^When you (add (\\d+) to a number|multiply a number by (\\d+|itself)"
            + "|divide a number by 1|take a number away from itself|add (\\d+) to a number and then take (\\d+) away)"
            + ", (.+)\\.$").matcher(statement);
        List<Boolean> seen = new ArrayList<>();
        if (one.matches()) {
            String act = one.group(1);
            for (int x = 0; x <= TRIED; x++) {
                int y;
                if (one.group(4) != null) {
                    y = x + Integer.parseInt(one.group(4)) - Integer.parseInt(one.group(5));
                } else if (one.group(2) != null) {
                    y = x + Integer.parseInt(one.group(2));
                } else if (one.group(3) != null) {
                    y = x * (one.group(3).equals("itself") ? x : Integer.parseInt(one.group(3)));
                } else {
                    y = act.startsWith("divide") ? x : 0;
                }
                seen.add(claim(one.group(6), x, where).test(y));
            }
        } else {
            Matcher two = Pattern.compile("^When you (add|multiply) two numbers(.*)\\.$").matcher(statement);
            assertThat(two.matches()).as("no solver: " + where).isTrue();
            IntBinaryOperator op = two.group(1).equals("add") ? Integer::sum : (a, b) -> a * b;
            for (int a = 0; a <= 30; a++) {
                for (int b = 0; b <= 30; b++) {
                    int y = op.applyAsInt(a, b);
                    seen.add(switch (two.group(2)) {
                        case " in the other order, the answer stays the same" -> y == op.applyAsInt(b, a);
                        case ", the answer is bigger than both of them" -> y > a && y > b;
                        default -> throw new AssertionError("no solver: " + where);
                    });
                }
            }
        }
        return !seen.contains(false) ? "Always true" : seen.contains(true) ? "Sometimes true" : "Never true";
    }

    private static IntPredicate claim(String said, int x, String where) {
        Matcher m;
        String start = "the number you started with";
        if (said.equals("the answer is " + start) || said.equals("you get back " + start)) {
            return y -> y == x;
        }
        if (said.equals("the answer is bigger than " + start)) {
            return y -> y > x;
        }
        if (said.equals("the answer is smaller than " + start)) {
            return y -> y < x;
        }
        if (said.equals("the answer is an even number")) {
            return y -> y % 2 == 0;
        }
        if (said.equals("the answer is an odd number")) {
            return y -> y % 2 == 1;
        }
        if (said.equals("the answer ends in 5")) {
            return y -> y % 10 == 5;
        }
        if ((m = Pattern.compile("the answer is more than (\\d+)").matcher(said)).matches()) {
            int limit = Integer.parseInt(m.group(1));
            return y -> y > limit;
        }
        if ((m = Pattern.compile("the answer is (\\d+)").matcher(said)).matches()) {
            int is = Integer.parseInt(m.group(1));
            return y -> y == is;
        }
        throw new AssertionError("no solver for " + said + ": " + where);
    }

    // Grades, wiring and variety.

    @Test
    void gradesTwoToFourGetTheSmallVersion() {
        assertThat(new GeneratorRegistry(null, null).forSkill(SKILL)).isPresent();
        assertThat(GEN.usesGrade(SKILL)).isTrue();
        for (int grade = 1; grade <= 4; grade++) {
            assertThat(GEN.paramsFor(SKILL, grade)).isEmpty();
        }
        assertThat(GEN.paramsFor(SKILL, 5)).containsExactly(Map.entry("grade", "5"));
        for (String atom : List.of("balance-multiply", "balance-divide", "always-sometimes-never")) {
            assertThatThrownBy(() -> GEN.generate(new GenRequest(1, SKILL, 3, Map.of("atom", atom))))
                .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void everyStatementAndEveryAnswerIsServed() {
        Set<String> statements = new HashSet<>();
        Map<String, Integer> answers = new HashMap<>();
        for (int d = 1; d <= 5; d++) {
            for (long seed = 0; seed < 400; seed++) {
                GeneratedItem item = GEN.generate(new GenRequest(seed, SKILL, d,
                    params(5, "always-sometimes-never")));
                statements.add(INT.matcher(item.stem()).replaceAll("n"));
                answers.merge(solve(item, THREE, item.stem()), 1, Integer::sum);
            }
        }
        assertThat(statements).hasSizeGreaterThanOrEqualTo(18);
        assertThat(answers.keySet()).containsExactlyInAnyOrderElementsOf(THREE);
        assertThat(answers.values()).allMatch(n -> n > 500);
    }

    @Test
    void readingEqualsAsTheAnswerIsTagged() {
        int found = 0;
        for (long seed = 0; seed < 200; seed++) {
            NumberAnswer body = (NumberAnswer) GEN.generate(new GenRequest(seed, SKILL, 3,
                params(5, "balance-multiply"))).body();
            found += body.errorTags().containsValue(ErrorTags.EQUALS_AS_ANSWER) ? 1 : 0;
        }
        assertThat(found).isGreaterThan(180);
    }

    @Test
    void differentSeedsGiveVariety() {
        for (int grade : List.of(2, 5)) {
            for (int d = 1; d <= 5; d++) {
                Set<String> items = new HashSet<>();
                for (long s = 0; s < 200; s++) {
                    GeneratedItem item = GEN.generate(new GenRequest(s, SKILL, d, params(grade, null)));
                    items.add(item.stem() + (item.body() instanceof Mcq mcq
                        ? mcq.options().stream().map(Option::text).sorted().toList() : ""));
                }
                assertThat(items).as("grade " + grade + " difficulty " + d).hasSizeGreaterThan(80);
            }
        }
    }
}
