package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.scholarstride.scholarsprout.content.generator.Grade5NumberSelfTest.g;
import static org.scholarstride.scholarsprout.content.generator.Grade5NumberSelfTest.ints;
import static org.scholarstride.scholarsprout.content.generator.Grade5NumberSelfTest.num;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
 * Self-test for the Grade 5 multiplication, division, factors and primes skills (docs#60): for every skill and
 * difficulty 1,000 items, and for every atom at every difficulty 200 more. Each item is solved again from its stem
 * (and options, for choice questions) by solvers written apart from the generators, and checked against the Maths
 * Mela 5 cards (content {@code chapters/maths/NCERT.MM5.C06, C09, C13}): products to 99,999; dividends to 4 digits
 * (5 only for ÷ 10, 100, 1,000), 1- and 2-digit divisors, remainders smaller than the divisor; factors, multiples and
 * primes to 100, divisibility by 2, 5 and 10 only, never HCF or LCM. The worked steps in every explanation are checked
 * too.
 */
class Grade5MulDivSelfTest {

    static final Set<String> SKILLS = Set.of("M.MUL.BY10-100", "M.MUL.2D1D", "M.MUL.2D2D", "M.DIV.FACTS",
        "M.DIV.LONG", "M.DIV.2D", "M.DIV.REMAINDER", "M.NUM.FACTORS", "M.ENR.PRIMES", "M.NUM.DIVRULES");
    /** The chapter 13 skills: every number up to 100. */
    static final Set<String> TO_100 = Set.of("M.NUM.FACTORS", "M.ENR.PRIMES", "M.NUM.DIVRULES");

    static final String N = "([\\d,]+)";

    record Case(ChapterGenerator gen, String skill) {

        @Override
        public String toString() {
            return gen.id() + " " + skill;
        }
    }

    static List<Case> skillCases() {
        List<Case> out = new ArrayList<>();
        for (ChapterGenerator g : GeneratorRegistry.CHAPTER_GENERATORS) {
            for (String s : g.skills()) {
                if (SKILLS.contains(s)) {
                    out.add(new Case(g, s));
                }
            }
        }
        return out;
    }

    static Stream<Arguments> cases() {
        return skillCases().stream().flatMap(c -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(c, d)));
    }

    static Stream<Arguments> atomCases() {
        return skillCases().stream().flatMap(c -> c.gen().atoms(c.skill()).stream()
            .flatMap(a -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(c, a, d))));
    }

    @ParameterizedTest(name = "{0} difficulty {1}")
    @MethodSource("cases")
    void thousandItemsAreValidAndInScope(Case c, int difficulty) {
        for (long seed = 0; seed < 1000; seed++) {
            check(c, new GenRequest(seed * 7919 + difficulty, c.skill(), difficulty));
        }
    }

    @ParameterizedTest(name = "{0} atom {1} difficulty {2}")
    @MethodSource("atomCases")
    void everyAtomWorksAtEveryDifficulty(Case c, String atom, int difficulty) {
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = check(c, new GenRequest(seed * 104729 + difficulty, c.skill(), difficulty,
                Map.of("atom", atom)));
            assertThat(item.atom()).isEqualTo(atom);
        }
    }

    private static GeneratedItem check(Case c, GenRequest req) {
        ChapterGenerator gen = c.gen();
        GeneratedItem item = gen.generate(req);
        int d = req.difficulty();
        String where = c + " seed " + req.seed() + ": " + item;

        assertThat(item.skill()).as(where).isEqualTo(req.skill());
        assertThat(item.difficulty()).as(where).isEqualTo(d);
        assertThat(item.stem()).as(where).isNotBlank();
        assertThat(item.hint()).as(where).isNotBlank();
        assertThat(item.explanation()).as(where).isNotBlank();
        assertThat(item.generator().params()).as(where).isEqualTo(req.params());
        assertThat(gen.generate(req)).as("deterministic: " + where).isEqualTo(item);
        assertThat(gen.atoms(req.skill())).as(where).contains(item.atom());
        assertThat(gen.usesGrade(req.skill())).as("one set of limits: " + where).isFalse();
        assertThat(item.diagram()).as("no pictures in this strand: " + where).isNull();

        List<String> optionTexts = item.body() instanceof Mcq mcq ? mcq.options().stream().map(Option::text).toList()
            : List.of();
        Scope scope = new Scope(c.skill(), where);
        String answer = solve(item, optionTexts, scope);
        String stem = item.stem();
        boolean choice = !answer.matches("[\\d,]+") || stem.startsWith("Which") || stem.startsWith("I am a ")
            || stem.contains(", which number is the ");
        assertThat(revealed(item.hint(), answer)).as("hint gives away answer: " + where).isFalse();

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
            }
            case NumberAnswer num -> {
                assertThat(choice).as("choice answers are always MCQ: " + where).isFalse();
                assertThat(d).as(where).isGreaterThanOrEqualTo(3);
                assertThat(Diagrams.grouped(num.answer())).as(where).isEqualTo(answer);
                assertThat(num.errorTags()).as(where).doesNotContainKey(Long.toString(num.answer()));
                assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
                shown.add(answer);
                num.errorTags().keySet().forEach(k -> shown.add(Diagrams.grouped(Long.parseLong(k))));
            }
            default -> throw new AssertionError("unexpected body " + where);
        }
        if (!choice) {
            assertThat(item.type()).as(where).isEqualTo(d <= 2 ? "MCQ" : "NUMBER");
        }
        checkScope(c, item, shown, where);
        checkWorking(item.explanation(), where);
        return item;
    }

    // Scope: the Maths Mela 5 cards' limits.

    private static void checkScope(Case c, GeneratedItem item, List<String> shown, String where) {
        List<String> texts = new ArrayList<>(shown);
        texts.add(item.stem());
        texts.add(item.hint());
        texts.add(item.explanation());
        boolean to100 = TO_100.contains(c.skill());
        for (String text : texts) {
            assertThat(text).as("no negative numbers: " + where).doesNotContainPattern("(^|[^\\d\\p{L}])-\\d");
            assertThat(text).as("big numbers with commas: " + where)
                .doesNotContainPattern(Grade5NumberSelfTest.UNGROUPED);
            assertThat(text).as("no decimals: " + where).doesNotContainPattern("\\d\\.\\d");
            assertThat(text).as("one full stop: " + where).doesNotContain("..");
            assertThat(text.toLowerCase()).as("no lakhs: " + where).doesNotContain("lakh");
            assertThat(text).as("no HCF or LCM: " + where)
                .doesNotContainPattern("(?i)\\b(hcf|lcm|highest common|lowest common|least common)\\b");
            for (int x : ints(text)) {
                assertThat(x).as("number in range: " + where).isBetween(0, to100 ? 100 : 99_999);
            }
        }
        String s = item.stem();
        if (c.skill().startsWith("M.MUL.")) {
            assertThat(s).as("no division in chapter 6: " + where).doesNotContain("÷").doesNotContain("divide");
        }
        if (c.skill().equals("M.NUM.DIVRULES")) {
            assertThat(s).as("divisibility by 2, 5 and 10 only: " + where)
                .matches("Which number is divisible by (2|5|10|both 2 and 5)\\?");
        }
        if (c.skill().equals("M.ENR.PRIMES")) {
            assertThat(item.explanation()).as("primes are only named: " + where).doesNotContain("prime factor");
        }
    }

    /** Divisions as the solvers met them, checked against chapter 9's limits. */
    record Scope(String skill, String where) {

        void division(int dividend, int divisor) {
            boolean power = divisor == 10 || divisor == 100 || divisor == 1000;
            assertThat(dividend).as("dividends to 4 digits (5 for ÷ 10, 100, 1,000): " + where)
                .isBetween(1, power ? 99_999 : 9_999);
            boolean tens = divisor % 10 == 0 && Integer.toString(divisor).replace("0", "").length() == 1;
            assertThat(divisor <= 99 || tens).as("1- and 2-digit divisors, or tens and hundreds: " + where).isTrue();
            assertThat(divisor).as(where).isGreaterThan(1);
            switch (skill) {
                case "M.DIV.LONG" -> {
                    assertThat(divisor).as("1-digit divisor: " + where).isBetween(2, 9);
                    assertThat(dividend).as("3- and 4-digit dividends: " + where).isBetween(100, 9999);
                }
                case "M.DIV.2D" -> {
                    assertThat(divisor).as("2-digit divisor: " + where).isBetween(10, 99);
                    assertThat(dividend).as("3- and 4-digit dividends: " + where).isBetween(100, 9999);
                }
                default -> {
                }
            }
        }
    }

    /** Every simple step {@code a op b = c} written in an explanation must be true. */
    static final Pattern STEP = Pattern.compile("(?<![\\d,×÷+−=] ?)" + N + " ([×÷+−]) " + N + " = " + N
        + "(?= ?[.,;:]|$| and| so| remainder| groups| full| more| days)( remainder (\\d+))?");

    static void checkWorking(String explanation, String where) {
        Matcher m = STEP.matcher(explanation);
        while (m.find()) {
            long a = num(m.group(1));
            long b = num(m.group(3));
            long c = num(m.group(4));
            long expected = switch (m.group(2)) {
                case "×" -> a * b;
                case "+" -> a + b;
                case "−" -> a - b;
                default -> a / b;
            };
            assertThat(c).as("step " + m.group() + " in " + where).isEqualTo(expected);
            if (m.group(2).equals("÷")) {
                long r = m.group(6) == null ? 0 : num(m.group(6));
                assertThat(a % b).as("remainder in " + m.group() + " in " + where).isEqualTo(r);
            }
        }
    }

    // Independent solvers.

    private static String solve(GeneratedItem item, List<String> options, Scope scope) {
        String s = item.stem();
        Matcher m;
        if ((m = match("^" + N + " × " + N + " = \\?$", s)) != null) {
            return g((long) num(m.group(1)) * num(m.group(2)));
        }
        if ((m = match("^What number times " + N + " makes " + N + "\\?$", s)) != null) {
            return g(exact(num(m.group(2)), num(m.group(1)), s));
        }
        if ((m = match("^" + N + " × " + N + " = " + N + "\\. What is " + N + " × " + N + "\\?$", s)) != null) {
            assertThat(num(m.group(1)) * num(m.group(2))).as("the known fact holds: " + s).isEqualTo(num(m.group(3)));
            return g((long) num(m.group(4)) * num(m.group(5)));
        }
        if ((m = match("^Use halving and doubling to work out (\\d+) × (\\d+)\\.$", s)) != null) {
            assertThat(num(m.group(1)) % 2).as("an even number to halve: " + s).isZero();
            return g(num(m.group(1)) * num(m.group(2)));
        }
        if ((m = match("^Use (\\d+) × (\\d+) = " + N + " to work out (\\d+) × (\\d+)\\.$", s)) != null) {
            assertThat(num(m.group(1)) * num(m.group(2))).as(s).isEqualTo(num(m.group(3)));
            assertThat(m.group(1)).as(s).isEqualTo(m.group(4));
            assertThat(Math.abs(num(m.group(5)) - num(m.group(2)))).as("one away from friendly: " + s).isEqualTo(1);
            assertThat(num(m.group(2)) % 10).as("a friendly number: " + s).isZero();
            return g(num(m.group(4)) * num(m.group(5)));
        }
        if ((m = match("^In a grid, (\\d+) × (\\d+) is split into (\\d+) × (\\d+), (\\d+) × (\\d+), (\\d+) × (\\d+) "
            + "and (\\d+) × (\\d+)\\. (.+)$", s)) != null) {
            int a = num(m.group(1));
            int b = num(m.group(2));
            List<Integer> parts = ints(m.group(0).substring(0, m.group(0).indexOf(". "))).subList(2, 10);
            assertThat(parts).as("the grid splits tens and ones: " + s).containsExactly(a / 10 * 10, b / 10 * 10,
                a / 10 * 10, b % 10, a % 10, b / 10 * 10, a % 10, b % 10);
            Matcher q = match("^What goes in the (\\d+) × (\\d+) box\\?$", m.group(11));
            if (q != null) {
                return g(num(q.group(1)) * num(q.group(2)));
            }
            assertThat(m.group(11)).as(s).isEqualTo("What is " + a + " × " + b + "?");
            return g(a * b);
        }
        if ((m = match("^To work out " + N + " × (\\d+), Meena first finds " + N + " × (\\d) = " + N
            + "\\. What is " + N + " × (\\d+)\\?$", s)) != null) {
            int a = num(m.group(1));
            int b = num(m.group(2));
            assertThat(num(m.group(4))).as(s).isEqualTo(b % 10);
            assertThat(a * (b % 10)).as(s).isEqualTo(num(m.group(5)));
            assertThat(num(m.group(7))).as("the tens of the multiplier: " + s).isEqualTo(b / 10 * 10);
            return g(a * num(m.group(7)));
        }
        return solveDivision(s, options, scope);
    }

    private static String solveDivision(String s, List<String> options, Scope scope) {
        Matcher m;
        if ((m = match("^" + N + " ÷ " + N + " = \\?$", s)) != null) {
            scope.division(num(m.group(1)), num(m.group(2)));
            return g(exact(num(m.group(1)), num(m.group(2)), s));
        }
        if ((m = match("^What number do you divide " + N + " by to get " + N + "\\?$", s)) != null) {
            int divisor = exact(num(m.group(1)), num(m.group(2)), s);
            scope.division(num(m.group(1)), divisor);
            return g(divisor);
        }
        if ((m = match("^(\\d+) × (\\d+) = (\\d+)\\. What is (\\d+) ÷ (\\d+)\\?$", s)) != null) {
            assertThat(num(m.group(1)) * num(m.group(2))).as(s).isEqualTo(num(m.group(3)));
            assertThat(m.group(4)).as("same family: " + s).isEqualTo(m.group(3));
            scope.division(num(m.group(4)), num(m.group(5)));
            return g(exact(num(m.group(4)), num(m.group(5)), s));
        }
        if ((m = match("^In (\\d+) ÷ (\\d+) = (\\d+), which number is the (dividend|divisor|quotient)\\?$", s))
            != null) {
            assertThat(num(m.group(1))).as(s).isEqualTo(num(m.group(2)) * num(m.group(3)));
            return switch (m.group(4)) {
                case "dividend" -> m.group(1);
                case "divisor" -> m.group(2);
                default -> m.group(3);
            };
        }
        if ((m = match("^Split " + N + " into " + N + " \\+ (\\d+) to divide it by (\\d)\\. What is " + N + " ÷ (\\d)\\?$",
            s)) != null) {
            int dividend = num(m.group(1));
            int divisor = num(m.group(4));
            assertThat(num(m.group(2)) + num(m.group(3))).as(s).isEqualTo(dividend);
            assertThat(num(m.group(2)) % divisor).as("a friendly part: " + s).isZero();
            assertThat(num(m.group(3)) % divisor).as("a friendly part: " + s).isZero();
            assertThat(num(m.group(5))).as(s).isEqualTo(dividend);
            scope.division(dividend, divisor);
            return g(exact(dividend, divisor, s));
        }
        if ((m = match("^Divide " + N + " by (\\d) by halving it (twice|three times)\\. What do you get\\?$", s))
            != null) {
            int divisor = num(m.group(2));
            assertThat(divisor).as(s).isEqualTo(m.group(3).equals("twice") ? 4 : 8);
            scope.division(num(m.group(1)), divisor);
            return g(exact(num(m.group(1)), divisor, s));
        }
        if ((m = match("^How many digits will the quotient of " + N + " ÷ (\\d) have\\?$", s)) != null) {
            scope.division(num(m.group(1)), num(m.group(2)));
            int digits = Integer.toString(exact(num(m.group(1)), num(m.group(2)), s)).length();
            return digits == 1 ? "1 digit" : digits + " digits";
        }
        if ((m = match("^To work out " + N + " ÷ (\\d+), Asha first takes away (\\d+) groups of (\\d+)\\. How much is "
            + "left to divide\\?$", s)) != null) {
            int dividend = num(m.group(1));
            int divisor = num(m.group(2));
            scope.division(dividend, divisor);
            exact(dividend, divisor, s);
            assertThat(num(m.group(4))).as(s).isEqualTo(divisor);
            assertThat(num(m.group(3)) % 10).as("tens of groups: " + s).isZero();
            int left = dividend - num(m.group(3)) * divisor;
            assertThat(left).as("something left: " + s).isPositive();
            return g(left);
        }
        if ((m = match("^What is the remainder when " + N + " is divided by (\\d+)\\?$", s)) != null) {
            return g(remainder(num(m.group(1)), num(m.group(2)), s, scope));
        }
        if ((m = match("^" + N + " (.+) are packed (\\d+) to a ([a-z]+)\\. How many (.+) are left over\\?$", s))
            != null) {
            assertThat(m.group(5)).as(s).isEqualTo(m.group(2));
            return g(remainder(num(m.group(1)), num(m.group(3)), s, scope));
        }
        if ((m = match("^A division has divisor (\\d+), quotient " + N + " and remainder (\\d+)\\. What is the "
            + "dividend\\?$", s)) != null) {
            int divisor = num(m.group(1));
            int r = num(m.group(3));
            assertThat(r).as("remainder smaller than divisor: " + s).isBetween(1, divisor - 1);
            int dividend = divisor * num(m.group(2)) + r;
            scope.division(dividend, divisor);
            return g(dividend);
        }
        if ((m = match("^A farm packs " + N + " (.+), (\\d+) in each ([a-z]+)\\. How many ([a-z]+) does it need to "
            + "pack them all\\?$", s)) != null) {
            int r = remainder(num(m.group(1)), num(m.group(3)), s, scope);
            assertThat(r).as(s).isPositive();
            return g(num(m.group(1)) / num(m.group(3)) + 1);
        }
        if ((m = match("^A farm has " + N + " (.+)\\. It packs (\\d+) in each ([a-z]+)\\. How many ([a-z]+) can it "
            + "fill completely\\?$", s)) != null) {
            remainder(num(m.group(1)), num(m.group(3)), s, scope);
            return g(num(m.group(1)) / num(m.group(3)));
        }
        return solveFactors(s, options);
    }

    private static String solveFactors(String s, List<String> options) {
        Matcher m;
        if ((m = match("^How many factors does (\\d+) have\\?$", s)) != null) {
            return g(factors(num(m.group(1))).size());
        }
        if ((m = match("^What is the biggest factor of (\\d+) that is smaller than (\\d+)\\?$", s)) != null) {
            assertThat(m.group(2)).isEqualTo(m.group(1));
            int n = num(m.group(1));
            return g(IntStream.range(1, n).filter(f -> n % f == 0).max().orElseThrow());
        }
        if (s.equals("Which sentence is true?")) {
            return only(options, o -> {
                Matcher t = match("^(\\d+) is a (factor|multiple) of (\\d+)$", o);
                assertThat(t).as(o).isNotNull();
                int a = num(t.group(1));
                int b = num(t.group(3));
                return t.group(2).equals("factor") ? b % a == 0 : a % b == 0;
            }, s);
        }
        if ((m = match("^Which of these is a multiple of (\\d+)\\?$", s)) != null) {
            int base = num(m.group(1));
            return only(options, o -> num(o) % base == 0, s);
        }
        if ((m = match("^A ([a-z]+) jumps (\\d+) steps at a time and a ([a-z]+) jumps (\\d+) steps at a time, both "
            + "starting at 0\\. On which number do they first both land\\?$", s)) != null) {
            return g(meet(num(m.group(2)), num(m.group(4))));
        }
        if ((m = match("^A ([a-z]+) hunts every (\\d+) days and a ([a-z]+) every (\\d+) days\\. Both hunted today\\. "
            + "In how many days will they next hunt on the same day\\?$", s)) != null) {
            return g(meet(num(m.group(2)), num(m.group(4))));
        }
        if ((m = match("^How many common factors do (\\d+) and (\\d+) have\\?$", s)) != null) {
            int b = num(m.group(2));
            return g(factors(num(m.group(1))).stream().filter(f -> b % f == 0).count());
        }
        if ((m = match("^Which number is a factor of both (\\d+) and (\\d+)\\?$", s)) != null) {
            int a = num(m.group(1));
            int b = num(m.group(2));
            return only(options, o -> a % num(o) == 0 && b % num(o) == 0, s);
        }
        if (s.startsWith("I am a 2-digit number.")) {
            return mystery(s, options);
        }
        if (s.equals("Which of these is a prime number?")) {
            return only(options, o -> factors(num(o)).size() == 2, s);
        }
        if ((m = match("^How many prime numbers are there between (\\d+) and (\\d+)\\?$", s)) != null) {
            return g(IntStream.range(num(m.group(1)) + 1, num(m.group(2))).filter(x -> factors(x).size() == 2)
                .count());
        }
        if ((m = match("^Which number is divisible by (\\d+|both 2 and 5)\\?$", s)) != null) {
            int by = m.group(1).startsWith("both") ? 10 : num(m.group(1));
            return only(options, o -> num(o) % by == 0, s);
        }
        throw new AssertionError("no solver for " + s);
    }

    private static String mystery(String s, List<String> options) {
        Matcher m = match("^I am a 2-digit number\\. I am a multiple of (\\d)\\. I am (even|odd)\\. My digits add up "
            + "to (\\d+)\\. Which number am I\\?$", s);
        assertThat(m).as(s).isNotNull();
        int step = num(m.group(1));
        int parity = m.group(2).equals("even") ? 0 : 1;
        int sum = num(m.group(3));
        Predicate<Integer> fits = y -> y >= 10 && y <= 99 && y % step == 0 && y % 2 == parity
            && y / 10 + y % 10 == sum;
        assertThat(IntStream.rangeClosed(10, 99).boxed().filter(fits).count()).as("one number fits: " + s)
            .isEqualTo(1);
        return only(options, o -> fits.test(num(o)), s);
    }

    // The test's own arithmetic.

    private static Matcher match(String regex, String text) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.matches() ? m : null;
    }

    private static int exact(int a, int b, String s) {
        assertThat(a % b).as("divides exactly: " + s).isZero();
        return a / b;
    }

    private static int remainder(int dividend, int divisor, String s, Scope scope) {
        scope.division(dividend, divisor);
        int r = dividend % divisor;
        assertThat(r).as("a remainder: " + s).isPositive();
        assertThat(dividend / divisor).as("quotient and remainder differ: " + s).isNotEqualTo(r);
        return r;
    }

    static List<Integer> factors(int n) {
        List<Integer> out = new ArrayList<>();
        for (int f = 1; f <= n; f++) {
            if (n % f == 0) {
                out.add(f);
            }
        }
        return out;
    }

    /** Where two jumpers starting at 0 first land together, found by jumping. */
    static int meet(int a, int b) {
        int x = a;
        int y = b;
        while (x != y) {
            if (x < y) {
                x += a;
            } else {
                y += b;
            }
        }
        assertThat(x).as("first meeting not just a × b when they share a factor").isLessThanOrEqualTo(100);
        return x;
    }

    private static String only(List<String> options, Predicate<String> right, String s) {
        List<String> fits = options.stream().filter(right).toList();
        assertThat(fits).as("exactly one right option: " + s + " " + options).hasSize(1);
        return fits.get(0);
    }

    private static boolean revealed(String text, String answer) {
        return Pattern.compile("(^|[^\\p{L}\\p{N},:])" + Pattern.quote(answer.toLowerCase())
            + "($|[^\\p{L}\\p{N}:]|,(?!\\d))").matcher(text.toLowerCase()).find();
    }

    // Wiring and helpers.

    @Test
    void registryServesEveryMulDivSkill() {
        GeneratorRegistry registry = new GeneratorRegistry(null, null);
        for (String skill : SKILLS) {
            assertThat(registry.forSkill(skill)).as(skill).isPresent();
        }
    }

    @Test
    void helpersDoTheirSums() {
        assertThat(DivideGenerator.dropZeros(206)).isEqualTo(26);
        assertThat(DivideGenerator.dropZeros(1050)).isEqualTo(150);
        assertThat(DivideGenerator.dropZeros(60)).isEqualTo(60);
        assertThat(DivideGenerator.dropZeros(213)).isEqualTo(213);
        assertThat(MultiplyGenerator.noCarry(47, 6)).isEqualTo(242);
        assertThat(MultiplyGenerator.noCarry(312, 3)).isEqualTo(936);
        assertThat(DivideGenerator.partialSteps(852, 4)).isEqualTo("Partial quotients: 200 groups of 4 use 800, "
            + "10 groups of 4 use 40, 3 groups of 4 use 12, and 213 groups in all. ");
        assertThat(FactorsGenerator.firstCommonMultiple(4, 6)).isEqualTo(12);
        assertThat(FactorsGenerator.prime(91)).isFalse();
        assertThat(FactorsGenerator.prime(97)).isTrue();
        assertThat(FactorsGenerator.prime(1)).isFalse();
    }

    @Test
    void theDroppedZeroIsAnOption() {
        // 824 ÷ 4 at difficulty 2 is an MCQ; 26 for 206 must nearly always be one of its options.
        int found = 0;
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = new DivideGenerator().generate(new GenRequest(seed, DivideGenerator.LONG, 2,
                Map.of("atom", "zero-in-quotient")));
            found += ((Mcq) item.body()).options().stream()
                .anyMatch(o -> ErrorTags.ZERO_IN_QUOTIENT_MISSED.equals(o.errorTag())) ? 1 : 0;
        }
        assertThat(found).isGreaterThan(150);
    }

    @Test
    void theMissingPlaceZeroIsAnOption() {
        int found = 0;
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = new MultiplyGenerator().generate(new GenRequest(seed, MultiplyGenerator.BY2D, 2,
                Map.of("atom", "place-zero")));
            found += ((Mcq) item.body()).options().stream()
                .anyMatch(o -> ErrorTags.PLACE_ZERO_MISSED.equals(o.errorTag())) ? 1 : 0;
        }
        assertThat(found).isGreaterThan(150);
    }

    @Test
    void storiesWithLeftoversTagBothWaysOfGettingThemWrong() {
        for (long seed = 0; seed < 100; seed++) {
            NumberAnswer up = (NumberAnswer) new DivideGenerator().generate(new GenRequest(seed,
                DivideGenerator.REMAINDER, 3, Map.of("atom", "round-up-in-story"))).body();
            assertThat(up.errorTags()).containsValue(ErrorTags.REMAINDER_IGNORED);
            NumberAnswer full = (NumberAnswer) new DivideGenerator().generate(new GenRequest(seed,
                DivideGenerator.REMAINDER, 3, Map.of("atom", "full-groups"))).body();
            assertThat(full.errorTags()).containsValue(ErrorTags.ROUNDED_UP_NOT_NEEDED);
        }
    }

    @Test
    void differentSeedsGiveVariety() {
        for (Case c : skillCases()) {
            Set<String> items = new HashSet<>();
            for (long s = 0; s < 200; s++) {
                GeneratedItem item = c.gen().generate(new GenRequest(s, c.skill(), 3));
                items.add(item.stem() + (item.body() instanceof Mcq mcq ? mcq.options().stream().map(Option::text)
                    .sorted().toList() : ""));
            }
            assertThat(items).as(c.toString()).hasSizeGreaterThan(20);
        }
    }
}
