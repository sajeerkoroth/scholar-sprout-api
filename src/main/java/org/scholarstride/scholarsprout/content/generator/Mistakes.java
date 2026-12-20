package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Wrong answers for a number question, each named by the mistake rule (error tag) that produces it. A wrong answer
 * outside the chapter's number range is dropped, so no option breaks the chapter's scope (docs#59). The first rule
 * to name a number wins.
 */
final class Mistakes {

    private final int answer;
    private final int min;
    private final int max;
    private final Map<Integer, String> specific = new LinkedHashMap<>();

    /**
     * @param min smallest number an option may show (usually 0)
     * @param max largest number an option may show (the chapter's limit, such as 100)
     */
    Mistakes(int answer, int min, int max) {
        this.answer = answer;
        this.min = min;
        this.max = max;
    }

    Mistakes add(int wrong, String tag) {
        if (wrong >= min && wrong <= max && wrong != answer) {
            specific.putIfAbsent(wrong, tag);
        }
        return this;
    }

    /** How many wrong answers come from the question's own rules; an MCQ uses these before the fillers. */
    int specificCount() {
        return specific.size();
    }

    /** The question's own wrong answers, then one more or less and ten more or less as fillers. */
    Map<Integer, String> all() {
        Map<Integer, String> all = new LinkedHashMap<>(specific);
        fill(all, answer + 1, ErrorTags.OFF_BY_ONE);
        fill(all, answer - 1, ErrorTags.OFF_BY_ONE);
        fill(all, answer + 10, ErrorTags.OFF_BY_TEN);
        fill(all, answer - 10, ErrorTags.OFF_BY_TEN);
        return all;
    }

    private void fill(Map<Integer, String> all, int wrong, String tag) {
        if (wrong >= min && wrong <= max && wrong != answer) {
            all.putIfAbsent(wrong, tag);
        }
    }
}
