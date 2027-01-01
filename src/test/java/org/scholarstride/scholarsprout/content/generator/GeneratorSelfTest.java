package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Dictation;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.NumberAnswer;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * Generator self-test from the design doc: for every generator, skill and difficulty, generate 1,000 items and
 * check them with an independent solver. Runs in {@code ./mvnw verify}, so a broken generator fails CI.
 */
class GeneratorSelfTest {

    /** Same words as the content repo's wordlists/patterns/ai_ay.json (a sample is enough for the self-test). */
    static final List<String> WORDS = List.of("rain", "train", "wait", "paint", "tail", "snail", "chain", "paid",
        "aim", "play", "day", "say", "way", "stay", "tray", "clay", "hay", "spray", "away", "today");

    /** Same words as the content repo's wordlists/patterns/vowel_teams.json (all of them: each must work). */
    static final List<String> TEAM_WORDS = List.of("snail", "train", "chain", "trail", "day", "clay", "way", "hay",
        "pay", "seed", "deep", "green", "sleep", "sheep", "teeth", "street", "eat", "leaf", "meal", "heat", "dream",
        "clean", "peach", "foam", "goal", "toast", "float", "coach", "cloak", "snow", "grow", "crow", "blow", "window",
        "moon", "food", "room", "cool", "roof", "spoon", "tooth");

    /** Real words a misspelling must never be (a wrong option that is a real word is not wrong). */
    static final Set<String> REAL_WORDS = Set.of("ran", "bot", "cot", "got", "rode", "rod", "set", "feat", "fete",
        "meat", "see", "sea", "been", "beech", "teem", "reed", "ply", "try", "sty", "spry", "sloe", "shoe", "bout",
        "pane", "tale", "male", "sale", "mane", "plane", "cote", "lode", "bole", "sop", "tod", "pule", "bat");

    static final int N = 1000;
    static final Pattern MUL_STEM = Pattern.compile("^(\\d+) × (\\d+) = \\?$");

