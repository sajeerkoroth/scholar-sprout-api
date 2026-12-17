package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Dictation;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.GeneratorRef;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * ai in the middle, ay at the end ({@code E.SPELL.AI_AY}). Words come from the content repo's
 * {@code wordlists/patterns/ai_ay.json}.
 * <ul>
 *   <li>1: pick the right spelling, 3 options, short words (4 letters or fewer)</li>
 *   <li>2: pick the right spelling, 3 options, any word</li>
 *   <li>3: pick the right spelling, 4 options</li>
 *   <li>4-5: dictation (hear the word, type it)</li>
 * </ul>
 * Misspellings come from named rules: ai/ay swapped, a-e instead of ai/ay, vowel dropped.
 */
public final class AiAyWordGenerator implements ItemGenerator {

    public static final String ID = "ai-ay-words";
    public static final String SKILL = "E.SPELL.AI_AY";

    private final List<String> words;
    private final List<String> shortWords;

    public AiAyWordGenerator(List<String> words) {
        for (String w : words) {
            if (!follows(w)) {
                throw new IllegalArgumentException("not an ai/ay pattern word: " + w);
            }
        }
        this.words = List.copyOf(words);
        this.shortWords = this.words.stream().filter(w -> w.length() <= 4).toList();
        if (this.words.isEmpty() || this.shortWords.isEmpty()) {
            throw new IllegalArgumentException("word list needs at least one word of 4 letters or fewer");
        }
    }

    /** The rule this skill teaches: lowercase, exactly one long-a spelling, ai inside the word or ay at the end. */
    public static boolean follows(String w) {
        if (!w.matches("[a-z]+")) {
            return false;
        }
        int ai = w.indexOf("ai");
        int ay = w.indexOf("ay");
        if (ai >= 0 && ay < 0) {
            return ai + 2 < w.length() && w.indexOf("ai", ai + 1) < 0;
        }
        if (ay >= 0 && ai < 0) {
            return ay == w.length() - 2;
        }
        return false;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public Set<String> skills() {
        return Set.of(SKILL);
    }

    @Override
    public GeneratedItem generate(GenRequest req) {
        if (!SKILL.equals(req.skill())) {
            throw new IllegalArgumentException(ID + " does not serve " + req.skill());
        }
        SplittableRandom rng = new SplittableRandom(req.seed());
        int d = req.difficulty();
        String word = req.params().get("word");
        if (word == null) {
            List<String> pool = d == 1 ? shortWords : words;
            word = pool.get(rng.nextInt(pool.size()));
        } else if (!words.contains(word)) {
            throw new IllegalArgumentException("word not in the list: " + word);
        }

        boolean middle = word.contains("ai");
        Map<String, String> wrong = misspellings(word);
        String hint = middle ? "The long a sound is in the middle of this word."
            : "The long a sound comes at the end of this word.";
        String explanation = capitalise(word) + " has the long a sound "
            + (middle ? "in the middle, so we write ai." : "at the end, so we write ay.");
        String audio = "tts:" + word;
        GeneratorRef ref = new GeneratorRef(ID, version(), req.seed(), req.params());

        if (d >= 4) {
            return new GeneratedItem("DICTATION", SKILL, d, "Listen and spell the word.", audio,
                new Dictation(word, word, Map.copyOf(wrong)), hint, explanation, ref, word);
        }
        int optionCount = d == 3 ? 4 : 3;
        List<String> pool = new ArrayList<>(wrong.keySet());
        shuffle(pool, rng);
        List<Option> options = new ArrayList<>();
        options.add(new Option(word, true, null));
        for (int i = 0; i < optionCount - 1 && i < pool.size(); i++) {
            options.add(new Option(pool.get(i), false, wrong.get(pool.get(i))));
        }
        shuffle(options, rng);
        return new GeneratedItem("MCQ", SKILL, d, "Which spelling is right?", audio,
            new Mcq(List.copyOf(options)), hint, explanation, ref, word);
    }

    /** Misspellings of a pattern word, each with the mistake rule (error tag) that makes it. */
    static Map<String, String> misspellings(String w) {
        Map<String, String> m = new LinkedHashMap<>();
        int ai = w.indexOf("ai");
        if (ai >= 0) {
            String before = w.substring(0, ai);
            String after = w.substring(ai + 2);
            put(m, w, before + "ay" + after, ErrorTags.AI_AY_SWAP);
            put(m, w, before + "a" + after + "e", ErrorTags.LONG_A_A_E);
            put(m, w, before + "a" + after, ErrorTags.VOWEL_DROPPED);
        } else {
            String stem = w.substring(0, w.length() - 2);
            put(m, w, stem + "ai", ErrorTags.AI_AY_SWAP);
            put(m, w, stem + "ae", ErrorTags.LONG_A_A_E);
            put(m, w, stem + "y", ErrorTags.VOWEL_DROPPED);
        }
        return m;
    }

    private static void put(Map<String, String> m, String word, String wrong, String tag) {
        if (!wrong.equals(word) && !wrong.isEmpty()) {
            m.putIfAbsent(wrong, tag);
        }
    }

    private static String capitalise(String w) {
        return Character.toUpperCase(w.charAt(0)) + w.substring(1);
    }

    private static <T> void shuffle(List<T> list, SplittableRandom rng) {
        MulFacts69Generator.shuffle(list, rng);
    }
}
