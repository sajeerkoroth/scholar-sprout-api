package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.NumberAnswer;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * Items limited to the scope of chosen chapters (docs#102), for every skill that several chapters of one grade map.
 * The expected atoms are this test's own reading of the chapter cards, written apart from the generators.
 */
class ChapterScopeTest {

    static final String CONVERT = "M.MEAS.CONVERT";
    static final String MULDIV = "M.MULDIV.WORD";
    static final String WORD2 = "M.ADDSUB.WORD2";
    static final String WORD1 = "M.ADDSUB.WORD1";

    static final Pattern LENGTH = Pattern.compile("\\b(mm|cm|m|km|tape|cloth|rope|ribbon|cable|road)\\b|met(re|er)|length|long");
    static final Pattern WEIGHT = Pattern.compile("\\b(mg|g|kg|ml|l)\\b|gram|litre|quintal|tonne|rice|sugar|flour|dal\\b");

    static Arguments scope(String skill, String chapter, String... atoms) {
        return Arguments.of(skill, chapter, Set.of(atoms));
    }

    /** Skill, one chapter, and the atoms its card covers. */
    static Stream<Arguments> cards() {
        return Stream.of(
            scope(CONVERT, "NCERT.MM5.C05", "mm-cm", "cm-m", "m-km", "mixed-to-single", "single-to-mixed",
                "place-of-zero-error", "compare-mixed", "add-mixed", "subtract-mixed"),
            scope(CONVERT, "NCERT.MM5.C08", "kg-g", "g-mg", "l-ml", "quintal-tonne", "mixed-to-single",
                "single-to-mixed", "place-of-zero-error", "compare-mixed", "add-mixed", "subtract-mixed"),
            scope(MULDIV, "NCERT.MM5.C01", "vehicles-needed"),
            scope(MULDIV, "NCERT.MM5.C05", "multiply-length", "divide-length", "unit-rate"),
            scope(MULDIV, "NCERT.MM5.C06", "multi-step"),
            scope(MULDIV, "NCERT.MM5.C08", "unit-rate", "price-per-kg", "share-equally", "multi-step"),
            scope(MULDIV, "NCERT.MM5.C09", "vehicles-needed", "multi-step"),
            scope(WORD2, "NCERT.MM5.C04", "two-step", "three-step", "four-step"),
            scope(WORD2, "NCERT.MM5.C05", "two-step", "three-step", "four-step"),
            scope(WORD2, "NCERT.MM5.C08", "two-step", "three-step", "four-step"),
            scope("M.NUM.FACTORS", "NCERT.MM5.C06", "mystery-number"),
            scope("M.NUM.FACTORS", "NCERT.MM5.C13", "list-factors", "is-multiple", "common-multiples",
                "common-factors", "repeat-every-n-days"),
            scope("M.NUM.ESTIMATE", "NCERT.MM5.C04", "closest-sum", "budget-check"),
            scope("M.NUM.ESTIMATE", "NCERT.MM5.C06", "closest-product"),
            scope("M.MUL.CONCEPT", "NCERT.JM2.C07", "recipe-scale", "balance-swap"),
            scope("M.MUL.CONCEPT", "NCERT.JM2.C08", "groups-of", "repeated-addition", "times-sign",
                "equal-groups-story", "swap-order", "build-table"),
            scope("M.GEO.LINES", "NCERT.JM2.C04", "straight-vs-curved"),
            scope("M.GEO.LINES", "NCERT.JM2.C05", "straight-vs-curved", "vertical", "horizontal", "slanting"),
            scope("M.GEO.SHAPES3D", "NCERT.JM2.C02", "match-object", "name-solid", "odd-one-out", "count-faces",
                "count-edges", "count-corners"),
            scope("M.GEO.SHAPES3D", "NCERT.JM2.C04", "face-shape"),
            scope("M.TIME.CALENDAR", "NCERT.JM2.C01", "day-order", "date-to-day"),
            scope("M.TIME.CALENDAR", "NCERT.JM2.C09", "month-order", "day-order", "days-in-month", "weeks-to-days",
                "date-to-day", "count-weekdays", "two-months"),
            scope("M.ADD.MENTAL", "NCERT.JM2.C03", "ten-more", "ten-less"),
            scope("M.ADD.MENTAL", "NCERT.JM2.C06", "jump-add", "jump-sub"),
            scope(WORD1, "NCERT.JM2.C06", "story-add", "story-sub", "story-compare"),
            scope(WORD1, "NCERT.JM2.C10", "story-add", "story-sub", "story-compare"),
            scope("M.NUM.PV100", "NCERT.JM2.C01", "tens-ones-to-number", "number-to-tens-ones", "split-tens-ones",
                "tens-make-100", "group-tens"),
            scope("M.NUM.PV100", "NCERT.JM2.C03", "tens-ones-to-number", "number-to-tens-ones"),
            scope("M.NUM.COMPARE100", "NCERT.JM2.C01", "compare-tens", "compare-ones", "largest-from-digits",
                "order-descending"),
            scope("M.NUM.COMPARE100", "NCERT.JM2.C03", "before-after-between"),
            scope("M.ALG.GROW", "NCERT.JM2.C03", "chart-pattern", "decreasing-pattern", "block-pattern"),
            scope("M.ALG.GROW", "NCERT.JM2.C04", "add-same"));
    }

    static ChapterGenerator generator(String skill) {
        return GeneratorRegistry.CHAPTER_GENERATORS.stream().filter(g -> g.skills().contains(skill)).findFirst()
            .orElseThrow();
    }

    static int grade(String chapter) {
        return Character.digit(chapter.charAt("NCERT.MM".length()), 10);
    }

    static String code(int grade, int number) {
        return (grade == 5 ? "NCERT.MM5.C" : "NCERT.JM2.C") + (number < 10 ? "0" : "") + number;
    }

    /** Items as a quest with these chapters serves them: every difficulty, {@code seeds} each. */
    static List<GeneratedItem> items(String skill, int seeds, String... chapters) {
        ChapterGenerator g = generator(skill);
        Map<String, String> params = g.paramsFor(skill, grade(chapters[0]), List.of(chapters));
        List<GeneratedItem> items = new ArrayList<>();
        for (int d = 1; d <= 5; d++) {
            for (long seed = 0; seed < seeds; seed++) {
                items.add(g.generate(new GenRequest(seed * 7919 + d, skill, d, params)));
            }
        }
        return items;
    }

    /** Everything a child can read of an item. */
    static String words(GeneratedItem i) {
        String options = i.body() instanceof Mcq m ? m.options().stream().map(Option::text)
            .collect(Collectors.joining(" ; ")) : "";
        return String.join(" ; ", i.stem(), options, i.hint(), i.explanation());
    }

    static Set<String> atoms(List<GeneratedItem> items) {
        return items.stream().map(GeneratedItem::atom).collect(Collectors.toSet());
    }

    static int answer(GeneratedItem i) {
        return switch (i.body()) {
            case NumberAnswer n -> n.answer();
            case Mcq m -> Integer.parseInt(m.options().stream().filter(Option::correct).findFirst().orElseThrow()
                .text().replace(",", ""));
            default -> throw new IllegalArgumentException();
        };
    }

    static List<Integer> numbers(String text) {
        Matcher m = Pattern.compile("\\d+(,\\d+)*").matcher(text);
        List<Integer> out = new ArrayList<>();
        while (m.find()) {
            out.add(Integer.parseInt(m.group().replace(",", "")));
        }
        return out;
    }

    // ---- every shared skill ---------------------------------------------------------------------------------

    @ParameterizedTest(name = "{0} in {1}")
    @MethodSource("cards")
    void oneChapterServesExactlyItsAtoms(String skill, String chapter, Set<String> expected) {
        List<GeneratedItem> items = items(skill, 400, chapter);
        assertThat(atoms(items)).isEqualTo(expected);
        assertThat(items).allSatisfy(i -> assertThat(i.generator().params()).containsEntry("chapters", chapter));
        ChapterGenerator g = generator(skill);
        for (String atom : g.atoms(skill)) {
            assertThat(g.inScope(skill, atom, List.of(chapter))).as(atom).isEqualTo(expected.contains(atom));
            GenRequest one = new GenRequest(1, skill, 3, Map.of("atom", atom, "chapters", chapter));
            if (!expected.contains(atom)) {
                assertThatThrownBy(() -> g.generate(one)).isInstanceOf(IllegalArgumentException.class);
            }
        }
    }

    /** Every choice of chapters serves their atoms together, each at every difficulty, and rebuilds what it served. */
    @Test
    void anyChoiceOfChaptersServesTheUnionOfTheirScopesAndRebuilds() {
        Map<String, Map<String, Set<String>>> bySkill = new TreeMap<>();
        cards().map(Arguments::get).forEach(a -> bySkill.computeIfAbsent((String) a[0], k -> new TreeMap<>())
            .put((String) a[1], cast(a[2])));
        bySkill.forEach((skill, chapters) -> {
            List<String> codes = List.copyOf(chapters.keySet());
            ChapterGenerator g = generator(skill);
            for (int mask = 1; mask < 1 << codes.size(); mask++) {
                Set<String> union = new TreeSet<>();
                List<String> chosen = new ArrayList<>();
                for (int i = 0; i < codes.size(); i++) {
                    if ((mask >> i & 1) == 1) {
                        chosen.add(codes.get(i));
                        union.addAll(chapters.get(codes.get(i)));
                    }
                }
                Map<String, String> params = g.paramsFor(skill, grade(codes.get(0)), chosen);
                assertThat(params).isEqualTo(Map.of("chapters", String.join(",", chosen)));
                assertThat(atoms(items(skill, 300, chosen.toArray(String[]::new)))).as("%s %s", skill, chosen)
                    .isEqualTo(union);
                for (String atom : union) {
                    Map<String, String> one = new HashMap<>(params);
                    one.put("atom", atom);
                    for (int d = 1; d <= 5; d++) {
                        for (long seed = 0; seed < 40; seed++) {
                            GeneratedItem item = g.generate(new GenRequest(seed * 104729 + d, skill, d, one));
                            assertThat(item.atom()).isEqualTo(atom);
                            GeneratedItem.GeneratorRef ref = item.generator();
                            assertThat(g.generate(new GenRequest(ref.seed(), skill, d, ref.params()))).isEqualTo(item);
                            if (item.body() instanceof Mcq m) {
                                assertThat(m.options()).extracting(Option::text).doesNotHaveDuplicates();
                                assertThat(m.options()).filteredOn(Option::correct).hasSize(1);
                            }
                        }
                    }
                }
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static Set<String> cast(Object atoms) {
        return (Set<String>) atoms;
    }

    /**
     * {@code chapter-skills.txt} has the codes of the real chapter pack. A new chapter on a shared skill needs a
     * decision in its generator's {@code chapterAtoms}, and a skill newly shared needs one for each chapter.
     */
    @Test
    void everyChapterOfASharedSkillInTheRealPackHasADecision() throws IOException {
        Map<String, Set<String>> mapped = new TreeMap<>(); // "grade skill" -> chapters
        try (var in = getClass().getResourceAsStream("/chapters/chapter-skills.txt")) {
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (!line.startsWith("#")) {
                    String[] pair = line.split(" ");
                    mapped.computeIfAbsent(grade(pair[0]) + " " + pair[1], k -> new TreeSet<>()).add(pair[0]);
                }
            }
        }
        Map<String, Set<String>> shared = new TreeMap<>();
        Map<String, Set<String>> decided = new TreeMap<>();
        for (ChapterGenerator g : GeneratorRegistry.CHAPTER_GENERATORS) {
            for (String skill : g.skills()) {
                mapped.forEach((key, chapters) -> {
                    if (key.substring(2).equals(skill) && chapters.size() > 1) {
                        shared.put(skill, chapters);
                    }
                });
                if (!g.chapterAtoms(skill).isEmpty()) {
                    decided.put(skill, new TreeSet<>(g.chapterAtoms(skill).keySet()));
                    g.chapterAtoms(skill).values().forEach(a -> assertThat(a).isNotEmpty()
                        .isSubsetOf(g.atoms(skill)));
                }
            }
        }
        assertThat(shared).hasSize(14);
        assertThat(decided).isEqualTo(shared);
    }

    // ---- units, stories and numbers inside an atom ------------------------------------------------------------

    @Test
    void weightAndCapacityAloneNeverUsesLength() {
        for (String skill : List.of(CONVERT, MULDIV, WORD2)) {
            assertThat(items(skill, 2000, "NCERT.MM5.C08")).allSatisfy(i ->
                assertThat(words(i)).doesNotContainPattern(LENGTH).containsPattern(WEIGHT));
        }
        for (String skill : List.of("M.MEAS.WEIGHT", "M.MEAS.CAPACITY")) { // C08's other two, which no chapter shares
            assertThat(items(skill, 500, "NCERT.MM5.C08")).allSatisfy(i ->
                assertThat(words(i)).doesNotContainPattern("\\b(mm|cm|m|km)\\b|metre"));
        }
        ChapterGenerator g = generator(CONVERT); // adding in small units of length opens first, so ask for it
        for (String atom : List.of("add-mixed", "subtract-mixed", "compare-mixed")) {
            for (int d = 1; d <= 5; d++) {
                for (long seed = 0; seed < 300; seed++) {
                    assertThat(words(g.generate(new GenRequest(seed, CONVERT, d,
                        Map.of("atom", atom, "chapters", "NCERT.MM5.C08"))))).doesNotContainPattern(LENGTH);
                }
            }
        }
    }

    @Test
    void farAndNearAloneNeverUsesWeightOrCapacity() {
        for (String skill : List.of(CONVERT, MULDIV, WORD2)) {
            assertThat(items(skill, 1000, "NCERT.MM5.C05")).allSatisfy(i ->
                assertThat(words(i)).doesNotContainPattern(WEIGHT).containsPattern(LENGTH));
        }
    }

    @Test
    void bothMeasurementChaptersUseBothKindsOfUnit() {
        for (String skill : List.of(CONVERT, MULDIV, WORD2)) {
            List<GeneratedItem> items = items(skill, 400, "NCERT.MM5.C05", "NCERT.MM5.C08");
            assertThat(items).anyMatch(i -> LENGTH.matcher(words(i)).find());
            assertThat(items).anyMatch(i -> WEIGHT.matcher(words(i)).find());
        }
        assertThat(items(WORD2, 400, "NCERT.MM5.C05", "NCERT.MM5.C08")).noneMatch(i -> i.stem().contains("₹"));
    }

    @Test
    void vehiclesAreFilledExactlyInChapterOneAndLeaveSomeOverInChapterNine() {
        Set<Integer> sizes = Set.of(2, 3, 4, 6, 10, 20, 25, 180);
        for (GeneratedItem i : items(MULDIV, 500, "NCERT.MM5.C01")) {
            List<Integer> n = numbers(i.stem());
            assertThat(n).hasSize(2);
            assertThat(sizes).contains(n.get(1));
            assertThat(answer(i)).isBetween(2, 9);
            assertThat(n.get(0)).isEqualTo(n.get(1) * answer(i));
            assertThat(words(i)).doesNotContain("÷");
        }
        for (GeneratedItem i : items(MULDIV, 500, "NCERT.MM5.C09")) {
            List<Integer> n = numbers(i.stem());
            if (i.atom().equals("vehicles-needed")) {
                assertThat(n.get(0) % n.get(1)).isPositive();
                assertThat(n.get(1)).isLessThan(100);
                assertThat(answer(i)).isEqualTo(n.get(0) / n.get(1) + 1);
            } else {
                assertThat(i.stem()).contains("coconuts");
            }
        }
        Set<Boolean> exact = new HashSet<>();
        // All five chapters: still no 180 seats with people left over, which is in neither chapter.
        for (GeneratedItem i : items(MULDIV, 1000, "NCERT.MM5.C01", "NCERT.MM5.C05", "NCERT.MM5.C06",
                "NCERT.MM5.C08", "NCERT.MM5.C09")) {
            if (i.atom().equals("vehicles-needed")) {
                List<Integer> n = numbers(i.stem());
                exact.add(n.get(0) % n.get(1) == 0);
                assertThat(n.get(1) == 180 && n.get(0) % 180 != 0).isFalse();
            }
        }
        assertThat(exact).containsExactlyInAnyOrder(true, false);
    }

    @Test
    void theDairyFarmNeverDividesAndWeightMultipliesByTwentyFiveAtMost() {
        assertThat(items(MULDIV, 500, "NCERT.MM5.C06")).allSatisfy(i ->
            assertThat(words(i)).doesNotContain("÷").doesNotContain("equally"));
        assertThat(items(MULDIV, 1000, "NCERT.MM5.C08")).filteredOn(i -> i.atom().equals("multi-step")).isNotEmpty()
            .allSatisfy(i -> {
                assertThat(i.stem()).contains("milk");
                assertThat(numbers(i.stem()).get(0)).isLessThanOrEqualTo(25);
            });
    }

    @Test
    void theFairHasMoneyStoriesOnly() {
        assertThat(items(WORD1, 500, "NCERT.JM2.C10")).allSatisfy(i -> assertThat(i.stem()).contains("₹"));
        assertThat(items(WORD1, 500, "NCERT.JM2.C06")).anyMatch(i -> i.stem().contains("diyas"))
            .anyMatch(i -> i.stem().contains("₹"));
    }

    // ---- when there is nothing to limit -----------------------------------------------------------------------

    @Test
    void unknownChaptersAndSkillsWithoutLimitsKeepTodaysParams() {
        ChapterGenerator convert = generator(CONVERT);
        assertThat(convert.paramsFor(CONVERT, 5, List.of("NCERT.TB5.C99"))).isEmpty();
        assertThat(convert.paramsFor(CONVERT, 5, List.of("NCERT.MM5.C08", "NCERT.TB5.C99"))).isEmpty();
        assertThat(convert.paramsFor(CONVERT, 5, List.of())).isEmpty();
        assertThat(convert.inScope(CONVERT, "mm-cm", List.of("NCERT.TB5.C99"))).isTrue();
        assertThat(generator("M.MEAS.LEN").paramsFor("M.MEAS.LEN", 5, List.of("NCERT.MM5.C05")))
            .isEqualTo(generator("M.MEAS.LEN").paramsFor("M.MEAS.LEN", 5));
        assertThat(generator("M.GEO.SHAPES3D").paramsFor("M.GEO.SHAPES3D", 5, List.of("NCERT.MM5.C07")))
            .isEqualTo(Map.of("grade", "5"));
        assertThatThrownBy(() -> convert.generate(new GenRequest(1, CONVERT, 1, Map.of("chapters", "NCERT.TB5.C99"))))
            .isInstanceOf(IllegalArgumentException.class);
    }

    /** A child who moved up during a season keeps its chapters, so their items keep the earlier grade's limits. */
    @Test
    void aChapterKeptFromAnEarlierGradeKeepsThatGradesLimits() {
        for (String skill : List.of("M.GEO.SHAPES3D", "M.ALG.GROW")) {
            ChapterGenerator g = generator(skill);
            assertThat(g.paramsFor(skill, 5, List.of(code(2, 4)))).isEqualTo(Map.of("chapters", code(2, 4)));
            assertThat(g.paramsFor(skill, 5, g.chapterAtoms(skill).keySet())).containsOnlyKeys("chapters");
        }
    }
}
