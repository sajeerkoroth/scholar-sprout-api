package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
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
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.FillBlank;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;
import org.scholarstride.scholarsprout.content.generator.SpellingGenerator.Word;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The five grammar skills (docs#174) on a copy of the content repo's real lists. */
class GrammarGeneratorTest {

    static final Map<String, List<String>> LISTS = lists();

    private static Map<String, List<String>> lists() {
        try (var in = GrammarGeneratorTest.class.getResourceAsStream("/grammar/wordlists.json")) {
            return JsonMapper.builder().build().readValue(in.readAllBytes(), new TypeReference<>() { });
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static SpellingGenerator generator(String list) {
        return new SpellingGenerator(GrammarRules.ALL.get(list), LISTS.get(list));
    }

    static Stream<Arguments> cases() {
        return LISTS.keySet().stream().sorted().flatMap(l -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(l, d)));
    }

    @ParameterizedTest(name = "{0} difficulty {1}")
    @MethodSource("cases")
    void everyItemIsValid(String list, int difficulty) {
        SpellingGenerator gen = generator(list);
        String skill = gen.skills().iterator().next();
        for (long seed = 0; seed < 1000; seed++) {
            GenRequest free = new GenRequest(seed * 7919 + difficulty, skill, difficulty);
            GenRequest req = new GenRequest(free.seed(), skill, difficulty, gen.pinned(free));
            GeneratedItem item = gen.generate(req);
            String where = list + ": " + item;
            assertThat(gen.generate(req)).isEqualTo(item);
            String entry = req.params().get("word");
            assertThat(LISTS.get(list)).as(where).contains(entry);
            assertThat(item.stem()).as(where).containsOnlyOnce("___").doesNotContain("{", "/");
            assertThat(item.stemAudio()).isEqualTo("tts:" + item.stem().replace("___", "blank"));

            String answer = switch (item.body()) {
                case FillBlank f -> {
                    assertThat(difficulty).as(where).isGreaterThan(3);
                    assertThat(item.type()).isEqualTo("FILL_BLANK");
                    assertThat(f.word()).as("a letter pad can type it: " + where).matches("[a-z]+");
                    assertThat(f.errorTags()).as(where).isNotEmpty().doesNotContainKey(f.word());
                    assertThat(ErrorTags.ALL).containsAll(f.errorTags().values());
                    yield f.word();
                }
                case Mcq m -> {
                    assertThat(difficulty > 3 && Set.of("plurals", "tenses").contains(list)).as(where).isFalse();
                    assertThat(m.options()).as(where).hasSizeBetween(2, 3);
                    assertThat(m.options().stream().map(o -> o.text().toLowerCase()).distinct()).as(where).hasSameSizeAs(m.options());
                    m.options().stream().filter(o -> !o.correct()).forEach(o -> assertThat(ErrorTags.ALL).contains(o.errorTag()));
                    yield m.options().stream().filter(Option::correct).findFirst().orElseThrow().text();
                }
                default -> throw new AssertionError(where);
            };
            assertThat(entry).as(where).containsPattern("[{=]" + Pattern.quote(answer) + "[/}]");
            assertThat(item.atom()).as(where).isEqualToIgnoringCase(answer);
            if (!list.equals("articles")) {
                assertThat(whole(item.hint(), answer)).as("hint gives it away: " + where).isFalse();
                assertThat(whole(item.stem(), answer) && !item.stem().startsWith("One " + answer)).as("stem: " + where).isFalse();
            }
        }
    }

    private static boolean whole(String text, String word) {
        return Pattern.compile("(^|[^\\p{L}'])" + Pattern.quote(word) + "($|[^\\p{L}'])").matcher(text).find();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        articles  | We waited for {an} hour.                     | The h in hour is silent, so it starts with a vowel sound. We say an. | a=ARTICLE_BY_LETTER
        articles  | She wears {a} uniform to school.             | Uniform starts with a y sound, so we say a.        | an=ARTICLE_BY_LETTER
        articles  | I found {a} one-rupee coin.                  | One starts with a w sound, so we say a.            | an=ARTICLE_BY_LETTER
        articles  | The hen laid {a} big egg.                    | Big does not start with a vowel sound, so we say a. | an=ARTICLE_A_AN
        articles  | I have a kite. {The} kite is red.            | We know which kite now, so we say the.             | A=ARTICLE_THE_MISSED,An=ARTICLE_THE_MISSED
        plurals   | child=children/childs/childrens              | Child changes to children.                         | childs=PLURAL_REGULAR,childrens=PLURAL_DOUBLE
        plurals   | sheep=sheep/sheeps/sheepes                   | Sheep stays the same for one or many.              | sheeps=PLURAL_DOUBLE,sheepes=PLURAL_REGULAR
        plurals   | knife=knives/knifes/knivs                    | The f changes to v, and it ends in es: knives.     | knifes=PLURAL_F_VES,knivs=PLURAL_F_VES
        plurals   | potato=potatoes/potatos/potatoe              | Potato takes es: potatoes.                         | potatos=PLURAL_O_ES,potatoe=PLURAL_O_ES
        plurals   | day=days/daies/dayes                         | We just add s: days.                               | daies=SUFFIX_Y_CHANGED,dayes=SUFFIX_S_ES
        pronouns  | Please help {him/he/her}.                    | Here he changes to him.                            | he=PRONOUN_FORM,her=PRONOUN_WHO
        pronouns  | The bags are heavy. Please carry {them/they/it}. | Here they changes to them.                     | they=PRONOUN_FORM,it=PRONOUN_NUMBER
        pronouns  | My sister and {I/me/my} are twins.           | We use I, not me, for the one the sentence is about. | me=PRONOUN_FORM,my=PRONOUN_FORM
        tenses    | Yesterday we {went/go/goed} to the park.     | Yesterday is in the past. Go changes to went.      | go=TENSE_TIME_WORD,goed=TENSE_REGULAR_PAST
        tenses    | Last Sunday the children {sang/sing/singing} a song. | Last Sunday is in the past. Sing changes to sang. | sing=TENSE_TIME_WORD,singing=TENSE_FORM
        tenses    | Every day she {walks/walk/walking} to school. | This is about one person or thing, so walk changes to walks. | walk=TENSE_FORM,walking=TENSE_FORM
        tenses    | Next week she {will visit/visited/visiting} her aunt. | Next week is still to come, so we use will: will visit. | visited=TENSE_TIME_WORD,visiting=TENSE_FORM
        agreement | The basket of eggs {is/are} heavy.           | The sentence tells about "The basket". We say: The basket is. | are=AGREEMENT_NEAREST_WORD
        agreement | The dogs {are/is} asleep.                    | The sentence tells about "The dogs". We say: The dogs are. | is=AGREEMENT_NUMBER
        """)
    void theRuleShownAndTheMistakesKnown(String list, String entry, String why, String wrong) {
        Word word = GrammarRules.ALL.get(list).word(entry);
        assertThat(word.explanation()).isEqualTo(why);
        assertThat(word.wrong().entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()))
            .containsExactlyInAnyOrder(wrong.split(","));
    }

    /** Same vectors as "the word rules of the five grammar lists" in the content repo's test/pack.test.mjs. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        articles  | We waited for {a} hour.
        articles  | She wears {an} uniform.
        articles  | I ate {some} rice.
        articles  | I ate an apple.
        plurals   | child=children
        plurals   | leaf=leaves/leafs/leafs
        pronouns  | My {cat/dog/cow} is here.
        pronouns  | Please help {him/he}.
        pronouns  | Help {my/me/I}.
        tenses    | We {went/go/goed} home.
        tenses    | Every day they {walk/walks/walking} home.
        tenses    | Tomorrow we {play/played/playing}.
        agreement | The dogs {are} here.
        """)
    void entriesThatBreakTheRuleAreRefused(String list, String entry) {
        assertThatThrownBy(() -> GrammarRules.ALL.get(list).word(entry)).isInstanceOf(IllegalArgumentException.class);
    }

    /** "Every day she walked" is good English too, so only the past is ever typed, also when a review asks for the word. */
    @Test
    void onlyThePastIsTyped() {
        SpellingGenerator gen = generator("tenses");
        for (var e : Map.of("walks", "MCQ", "will watch", "MCQ", "went", "FILL_BLANK").entrySet()) {
            Map<String, String> params = gen.pinned(new GenRequest(3, "E.GRAM.TENSES", 5, Map.of("atom", e.getKey())));
            GeneratedItem item = gen.generate(new GenRequest(3, "E.GRAM.TENSES", 5, params));
            assertThat(item.type()).isEqualTo(e.getValue());
            assertThat(item.atom()).isEqualTo(e.getKey());
        }
    }

    /** Prints every question, to read them; not a check. */
    public static void main(String[] args) {
        LISTS.forEach((list, entries) -> entries.forEach(e -> {
            Word w = GrammarRules.ALL.get(list).word(e);
            System.out.println(list + "\t" + e + "\t" + w.wrong() + "\t" + w.explanation());
        }));
    }
}
