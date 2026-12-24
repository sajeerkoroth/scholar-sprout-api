package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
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
 * Self-test for the advanced questions of CORDOVA.MME5 (docs#131): 1,000 items of every kind, each solved again from its
 * words and the words of its picture, mostly by counting or acting it out instead of the generator's formula.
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
        assertThat(kinds()).hasSize(29);
        assertThat(kinds().map(k -> k.get()[2])).doesNotHaveDuplicates();
        // a practice asks 5 kinds and never the same one twice
        assertThat(GeneratorRegistry.ADVANCED.values())
            .allMatch(g -> g.skills().stream().mapToInt(s -> g.atoms(s).size()).sum() >= 5);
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
                case Mcq mcq -> atom.equals("many-quarter-turns") ? turn(item, mcq, where) : choice(item, mcq, where);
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
        assertThat(num.answer()).as(where).isEqualTo(solve(item, n)).isBetween(1, 999_999);
        assertThat(num.errorTags().keySet()).as(where).doesNotContain(Integer.toString(num.answer()));
        assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
        assertThat(num.errorTags().values().stream().filter(t -> !t.startsWith("OFF_BY_")).distinct().count())
            .as("named mistakes: " + where).isGreaterThanOrEqualTo(2);
        if (item.skill().equals("M.MEAS.PERIM") || item.skill().equals("M.MEAS.AREA")) { // the chapter's limits: sides up to 50, areas up to 4 digits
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

    private static String turn(GeneratedItem item, Mcq mcq, String where) {
        List<String> ways = List.of("up", "right", "down", "left");
        String stem = item.stem();
        int at = ways.indexOf(stem.substring("An arrow points ".length(), stem.indexOf('.')));
        for (int i = 0; i < numbers(stem).getFirst(); i++) {
            at = (at + (stem.contains("anticlockwise") ? 3 : 1)) % 4;
        }
        assertThat(mcq.options()).as(where).extracting(Option::text).containsExactlyInAnyOrderElementsOf(ways);
        assertThat(mcq.options()).as(where).filteredOn(o -> !o.correct())
            .allSatisfy(o -> assertThat(ErrorTags.ALL).contains(o.errorTag()));
        String right = ways.get(at);
        assertThat(mcq.options()).as(where).filteredOn(Option::correct).extracting(Option::text).containsExactly(right);
        assertThat(item.explanation()).as(where).containsPattern("\\b" + right + "( again)?\\.$");
        return right;
    }

    /** The number of each category in a graph's alt text, in order. */
    private static Map<String, Integer> graph(GeneratedItem item) {
        Map<String, Integer> out = new LinkedHashMap<>();
        Matcher m = Pattern.compile("([A-Za-z]+): (\\d+)").matcher(item.diagram().alt());
        while (m.find()) {
            out.put(m.group(1), Integer.parseInt(m.group(2)));
        }
        assertThat(out).hasSize(3);
        return out;
    }

    private static int lines(String shape) {
        if (shape.contains("rectangle")) {
            return 2;
        }
        if (shape.contains("square")) {
            return 4;
        }
        String letter = shape.replaceAll(".*the letter (.) .*", "$1");
        return "HX".contains(letter) ? 2 : "AMTUVWYBCDEK".contains(letter) ? 1 : 0;
    }

    private static int solve(GeneratedItem item, List<Integer> n) {
        String stem = item.stem();
        return switch (item.atom()) {
            case "poles-in-a-row" -> {
                int metres = 0;
                for (int pole = 2; pole <= n.get(0); pole++) {
                    metres += n.get(1);
                }
                yield metres;
            }
            case "ribbon-left-over" -> {
                int left = n.get(0) * 100;
                while (left >= n.get(1)) {
                    left -= n.get(1);
                }
                yield left;
            }
            case "half-full-jar" -> 2 * n.get(1) - n.get(0);
            case "boxes-on-a-balance" -> {
                int box = 0;
                while (n.get(0) * box + n.get(1) < 1000 * n.get(2)) {
                    box++;
                }
                assertThat(n.get(0) * box + n.get(1)).isEqualTo(1000 * n.get(2));
                yield box;
            }
            case "tank-with-a-leak" -> {
                int water = 0;
                int minutes = 0;
                while (water < 1000 * n.get(1)) {
                    water += 1000 * n.get(0) - n.get(2);
                    minutes++;
                }
                assertThat(water).isEqualTo(1000 * n.get(1));
                yield minutes;
            }
            case "bottles-from-a-can" -> {
                int left = 1000 * n.get(0) - 1000 * n.get(1) - n.get(2);
                int bottles = 0;
                while (left > 0) {
                    left -= n.get(3);
                    bottles++;
                }
                assertThat(left).isZero();
                yield bottles;
            }
            case "holes-in-folded-paper" -> {
                int holes = n.getLast();
                for (int fold = 0; fold < (stem.contains("twice") ? 2 : n.get(0)); fold++) {
                    holes += holes;
                }
                yield holes;
            }
            case "more-lines" -> {
                String[] shapes = stem.split(" have than ");
                assertThat(item.diagram() != null).isEqualTo(stem.contains("letter"));
                yield lines(shapes[0]) - lines(shapes[1]);
            }
            case "fewest-squares" -> {
                String alt = item.diagram().alt();
                String[] squares = alt.substring(alt.indexOf(": ") + 2, alt.length() - 1).split("[,;] ");
                assertThat(squares.length).isIn(9, 16);
                int shade = 0;
                for (int i = 0; i < squares.length; i++) {
                    shade += squares[i].equals("white") && squares[squares.length - 1 - i].equals("shaded") ? 1 : 0;
                }
                yield shade;
            }
            case "sticks-in-a-row" -> {
                assertThat(List.of(n.get(0), n.get(2), n.get(4))).isEqualTo(List.of(1, 2, 3));
                int step = n.get(3) - n.get(1);
                assertThat(n.get(5) - n.get(3)).isEqualTo(step).isEqualTo(n.get(1) - 1);
                assertThat(n.get(1)).isEqualTo(
                    3 + List.of("triangle", "square", "pentagon", "hexagon").indexOf(stem.replaceAll("Sticks make (\\w+)s in.*", "$1")));
                int sticks = n.get(1);
                for (int shape = 2; shape <= n.get(6); shape++) {
                    sticks += step;
                }
                yield sticks;
            }
            case "consecutive-ends" -> {
                int from = 0;
                while (IntStream.range(from, from + n.get(0)).sum() < n.get(1)) {
                    from++;
                }
                assertThat(IntStream.range(from, from + n.get(0)).sum()).isEqualTo(n.get(1));
                yield stem.contains("largest") ? from + n.get(0) - 1 : from;
            }
            case "beads-of-one-colour" -> {
                String[] unit = stem.substring(stem.indexOf(": ") + 2, stem.indexOf('.')).split(", ");
                String colour = stem.replaceAll(".* beads are (\\w+)\\?", "$1");
                yield (int) IntStream.range(0, n.getFirst()).filter(i -> unit[i % unit.length].equals(colour)).count();
            }
            case "missing-bar" -> {
                int left = n.getFirst();
                Map<String, Integer> bars = graph(item);
                assertThat(bars).doesNotContainKey(stem.replaceAll(".*The bar for (...).*", "$1"));
                assertThat(n.getFirst()).isLessThanOrEqualTo(100);
                for (int bar : bars.values()) {
                    left -= bar;
                }
                yield left;
            }
            case "steps-to-value", "find-the-key" -> {
                assertThat(n.get(1) * n.get(2) % n.get(0)).isZero();
                yield n.get(1) * n.get(2) / n.get(0);
            }
            case "change-the-key" -> {
                Matcher row = Pattern.compile("stands for (\\d+) children.*" + stem.replaceAll(".* does the (\\w+) row.*", "$1")
                    + ": (\\d+) and a half circles").matcher(item.diagram().alt());
                assertThat(row.find()).isTrue();
                int children = Integer.parseInt(row.group(1)) * (2 * Integer.parseInt(row.group(2)) + 1) / 2;
                assertThat(children % n.getFirst()).isZero();
                yield children / n.getFirst();
            }
            case "children-change-sport" -> {
                Map<String, Integer> bars = graph(item);
                Matcher move = Pattern.compile("change from (\\w+) to (\\w+)\\.").matcher(stem);
                assertThat(move.find()).isTrue();
                bars.merge(move.group(1), -n.getFirst(), Integer::sum);
                bars.merge(move.group(2), n.getFirst(), Integer::sum);
                assertThat(bars.values()).allMatch(v -> v > 0);
                yield bars.get(move.group(2)) - bars.get(move.group(1));
            }
            case "ticket-money" -> {
                Map<String, Integer> bars = graph(item);
                assertThat(bars.values().stream().mapToInt(Integer::intValue).sum()).isLessThanOrEqualTo(100);
                Matcher days = Pattern.compile(" on (...)\\w+ than on (...)").matcher(stem);
                assertThat(days.find()).isTrue();
                yield bars.get(days.group(1)) * n.getFirst() - bars.get(days.group(2)) * n.getFirst();
            }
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
            default -> throw new AssertionError(item.atom());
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
