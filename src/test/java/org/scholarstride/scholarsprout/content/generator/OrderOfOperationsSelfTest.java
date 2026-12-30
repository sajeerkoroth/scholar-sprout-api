package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.NumberAnswer;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * Self-test for the order of operations (card CORDOVA.MME5.C03, docs#117): 1,000 items for every difficulty and 200 more
 * for every atom, each solved again from its words by rewriting the text, apart from the generator.
 */
class OrderOfOperationsSelfTest {

    static final String SKILL = "M.MULDIV.ORDER";
    static final ChapterGenerator GEN = GeneratorRegistry.CHAPTER_GENERATORS.stream()
        .filter(g -> g.skills().contains(SKILL)).findFirst().orElseThrow();
    static final Pattern FIRST = Pattern.compile("(\\d+) ([×÷]) (\\d+)");
    static final Pattern THEN = Pattern.compile("^(\\d+) ([+−]) (\\d+)");

    static Stream<Arguments> atomCases() {
        return GEN.atoms(SKILL).stream().flatMap(a -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(a, d)));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void thousandItemsAreRight(int d) {
        for (long seed = 0; seed < 1000; seed++) {
            check(new GenRequest(seed * 7919 + d, SKILL, d));
        }
    }

    @ParameterizedTest(name = "{0} difficulty {1}")
    @MethodSource("atomCases")
    void everyAtomWorksAtEveryDifficulty(String atom, int d) {
        Set<String> stems = new TreeSet<>();
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = check(new GenRequest(seed * 104729 + d, SKILL, d, Map.of("atom", atom)));
            assertThat(item.atom()).isEqualTo(atom);
            stems.add(item.stem());
        }
        assertThat(stems).hasSizeGreaterThanOrEqualTo(100);
    }

    /** Most questions need the rule, and some do not, so "always the second part first" is no shortcut. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void mostQuestionsNeedTheRule(int d) {
        long free = LongStream.range(0, 1000).mapToObj(seed -> GEN.generate(new GenRequest(seed * 7919 + d, SKILL, d)))
            .filter(i -> leftToRight(i.stem()) == solve(i.stem())).count();
        assertThat(free).isBetween(5L, 250L);
    }

    @Test
    void divisionIsReadAsWords() {
        GeneratedItem item = LongStream.range(0, 100).mapToObj(seed -> GEN.generate(new GenRequest(seed, SKILL, 1)))
            .filter(i -> i.stem().contains("÷")).findFirst().orElseThrow();
        assertThat(item.stemAudio()).contains(" divided by ").endsWith("equals what?");
    }

    private static GeneratedItem check(GenRequest req) {
        GeneratedItem item = GEN.generate(req);
        int d = req.difficulty();
        String where = req + ": " + item;
        assertThat(GEN.generate(req)).as("deterministic: " + where).isEqualTo(item);
        scope(item, where);
        int right = (int) solve(item.stem());
        assertThat(right).as(where).isBetween(2, 999);
        assertThat(item.stemAudio()).as(where).doesNotContainPattern("[×÷−+=]");
        assertThat(item.type()).as(where).isEqualTo(d >= 3 ? "NUMBER" : "MCQ");
        switch (item.body()) {
            case Mcq mcq -> {
                assertThat(mcq.options()).as(where).hasSize(d == 1 ? 3 : 4);
                assertThat(mcq.options().stream().map(Option::text)).as(where).doesNotHaveDuplicates();
                assertThat(mcq.options().stream().filter(Option::correct).map(Option::text)).as(where)
                    .containsExactly(ChapterGenerator.n(right));
                assertThat(mcq.options().stream().filter(o -> !o.correct()).map(Option::errorTag)).as(where)
                    .allMatch(ErrorTags.ALL::contains);
                double left = leftToRight(item.stem());
                if (left != right && left >= 1 && wholeSteps(item.stem())) {
                    assertThat(mcq.options().stream().map(Option::text)).as("the main mistake is offered: " + where)
                        .contains(ChapterGenerator.n((int) left));
                }
            }
            case NumberAnswer num -> {
                assertThat(num.answer()).as(where).isEqualTo(right);
                assertThat(num.errorTags()).as(where).doesNotContainKey(Integer.toString(right));
                assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
                double left = leftToRight(item.stem());
                if (left != right && left >= 1 && left == Math.rint(left) && wholeSteps(item.stem())) {
                    assertThat(num.errorTags()).as(where).containsEntry(Integer.toString((int) left), "ORDER_NOT_FOLLOWED");
                }
            }
            default -> throw new AssertionError(where);
        }
        assertThat(item.explanation()).as(where).endsWith(" = " + ChapterGenerator.n(right) + ".")
            .doesNotContainPattern("null|  |\\.\\.");
        Matcher step = Pattern.compile("(\\d+) ([×÷+−]) (\\d+) = (\\d+)").matcher(item.explanation());
        int steps = 0;
        for (; step.find(); steps++) {
            assertThat(one(step.group(1), step.group(2), step.group(3))).as(step.group() + " in " + where)
                .isEqualTo(Double.parseDouble(step.group(4)));
        }
        assertThat(steps).as("one step for each sign: " + where).isEqualTo(signs(item.stem()).length());
        return item;
    }

    private static void scope(GeneratedItem item, String where) {
        assertThat(item.stem()).as(where).matches("\\d+( [×÷+−] \\d+)+ = \\?");
        String signs = signs(item.stem());
        assertThat(signs).as(where).hasSize(Map.of("two-signs", 2, "three-signs", 3, "four-signs", 4).get(item.atom()))
            .containsPattern("[×÷]").containsPattern("[+−]");
        assertThat(signs).as("never adds after subtracting: " + where).doesNotContainPattern("−.*\\+");
        assertThat(signs).as("no × or ÷ side by side: " + where).doesNotContainPattern("[×÷]{2}");
        assertThat(Pattern.compile("\\d+").matcher(item.stem()).results().map(m -> Integer.parseInt(m.group())))
            .as(where).allMatch(x -> x >= 2 && x <= 999);
    }

    private static String signs(String stem) {
        return stem.replaceAll("[^×÷+−]", "");
    }

    private static double one(String a, String op, String b) {
        double x = Double.parseDouble(a);
        double y = Double.parseDouble(b);
        return switch (op) {
            case "×" -> x * y;
            case "÷" -> x / y;
            case "+" -> x + y;
            default -> x - y;
        };
    }

    /** Replaces one × or ÷ at a time by its value, then the first + or −; every step must be a whole number from 0. */
    private static double solve(String stem) {
        String text = stem.replace(" = ?", "");
        for (Pattern p : List.of(FIRST, THEN)) {
            Matcher m = p.matcher(text);
            while (m.find()) {
                double v = one(m.group(1), m.group(2), m.group(3));
                assertThat(v == Math.rint(v) && v >= 0 && v <= 999).as(m.group() + " in " + stem).isTrue();
                text = text.substring(0, m.start()) + (int) v + text.substring(m.end());
                m = p.matcher(text);
            }
        }
        return Double.parseDouble(text);
    }

    private static double leftToRight(String stem) {
        String[] parts = stem.replace(" = ?", "").split(" ");
        double total = Double.parseDouble(parts[0]);
        for (int i = 1; i < parts.length; i += 2) {
            total = one(Double.toString(total), parts[i], parts[i + 1]);
        }
        return total;
    }

    /** Whether every step from left to right is a whole number from 0, as a child would accept. */
    private static boolean wholeSteps(String stem) {
        String[] parts = stem.replace(" = ?", "").split(" ");
        double total = Double.parseDouble(parts[0]);
        for (int i = 1; i < parts.length; i += 2) {
            total = one(Double.toString(total), parts[i], parts[i + 1]);
            if (total < 0 || total != Math.rint(total)) {
                return false;
            }
        }
        return total <= 9_999;
    }
}
