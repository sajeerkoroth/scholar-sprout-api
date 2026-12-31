package org.scholarstride.scholarsprout.topic;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * How well a topic fits what a child typed (docs#190). Pure text matching, no state. A word fits when it is the same word,
 * its start (the child is still typing), one or two letters off, or sounds the same ("fracshun"). Numbers and single
 * letters only help the order, so "7 times table" finds the tables even where no 7 is written.
 */
final class TopicSearch {

    private static final double SAME = 1;
    private static final double SAME_STEM = 0.95;
    private static final double START = 0.85;
    private static final double SOUND = 0.7;
    private static final double TYPO = 0.6;
    /** The same sound with only two consonants to go by: fud, muny. */
    private static final double SHORT_SOUND = 0.55;
    /** Part of a longer question fits: below every topic that fits all of it. */
    private static final double PARTLY = 0.5;
    /** Topics scoring below this part of the best one are left out: guesses, once the word itself is found. */
    private static final double CLOSE = 0.65;

    private static final Set<String> FILLERS = Set.of("a", "an", "and", "about", "are", "can", "do", "does", "for", "how", "i",
        "in", "is", "know", "learn", "learning", "me", "my", "of", "on", "please", "practice", "practise", "show", "teach", "the",
        "to", "topic", "want", "what", "with");
    /** Words of titles too common to guess at: "muny" is money, not many. */
    private static final Set<String> NEVER_GUESSED = Set.of("many", "much", "more", "than", "that", "them", "then", "they");

    private TopicSearch() {
    }

    /** What the child typed, cut into words; {@code needed} must fit, {@code extra} only helps the order. */
    record Query(String text, List<String> needed, List<String> extra) {

        boolean isEmpty() {
            return needed.isEmpty();
        }
    }

    /** What a topic can be found by: its title and search words, as phrases and as single words. */
    record Entry(List<String> phrases, Set<String> words) {

        static Entry of(String title, Collection<String> searchWords) {
            List<String> phrases = new ArrayList<>(List.of(plain(title)));
            searchWords.forEach(w -> phrases.add(plain(w)));
            Set<String> words = new LinkedHashSet<>();
            phrases.forEach(p -> words.addAll(split(p)));
            return new Entry(phrases, words);
        }
    }

    static Query query(String typed) {
        String text = plain(typed.replaceAll("(?<=\\d)\\s*[xX*×]\\s*(?=\\d)", " times ")
            .replaceAll("(?<=\\d)\\s*[-−–]\\s*(?=\\d)", " minus ")
            .replace("+", " plus ").replace("÷", " divide ").replace("×", " times ").replace("%", " percent "));
        List<String> all = split(text);
        List<String> strong = all.stream().filter(w -> w.length() > 1 && !w.matches("\\d+") && !FILLERS.contains(w)).toList();
        // "a an the" is a topic of its own, and "7" is all the child has typed so far.
        List<String> needed = strong.isEmpty() ? all : strong;
        return new Query(text, needed, all.stream().filter(w -> !needed.contains(w)).toList());
    }

    /** Above 1 at best; empty when nothing the child typed fits. */
    static OptionalDouble score(Query query, Entry topic) {
        double sum = 0;
        int fit = 0;
        for (String word : query.needed()) {
            double best = best(word, topic.words());
            sum += best;
            if (best > 0) {
                fit++;
            }
        }
        if (fit == 0) {
            return OptionalDouble.empty();
        }
        double score = sum / query.needed().size();
        if (fit < query.needed().size()) {
            return OptionalDouble.of(score * PARTLY);
        }
        if (!query.extra().isEmpty()) {
            score += 0.1 * query.extra().stream().filter(topic.words()::contains).count() / query.extra().size();
        }
        String text = stems(query.text());
        if (topic.phrases().stream().anyMatch(p -> stems(p).equals(text))) {
            score += 0.2;
        } else if (topic.phrases().stream().anyMatch(p -> (" " + stems(p) + " ").contains(" " + text + " "))) {
            score += 0.1;
        }
        return OptionalDouble.of(score);
    }

    /**
     * The lowest score worth showing next to the best one. A topic that fits only a part of what was typed is never shown
     * next to one that fits all of it.
     */
    static double lowest(double best) {
        return best > PARTLY ? Math.max(best * CLOSE, Math.nextUp(PARTLY)) : best * CLOSE;
    }

    private static double best(String typed, Set<String> words) {
        double best = 0;
        for (String w : words) {
            best = Math.max(best, fit(typed, w));
        }
        return best;
    }

    private static double fit(String typed, String word) {
        if (typed.equals(word)) {
            return SAME;
        }
        if (stem(typed).equals(stem(word))) {
            return SAME_STEM;
        }
        if (typed.length() >= 2 && word.startsWith(typed)) {
            return START;
        }
        if (typed.length() < 3 || word.length() < 3 || FILLERS.contains(word) || NEVER_GUESSED.contains(word)) {
            return 0;
        }
        String sound = sound(stem(typed));
        boolean alike = sound.length() >= 2 && sound.equals(sound(stem(word)));
        if (alike && sound.length() >= 3) {
            return SOUND;
        }
        // Short words are one letter away from too many others.
        if (typed.length() < 4 || word.length() < 4) {
            return alike ? SHORT_SOUND : 0;
        }
        return edits(typed, word) <= (Math.min(typed.length(), word.length()) >= 8 ? 2 : 1) ? TYPO : alike ? SHORT_SOUND : 0;
    }

    /** Lower case, no accents or signs, one space between words; "o'clock" is one word. */
    static String plain(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).toLowerCase(Locale.ROOT).replaceAll("\\p{M}", "")
            .replaceAll("['’]", "").replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static List<String> split(String plain) {
        return plain.isEmpty() ? List.of() : List.of(plain.split(" "));
    }

    private static String stems(String plain) {
        return split(plain).stream().map(TopicSearch::stem).collect(Collectors.joining(" "));
    }

    /** Without a plural or -ing ending: fractions, adding. "times" is not more than one time. */
    private static String stem(String word) {
        if (word.equals("times") || word.endsWith("ss") || word.endsWith("us")) {
            return word;
        }
        String w = word;
        if (w.length() > 5 && w.endsWith("ing")) {
            w = w.substring(0, w.length() - 3);
        } else if (w.length() > 4 && w.endsWith("ies")) {
            w = w.substring(0, w.length() - 3) + "y";
        } else if (w.length() > 3 && w.endsWith("s")) {
            w = w.substring(0, w.length() - 1);
        }
        return w;
    }

    /** The consonants as they sound, so that a word spelled by ear meets the right one. */
    static String sound(String word) {
        String s = word.replaceAll("[ts]ion|shun|shon|shan", "S").replace("sh", "S").replace("th", "T").replace("ph", "f").replace("ght", "t")
            .replaceAll("^kn", "n").replaceAll("^wr", "r").replace("ck", "k").replaceAll("c(?=[eiy])", "s").replace("ch", "C")
            .replace('c', 'k').replace('q', 'k').replace('z', 's').replace("wh", "w");
        String first = s.substring(0, 1).replaceAll("[aeiouy]", "A");
        return (first + s.substring(1).replaceAll("[aeiouyhw]", "")).replaceAll("(.)\\1+", "$1");
    }

    /** Letters to add, drop, change or swap with the next one. */
    static int edits(String a, String b) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            for (int j = 0; j <= b.length(); j++) {
                if (i == 0 || j == 0) {
                    d[i][j] = i + j;
                    continue;
                }
                int change = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j], d[i][j - 1]) + 1, d[i - 1][j - 1] + change);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        return d[a.length()][b.length()];
    }
}
