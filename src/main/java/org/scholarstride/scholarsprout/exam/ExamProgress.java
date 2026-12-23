package org.scholarstride.scholarsprout.exam;

import java.util.Collection;

import org.scholarstride.scholarsprout.mastery.Forgetting.State;

/** How far a child is with an exam's skills (docs#63). Tracking only: it never blocks anything. Pure arithmetic. */
public final class ExamProgress {

    /** What a skill still being learned can reach: only a mastered one is complete. */
    static final int LEARNING_MAX = 99;
    static final int RUSTY_MAX = 50;

    /** A skill as the child stands on it now. */
    public record Standing(State state, int mastery) {
        static final Standing NEW = new Standing(State.NEW, 0);

        /** Mastered, even if its next review is due: the Daily Mix brings Due skills back by itself. */
        boolean mastered() {
            return state == State.MASTERED || state == State.DUE;
        }

        public int percent() {
            return switch (state) {
                case NEW -> 0;
                case LEARNING -> Math.min(mastery, LEARNING_MAX);
                case RUSTY, RELEARNING -> Math.min(mastery, RUSTY_MAX);
                case MASTERED, DUE -> 100;
            };
        }
    }

    private ExamProgress() {
    }

    /** The average, rounded down so 100 means every skill is mastered; null when there are no skills. */
    static Integer of(Collection<Standing> skills) {
        return skills.isEmpty() ? null : skills.stream().mapToInt(Standing::percent).sum() / skills.size();
    }
}
