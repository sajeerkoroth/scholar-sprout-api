package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.NumberAnswer;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * Self-test for the advanced questions of CORDOVA.MME5.C12 (docs#131): 1,000 items of every kind, each solved again from
 * its words, mostly by counting squares, cubes or pairs instead of the generator's formula.
 */
class AdvancedQuestionsTest {

    static final Pattern NUMBER = Pattern.compile("\\d+(?:,\\d+)*");

    static Stream<Arguments> kinds() {
        return GeneratorRegistry.ADVANCED.values().stream().flatMap(g -> g.skills().stream().sorted()
            .flatMap(s -> g.atoms(s).stream().map(a -> Arguments.of(g, s, a))));
    }

    @Test
    void theOrdinaryGeneratorsDoNotKnowThem() {
        Set<String> ids = Set.copyOf(GeneratorRegistry.CHAPTER_GENERATORS.stream().map(ItemGenerator::id).toList());
        assertThat(GeneratorRegistry.ADVANCED.values()).noneMatch(g -> ids.contains(g.id()));
        assertThat(kinds()).hasSize(10);
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("kinds")
    void everyItemIsRight(ChapterGenerator gen, String skill, String atom) {
        for (long seed = 0; seed < 1000; seed++) {
            GenRequest req = new GenRequest(seed * 104729, skill, 5, Map.of("atom", atom));
            GeneratedItem item = gen.generate(req);
            String where = item.toString();
            assertThat(gen.generate(req)).as(where).isEqualTo(item);
            assertThat(List.of(item.stem(), item.hint(), item.explanation())).as(where)
                .allSatisfy(t -> assertThat(t).isNotBlank().doesNotContainPattern("null|  |(^|\\s)-\\d"));
            String answer = switch (item.body()) {
                case Mcq mcq -> choice(item, mcq, where);
                case NumberAnswer num -> number(item, num, where);
                default -> throw new AssertionError(where);
            };
            assertThat(item.explanation().replace(",", "")).as(where).contains(answer);
            assertThat(item.hint()).as("hint gives away answer: " + where)
                .doesNotContainPattern("(^|\\D)" + Pattern.quote(answer) + "($|\\D)");
            checkSums(item.explanation(), where);
        }
    }

    private static String number(GeneratedItem item, NumberAnswer num, String where) {
        List<Integer> n = numbers(item.stem());
        assertThat(num.answer()).as(where).isEqualTo(solve(item.atom(), item.stem(), n)).isBetween(1, 999_999);
        assertThat(num.errorTags().keySet()).as(where).doesNotContain(Integer.toString(num.answer()));
        assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
        assertThat(num.errorTags().values().stream().filter(t -> !t.startsWith("OFF_BY_")).distinct().count())
            .as("named mistakes: " + where).isGreaterThanOrEqualTo(2);
        if (!item.skill().equals("M.MEAS.VOLUME")) { // the chapter's limits: sides up to 50, areas up to 4 digits
            Matcher sides = Pattern.compile("(\\d+) (?:c?m )?(?:by|long|wide|high)").matcher(item.explanation() + item.stem());
            while (sides.find()) {
                assertThat(Integer.parseInt(sides.group(1))).as(where).isLessThanOrEqualTo(50);
            }
        }
        return Integer.toString(num.answer());
    }

    private static String choice(GeneratedItem item, Mcq mcq, String where) {
        boolean samePerimeter = item.stem().contains("same perimeter always");
        List<Option> right = mcq.options().stream().filter(o -> {
            List<Integer> n = numbers(o.text());
            boolean round = n.get(0) + n.get(1) == n.get(2) + n.get(3);
            boolean area = n.get(0) * n.get(1) == n.get(2) * n.get(3);
            return samePerimeter ? round && !area : area && !round;
        }).toList();
        assertThat(right).as(where).hasSize(1);
        assertThat(right.getFirst().correct()).as(where).isTrue();
        assertThat(mcq.options()).as(where).hasSize(4).extracting(Option::text).doesNotHaveDuplicates();
        assertThat(mcq.options()).as(where).filteredOn(o -> !o.correct())
            .allSatisfy(o -> assertThat(ErrorTags.ALL).contains(o.errorTag()));
        return right.getFirst().text();
    }

    private static int solve(String atom, String stem, List<Integer> n) {
        return switch (atom) {
            case "path-around" -> squares(n.get(0) + 2 * n.get(2), n.get(1) + 2 * n.get(2), (x, y) ->
                x < n.get(2) || y < n.get(2) || x >= n.get(0) + n.get(2) || y >= n.get(1) + n.get(2));
            case "wire-reshaped" -> {
                int side = (n.get(0) + n.get(1) + n.get(0) + n.get(1)) / 4;
                assertThat(side * 4).isEqualTo(2 * (n.get(0) + n.get(1)));
                yield side * side - n.get(0) * n.get(1);
            }
            case "fence-with-gate" -> {
                int width = 1;
                while (width * n.get(1) < n.get(0)) {
                    width++;
                }
                assertThat(width * n.get(1)).isEqualTo(n.get(0)).isLessThanOrEqualTo(9999);
                yield (n.get(1) + width + n.get(1) + width - n.get(2)) * n.get(3);
            }
            case "sides-scaled" -> {
                int k = stem.contains("twice") ? 2 : n.get(0);
                yield (3 * k) * (7 * k) / 21;
            }
            case "corner-cut-out" -> {
                int l = n.get(0);
                int b = n.get(1);
                boolean[] on = new boolean[l * b];
                for (int i = 0; i < on.length; i++) {
                    on[i] = !(i % l < n.get(2) && i / l < n.get(3));
                }
                yield AreaPerimeterGenerator.border(on, l, b);
            }
            case "largest-pen" -> {
                int best = 0;
                for (int l = 1; 2 * l < n.get(0); l++) {
                    best = Math.max(best, l * (n.get(0) / 2 - l));
                }
                yield best;
            }
            case "panels-on-a-wall" -> {
                assertThat(n.get(0) % n.get(2) + n.get(1) % n.get(2)).isZero();
                yield n.get(0) * n.get(1) / (n.get(2) * n.get(2));
            }
            case "painted-block" -> {
                int bare = 0;
                for (int x = 1; x <= n.get(0); x++) {
                    for (int y = 1; y <= n.get(1); y++) {
                        for (int z = 1; z <= n.get(2); z++) {
                            bare += x > 1 && x < n.get(0) && y > 1 && y < n.get(1) && z > 1 && z < n.get(2) ? 1 : 0;
                        }
                    }
                }
                yield bare;
            }
            case "rest-of-the-box" -> n.get(0) * n.get(1) * n.get(2) - n.get(0) * n.get(1) * n.get(3);
            default -> throw new AssertionError(atom);
        };
    }

    private interface Square {
        boolean counts(int x, int y);
    }

    private static int squares(int l, int b, Square s) {
        int count = 0;
        for (int x = 0; x < l; x++) {
            for (int y = 0; y < b; y++) {
                count += s.counts(x, y) ? 1 : 0;
            }
        }
        return count;
    }

    private static List<Integer> numbers(String text) {
        List<Integer> out = new ArrayList<>();
        Matcher m = NUMBER.matcher(text);
        while (m.find()) {
            out.add(Integer.parseInt(m.group().replace(",", "")));
        }
        return out;
    }

    private static void checkSums(String text, String where) {
        Matcher m = Pattern.compile("([\\d,]*\\d) ([+−×÷]) ([\\d,]*\\d) = ([\\d,]*\\d)").matcher(text);
        int sums = 0;
        while (m.find()) {
            int[] v = Arrays.stream(new int[] {1, 3, 4}).map(i -> Integer.parseInt(m.group(i).replace(",", ""))).toArray();
            int c = switch (m.group(2)) {
                case "+" -> v[0] + v[1];
                case "−" -> v[0] - v[1];
                case "×" -> v[0] * v[1];
                default -> v[0] % v[1] == 0 ? v[0] / v[1] : -1;
            };
            assertThat(c).as(m.group() + " in " + where).isEqualTo(v[2]);
            sums++;
        }
        assertThat(sums).as("a worked explanation: " + where).isPositive();
    }
}
