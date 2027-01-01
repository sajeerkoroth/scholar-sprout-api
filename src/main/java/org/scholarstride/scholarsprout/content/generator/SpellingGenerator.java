package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.Function;

import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Dictation;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.FillBlank;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.GeneratorRef;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * Questions from a word list of the content repo, for the eight spelling skills of docs#173 ({@link SpellingRules}) and the
 * five grammar skills of docs#174 ({@link GrammarRules}). The rules say what a list entry means and which mistakes children
 * make with it; this class turns that into items:
 * <ul>
 *   <li>1: choose, 3 options, easier words (Double letters may have 2 options)</li>
 *   <li>2: choose, 3 options, any word</li>
 *   <li>3: choose, up to 4 options</li>
 *   <li>4-5: dictation (hear the word, type it); Homophones, which nobody can tell apart by ear, stays choose-only;
 *       grammar never uses dictation, and some of its skills ask the child to type the missing word instead</li>
 * </ul>
 * An import replaces the word lists, so {@link #pinned} names every entry an item uses and the item rebuilt for grading
 * is the one served.
 */
public final class SpellingGenerator implements ItemGenerator {

    /** Params: the list entry the item is about, and the other entries it takes wrong answers from. */
    static final String WORD = "word";
    static final String OTHERS = "others";
    private static final String BETWEEN = "|";

    /**
     * One entry of a word list.
     *
     * @param answer the word to spell or choose, which is also the atom
     * @param wrong  the mistakes children make with it and their error tags, those safe to show as an option first
     * @param offered how many of {@code wrong} may be shown; the rest are real words, only recognised when typed
     * @param easy   suits difficulty 1
     */
    record Word(String entry, String answer, Map<String, String> wrong, int offered, boolean easy, String hint,
                String explanation) {

        List<Option> options() {
            return wrong.entrySet().stream().limit(offered).map(e -> new Option(e.getKey(), false, e.getValue())).toList();
        }
    }

    /**
     * A question other than dictation.
     *
     * @param spoken what is read aloud when that is not the stem; null for the stem
     */
    record Ask(String stem, String spoken, String answer, List<Option> wrong, String hint, String explanation) {
    }

    /** What makes one skill's questions different. */
    interface Rule {

        String id();

        String skill();

        /** The entry, or an {@link IllegalArgumentException} when it breaks the list's rule. */
        Word word(String entry);

        default boolean dictation() {
            return true;
        }

        /** Whether the child types the word missing from {@link #ask}'s stem instead of choosing it. */
        default boolean typed(Word word, int difficulty) {
            return false;
        }

        /** Whether the entry suits this difficulty. */
        default boolean suits(Word word, int difficulty) {
            return difficulty > 1 || word.easy();
        }

        /**
         * The entries whose answers or mistakes the question also shows, in order; empty when it needs none.
         *
         * @param roll 0 or 1, for skills with two kinds of question
         */
        default List<Word> others(Word word, List<Word> all, int difficulty, int roll, SplittableRandom rng) {
            return List.of();
        }

        Ask ask(Word word, List<Word> others, int difficulty, int roll, SplittableRandom rng);
    }

    private final Rule rule;
    private final List<Word> words;

    SpellingGenerator(Rule rule, List<String> entries) {
        this.rule = rule;
        this.words = entries.stream().map(rule::word).toList();
        for (int d = 1; d <= 5; d++) {
            if (pool(d).isEmpty()) {
                throw new IllegalArgumentException("no words for difficulty " + d);
            }
        }
    }

    /** The generators of docs#173 and docs#174 by skill: the word list's name and how to build the generator from it. */
    record Source(String list, Function<List<String>, ItemGenerator> build) {
    }

    static final Map<String, Source> SOURCES = sources();

    private static Map<String, Source> sources() {
        Map<String, Source> map = new HashMap<>();
        for (Map<String, Rule> rules : List.of(SpellingRules.ALL, GrammarRules.ALL)) {
            rules.forEach((list, rule) ->
                map.put(rule.skill(), new Source(list, words -> new SpellingGenerator(rule, words))));
        }
        return Map.copyOf(map);
    }

    @Override
    public String id() {
        return rule.id();
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public Set<String> skills() {
        return Set.of(rule.skill());
    }

    private List<Word> pool(int difficulty) {
        return words.stream().filter(w -> rule.suits(w, difficulty)).toList();
    }

    /** What an item is made of, before its options are drawn. */
    private record Plan(Word word, List<Word> others, int roll, SplittableRandom rng) {
    }

    private Plan plan(GenRequest req) {
        if (!rule.skill().equals(req.skill())) {
            throw new IllegalArgumentException(id() + " does not serve " + req.skill());
        }
        SplittableRandom rng = new SplittableRandom(req.seed());
        int roll = rng.nextInt(2);
        String entry = req.params().get(WORD);
        String atom = req.params().get("atom");
        Word word;
        if (entry != null) {
            word = rule.word(entry);
        } else {
            List<Word> pool = atom == null ? pool(req.difficulty())
                : words.stream().filter(w -> w.answer().equals(atom)).toList();
            if (pool.isEmpty()) {
                throw new IllegalArgumentException("no word for " + atom);
            }
            word = pool.get(rng.nextInt(pool.size()));
        }
        String others = req.params().get(OTHERS);
        if (others != null) {
            return new Plan(word, List.of(others.split("\\" + BETWEEN)).stream().map(rule::word).toList(), roll, rng);
        }
        return new Plan(word, spelt(req) ? List.of() : rule.others(word, words, req.difficulty(), roll, rng), roll, rng);
    }

    private boolean spelt(GenRequest req) {
        return rule.dictation() && req.difficulty() >= 4;
    }

    /** The params to store with the item this request makes, so an import cannot change it. */
    public Map<String, String> pinned(GenRequest req) {
        Plan plan = plan(req);
        Map<String, String> params = new HashMap<>();
        params.put(WORD, plan.word().entry());
        if (!plan.others().isEmpty()) {
            params.put(OTHERS, String.join(BETWEEN, plan.others().stream().map(Word::entry).toList()));
        }
        return Map.copyOf(params);
    }

    @Override
    public GeneratedItem generate(GenRequest req) {
        Plan plan = plan(req);
        Word word = plan.word();
        GeneratorRef ref = new GeneratorRef(id(), version(), req.seed(), req.params());
        if (spelt(req)) {
            return new GeneratedItem("DICTATION", req.skill(), req.difficulty(),
                word.answer().equals("listen") ? "Hear the word and spell it." : "Listen and spell the word.", "tts:" + word.answer(),
                new Dictation(word.answer(), word.answer(), Map.copyOf(word.wrong())), word.hint(), word.explanation(), ref, word.answer());
        }
        Ask ask = rule.ask(word, plan.others(), req.difficulty(), plan.roll(), plan.rng());
        String spoken = ask.spoken() == null ? null : "tts:" + ask.spoken();
        if (rule.typed(word, req.difficulty())) {
            return new GeneratedItem("FILL_BLANK", req.skill(), req.difficulty(), ask.stem(), spoken,
                new FillBlank(word.answer(), Map.copyOf(word.wrong())), ask.hint(), ask.explanation(), ref, word.answer());
        }
        List<Option> pool = new ArrayList<>(ask.wrong());
        MulFacts69Generator.shuffle(pool, plan.rng());
        List<Option> options = new ArrayList<>();
        options.add(new Option(ask.answer(), true, null));
        options.addAll(pool.subList(0, Math.min(pool.size(), req.difficulty() < 3 ? 2 : 3)));
        MulFacts69Generator.shuffle(options, plan.rng());
        return new GeneratedItem("MCQ", req.skill(), req.difficulty(), ask.stem(),
            spoken, new Mcq(List.copyOf(options)), ask.hint(),
            ask.explanation(), ref, word.answer());
    }

    /** {@code count} different words from {@code from}, in a random order; fewer when there are not enough. */
    static List<Word> draw(List<Word> from, int count, SplittableRandom rng) {
        List<Word> pool = new ArrayList<>(from);
        MulFacts69Generator.shuffle(pool, rng);
        return List.copyOf(pool.subList(0, Math.min(count, pool.size())));
    }

    /** Mistakes in the order given; the first tag for a spelling wins and the right spelling is never one. */
    static Map<String, String> mistakes(String answer, String... wrongThenTag) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < wrongThenTag.length; i += 2) {
            if (!wrongThenTag[i].equals(answer)) {
                m.putIfAbsent(wrongThenTag[i], wrongThenTag[i + 1]);
            }
        }
        return m;
    }
}