    static Stream<Arguments> cases() {
        List<ItemGenerator> gens = List.of(new MulFacts69Generator(), TimesTablesGenerator.FACTS_3_4,
            TimesTablesGenerator.FACTS_2_5_10, new AiAyWordGenerator(WORDS), new VowelTeamWordGenerator(TEAM_WORDS));
        return gens.stream().flatMap(g -> g.skills().stream().flatMap(s ->
            IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(g, s, d))));
    }

    @ParameterizedTest(name = "{0} {1} difficulty {2}")
    @MethodSource("cases")
    void thousandItemsAreValid(ItemGenerator gen, String skill, int difficulty) {
        for (long seed = 0; seed < N; seed++) {
            GenRequest req = new GenRequest(seed * 7919 + difficulty, skill, difficulty);
            GeneratedItem item = gen.generate(req);
            String where = gen.id() + " seed " + req.seed() + ": " + item;

            assertThat(item.skill()).as(where).isEqualTo(skill);
            assertThat(item.difficulty()).as(where).isEqualTo(difficulty);
            assertThat(item.stem()).as(where).isNotBlank();
            assertThat(item.hint()).as(where).isNotBlank();
            assertThat(item.explanation()).as(where).isNotBlank();
            assertThat(item.generator().id()).isEqualTo(gen.id());
            assertThat(item.generator().version()).isEqualTo(gen.version());
            assertThat(item.generator().seed()).isEqualTo(req.seed());
            assertThat(gen.generate(req)).as("deterministic: " + where).isEqualTo(item);
            assertThat(item.atom()).as("atom: " + where).isEqualTo(expectedAtom(gen, item));

            String answer = solve(gen, item);
            assertThat(revealed(item.hint(), answer)).as("hint gives away answer: " + where).isFalse();

            switch (item.body()) {
                case Mcq mcq -> checkMcq(mcq, answer, gen, difficulty, where);
                case NumberAnswer num -> {
                    assertThat(Integer.toString(num.answer())).as(where).isEqualTo(answer);
                    assertThat(num.errorTags()).as(where).doesNotContainKey(answer);
                    assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
                }
                case GeneratedItem.FillBlank f -> throw new AssertionError("GrammarGeneratorTest covers these: " + where);
                case Dictation dict -> {
                    assertThat(dict.word()).as(where).isEqualTo(answer);
                    assertThat(dict.errorTags()).as(where).doesNotContainKey(answer).isNotEmpty();
                    assertThat(ErrorTags.ALL).as(where).containsAll(dict.errorTags().values());
                    if (gen instanceof AiAyWordGenerator) {
                        dict.errorTags().keySet().forEach(w -> assertThat(AiAyWordGenerator.follows(w)).as(where + " " + w).isFalse());
                    }
                }
            }
            checkDifficulty(gen, item, where);
        }
    }

    private static boolean isMul(ItemGenerator gen) {
        return gen instanceof MulFacts69Generator || gen instanceof TimesTablesGenerator;
    }

    /** The atom worked out independently: the fact as shown in the stem, or the word read aloud. */
    private static String expectedAtom(ItemGenerator gen, GeneratedItem item) {
        if (isMul(gen)) {
            Matcher m = MUL_STEM.matcher(item.stem());
            assertThat(m.matches()).as(item.stem()).isTrue();
            return m.group(1) + "x" + m.group(2);
        }
        return item.stemAudio().substring("tts:".length());
    }

    /** Independent solver: works the answer out from the stem or the word list, not from the generator's body. */
    private static String solve(ItemGenerator gen, GeneratedItem item) {
        if (isMul(gen)) {
            Matcher m = MUL_STEM.matcher(item.stem());
            assertThat(m.matches()).as(item.stem()).isTrue();
            return Integer.toString(Integer.parseInt(m.group(1)) * Integer.parseInt(m.group(2)));
        }
        String word = item.stemAudio().substring("tts:".length());
        if (gen instanceof VowelTeamWordGenerator) {
            assertThat(TEAM_WORDS).contains(word);
            assertThat(VowelTeamWordGenerator.follows(word)).isTrue();
        } else {
            assertThat(WORDS).contains(word);
            assertThat(AiAyWordGenerator.follows(word)).isTrue();
        }
        return word;
    }

    private static void checkMcq(Mcq mcq, String answer, ItemGenerator gen, int difficulty, String where) {
        List<Option> options = mcq.options();
        int expected = (isMul(gen) ? difficulty == 1 : difficulty < 3) ? 3 : 4;
        assertThat(options).as(where).hasSize(expected);
        assertThat(options.stream().filter(Option::correct).map(Option::text)).as(where).containsExactly(answer);
        Set<String> texts = new HashSet<>();
        for (Option o : options) {
            assertThat(texts.add(o.text())).as("distinct options: " + where).isTrue();
            if (!o.correct()) {
                assertThat(o.text()).as(where).isNotEqualTo(answer);
                assertThat(o.errorTag()).as("distractor tagged: " + where).isIn(ErrorTags.ALL);
                if (gen instanceof AiAyWordGenerator) {
                    assertThat(AiAyWordGenerator.follows(o.text())).as(where).isFalse();
                }
                if (gen instanceof VowelTeamWordGenerator) {
                    assertThat(REAL_WORDS).as("misspelling is a real word: " + where).doesNotContain(o.text());
                }
            }
        }
    }

    private static void checkDifficulty(ItemGenerator gen, GeneratedItem item, String where) {
        int d = item.difficulty();
        if (isMul(gen)) {
            Matcher m = MUL_STEM.matcher(item.stem());
            m.matches();
            int x = Integer.parseInt(m.group(1));
            int y = Integer.parseInt(m.group(2));
            int bMin = d == 4 || d == 5 ? 6 : 1;
            int bMax = d == 1 ? 5 : 10;
            boolean inOrder = isTable(gen, x) && y >= bMin && y <= bMax;
            boolean swapped = d == 5 && isTable(gen, y) && x >= bMin && x <= bMax;
            assertThat(inOrder || swapped).as("factor ranges: " + where).isTrue();
            assertThat(item.type()).as(where).isEqualTo(d <= 2 ? "MCQ" : "NUMBER");
        } else {
            assertThat(item.type()).as(where).isEqualTo(d >= 4 ? "DICTATION" : "MCQ");
            if (d == 1) {
                assertThat(item.stemAudio().length() - 4).as(where).isLessThanOrEqualTo(4);
            }
        }
    }

    private static boolean isTable(ItemGenerator gen, int n) {
        return gen instanceof TimesTablesGenerator t ? t.isTable(n) : n >= 6 && n <= 9;
    }

    private static boolean revealed(String hint, String answer) {
        return Pattern.compile("(^|[^\\p{L}\\p{N}])" + Pattern.quote(answer.toLowerCase()) + "($|[^\\p{L}\\p{N}])")
            .matcher(hint.toLowerCase()).find();
    }

    @Test
    void differentSeedsGiveVariety() {
        MulFacts69Generator gen = new MulFacts69Generator();
        Set<String> stems = new HashSet<>();
        for (long s = 0; s < 200; s++) {
            stems.add(gen.generate(new GenRequest(s, MulFacts69Generator.SKILL, 3)).stem());
        }
        assertThat(stems).hasSizeGreaterThan(30);
    }

    @Test
    void atomParamPicksTheFact() {
        GeneratedItem item = new MulFacts69Generator()
            .generate(new GenRequest(1, MulFacts69Generator.SKILL, 3, Map.of("atom", "7x8")));
        assertThat(item.stem()).isEqualTo("7 × 8 = ?");
        assertThat(((NumberAnswer) item.body()).answer()).isEqualTo(56);
        assertThat(((NumberAnswer) item.body()).errorTags())
            .containsEntry("49", ErrorTags.NEIGHBOUR_FACT)
            .containsEntry("63", ErrorTags.NEIGHBOUR_FACT)
            .containsEntry("15", ErrorTags.ADD_NOT_MULTIPLY)
            .containsEntry("65", ErrorTags.SWAPPED_DIGITS);
    }

    @Test
    void wordParamAndMisspellings() {
        GeneratedItem item = new AiAyWordGenerator(WORDS)
            .generate(new GenRequest(1, AiAyWordGenerator.SKILL, 4, Map.of("word", "rain")));
        assertThat(((Dictation) item.body()).errorTags())
            .containsEntry("rayn", ErrorTags.AI_AY_SWAP)
            .containsEntry("rane", ErrorTags.LONG_A_A_E)
            .containsEntry("ran", ErrorTags.VOWEL_DROPPED);
    }

    @Test
    void timesTableAtomsKeepTheirOrder() {
        GeneratedItem shown = TimesTablesGenerator.FACTS_3_4
            .generate(new GenRequest(1, "M.MUL.FACTS.3-4", 3, Map.of("atom", "8x3")));
        assertThat(shown.stem()).isEqualTo("8 × 3 = ?");
        assertThat(shown.atom()).isEqualTo("8x3");
        assertThat(((NumberAnswer) shown.body()).answer()).isEqualTo(24);
        assertThat(TimesTablesGenerator.FACTS_3_4
            .generate(new GenRequest(1, "M.MUL.FACTS.3-4", 3, Map.of("atom", "3x8"))).atom()).isEqualTo("3x8");
        assertThat(new MulFacts69Generator()
            .generate(new GenRequest(1, MulFacts69Generator.SKILL, 3, Map.of("atom", "8x7"))).atom()).isEqualTo("8x7");
        assertThatThrownBy(() -> TimesTablesGenerator.FACTS_3_4
            .generate(new GenRequest(1, "M.MUL.FACTS.3-4", 3, Map.of("atom", "7x8"))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(TimesTablesGenerator.FACTS_2_5_10
            .generate(new GenRequest(1, "M.MUL.FACTS.2-5-10", 3, Map.of("atom", "10x10"))).atom()).isEqualTo("10x10");
    }

    @Test
    void smallSquaresStillGetThreeWrongOptions() {
        for (String atom : List.of("2x2", "3x3", "4x4", "5x5", "10x10")) {
            TimesTablesGenerator gen = atom.startsWith("3") || atom.startsWith("4")
                ? TimesTablesGenerator.FACTS_3_4 : TimesTablesGenerator.FACTS_2_5_10;
            GeneratedItem item = gen.generate(new GenRequest(1, gen.skills().iterator().next(), 2, Map.of("atom", atom)));
            assertThat(((Mcq) item.body()).options()).as(atom).hasSize(4);
        }
    }

    /**
     * Same vectors as RULE_VECTORS in the content repo's test/pack.test.mjs, which checks word lists before release.
     * Change both together, or a list the content check accepts can be one this generator rejects.
     */
    @Test
    void vowelTeamRuleMatchesContentRepo() {
        for (String w : List.of("rain", "day", "seed", "leaf", "boat", "snow", "moon", "window", "tree")) {
            assertThat(VowelTeamWordGenerator.follows(w)).as(w).isTrue();
        }
        for (String w : List.of("plai", "rayn", "cat", "boatee", "teeoo", "Moon", "ai")) {
            assertThat(VowelTeamWordGenerator.follows(w)).as(w).isFalse();
        }
        assertThat(VowelTeamWordGenerator.misspellings("seed")).containsOnlyKeys("sead", "sede", "sed");
        assertThat(VowelTeamWordGenerator.misspellings("snow")).containsOnlyKeys("snoa", "snoe", "sno");
        assertThat(VowelTeamWordGenerator.misspellings("rain")).containsOnlyKeys("rayn", "rane", "ran");
        assertThat(VowelTeamWordGenerator.misspellings("tree")).hasSizeLessThan(3);
    }

    @Test
    void vowelTeamMisspellings() {
        GeneratedItem item = new VowelTeamWordGenerator(TEAM_WORDS)
            .generate(new GenRequest(1, VowelTeamWordGenerator.SKILL, 4, Map.of("word", "seed")));
        assertThat(item.atom()).isEqualTo("seed");
        assertThat(((Dictation) item.body()).errorTags())
            .containsEntry("sead", ErrorTags.VOWEL_TEAM_SWAP)
            .containsEntry("sede", ErrorTags.MAGIC_E_FOR_TEAM)
            .containsEntry("sed", ErrorTags.VOWEL_DROPPED);
        assertThat(VowelTeamWordGenerator.misspellings("snow"))
            .containsEntry("snoa", ErrorTags.VOWEL_TEAM_SWAP)
            .containsEntry("snoe", ErrorTags.MAGIC_E_FOR_TEAM)
            .containsEntry("sno", ErrorTags.VOWEL_DROPPED);
        assertThat(VowelTeamWordGenerator.misspellings("moon"))
            .containsKeys("moun", "mune", "mon");
        assertThatThrownBy(() -> new VowelTeamWordGenerator(List.of("seed", "boatee")))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new VowelTeamWordGenerator(List.of("seed", "tree")))
            .as("tree has only two misspellings").isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsWrongSkillBadAtomAndNonPatternWords() {
        assertThatThrownBy(() -> new MulFacts69Generator().generate(new GenRequest(1, "M.MUL.FACTS.3-4", 1)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MulFacts69Generator()
            .generate(new GenRequest(1, MulFacts69Generator.SKILL, 1, Map.of("atom", "5x5"))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AiAyWordGenerator(List.of("day", "boy"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GenRequest(1, "x", 6)).isInstanceOf(IllegalArgumentException.class);
    }
}
