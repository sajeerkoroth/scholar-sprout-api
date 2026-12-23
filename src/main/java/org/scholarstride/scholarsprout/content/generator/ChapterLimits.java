package org.scholarstride.scholarsprout.content.generator;

import java.util.Set;

/**
 * The chapters whose scope an item must stay inside (docs#102), for a skill that several chapters of one grade map
 * with different limits. {@link #NONE} means no chapters were asked for, so the whole skill is allowed.
 */
record ChapterLimits(Set<String> chapters) {

    static final ChapterLimits NONE = new ChapterLimits(Set.of());

    boolean none() {
        return chapters.isEmpty();
    }

    /** Whether something these chapters teach may be asked: one of them was chosen, or there are no limits. */
    boolean allow(String... taughtIn) {
        if (none()) {
            return true;
        }
        for (String chapter : taughtIn) {
            if (chapters.contains(chapter)) {
                return true;
            }
        }
        return false;
    }
}
