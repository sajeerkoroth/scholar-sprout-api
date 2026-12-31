package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Dictation;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;
import org.scholarstride.scholarsprout.content.generator.SpellingGenerator.Word;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The eight spelling skills (docs#173) on a copy of the content repo's real word lists. */
class SpellingGeneratorTest {

    static final Map<String, List<String>> LISTS = lists();
    /** Lists whose wrong choices may be real words, because the question itself settles which is right. */
    static final Set<String> REAL_WORDS_ALLOWED = Set.of("suffix", "homophones", "prefix");

    private static Map<String, List<String>> lists() {
        try (var in = SpellingGeneratorTest.class.getResourceAsStream("/spelling/wordlists.json")) {
            return JsonMapper.builder().build().readValue(in.readAllBytes(), new TypeReference<>() { });
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static SpellingGenerator generator(String list) {
        return new SpellingGenerator(SpellingRules.ALL.get(list), LISTS.get(list));
    }

    static Stream<Arguments> cases() {
        return LISTS.keySet().stream().sorted().flatMap(l -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(l, d)));
    }

    @ParameterizedTest(name = "{0} difficulty {1}")
    @MethodSource("cases")
    void thousandItemsAreValid(String list, int difficulty) {
        SpellingGenerator gen = generator(list);
        String skill = gen.skills().iterator().next();
        for (long seed = 0; seed < 1000; seed++) {
            GenRequest free = new GenRequest(seed * 7919 + difficulty, skill, difficulty);
            GenRequest req = new GenRequest(free.seed(), skill, difficulty, gen.pinned(free));
            GeneratedItem item = gen.generate(req);
            String where = list + ": " + item;
            assertThat(gen.generate(req)).isEqualTo(item);
            assertThat(gen.generate(free).atom()).as(where).isEqualTo(item.atom());
            assertThat(LISTS.get(list)).as(where).contains(req.params().get("word"));

            String answer = switch (item.body()) {
                case Dictation d -> {
                    assertThat(difficulty).as(where).isGreaterThan(3);
                    assertThat(d.errorTags()).as(where).isNotEmpty().doesNotContainKey(d.word());
                    assertThat(ErrorTags.ALL).containsAll(d.errorTags().values());
                    assertThat(item.stemAudio()).isEqualTo("tts:" + d.word());
                    yield d.word();
                }
                case Mcq m -> {
                    assertThat(list.equals("homophones") || difficulty <= 3).as(where).isTrue();
                    checkOptions(list, difficulty, m.options(), where);
                    yield m.options().stream().filter(Option::correct).findFirst().orElseThrow().text();
                }
                default -> throw new AssertionError(where);
            };
            assertThat(whole(item.hint(), answer)).as("hint gives it away: " + where).isFalse();
            assertThat(whole(item.stem(), answer)).as("stem gives it away: " + where).isFalse();
            boolean heard = item.stem().equals("Which spelling is right?") || item.type().equals("DICTATION");
            assertThat(item.stemAudio() != null && whole(item.stemAudio(), answer)).as(where).isEqualTo(heard);
        }
    }

    private static void checkOptions(String list, int difficulty, List<Option> options, String where) {
        assertThat(options.stream().filter(Option::correct)).as(where).hasSize(1);
        assertThat(options.stream().map(Option::text).distinct()).as(where).hasSize(options.size());
        assertThat(options).as(where).hasSizeBetween(list.equals("double") && difficulty == 1 ? 2 : 3, 4);
        for (Option o : options) {
            if (!o.correct()) {
                assertThat(ErrorTags.ALL).as(where).contains(o.errorTag());
                if (!REAL_WORDS_ALLOWED.contains(list) && !where.contains("sounds like")) {
                    assertThat(SpellingRules.NOT_SHOWN).as(where).doesNotContain(o.text());
                }
            }
        }
    }

    private static boolean whole(String text, String word) {
        return Pattern.compile("(^|[^\\p{L}'])" + Pattern.quote(word.toLowerCase()) + "($|[^\\p{L}'])")
            .matcher(text.toLowerCase()).find();
    }

    @ParameterizedTest
    @CsvSource({
        "ck_k, duck, duk duc dukk", "ck_k, milk, milck milc milkk", "y_end, fly, flie fligh", "y_end, happy, happee happie",
        "soft_c, city, sity cety ssity", "soft_c, face, fase fac fasse", "double, rabbit, rabit", "double, balloon, baloon",
        "suffix, run+ing, runing runeing", "suffix, hope+ing, hopeing hopping", "suffix, carry+ed, carryed carryied",
        "suffix, box+s, boxs boxies", "suffix, hop+ed, hoped hopt", "suffix, hope+ed, hopeed hopped hopt",
        "suffix, play+ed, plaied playd", "suffix, jump+ed, jumpt jumpped", "suffix, baby+s, babys babyes",
        "silent, knife, nife", "silent, castle, casle", "silent, answer, anser", "silent, scissors, sissors",
        "prefix, un+happy=not happy, rehappy dishappy prehappy"})
    void mistakesChildrenMake(String list, String entry, String wrong) {
        assertThat(SpellingRules.ALL.get(list).word(entry).wrong().keySet()).containsExactlyInAnyOrder(wrong.split(" "));
    }

    @ParameterizedTest
    @CsvSource({"hop+ing, hopping", "hope+ing, hoping", "carry+ing, carrying", "swim+ing, swimming", "play+ing, playing",
        "stop+ed, stopped", "dance+ed, danced", "carry+ed, carried", "play+ed, played", "help+ed, helped", "box+s, boxes",
        "dish+s, dishes", "watch+s, watches", "class+s, classes", "bus+s, buses", "cat+s, cats", "party+s, parties"})
    void wordEndings(String entry, String answer) {
        assertThat(SpellingRules.ALL.get("suffix").word(entry).answer()).isEqualTo(answer);
    }

    /** Same vectors as "the word rules of the eight spelling lists" in the content repo's test/pack.test.mjs. */
    @ParameterizedTest
    @CsvSource({"ck_k, duk milck boock kick cat", "y_end, play boy yes", "soft_c, cat sity", "double, rabit moon",
        "suffix, running run+er", "silent, nife cat", "prefix, unhappy mis+use=not"})
    void entriesThatBreakTheRuleAreRefused(String list, String entries) {
        for (String entry : entries.split(" ")) {
            assertThatThrownBy(() -> SpellingRules.ALL.get(list).word(entry)).as(entry)
                .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void homophoneSentences() {
        SpellingGenerator gen = generator("homophones");
        Set<String> stems = new HashSet<>();
        for (long seed = 0; seed < 50; seed++) {
            GeneratedItem item = gen.generate(new GenRequest(seed, "E.SPELL.HOMOPHONES", 3,
                Map.of("word", "{They're} going home.")));
            assertThat(item.atom()).isEqualTo("they're");
            List<String> texts = ((Mcq) item.body()).options().stream().map(Option::text).toList();
            if (item.stem().equals("Which sentence is right?")) {
                assertThat(item.stemAudio()).isNull();
                assertThat(texts).containsExactlyInAnyOrder("They're going home.", "Their going home.", "There going home.");
            } else {
                assertThat(item.stem()).isEqualTo("___ going home.");
                assertThat(item.stemAudio()).isEqualTo("tts:blank going home.");
                assertThat(texts).containsExactlyInAnyOrder("They're", "Their", "There");
            }
            stems.add(item.stem());
        }
        assertThat(stems).hasSize(2);
        assertThatThrownBy(() -> SpellingRules.ALL.get("homophones").word("The {cat} sat."))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void silentLetterChoicesAreHeardInTheWord() {
        SpellingGenerator gen = generator("silent");
        for (long seed = 0; seed < 500; seed++) {
            GeneratedItem item = gen.generate(new GenRequest(seed, "E.SPELL.SILENT", 2));
            if (item.stem().contains("\"thumb\"") || item.stem().contains("\"wrong\"") || item.stem().contains("\"knock\"")) {
                throw new AssertionError("too few clearly heard letters: " + item.stem());
            }
            if (item.stem().contains("\"whistle\"")) {
                assertThat(((Mcq) item.body()).options()).extracting(Option::text).doesNotContain("h", "w").contains("t");
            }
        }
    }

    /** An import between serving and grading must not change the question: the item needs only its params. */
    @Test
    void aPinnedItemDoesNotNeedTheWordList() {
        for (String list : LISTS.keySet()) {
            SpellingGenerator before = generator(list);
            List<String> kept = LISTS.get(list);
            SpellingGenerator after = new SpellingGenerator(SpellingRules.ALL.get(list), kept.subList(kept.size() / 4, kept.size()));
            String skill = before.skills().iterator().next();
            for (long seed = 0; seed < 100; seed++) {
                for (int d = 1; d <= 5; d++) {
                    GenRequest req = new GenRequest(seed, skill, d, before.pinned(new GenRequest(seed, skill, d)));
                    assertThat(after.generate(req)).isEqualTo(before.generate(req));
                }
            }
        }
    }

    @Test
    void anAtomPicksItsWord() {
        SpellingGenerator gen = generator("suffix");
        for (int d = 1; d <= 5; d++) {
            Map<String, String> params = gen.pinned(new GenRequest(3, "E.SPELL.SUFFIX", d, Map.of("atom", "running")));
            assertThat(params).containsEntry("word", "run+ing");
            assertThat(gen.generate(new GenRequest(3, "E.SPELL.SUFFIX", d, params)).atom()).isEqualTo("running");
        }
        assertThatThrownBy(() -> gen.pinned(new GenRequest(3, "E.SPELL.SUFFIX", 1, Map.of("atom", "zebra"))))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void everyWordHasAMistakeToRecognise() {
        LISTS.forEach((list, entries) -> {
            List<Word> words = entries.stream().map(SpellingRules.ALL.get(list)::word).toList();
            assertThat(words).as(list).allSatisfy(w -> assertThat(w.wrong()).isNotEmpty());
        });
    }

    /** Prints every shown mistake, to read them against a dictionary; not a check. */
    public static void main(String[] args) {
        LISTS.forEach((list, entries) -> entries.forEach(e -> {
            Word w = SpellingRules.ALL.get(list).word(e);
            System.out.println(list + "\t" + w.answer() + "\t" + w.options().stream().map(Option::text).toList());
        }));
    }
}
