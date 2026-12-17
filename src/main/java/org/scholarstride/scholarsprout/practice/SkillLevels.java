package org.scholarstride.scholarsprout.practice;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * A child's working level per skill (docs#14), stored in learner.skill_level and carried from session to session.
 * The design doc's practise rule: two correct in a row move up one level (1–5); one wrong holds; two wrong in a row
 * move down one and the next item opens with its hint shown. A new skill starts at level 1 (placement is M4).
 * The only place that knows the rule or the table. M4 keeps it for item difficulty; Elo mastery (docs#33) drives
 * states, reviews, placement and Power-ups (DECISIONS, M4 mastery, answer E).
 */
@Service
class SkillLevels {

    static final int MIN = 1;
    static final int MAX = 5;

    /** The level of one skill, its answer streaks since the last change, and whether the next item shows its hint. */
    record State(int level, int correctStreak, int wrongStreak, boolean hintNext) {

        static final State NEW = new State(MIN, 0, 0, false);

        /** The state after one graded answer. */
        State after(boolean correct) {
            if (correct) {
                return correctStreak + 1 >= 2
                    ? new State(Math.min(MAX, level + 1), 0, 0, false)
                    : new State(level, correctStreak + 1, 0, false);
            }
            return wrongStreak + 1 >= 2
                ? new State(Math.max(MIN, level - 1), 0, 0, true)
                : new State(level, 0, wrongStreak + 1, false);
        }
    }

    /** What the next item of a skill is served with. */
    record Serving(int level, boolean showHint) {
    }

    private final JdbcClient jdbc;

    SkillLevels(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** The level for the next item and whether it opens with its hint. Call {@link #hintShown} once it is served. */
    @Transactional(propagation = Propagation.MANDATORY)
    Serving forNextItem(String childSub, String skillCode) {
        State s = lock(childSub, skillCode);
        return new Serving(s.level(), s.hintNext());
    }

    /** The item that opens with its hint was served: the next one does not. */
    @Transactional(propagation = Propagation.MANDATORY)
    void hintShown(String childSub, String skillCode) {
        jdbc.sql("UPDATE learner.skill_level SET hint_next = FALSE WHERE child_sub = ? AND skill_code = ?")
            .params(childSub, skillCode).update();
    }

    /** Applies one graded answer to the skill's level. Call once per new attempt, never on a retried one. */
    @Transactional(propagation = Propagation.MANDATORY)
    State record(String childSub, String skillCode, boolean correct) {
        State next = lock(childSub, skillCode).after(correct);
        jdbc.sql("""
                UPDATE learner.skill_level SET level = ?, correct_streak = ?, wrong_streak = ?, hint_next = ?,
                  updated_at = now() WHERE child_sub = ? AND skill_code = ?
                """)
            .params(next.level(), next.correctStreak(), next.wrongStreak(), next.hintNext(), childSub, skillCode)
            .update();
        return next;
    }

    /** The current state, creating the level-1 row on first use; the row stays locked until the transaction ends. */
    private State lock(String childSub, String skillCode) {
        jdbc.sql("INSERT INTO learner.skill_level (child_sub, skill_code) VALUES (?, ?) ON CONFLICT DO NOTHING")
            .params(childSub, skillCode).update();
        return jdbc.sql("""
                SELECT level, correct_streak, wrong_streak, hint_next FROM learner.skill_level
                WHERE child_sub = ? AND skill_code = ? FOR UPDATE
                """).params(childSub, skillCode).query(State.class).single();
    }
}
