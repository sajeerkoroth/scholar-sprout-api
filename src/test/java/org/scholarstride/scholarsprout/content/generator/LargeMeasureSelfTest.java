package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
 * Self-test for lakhs, temperature, degrees and volume (cards CORDOVA.MME5.C01, C10, C11 and C12): 1,000 items for every
 * skill and difficulty and 200 more for every atom, each solved again from its words, or from what its picture's alt text
 * says is drawn, apart from the generators.
 */
class LargeMeasureSelfTest {

    static final Set<String> SKILLS = Set.of("M.NUM.LARGE", "M.MEAS.TEMP", "M.GEO.ANGLEMEASURE", "M.MEAS.VOLUME");
    /** Questions answered with one of the choices at every difficulty. */
    static final Set<String> CHOICES = Set.of("indian-commas", "international-commas", "lakhs-to-figures", "lakhs-to-words",
        "compare-lakhs", "compare-temperatures", "known-temperatures", "angle-kind-degrees", "compare-volumes");
    static final Set<String> PICTURED = Set.of("read-thermometer", "read-protractor", "count-block", "count-steps");
    static final Pattern NUMBER = Pattern.compile("\\d+(?:,\\d+)*");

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
    void numberNamesWithLakhs() {
        assertThat(NumberWords.lakhs(452_006)).isEqualTo("four lakh fifty-two thousand six");
        assertThat(NumberWords.lakhs(100_000)).isEqualTo("one lakh");
        assertThat(NumberWords.lakhs(9_999_999)).isEqualTo("ninety-nine lakh ninety-nine thousand nine hundred ninety-nine");
        assertThat(NumberWords.lakhs(45_078)).isEqualTo(NumberWords.of(45_078));
        assertThatThrownBy(() -> NumberWords.lakhs(10_000_000)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void degreesAreReadAsWords() {
        assertThat(Question.spoken("It was 24°C. What is it now, in °C?"))
            .isEqualTo("It was 24 degrees Celsius. What is it now, in degrees Celsius?");
        assertThat(Question.spoken("What kind of angle measures 130°?")).isEqualTo("What kind of angle measures 130 degrees?");
    }

    private static GeneratedItem check(ChapterGenerator gen, GenRequest req) {
        GeneratedItem item = gen.generate(req);
        int d = req.difficulty();
        String where = gen.id() + " " + req + ": " + item;
        assertThat(gen.generate(req)).as("deterministic: " + where).isEqualTo(item);
        assertThat(gen.atoms(req.skill())).as(where).contains(item.atom());
        assertThat(item.hint()).as(where).isNotBlank();
        assertThat(item.stemAudio()).as("signs read as words: " + where).doesNotContain("°").doesNotContain("  ");
        assertThat(List.of(item.stem(), item.hint(), item.explanation())).as("clean text: " + where)
            .allSatisfy(t -> assertThat(t).doesNotContainPattern("null|  |(^|\\s)-\\d"));
        assertThat(item.diagram() != null).as("picture: " + where).isEqualTo(PICTURED.contains(item.atom()));
        assertThat(item.type()).as(where).isEqualTo(CHOICES.contains(item.atom()) || d <= 2 ? "MCQ" : "NUMBER");
        String answer;
        switch (item.body()) {
            case Mcq mcq -> {
                List<String> options = mcq.options().stream().map(Option::text).toList();
                List<Option> right = mcq.options().stream().filter(o -> right(item, o.text(), options)).toList();
                assertThat(right).as("exactly one right option: " + where).hasSize(1);
                assertThat(right.getFirst().correct()).as(where).isTrue();
                answer = right.getFirst().text();
                assertThat(mcq.options().stream().filter(Option::correct)).as(where).hasSize(1);
                assertThat(options).as(where).hasSizeBetween(3, d == 1 ? 3 : 4).doesNotHaveDuplicates();
                for (Option o : mcq.options()) {
                    if (!o.correct()) {
                        assertThat(ErrorTags.ALL).as(where).contains(o.errorTag());
                    }
                }
            }
            case NumberAnswer num -> {
                answer = Integer.toString(num.answer());
                assertThat(answer.length()).as("the number pad takes 6 digits: " + where).isLessThanOrEqualTo(6);
                assertThat(right(item, answer, List.of())).as("right answer: " + where).isTrue();
                assertThat(num.errorTags().keySet()).as(where).noneMatch(w -> right(item, w, List.of()));
                assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
            }
            default -> throw new AssertionError(where);
        }
        assertThat(Pattern.compile("(^|[^\\p{L}\\p{N},])" + Pattern.quote(answer) + "($|[^\\p{L}\\p{N},])").matcher(item.hint())
            .find()).as("hint gives away answer: " + where).isFalse();
        assertThat(item.explanation().replace(",", "")).as("explanation reaches the answer: " + where)
            .containsIgnoringCase(answer.replace(",", ""));
        assertThat(item.explanation()).as("one mark, not 1 marks: " + where).doesNotContainPattern("\\b1 marks");
        checkSums(item.explanation(), where);
        return item;
    }

    /** Every "a op b = c" in an explanation must be true. */
    private static void checkSums(String text, String where) {
        Matcher m = Pattern.compile("([\\d,]*\\d) ([+−×÷]) ([\\d,]*\\d) = ([\\d,]*\\d)").matcher(text);
        while (m.find()) {
            if (m.start() >= 2 && "+".equals(text.substring(m.start() - 2, m.start()).trim())) {
                continue; // the end of a longer sum, checked by the answer itself
            }
            long a = number(m.group(1));
            long b = number(m.group(3));
            long c = switch (m.group(2)) {
                case "+" -> a + b;
                case "−" -> a - b;
                case "×" -> a * b;
                default -> a % b == 0 ? a / b : -1;
            };
            assertThat(c).as(m.group() + " in " + where).isEqualTo(number(m.group(4)));
        }
    }

    // The test's own answers.

    private static long number(String text) {
        return numbers(text).getFirst();
    }

    private static List<Long> numbers(String text) {
        return NUMBER.matcher(text).results().map(r -> Long.parseLong(r.group().replace(",", ""))).toList();
    }

    /** A number name back to its number, word by word. */
    private static long fromWords(String words) {
        Map<String, Integer> names = Map.ofEntries(Map.entry("one", 1), Map.entry("two", 2), Map.entry("three", 3),
            Map.entry("four", 4), Map.entry("five", 5), Map.entry("six", 6), Map.entry("seven", 7), Map.entry("eight", 8),
            Map.entry("nine", 9), Map.entry("ten", 10), Map.entry("eleven", 11), Map.entry("twelve", 12),
            Map.entry("thirteen", 13), Map.entry("fourteen", 14), Map.entry("fifteen", 15), Map.entry("sixteen", 16),
            Map.entry("seventeen", 17), Map.entry("eighteen", 18), Map.entry("nineteen", 19), Map.entry("twenty", 20),
            Map.entry("thirty", 30), Map.entry("forty", 40), Map.entry("fifty", 50), Map.entry("sixty", 60),
            Map.entry("seventy", 70), Map.entry("eighty", 80), Map.entry("ninety", 90));
        long total = 0;
        long part = 0;
        for (String w : words.split("[ -]")) {
            switch (w) {
                case "lakh" -> { total += part * 100_000; part = 0; }
                case "thousand" -> { total += part * 1000; part = 0; }
                case "hundred" -> part *= 100;
                default -> part += names.get(w);
            }
        }
        return total + part;
    }

    private static String kind(long degrees) {
        return degrees < 90 ? "acute" : degrees == 90 ? "right" : degrees < 180 ? "obtuse" : "straight";
    }

    private static boolean right(GeneratedItem item, String option, List<String> options) {
        String stem = item.stem();
        List<Long> n = numbers(stem);
        String alt = item.diagram() == null ? "" : item.diagram().alt();
        return switch (item.atom()) {
            case "indian-commas" -> option.matches("\\d{1,2}(,\\d\\d)+,\\d{3}") && number(option) == n.getFirst();
            case "international-commas" -> option.matches("\\d{1,3}(,\\d{3})+") && number(option) == n.getFirst();
            case "lakhs-to-figures" -> number(option) == fromWords(stem.replaceAll("^Which number is |\\?$", ""));
            case "lakhs-to-words" -> fromWords(option) == n.getFirst();
            case "digit-worth-lakhs" -> {
                String all = Long.toString(n.get(0));
                assertThat(n.get(0)).isBetween(100_000L, 9_999_999L);
                String digit = Long.toString(n.get(1));
                assertThat(all.indexOf(digit)).as("one such digit: " + stem).isEqualTo(all.lastIndexOf(digit));
                yield Long.toString(number(option)).equals(digit + "0".repeat(all.length() - 1 - all.indexOf(digit)));
            }
            case "compare-lakhs" -> {
                List<Long> all = options.stream().map(LargeMeasureSelfTest::number).sorted().toList();
                assertThat(all.getLast()).isLessThanOrEqualTo(9_999_999L);
                yield number(option) == (stem.contains("largest") ? all.getLast() : all.getFirst());
            }
            case "thousands-in-lakhs" -> number(option) * (stem.contains("ten thousands") ? 10_000 : 1000) == n.getFirst();
            case "read-thermometer" -> {
                Matcher m = Pattern.compile("from (\\d+) to (\\d+), with a mark every (?:(\\d+) degrees|degree)\\. The liquid ends "
                    + "(\\d+) marks? above (\\d+)\\.").matcher(alt);
                assertThat(m.find()).as(alt).isTrue();
                long step = m.group(3) == null ? 1 : Long.parseLong(m.group(3));
                assertThat(Long.parseLong(m.group(2))).isLessThanOrEqualTo(50);
                yield number(option) == Long.parseLong(m.group(5)) + step * Long.parseLong(m.group(4));
            }
            case "warmer-cooler" -> number(option) == (stem.contains("warmer") ? n.get(0) + n.get(1) : n.get(0) - n.get(1));
            case "temperature-difference" -> number(option) == n.get(0) - n.get(1);
            case "compare-temperatures" -> {
                List<Long> sorted = n.stream().sorted().toList();
                int at = (stem.contains("second") ? 1 : 0);
                long wanted = stem.contains("hottest") ? sorted.get(sorted.size() - 1 - at) : sorted.get(at);
                assertThat(options).as("every day is an option: " + stem).hasSize(n.size());
                yield stem.contains(option + " " + wanted + "°C");
            }
            case "known-temperatures" -> option.equals(stem.contains("boil") ? "100°C" : stem.contains("freeze") ? "0°C"
                : stem.contains("body") ? "37°C" : stem.contains("summer") ? "42°C" : "4°C");
            case "read-protractor" -> {
                List<Long> a = numbers(alt);
                yield number(option) == a.get(0) * a.get(1);
            }
            case "angle-kind-degrees" -> n.isEmpty() ? stem.contains(kind(number(option)) + " angle")
                : option.equals(kind(n.getFirst()) + " angle");
            case "turn-degrees" -> {
                long quarters = n.isEmpty() ? stem.contains("three-quarter") ? 3 : stem.contains("quarter") ? 1
                    : stem.contains("half") ? 2 : 4 : n.get(0).equals(n.get(1)) ? 4 : Math.floorMod(n.get(1) - n.get(0), 12L) / 3;
                yield number(option) == 90 * quarters;
            }
            case "angle-parts" -> number(option) + n.getFirst() == (stem.contains("right angle") ? 90 : 180);
            case "count-block", "count-steps" -> number(option) == Arrays.stream(alt.split("Row \\d+: ")).skip(1)
                .flatMap(r -> numbers(r.replace(", ", " ")).stream()).mapToLong(Long::longValue).sum();
            case "cubes-in-layers" -> stem.contains("How many layers") ? number(option) * n.get(2) == n.get(1)
                : number(option) == n.get(1) * n.get(2);
            case "fill-a-box" -> number(option) == n.get(0) * n.get(1) * n.get(2);
            case "compare-volumes" -> {
                long a = n.get(0) * n.get(1);
                long b = n.get(2) * n.get(3);
                yield option.equals(a == b ? "They have the same volume" : a > b ? "Block A" : "Block B");
            }
            default -> throw new AssertionError("no solver for " + item.atom());
        };
    }

    @Test
    void anglesAreAskedByNameAndBySize() {
        Set<String> seen = new HashSet<>();
        AngleMeasureGenerator gen = new AngleMeasureGenerator();
        for (long seed = 0; seed < 300; seed++) {
            seen.add(gen.generate(new GenRequest(seed, "M.GEO.ANGLEMEASURE", 2, Map.of("atom", "angle-kind-degrees"))).stem());
        }
        assertThat(seen).anyMatch(s -> s.startsWith("Which could be the size of an obtuse angle"))
            .anyMatch(s -> s.contains("90°")).anyMatch(s -> s.contains("180°"));
    }
}
