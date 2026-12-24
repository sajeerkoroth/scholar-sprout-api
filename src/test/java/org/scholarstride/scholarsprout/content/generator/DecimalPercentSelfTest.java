package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Arrays;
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
 * Self-test for decimals, decimal money and percentages (cards CORDOVA.MME5.C06 to C08): 1,000 items for every skill
 * and difficulty and 200 more for every atom. Each item is solved again from its words with exact decimal arithmetic,
 * apart from the generators; exactly one option may have the right value, so 0.5 and 0.50 are never both offered.
 */
class DecimalPercentSelfTest {

    static final Set<String> SKILLS = Set.of("M.DEC.TENTHS", "M.DEC.COMPARE", "M.DEC.ADDSUB", "M.MONEY.DEC",
        "M.NUM.PERCENT");
    static final Set<String> TYPED = Set.of("rupees-to-paise", "out-of-hundred", "percent-of", "percent-left");
    static final Pattern NUMBER = Pattern.compile("\\d+(?:,\\d+)*(?:\\.\\d+)?");
    static final BigDecimal HUNDRED = new BigDecimal(100);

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
        for (long seed = 0; seed < 200; seed++) {
            assertThat(check(gen, new GenRequest(seed * 104729 + d, skill, d, Map.of("atom", atom))).atom()).isEqualTo(atom);
        }
    }

    @Test
    void rupeesPaiseAndPercentAreReadAsWords() {
        assertThat(Question.spoken("A pen costs ₹12.50 and a cap costs ₹1,120.05."))
            .isEqualTo("A pen costs 12 rupees 50 paise and a cap costs 1,120 rupees 5 paise.");
        assertThat(Question.spoken("Pay ₹50. What is 25% of 80?")).isEqualTo("Pay 50 rupees. What is 25 percent of 80?");
        assertThat(Question.spoken("A bun costs ₹1.50 and a pen costs ₹1. Together ₹11.50, not ₹1,120."))
            .isEqualTo("A bun costs 1 rupee 50 paise and a pen costs 1 rupee. Together 11 rupees 50 paise, not 1,120 rupees.");
        assertThat(Question.spoken("Pay with a ₹10 note, two ₹5 coins and a ₹1 coin."))
            .isEqualTo("Pay with a 10 rupee note, two 5 rupee coins and a 1 rupee coin.");
        assertThat(Question.spoken("2.4 + 1.35 = ?")).isEqualTo("2.4 plus 1.35 equals what?");
    }

    private static GeneratedItem check(ChapterGenerator gen, GenRequest req) {
        GeneratedItem item = gen.generate(req);
        int d = req.difficulty();
        String where = gen.id() + " " + req + ": " + item;
        assertThat(gen.generate(req)).as("deterministic: " + where).isEqualTo(item);
        assertThat(gen.atoms(req.skill())).as(where).contains(item.atom());
        assertThat(item.hint()).as(where).isNotBlank();
        assertThat(item.stemAudio()).as("signs read as words: " + where).doesNotContain("₹").doesNotContain("%");
        List<String> texts = List.of(item.stem(), item.hint(), item.explanation());
        assertThat(texts).as("clean text: " + where).allSatisfy(t -> assertThat(t).doesNotContainPattern("null|  |(^|\\s)-\\d"));

        boolean typed = TYPED.contains(item.atom());
        assertThat(item.type()).as(where).isEqualTo(typed && d >= 3 ? "NUMBER" : "MCQ");
        String answer;
        switch (item.body()) {
            case Mcq mcq -> {
                List<Option> right = mcq.options().stream().filter(o -> right(item, o.text())).toList();
                assertThat(right).as("exactly one right option: " + where).hasSize(1);
                assertThat(right.getFirst().correct()).as(where).isTrue();
                answer = right.getFirst().text();
                assertThat(mcq.options().size()).as(where).isBetween(3, d == 1 ? 3 : 4);
                assertThat(mcq.options().stream().filter(Option::correct)).as(where).hasSize(1);
                Set<Object> values = new HashSet<>();
                for (Option o : mcq.options()) {
                    assertThat(values.add(o.text().matches("₹?[\\d,.]+( \\w+)?") && !item.atom().equals("digit-value")
                        && !o.text().contains(", ") ? number(o.text()).stripTrailingZeros() : o.text()))
                        .as("no two options of one value: " + where).isTrue();
                    if (!o.correct()) {
                        assertThat(ErrorTags.ALL).as(where).contains(o.errorTag());
                    }
                }
            }
            case NumberAnswer num -> {
                answer = Integer.toString(num.answer());
                assertThat(right(item, answer)).as("right answer: " + where).isTrue();
                assertThat(num.errorTags().keySet()).as(where).noneMatch(w -> right(item, w));
                assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
            }
            default -> throw new AssertionError(where);
        }
        String shown = Pattern.quote(answer);
        assertThat(Pattern.compile("(^|[^\\p{L}\\p{N}.,])" + shown + "($|[^\\p{L}\\p{N}%.]|\\.($|\\s))").matcher(item.hint()).find())
            .as("hint gives away answer: " + where).isFalse();
        if (item.diagram() != null) {
            assertThat(item.diagram().alt()).as("picture gives away answer: " + where).doesNotContain(answer);
        }
        assertThat(item.explanation().replace(",", "")).as("explanation reaches the answer: " + where)
            .contains(item.atom().equals("order-decimals") ? "With two places"
                : answer.replace(",", "").replaceAll(" (m|kg|litres)$", ""));
        checkSums(item.explanation(), where);
        return item;
    }

    /** Every "a op b = c" in an explanation must be true. */
    private static void checkSums(String text, String where) {
        Matcher m = Pattern.compile("(₹?[\\d.,]*\\d) ([+−×÷]) (₹?[\\d.,]*\\d)(?: paise)? = (₹?[\\d.,]*\\d)").matcher(text);
        while (m.find()) {
            BigDecimal a = number(m.group(1));
            BigDecimal b = number(m.group(3));
            BigDecimal c = switch (m.group(2)) {
                case "+" -> a.add(b);
                case "−" -> a.subtract(b);
                case "×" -> a.multiply(b);
                default -> a.divide(b);
            };
            assertThat(c).as(m.group() + " in " + where).isEqualByComparingTo(number(m.group(4)));
        }
    }

    // The test's own answers.

    private static BigDecimal number(String text) {
        Matcher m = NUMBER.matcher(text);
        assertThat(m.find()).as("a number in " + text).isTrue();
        return new BigDecimal(m.group().replace(",", ""));
    }

    private static List<BigDecimal> numbers(String text) {
        return NUMBER.matcher(text).results().map(r -> new BigDecimal(r.group().replace(",", ""))).toList();
    }

    /** {@code option}'s value equals {@code top/bottom}. */
    private static boolean same(BigDecimal value, BigDecimal top, BigDecimal bottom) {
        return value.multiply(bottom).compareTo(top) == 0;
    }

    private static boolean sameFraction(String option, BigDecimal value) {
        String[] f = option.split("/");
        return f.length == 2 && value.multiply(new BigDecimal(f[1])).compareTo(new BigDecimal(f[0])) == 0;
    }

    private static boolean right(GeneratedItem item, String option) {
        String stem = item.stem();
        List<BigDecimal> n = numbers(stem);
        return switch (item.atom()) {
            case "fraction-to-decimal" -> same(number(option), n.get(0), n.get(1));
            case "decimal-to-fraction" -> sameFraction(option, n.get(0));
            case "digit-value" -> {
                String written = stem.replaceAll("^In ([\\d.]+),.*", "$1");
                String digit = stem.replaceAll(".*the digit (\\d) worth.*", "$1");
                int after = written.indexOf(digit) - written.indexOf('.');
                String place = switch (after) {
                    case -2 -> "ten";
                    case -1 -> "one";
                    case 1 -> "tenth";
                    default -> "hundredth";
                };
                yield option.equals(digit + " " + place + (digit.equals("1") ? "" : "s"));
            }
            case "compare-decimals" -> !option.equals("They are equal") && number(option).compareTo(
                stem.startsWith("Which is more") ? n.get(0).max(n.get(1)) : n.get(0).min(n.get(1))) == 0;
            case "equal-decimals" -> number(option).compareTo(n.get(0)) == 0;
            case "order-decimals" -> {
                List<BigDecimal> list = Arrays.stream(option.split(", ")).map(BigDecimal::new).toList();
                int sign = stem.contains("smallest to the largest") ? -1 : 1;
                yield list.get(0).compareTo(list.get(1)) == sign && list.get(1).compareTo(list.get(2)) == sign;
            }
            case "add-decimals" -> number(option).compareTo(n.get(0).add(n.get(1))) == 0;
            case "subtract-decimals" -> number(option).compareTo(n.get(0).subtract(n.get(1))) == 0;
            case "decimal-story" -> number(option).compareTo(stem.contains("left?") ? n.get(0).subtract(n.get(1))
                : n.get(0).add(n.get(1))) == 0;
            case "paise-to-rupees" -> same(number(option), n.get(0), HUNDRED);
            case "rupees-to-paise" -> number(option).compareTo(n.get(0).multiply(HUNDRED)) == 0;
            case "bill-total" -> number(option).compareTo(n.get(0).add(n.get(1))) == 0;
            case "change-back" -> number(option).compareTo(n.get(1).subtract(n.get(0))) == 0;
            case "price-times" -> number(option).compareTo(n.get(0).multiply(n.get(1))) == 0;
            case "out-of-hundred" -> same(number(option), n.get(1).multiply(HUNDRED), n.get(0));
            case "percent-to-fraction" -> sameFraction(option, n.get(0).movePointLeft(2));
            case "percent-to-decimal" -> same(number(option), n.get(0), HUNDRED);
            case "percent-of" -> same(number(option), n.get(0).multiply(n.get(1)), HUNDRED);
            case "percent-left" -> number(option).compareTo(HUNDRED.subtract(n.stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add))) == 0;
            default -> throw new AssertionError("no solver for " + item.atom());
        };
    }
}
