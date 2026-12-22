package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
 * Self-test for the Grade 5 fractions skills (docs#60): for every skill and difficulty 1,000 items, and for every atom
 * at every difficulty 200 more. Each item is solved again from its stem, options and picture by solvers written apart
 * from the generator, with the test's own fraction arithmetic, and checked against the Maths Mela 5 card (content
 * {@code chapters/maths/NCERT.MM5.C02}): denominators 2–12 in comparing and on number lines, equivalents up to 100;
 * adding the same unit fraction only, up to 1 whole, never subtracting; mixed numbers in halves, thirds and quarters,
 * eighths only on the number line; no wrong option equal to the answer.
 */
class Grade5FractionSelfTest {

    static final Set<String> SKILLS = Set.of("M.FRAC.COMPARE", "M.FRAC.EQUIV", "M.FRAC.ADDLIKE", "M.FRAC.IMPROPER");

    static final Pattern FRACTION = Pattern.compile("(?<![\\d/])(\\d+)/(\\d+)(?![\\d/])");
    static final Pattern MIXED = Pattern.compile("^(\\d+) (\\d+)/(\\d+)");
    static final String FR = "(\\d+/\\d+)";

    /** The test's own fraction: {@code n/d}, compared by value. */
    record Q(long n, long d) {

        static Q parse(String text) {
            Matcher m = MIXED.matcher(text);
            if (m.find()) {
                long d = Long.parseLong(m.group(3));
                return new Q(Long.parseLong(m.group(1)) * d + Long.parseLong(m.group(2)), d);
            }
            Matcher f = FRACTION.matcher(text);
            assertThat(f.find()).as("a fraction in " + text).isTrue();
            return new Q(Long.parseLong(f.group(1)), Long.parseLong(f.group(2)));
        }

        int cmp(Q o) {
            return Long.compare(n * o.d, o.n * d);
        }

        boolean same(Q o) {
            return cmp(o) == 0;
        }
    }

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

