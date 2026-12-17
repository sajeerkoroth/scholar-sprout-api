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
 * Vowel teams ai/ay, ee/ea, oa/ow, oo ({@code E.PHON.VOWELTEAMS}, docs#32), the strong prerequisite under
 * {@code E.SPELL.AI_AY}. Words come from the content repo's {@code wordlists/patterns/vowel_teams.json}; the atom is
 * the word. Same difficulty scale as {@link AiAyWordGenerator}:
 * <ul>
 *   <li>1: pick the right spelling, 3 options, short words (4 letters or fewer)</li>
 *   <li>2: pick the right spelling, 3 options, any word</li>
 *   <li>3: pick the right spelling, 4 options</li>
 *   <li>4-5: dictation (hear the word, type it)</li>
 * </ul>
 * Misspellings come from named rules: another team for the same sound, a split (magic e) spelling, a vowel dropped.
 * ai/ay words use the ai/ay rules. The word list is chosen so that no misspelling is itself a real word.
 */
public final class VowelTeamWordGenerator implements ItemGenerator {

    public static final String ID = "vowel-team-words";
    public static final String SKILL = "E.PHON.VOWELTEAMS";

    static final List<String> TEAMS = List.of("ai", "ay", "ee", "ea", "oa", "ow", "oo");

    private final List<String> words;
    private final List<String> shortWords;

    public VowelTeamWordGenerator(List<String> words) {
        for (String w : words) {
            if (!follows(w)) {
                throw new IllegalArgumentException("not a vowel team word: " + w);
            }
            if (misspellings(w).size() < 3) {
                throw new IllegalArgumentException("too few misspellings for a 4-option item: " + w);
            }
        }
        this.words = List.copyOf(words);
        this.shortWords = this.words.stream().filter(w -> w.length() <= 4).toList();
        if (this.words.isEmpty() || this.shortWords.isEmpty()) {
            throw new IllegalArgumentException("word list needs at least one word of 4 letters or fewer");
        }
    }

    /**
     * The content repo's {@code vowel_teams} rule: lowercase, exactly one team; ai inside the word, ay at the end.
     * Mirrored in its {@code tools/checks.mjs}; both suites pin it with the same vectors
     * ({@code GeneratorSelfTest.vowelTeamRuleMatchesContentRepo} and the content repo's {@code test/pack.test.mjs}).
     */
    public static boolean follows(String w) {
        if (!w.matches("[a-z]+")) {
            return false;
        }
        int at = -1;
        for (int i = 0; i + 1 < w.length(); i++) {
            if (TEAMS.contains(w.substring(i, i + 2))) {
                if (at >= 0) {
                    return false;
                }
                at = i;
            }
        }
        if (at < 0) {
            return false;
        }
        String team = w.substring(at, at + 2);
        return switch (team) {
            case "ai" -> at + 2 < w.length();
            case "ay" -> at == w.length() - 2;
            default -> true;
        };
    }

    /** The vowel team in a word that {@link #follows} the rule. */
    static String team(String w) {
        for (int i = 0; i + 1 < w.length(); i++) {
            String t = w.substring(i, i + 2);
            if (TEAMS.contains(t)) {
                return t;
            }
        }
        throw new IllegalArgumentException("no vowel team in " + w);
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

        String team = team(word);
        Map<String, String> wrong = misspellings(word);
        String audio = "tts:" + word;
        GeneratorRef ref = new GeneratorRef(ID, version(), req.seed(), req.params());

        if (d >= 4) {
            return new GeneratedItem("DICTATION", SKILL, d, "Listen and spell the word.", audio,
                new Dictation(word, word, Map.copyOf(wrong)), hint(team), explanation(word, team), ref, word);
        }
        int optionCount = d == 3 ? 4 : 3;
        List<String> pool = new ArrayList<>(wrong.keySet());
        MulFacts69Generator.shuffle(pool, rng);
        List<Option> options = new ArrayList<>();
        options.add(new Option(word, true, null));
        for (int i = 0; i < optionCount - 1; i++) {
            options.add(new Option(pool.get(i), false, wrong.get(pool.get(i))));
        }
        MulFacts69Generator.shuffle(options, rng);
        return new GeneratedItem("MCQ", SKILL, d, "Which spelling is right?", audio,
            new Mcq(List.copyOf(options)), hint(team), explanation(word, team), ref, word);
    }

    /** Misspellings of a team word, each with the mistake rule (error tag) that makes it. */
    static Map<String, String> misspellings(String w) {
        String team = team(w);
        if (team.equals("ai") || team.equals("ay")) {
            return AiAyWordGenerator.misspellings(w);
        }
        int at = w.indexOf(team);
        String before = w.substring(0, at);
        String after = w.substring(at + 2);
        String other = switch (team) {
            case "ee" -> "ea";
            case "ea" -> "ee";
            case "oa" -> "ow";
            case "ow" -> "oa";
            default -> "ou";
        };
        String single = team.equals("oo") ? "u" : team.substring(0, 1);
        Map<String, String> m = new LinkedHashMap<>();
        put(m, w, before + other + after, ErrorTags.VOWEL_TEAM_SWAP);
        put(m, w, before + single + after + "e", ErrorTags.MAGIC_E_FOR_TEAM);
        put(m, w, before + team.charAt(0) + after, ErrorTags.VOWEL_DROPPED);
        return m;
    }

    private static void put(Map<String, String> m, String word, String wrong, String tag) {
        if (!wrong.equals(word) && !wrong.isEmpty()) {
            m.putIfAbsent(wrong, tag);
        }
    }

    private static String hint(String team) {
        return switch (team) {
            case "ai" -> "The long a sound is in the middle of this word.";
            case "ay" -> "The long a sound comes at the end of this word.";
            case "ee", "ea" -> "Two letters work as a team to make the long e sound: ee or ea.";
            case "oa", "ow" -> "The long o sound: oa in the middle of a word, ow at the end.";
            default -> "Two o's together make the long oo sound.";
        };
    }

    private static String explanation(String word, String team) {
        String sound = switch (team) {
            case "ai", "ay" -> "long a";
            case "ee", "ea" -> "long e";
            case "oa", "ow" -> "long o";
            default -> "long oo";
        };
        return Character.toUpperCase(word.charAt(0)) + word.substring(1) + " has the " + sound
            + " sound, spelled " + team + ".";
    }
}
