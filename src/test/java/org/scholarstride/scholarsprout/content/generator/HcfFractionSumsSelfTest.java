package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.NumberAnswer;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * Self-test for HCF and LCM, unlike fractions, and multiplying and dividing fractions (cards CORDOVA.MME5.C04 and C05, docs#117): 1,000
 * items for every skill and difficulty and 200 more for every atom. Each is solved again from its words with the test's
 * own arithmetic, apart from the generators, and exactly one option may have the right value.
 */
class HcfFractionSumsSelfTest {

    static final Set<String> SKILLS = Set.of("M.NUM.HCFLCM", "M.FRAC.ADDUNLIKE", "M.FRAC.MUL", "M.FRAC.DIV");
    static final Set<String> TYPED = Set.of("hcf-of-two", "lcm-of-two", "hcf-story", "lcm-story", "hcf-of-three",
        "lcm-of-three", "hcf-from-primes", "lcm-from-primes", "hcf-division", "common-denominator");
    /** A mixed number, a fraction or a whole number. */
    static final Pattern VALUE = Pattern.compile("(?:(\\d+) )?(\\d+)/(\\d+)|(\\d+)");

    /** The test's own fraction. */
    record Q(long n, long d) {

        boolean same(Q o) {
            return n * o.d == o.n * d;
        }

        Q plus(Q o) {
            return new Q(n * o.d + o.n * d, d * o.d);
        }

        Q minus(Q o) {
            return new Q(n * o.d - o.n * d, d * o.d);
        }

        Q over(Q o) {
            return new Q(n * o.d, d * o.n);
        }

        Q times(Q o) {
            return new Q(n * o.n, d * o.d);
        }
    }

    static Stream<ChapterGenerator> generators() {
        return GeneratorRegistry.CHAPTER_GENERATORS.stream().filter(g -> g.skills().stream().anyMatch(SKILLS::contains));
    }

    static Stream<Arguments> cases() {
        return generators().flatMap(g -> g.skills().stream().sorted().flatMap(s ->
            IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(g, s, d))));
    }

    static Stream<Arguments> atomCases() {
        return generators().flatMap(g -> g.skills().stream().sorted().flatMap(s -> g.atoms(s).stream()
            .flatMap(a -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(g, s, a, d)))));
    }

    @Test
    void everySkillIsServed() {
        assertThat(generators().flatMap(g -> g.skills().stream())).containsExactlyInAnyOrderElementsOf(SKILLS);
    }

    @ParameterizedTest(name = "{1} difficulty {2}")
    @MethodSource("cases")
    void thousandItemsAreRight(ChapterGenerator gen, String skill, int d) {
        for (long seed = 0; seed < 1000; seed++) {
            check(gen, new GenRequest(seed * 7919 + d, skill, d));
        }
    }

    @ParameterizedTest(name = "{1} atom {2} difficulty {3}")
    @MethodSource("atomCases")
    void everyAtomWorksAtEveryDifficulty(ChapterGenerator gen, String skill, String atom, int d) {
        Set<String> stems = new TreeSet<>();
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = check(gen, new GenRequest(seed * 104729 + d, skill, d, Map.of("atom", atom)));
            assertThat(item.atom()).isEqualTo(atom);
            stems.add(item.stem());
        }
        assertThat(stems).as("enough different questions to practise").hasSizeGreaterThanOrEqualTo(6);
    }

    /** The owner asked for simple denominators as well as the book's bigger ones (docs#117). */
    @ParameterizedTest(name = "{1} difficulty {2}")
    @MethodSource("cases")
    void simpleDenominatorsStayAtEveryLevel(ChapterGenerator gen, String skill, int d) {
        if (!skill.startsWith("M.FRAC.")) {
            return;
        }
        long simple = LongStream.range(0, 1000).mapToObj(seed -> gen.generate(new GenRequest(seed * 7919 + d, skill, d)).stem())
            .filter(stem -> Pattern.compile("/(\\d+)").matcher(stem).results().allMatch(m -> Integer.parseInt(m.group(1)) <= 12))
            .count();
        assertThat(simple).as("questions with denominators to 12").isGreaterThanOrEqualTo(500);
        if (d >= 3) {
            assertThat(simple).as("some have bigger denominators").isLessThan(1000);
        }
    }

    @Test
    void sumsAreReadAsWords() {
        assertThat(Question.spoken("3/4 − 1/6 = ?")).isEqualTo("3 quarters minus 1 sixth equals what?");
        assertThat(Question.spoken("3 × 2/7 = ?")).isEqualTo("3 times 2 sevenths equals what?");
        ChapterGenerator divide = generators().filter(g -> g.skills().contains("M.FRAC.DIV")).findFirst().orElseThrow();
        assertThat(divide.generate(new GenRequest(1, "M.FRAC.DIV", 3, Map.of("atom", "whole-by-fraction"))).stemAudio())
            .matches("tts:\\d+ divided by .+ equals what\\?");
    }

    private static GeneratedItem check(ChapterGenerator gen, GenRequest req) {
        GeneratedItem item = gen.generate(req);
        int d = req.difficulty();
        String where = gen.id() + " " + req + ": " + item;
        assertThat(gen.generate(req)).as("deterministic: " + where).isEqualTo(item);
        assertThat(gen.atoms(req.skill())).as(where).contains(item.atom());
        assertThat(item.hint()).as(where).isNotBlank();
        assertThat(item.stemAudio()).as("signs read as words: " + where).doesNotContainPattern("[/×÷−+=]");
        assertThat(List.of(item.stem(), item.hint(), item.explanation())).as("clean text: " + where)
            .allSatisfy(t -> assertThat(t).doesNotContainPattern("null|  |\\.\\.|(^|\\s)-\\d|\\b1 \\w+( bead)?s\\b"));
        boolean typed = TYPED.contains(item.atom());
        assertThat(item.type()).as(where).isEqualTo(typed && d >= 3 ? "NUMBER" : "MCQ");
        Q right = solve(item);
        scope(item, right, d, where);
        String answer;
        switch (item.body()) {
            case Mcq mcq -> {
                List<Option> matching = mcq.options().stream().filter(o -> value(o.text()).same(right)).toList();
                assertThat(matching).as("exactly one right option: " + where).hasSize(1);
                assertThat(matching.getFirst().correct()).as(where).isTrue();
                assertThat(mcq.options().stream().filter(Option::correct)).as(where).hasSize(1);
                answer = matching.getFirst().text();
                assertThat(mcq.options()).as(where).hasSizeBetween(3, d == 1 ? 3 : 4);
                for (int i = 0; i < mcq.options().size(); i++) {
                    Option o = mcq.options().get(i);
                    assertThat(value(o.text()).n()).as("no option of 0: " + where).isPositive();
                    for (Option other : mcq.options().subList(0, i)) {
                        assertThat(value(other.text()).same(value(o.text()))).as("options of one value: " + where).isFalse();
                    }
                    if (!o.correct()) {
                        assertThat(ErrorTags.ALL).as(where).contains(o.errorTag());
                    }
                }
            }
            case NumberAnswer num -> {
                answer = Integer.toString(num.answer());
                assertThat(value(answer).same(right)).as("right answer: " + where).isTrue();
                assertThat(num.errorTags()).as(where).doesNotContainKey(answer);
                assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
            }
            default -> throw new AssertionError(where);
        }
        simplest(answer, where);
        assertThat(Pattern.compile("(^|[^\\d/])" + Pattern.quote(answer) + "($|[^\\d/])").matcher(item.hint()).find())
            .as("hint gives away answer: " + where).isFalse();
        assertThat(item.explanation()).as("explanation reaches the answer: " + where).contains(answer);
        assertThat(item.hint().contains("simplest form")).as("hint asks for simplest form when needed: " + where)
            .isEqualTo(item.explanation().contains("which is the same as"));
        checkSums(item.explanation(), where);
        return item;
    }

    /** A fraction answer cannot be made simpler, and its fraction part is below 1. */
    private static void simplest(String answer, String where) {
        Matcher m = VALUE.matcher(answer);
        assertThat(m.matches()).as(where).isTrue();
        if (m.group(3) != null) {
            long n = Long.parseLong(m.group(2));
            long d = Long.parseLong(m.group(3));
            assertThat(n).as(where).isLessThan(d);
            assertThat(LongStream.rangeClosed(2, n).noneMatch(k -> n % k == 0 && d % k == 0)).as("simplest: " + where).isTrue();
        }
    }

    /** Every whole-number "a op b = c", and every "a/b = c/d", in an explanation must be true. */
    private static void checkSums(String text, String where) {
        Matcher chain = Pattern.compile("(?:(\\d+) = )?(\\d+(?: × \\d+)+)(?: = (\\d+))?").matcher(text);
        while (chain.find()) {
            long all = Stream.of(chain.group(2).split(" × ")).mapToLong(Long::parseLong).reduce(1, (x, y) -> x * y);
            for (String side : Arrays.asList(chain.group(1), chain.group(3))) {
                assertThat(side == null || Long.parseLong(side) == all).as(chain.group() + " in " + where).isTrue();
            }
        }
        Matcher div = Pattern.compile("(\\d+) ÷ (\\d+) = (\\d+)(?: remainder (\\d+)| with nothing left)").matcher(text);
        while (div.find()) {
            long a = Long.parseLong(div.group(1));
            long b = Long.parseLong(div.group(2));
            assertThat(a / b).as(div.group() + " in " + where).isEqualTo(Long.parseLong(div.group(3)));
            assertThat(a % b).as(div.group() + " in " + where)
                .isEqualTo(div.group(4) == null ? 0 : Long.parseLong(div.group(4)));
        }
        Matcher same = Pattern.compile("(\\d+ \\d+/\\d+) is the same as (\\d+/\\d+)").matcher(text);
        while (same.find()) {
            assertThat(value(same.group(1)).same(value(same.group(2)))).as(same.group() + " in " + where).isTrue();
        }
        Matcher m = Pattern.compile("(?<![\\d/])(\\d+) ([+−]) (\\d+) = (\\d+)(?![\\d/])").matcher(text);
        while (m.find()) {
            long a = Long.parseLong(m.group(1));
            long b = Long.parseLong(m.group(3));
            long c = switch (m.group(2)) {
                case "+" -> a + b;
                default -> a - b;
            };
            assertThat(c).as(m.group() + " in " + where).isEqualTo(Long.parseLong(m.group(4)));
        }
        Matcher f = Pattern.compile("(\\d+/\\d+)(?: = |, which is the same as )((?:\\d+ )?\\d+/\\d+)").matcher(text);
        while (f.find()) {
            assertThat(value(f.group(1)).same(value(f.group(2)))).as(f.group() + " in " + where).isTrue();
        }
    }

    // The test's own answers and the cards' limits.

    private static Q value(String text) {
        Matcher m = VALUE.matcher(text);
        assertThat(m.matches()).as("a number: " + text).isTrue();
        return value(m.toMatchResult());
    }

    private static Q value(MatchResult m) {
        if (m.group(4) != null) {
            return new Q(Long.parseLong(m.group(4)), 1);
        }
        long d = Long.parseLong(m.group(3));
        return new Q((m.group(1) == null ? 0 : Long.parseLong(m.group(1)) * d) + Long.parseLong(m.group(2)), d);
    }

    private static List<Q> values(String text) {
        return VALUE.matcher(text).results().map(HcfFractionSumsSelfTest::value).toList();
    }

    /** The biggest number that fits into all of them, by trying every one. */
    private static long hcf(List<Long> x) {
        return LongStream.rangeClosed(1, x.getFirst()).filter(k -> x.stream().allMatch(v -> v % k == 0)).max().orElseThrow();
    }

    /** The first number all of them fit into, by counting up. */
    private static long lcm(List<Long> x) {
        return LongStream.iterate(1, k -> k + 1).filter(k -> x.stream().allMatch(v -> k % v == 0)).findFirst().orElseThrow();
    }

    private static Q solve(GeneratedItem item) {
        List<Q> v = values(item.stem());
        List<Long> whole = v.stream().map(Q::n).toList();
        return switch (item.atom()) {
            case "hcf-of-two", "hcf-of-three", "hcf-story" -> new Q(hcf(whole), 1);
            case "lcm-of-two", "lcm-of-three" -> new Q(lcm(whole), 1);
            case "lcm-story" -> new Q(lcm(whole), 1);
            case "hcf-from-primes" -> new Q(hcf(givenAsPrimes(item.stem())), 1);
            case "lcm-from-primes" -> new Q(lcm(givenAsPrimes(item.stem())), 1);
            case "hcf-division" -> new Q(whole.get(1) % whole.get(0), 1);
            case "common-denominator" -> new Q(lcm(v.stream().map(Q::d).toList()), 1);
            case "subtract-like", "subtract-unlike" -> v.get(0).minus(v.get(1));
            case "add-unlike" -> v.get(0).plus(v.get(1));
            case "unlike-story" -> item.stem().contains("cuts off") ? v.get(0).minus(v.get(1)) : v.get(0).plus(v.get(1));
            case "whole-times-fraction", "fraction-times-fraction", "times-story", "part-of-a-part",
                "whole-times-mixed", "mixed-times-fraction", "mixed-story" ->
                v.get(0).times(v.get(1));
            case "reciprocal" -> new Q(1, 1).over(v.get(0));
            case "whole-by-fraction", "fraction-by-whole", "fraction-by-fraction" -> v.get(0).over(v.get(1));
            default -> throw new AssertionError("no solver for " + item.atom());
        };
    }

    /** The numbers in "12 is 2 × 2 × 3", after checking that each product is right and all its factors are prime. */
    private static List<Long> givenAsPrimes(String stem) {
        List<Long> numbers = new ArrayList<>();
        Matcher m = Pattern.compile("(\\d+) is (\\d+(?: × \\d+)+)").matcher(stem);
        while (m.find()) {
            List<Long> primes = Stream.of(m.group(2).split(" × ")).map(Long::parseLong).toList();
            assertThat(primes).as(stem).allMatch(p -> p > 1 && LongStream.range(2, p).noneMatch(k -> p % k == 0));
            assertThat(primes.stream().reduce(1L, (x, y) -> x * y)).as(stem).isEqualTo(Long.parseLong(m.group(1)));
            numbers.add(Long.parseLong(m.group(1)));
        }
        assertThat(numbers).as(stem).hasSize(2);
        return numbers;
    }

    private static void scope(GeneratedItem item, Q right, int d, String where) {
        List<Q> v = values(item.stem());
        String atom = item.atom();
        if (atom.contains("hcf") || atom.contains("lcm")) {
            List<Long> numbers = atom.endsWith("primes") ? givenAsPrimes(item.stem())
                : v.stream().map(Q::n).limit(atom.endsWith("three") ? 3 : 2).toList();
            assertThat(numbers).as(where).hasSize(atom.endsWith("three") ? 3 : 2).doesNotHaveDuplicates();
            assertThat(numbers).as("numbers to 300: " + where).allMatch(x -> x >= 2 && x <= 300);
            assertThat(right.n()).as("LCM to 720: " + where).isBetween(atom.equals("hcf-division") ? 1L : 2L, 720L);
            return;
        }
        if (atom.equals("reciprocal") || atom.contains("-by-")) {
            assertThat(v).as(where).hasSize(atom.equals("reciprocal") ? 1 : 2);
            assertThat(v.stream().map(q -> q.d() == 1)).as("whole numbers where they belong: " + where)
                .containsExactlyElementsOf(switch (atom) {
                    case "reciprocal" -> List.of(!item.stem().contains("/"));
                    case "whole-by-fraction" -> List.of(true, false);
                    case "fraction-by-whole" -> List.of(false, true);
                    default -> List.of(false, false);
                });
            assertThat(v).as("numbers to 24, not 1: " + where).allMatch(q -> q.d() <= 24 && q.n() != q.d()
                && (q.d() > 1 || q.n() <= 24));
            assertThat(item.stem()).as("mixed numbers only as reciprocals, from 3: " + where)
                .doesNotContainPattern(atom.equals("reciprocal") && d >= 3 ? "÷" : "\\d \\d+/");
            assertThat(right.n()).as("not 1, at most 100: " + where).isNotEqualTo(right.d())
                .isLessThanOrEqualTo(100 * right.d());
            if (d <= 2 && !atom.equals("reciprocal")) {
                assertThat(right.n() < right.d() || right.n() % right.d() == 0).as("no mixed answers yet: " + where).isTrue();
            }
            return;
        }
        List<Long> denominators = new ArrayList<>(v.stream().map(Q::d).toList());
        if (atom.equals("whole-times-fraction") || atom.equals("times-story")) {
            assertThat(right.n() % right.d()).as("not a whole number: " + where).isNotZero();
            denominators = List.of(atom.equals("times-story") ? v.get(0).d() : v.get(1).d());
        }
        boolean mixed = atom.contains("mixed");
        if (atom.equals("whole-times-mixed") || atom.equals("mixed-story")) {
            denominators = List.of(Math.max(v.get(0).d(), v.get(1).d()));
        }
        assertThat(denominators).as("denominators 2–24: " + where).allMatch(x -> x >= 2 && x <= 24);
        assertThat(right.n()).as("above 0: " + where).isPositive();
        if (d <= 2 && !mixed && !atom.equals("common-denominator")) {
            assertThat(right.n()).as("below 1 to difficulty 2: " + where).isLessThan(right.d());
        }
        if (Arrays.asList("add-unlike", "subtract-unlike", "unlike-story", "common-denominator").contains(atom)) {
            assertThat(denominators.get(0)).as("unlike: " + where).isNotEqualTo(denominators.get(1));
            assertThat(lcm(denominators)).as("common denominator to 144: " + where).isLessThanOrEqualTo(144);
        }
    }
}
