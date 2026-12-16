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

    static final int N = 1000;
    static final Pattern MUL_STEM = Pattern.compile("^(\\d+) × (\\d+) = \\?$");

    static Stream<Arguments> cases() {
        List<ItemGenerator> gens = List.of(new MulFacts69Generator(), new AiAyWordGenerator(WORDS));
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

            String answer = solve(gen, item);
            assertThat(revealed(item.hint(), answer)).as("hint gives away answer: " + where).isFalse();

            switch (item.body()) {
                case Mcq mcq -> checkMcq(mcq, answer, gen, difficulty, where);
                case NumberAnswer num -> {
                    assertThat(Integer.toString(num.answer())).as(where).isEqualTo(answer);
                    assertThat(num.errorTags()).as(where).doesNotContainKey(answer);
                    assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
                }
                case Dictation dict -> {
                    assertThat(dict.word()).as(where).isEqualTo(answer);
                    assertThat(dict.errorTags()).as(where).doesNotContainKey(answer).isNotEmpty();
                    assertThat(ErrorTags.ALL).as(where).containsAll(dict.errorTags().values());
                    dict.errorTags().keySet().forEach(w -> assertThat(AiAyWordGenerator.follows(w)).as(where + " " + w).isFalse());
                }
            }
            checkDifficulty(gen, item, where);
        }
    }

    /** Independent solver: works the answer out from the stem or the word list, not from the generator's body. */
    private static String solve(ItemGenerator gen, GeneratedItem item) {
        if (gen instanceof MulFacts69Generator) {
            Matcher m = MUL_STEM.matcher(item.stem());
            assertThat(m.matches()).as(item.stem()).isTrue();
            return Integer.toString(Integer.parseInt(m.group(1)) * Integer.parseInt(m.group(2)));
        }
        String word = item.stemAudio().substring("tts:".length());
        assertThat(WORDS).contains(word);
        assertThat(AiAyWordGenerator.follows(word)).isTrue();
        return word;
    }

    private static void checkMcq(Mcq mcq, String answer, ItemGenerator gen, int difficulty, String where) {
        List<Option> options = mcq.options();
        int expected = (gen instanceof MulFacts69Generator ? difficulty == 1 : difficulty < 3) ? 3 : 4;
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
            }
        }
    }

    private static void checkDifficulty(ItemGenerator gen, GeneratedItem item, String where) {
        int d = item.difficulty();
        if (gen instanceof MulFacts69Generator) {
            Matcher m = MUL_STEM.matcher(item.stem());
            m.matches();
            int x = Integer.parseInt(m.group(1));
            int y = Integer.parseInt(m.group(2));
            int bMin = d == 4 || d == 5 ? 6 : 1;
            int bMax = d == 1 ? 5 : 10;
            boolean inOrder = x >= 6 && x <= 9 && y >= bMin && y <= bMax;
            boolean swapped = d == 5 && y >= 6 && y <= 9 && x >= bMin && x <= bMax;
            assertThat(inOrder || swapped).as("factor ranges: " + where).isTrue();
            assertThat(item.type()).as(where).isEqualTo(d <= 2 ? "MCQ" : "NUMBER");
        } else {
            assertThat(item.type()).as(where).isEqualTo(d >= 4 ? "DICTATION" : "MCQ");
            if (d == 1) {
                assertThat(item.stemAudio().length() - 4).as(where).isLessThanOrEqualTo(4);
            }
        }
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