    @Test
    void everySkillIsServed() {
        assertThat(skillCases().stream().map(Case::skill)).containsExactlyInAnyOrderElementsOf(SKILLS);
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

    @Test
    void fractionsAreReadAloudAsWords() {
        assertThat(Question.spoken("Which is more, 3/8 or 1/2?")).isEqualTo("Which is more, 3 eighths or 1 half?");
        assertThat(Question.spoken("3/4 = ?/12. What is the missing number?"))
            .isEqualTo("3 quarters equals how many twelfths. What is the missing number?");
        assertThat(Question.spoken("2/5 = 40/?. What is the missing number?"))
            .isEqualTo("2 fifths equals 40 over what. What is the missing number?");
        assertThat(Question.spoken("11/4 = 2 ?/4. What is the missing number?"))
            .isEqualTo("11 quarters equals 2 and how many quarters. What is the missing number?");
        assertThat(Question.spoken("1/5 + 1/5 = ?")).isEqualTo("1 fifth plus 1 fifth equals what?");
        assertThat(Question.spoken("Which fraction is the same as 2 1/3?"))
            .isEqualTo("Which fraction is the same as 2 and 1 third?");
        assertThat(Question.spoken("Is 7/24 more?")).isEqualTo("Is 7 over 24 more?");
        assertThat(Question.spoken("12 × 3 = ? km/h")).as("no fraction, unchanged rules")
            .isEqualTo("12 times 3 equals what? km/h");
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
        assertThat(item.stemAudio()).as("fractions read as words: " + where).doesNotContainPattern("\\d/|/\\d|\\?/");

        List<String> options = item.body() instanceof Mcq mcq ? mcq.options().stream().map(Option::text).toList()
            : List.of();
        String answer = solve(item, options, where);
        boolean choice = !answer.matches("\\d+");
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
                checkNoEqualWrongOption(answer, mcq, where);
            }
            case NumberAnswer num -> {
                assertThat(choice).as("choice answers are always MCQ: " + where).isFalse();
                assertThat(d).as(where).isGreaterThanOrEqualTo(3);
                assertThat(Integer.toString(num.answer())).as(where).isEqualTo(answer);
                assertThat(num.errorTags()).as(where).doesNotContainKey(Integer.toString(num.answer()));
                assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
                shown.add(answer);
                shown.addAll(num.errorTags().keySet());
            }
            default -> throw new AssertionError("unexpected body " + where);
        }
        if (!choice) {
            assertThat(item.type()).as(where).isEqualTo(d <= 2 ? "MCQ" : "NUMBER");
        }
        checkScope(c.skill(), item, shown, where);
        checkPicture(item, where);
        return item;
    }

    /** Fraction options must not equal the answer in value (2/4 is not a wrong answer for 1/2). */
    private static void checkNoEqualWrongOption(String answer, Mcq mcq, String where) {
        if (!FRACTION.matcher(answer).find() || answer.contains(" < ") || answer.contains(" > ")
            || answer.contains(" and ")) {
            return;
        }
        Q value = Q.parse(answer);
        for (Option o : mcq.options()) {
            if (!o.correct() && FRACTION.matcher(o.text()).find()) {
                assertThat(Q.parse(o.text()).same(value)).as("wrong option " + o.text() + " equals the answer: " + where)
                    .isFalse();
            }
        }
    }

    // Scope: the Maths Mela 5 card's limits.

    private static void checkScope(String skill, GeneratedItem item, List<String> shown, String where) {
        List<String> texts = new ArrayList<>(shown);
        texts.add(item.stem());
        texts.add(item.hint());
        texts.add(item.explanation());
        for (String text : texts) {
            assertThat(text).as("no negative numbers: " + where).doesNotContainPattern("(^|[^\\d\\p{L}])-\\d");
            assertThat(text).as("no decimals: " + where).doesNotContainPattern("\\d\\.\\d");
            assertThat(text).as("one full stop: " + where).doesNotContain("..");
            assertThat(text).as("no LCM or cross-multiplying: " + where)
                .doesNotContainPattern("(?i)\\b(lcm|common multiple|cross)");
            for (MatchResult f : fractions(text)) {
                assertThat(f.d).as("denominators from 2 (or 1 for an equivalent of a whole) to 100: " + where)
                    .isBetween(1, 100);
                assertThat(f.n).as("numerators to 100: " + where).isBetween(0, 100);
            }
            for (String number : text.replaceAll("\\d+/\\d+", " ").split("[^\\d]+")) {
                if (!number.isEmpty()) {
                    assertThat(Integer.parseInt(number)).as("numbers to 100: " + where).isBetween(0, 100);
                }
            }
        }
        String stem = item.stem();
        assertThat(stem).as("no subtraction in a stem: " + where).doesNotContain("−").doesNotContain("take away");
        List<String> stemAndOptions = new ArrayList<>(shown);
        stemAndOptions.add(stem);
        switch (skill) {
            case "M.FRAC.COMPARE" -> {
                for (String t : stemAndOptions) {
                    for (MatchResult f : fractions(t)) {
                        assertThat(f.d).as("comparing: denominators 2–12: " + where).isBetween(2, 12);
                    }
                }
                assertThat(stem).as("two fractions at a time, never three or more to order: " + where)
                    .doesNotContainPattern("(?i)order|smallest|largest|greatest");
            }
            case "M.FRAC.ADDLIKE" -> {
                List<MatchResult> inStem = fractions(stem);
                assertThat(inStem.stream().map(f -> f.d).distinct().count()).as("one denominator: " + where)
                    .isLessThanOrEqualTo(1);
                for (MatchResult f : inStem) {
                    assertThat(f.d).as(where).isBetween(2, 12);
                }
            }
            case "M.FRAC.IMPROPER" -> {
                for (String t : stemAndOptions) {
                    Matcher m = Pattern.compile("(\\d+) (\\d+)/(\\d+)").matcher(t);
                    while (m.find()) {
                        int n = Integer.parseInt(m.group(2));
                        int den = Integer.parseInt(m.group(3));
                        assertThat(n).as("proper part of a mixed number: " + where).isBetween(1, den - 1);
                        if (t.equals(stem) || t.equals(answerOf(item))) {
                            assertThat(den).as("mixed numbers in halves, thirds, quarters (eighths on the line): "
                                + where).isIn(item.atom().equals("number-line") ? List.of(2, 3, 4, 8) : List.of(2, 3, 4));
                        }
                    }
                }
            }
            default -> {
            }
        }
    }

    private static String answerOf(GeneratedItem item) {
        return item.body() instanceof Mcq mcq ? mcq.options().stream().filter(Option::correct).map(Option::text)
            .findFirst().orElse("") : "";
    }

    /** Pictures only where the card's pictures help: fraction walls and number lines. */
    private static void checkPicture(GeneratedItem item, String where) {
        String atom = item.atom();
        int d = item.difficulty();
        if (item.diagram() == null) {
            assertThat(atom.equals("number-line")).as("a number line always has its picture: " + where).isFalse();
            return;
        }
        String alt = item.diagram().alt();
        switch (atom) {
            case "same-denominator", "same-numerator" -> {
                assertThat(d).as(where).isEqualTo(1);
                List<MatchResult> f = fractions(item.stem());
                assertThat(alt).as(where).isEqualTo("2 strips of the same length, one under another. From the top, strip 1 is "
                    + "cut into " + f.get(0).d + " equal parts, with " + parts(f.get(0).n) + "; strip 2 is cut into "
                    + f.get(1).d + " equal parts, with " + parts(f.get(1).n) + ".");
            }
            case "pieces-in-piece" -> {
                assertThat(d).as(where).isLessThanOrEqualTo(2);
                Matcher m = Pattern.compile("How many 1/(\\d+) pieces make 1/(\\d+)\\?").matcher(item.stem());
                assertThat(m.matches()).as(where).isTrue();
                assertThat(alt).as(where).isEqualTo("2 strips of the same length, one under another. From the top, strip 1 is "
                    + "cut into " + m.group(2) + " equal parts, with 1 part shaded; strip 2 is cut into " + m.group(1)
                    + " equal parts, with no parts shaded.");
            }
            case "number-line" -> assertThat(alt).as(where).startsWith("A number line from 0 to ");
            default -> throw new AssertionError("no picture expected: " + where);
        }
        if (!atom.equals("pieces-in-piece")) {
            // A wall's alt text is checked word for word above: its part counts are the picture, not the answer.
            assertThat(revealed(alt, answerOf(item))).as("picture gives away answer: " + where).isFalse();
        }
    }

    private static String parts(int n) {
        return n == 0 ? "no parts shaded" : n == 1 ? "1 part shaded" : n + " parts shaded";
    }

    record MatchResult(int n, int d) {
    }

    static List<MatchResult> fractions(String text) {
        return FRACTION.matcher(text).results()
            .map(r -> new MatchResult(Integer.parseInt(r.group(1)), Integer.parseInt(r.group(2)))).toList();
    }

    // Solvers, written apart from the generator.

    private static String solve(GeneratedItem item, List<String> options, String where) {
        String s = item.stem();
        Matcher m;
        if ((m = Pattern.compile("Which is (more|less), " + FR + " or " + FR + "\\?").matcher(s)).matches()) {
            Q a = Q.parse(m.group(2));
            Q b = Q.parse(m.group(3));
            assertThat(a.same(b)).as(where).isFalse();
            assertThat(options).as(where).contains(FractionsGenerator.EQUAL);
            boolean aBig = a.cmp(b) > 0;
            boolean more = m.group(1).equals("more");
            checkMethod(item, a, b, where);
            return aBig == more ? m.group(2) : m.group(3);
        }
        if (s.equals("Which is true?")) {
            List<String> right = new ArrayList<>();
            for (String o : options) {
                Matcher sign = Pattern.compile(FR + " ([<>=]) " + FR).matcher(o);
                assertThat(sign.matches()).as(where).isTrue();
                int cmp = Q.parse(sign.group(1)).cmp(Q.parse(sign.group(3)));
                String op = sign.group(2);
                if ((op.equals("<") && cmp < 0) || (op.equals(">") && cmp > 0) || (op.equals("=") && cmp == 0)) {
                    right.add(o);
                }
                checkMethod(item, Q.parse(sign.group(1)), Q.parse(sign.group(3)), where);
            }
            assertThat(right).as(where).hasSize(1);
            return right.get(0);
        }
        if (s.equals("Which fraction is more than 1 whole?")) {
            return only(options, o -> Q.parse(o).cmp(new Q(1, 1)) > 0, where);
        }
        if (s.equals("Which fraction is equal to half?")) {
            return only(options, o -> Q.parse(o).same(new Q(1, 2)), where);
        }
        if ((m = Pattern.compile("(\\w+) ate " + FR + " of a (big|small) ([a-z ]+)\\. (\\w+) ate " + FR
            + " of a (big|small) \\4\\. Who ate more\\?").matcher(s)).matches()) {
            assertThat(m.group(2)).as("the same fraction of different wholes: " + where).isEqualTo(m.group(6));
            assertThat(m.group(3)).as(where).isNotEqualTo(m.group(7));
            return m.group(3).equals("big") ? m.group(1) : m.group(5);
        }
        if ((m = Pattern.compile("How many 1/(\\d+) pieces make 1/(\\d+)\\?").matcher(s)).matches()) {
            int small = Integer.parseInt(m.group(1));
            int big = Integer.parseInt(m.group(2));
            assertThat(small % big).as("whole pieces fit: " + where).isZero();
            assertThat(small).as(where).isGreaterThan(big).isLessThanOrEqualTo(12);
            return Integer.toString(small / big);
        }
        if ((m = Pattern.compile("One 1/(\\d+) piece and some 1/(\\d+) pieces make 1 whole together\\. How many 1/\\2 "
            + "pieces are there\\?").matcher(s)).matches()) {
            int big = Integer.parseInt(m.group(1));
            int small = Integer.parseInt(m.group(2));
            assertThat(small % big).as(where).isZero();
            assertThat(small).as(where).isLessThanOrEqualTo(12);
            return Integer.toString(small - small / big);
        }
        if ((m = Pattern.compile("Which fraction is equal to " + FR + "\\?").matcher(s)).matches()) {
            Q f = Q.parse(m.group(1));
            assertThat(f.n()).as("scale up from a fraction below 1: " + where).isLessThan(f.d());
            return only(options, o -> Q.parse(o).same(f) && Q.parse(o).d() > f.d(), where);
        }
        if ((m = Pattern.compile(FR + " = \\?/(\\d+)\\. What is the missing number\\?").matcher(s)).matches()) {
            Q f = Q.parse(m.group(1));
            long bottom = Long.parseLong(m.group(2));
            assertThat(bottom % f.d()).as("scaled up: " + where).isZero();
            return Long.toString(f.n() * bottom / f.d());
        }
        if ((m = Pattern.compile(FR + " = (\\d+)/\\?\\. What is the missing number\\?").matcher(s)).matches()) {
            Q f = Q.parse(m.group(1));
            long top = Long.parseLong(m.group(2));
            assertThat(top % f.n()).as("scaled up: " + where).isZero();
            assertThat(top).as(where).isGreaterThan(f.n());
            return Long.toString(f.d() * top / f.n());
        }
        if (s.equals("Which two fractions are equal?")) {
            return only(options, o -> {
                String[] pair = o.split(" and ");
                return Q.parse(pair[0]).same(Q.parse(pair[1]));
            }, where);
        }
        if ((m = Pattern.compile("((?:1/(\\d+))(?: \\+ 1/\\2)+) = \\?(/\\2\\. What is the missing number\\?)?")
            .matcher(s)).matches()) {
            int times = m.group(1).split(" \\+ ").length;
            int den = Integer.parseInt(m.group(2));
            assertThat(times).as("up to 1 whole: " + where).isLessThanOrEqualTo(den);
            return m.group(3) == null ? times + "/" + den : Integer.toString(times);
        }
        if ((m = Pattern.compile("How many 1/(\\d+) pieces make 1 whole\\?").matcher(s)).matches()) {
            return m.group(1);
        }
        if ((m = Pattern.compile("An? ([a-z ]+) is cut into (\\d+) equal pieces\\. (\\w+) eats " + FR + " of it\\. "
            + "How many pieces does \\3 eat\\?").matcher(s)).matches()) {
            Q f = Q.parse(m.group(4));
            assertThat(f.d()).as(where).isEqualTo(Long.parseLong(m.group(2)));
            assertThat(f.n()).as("up to 1 whole: " + where).isBetween(2L, f.d());
            return Long.toString(f.n());
        }
        if ((m = Pattern.compile("(\\w+) eats 1/(\\d+) of a ([a-z ]+) every day for (\\d+) days\\. What part of the "
            + "\\3 has \\1 eaten\\?").matcher(s)).matches()
            || (m = Pattern.compile("()(\\d+) children each get 1/(\\d+) of a ([a-z ]+)\\. What part of the \\4 do they "
            + "get in all\\?").matcher(s)).matches()) {
            boolean days = s.contains("every day");
            int den = Integer.parseInt(days ? m.group(2) : m.group(3));
            int times = Integer.parseInt(days ? m.group(4) : m.group(2));
            assertThat(times).as("up to 1 whole: " + where).isBetween(2, den);
            return times + "/" + den;
        }
        if ((m = Pattern.compile("Which mixed number is the same as " + FR + "\\?").matcher(s)).matches()) {
            Q f = Q.parse(m.group(1));
            assertThat(f.n() % f.d()).as(where).isNotZero();
            return mixed(f.n(), f.d());
        }
        if ((m = Pattern.compile(FR + " = (\\d+) \\?/(\\d+)\\. What is the missing number\\?").matcher(s)).matches()) {
            Q f = Q.parse(m.group(1));
            long wholes = Long.parseLong(m.group(2));
            assertThat(Long.parseLong(m.group(3))).as(where).isEqualTo(f.d());
            assertThat(wholes).as(where).isEqualTo(f.n() / f.d());
            return Long.toString(f.n() - wholes * f.d());
        }
        if ((m = Pattern.compile("How many whole ones are there in " + FR + "\\?").matcher(s)).matches()) {
            Q f = Q.parse(m.group(1));
            assertThat(f.n()).as(where).isGreaterThan(f.d());
            return Long.toString(f.n() / f.d());
        }
        if ((m = Pattern.compile("Which fraction is the same as (\\d+ \\d+/\\d+)\\?").matcher(s)).matches()) {
            Q f = Q.parse(m.group(1));
            return f.n() + "/" + f.d();
        }
        if ((m = Pattern.compile("(\\d+ \\d+/(\\d+)) = \\?/\\2\\. What is the missing number\\?").matcher(s)).matches()) {
            return Long.toString(Q.parse(m.group(1)).n());
        }
        if (s.endsWith("at the question mark on the number line?")) {
            Matcher line = Pattern.compile("A number line from 0 to (\\d+), with each whole cut into (\\d+) equal steps\\. "
                + "A question mark is at (?:(\\d+) steps? after )?(\\d+)\\.").matcher(item.diagram().alt());
            assertThat(line.matches()).as(where).isTrue();
            int den = Integer.parseInt(line.group(2));
            int at = Integer.parseInt(line.group(4)) * den + (line.group(3) == null ? 0 : Integer.parseInt(line.group(3)));
            assertThat(at % den).as("not a whole number: " + where).isNotZero();
            assertThat(den).as(where).isIn(2, 3, 4, 8);
            assertThat(Integer.parseInt(line.group(1))).as("0 to 3 at most: " + where).isBetween(1, 3);
            return s.startsWith("Which mixed number") ? mixed(at, den) : at + "/" + den;
        }
        if ((m = Pattern.compile("Each ant is 1/(\\d+) cm long\\. (\\d+) ants walk in a line, one just behind another\\. "
            + "How long is the line\\?").matcher(s)).matches()) {
            int den = Integer.parseInt(m.group(1));
            int times = Integer.parseInt(m.group(2));
            assertThat(times).as("more than 1 whole: " + where).isGreaterThan(den);
            return mixed(times, den) + " cm";
        }
        if ((m = Pattern.compile("A teacher gives each of (\\d+) children 1/(\\d+) of a chocolate bar\\. How many "
            + "chocolate bars does she give in all\\?").matcher(s)).matches()) {
            int times = Integer.parseInt(m.group(1));
            int den = Integer.parseInt(m.group(2));
            assertThat(times).as(where).isGreaterThan(den);
            return mixed(times, den) + " chocolate bars";
        }
        throw new AssertionError("no solver for " + where);
    }

    /** The comparison methods each atom stands for: same denominator, same numerator, 1 whole or half. */
    private static void checkMethod(GeneratedItem item, Q a, Q b, String where) {
        Q one = new Q(1, 1);
        Q half = new Q(1, 2);
        switch (item.atom()) {
            case "same-denominator" -> assertThat(a.d()).as(where).isEqualTo(b.d());
            case "same-numerator" -> assertThat(a.n()).as(where).isEqualTo(b.n());
            case "benchmark-1" -> assertThat(a.cmp(one) * b.cmp(one)).as("one each side of 1: " + where).isNegative();
            case "benchmark-half" -> assertThat(a.cmp(half) * b.cmp(half)).as("one each side of half: " + where)
                .isNegative();
            default -> throw new AssertionError("unexpected comparison " + where);
        }
    }

    private static String mixed(long n, long d) {
        assertThat(n % d).isNotZero();
        return n / d + " " + n % d + "/" + d;
    }

    private static String only(List<String> options, java.util.function.Predicate<String> right, String where) {
        List<String> found = options.stream().filter(right).toList();
        assertThat(found).as("exactly one right option: " + where).hasSize(1);
        return found.get(0);
    }

    /** True when {@code answer} appears as a whole token: 3/4 not inside 13/4, 2 not inside 1/2 or 2/5. */
    private static boolean revealed(String text, String answer) {
        if (answer.isEmpty()) {
            return false;
        }
        return Pattern.compile("(^|[^\\p{L}\\p{N},/])" + Pattern.quote(answer.toLowerCase()) + "($|[^\\p{L}\\p{N}/])")
            .matcher(text.toLowerCase()).find();
    }
}
