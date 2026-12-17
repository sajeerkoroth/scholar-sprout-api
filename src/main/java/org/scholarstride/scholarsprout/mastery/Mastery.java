package org.scholarstride.scholarsprout.mastery;

import java.util.List;
import java.util.OptionalDouble;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Elo mastery per child and skill, and per child, skill and atom (docs#33), stored in learner.skill_mastery and
 * learner.atom_mastery. The rule is {@link EloRule}; this service applies it inside the attempt's transaction.
 * The #14 working level (learner.skill_level) still sets item difficulty; mastery drives states (DECISIONS, M4).
 */
@Service
public class Mastery {

    /** Fluency looks at this many of the latest counted, correct, unhinted answers. */
    static final int FLUENCY_WINDOW = 10;

    /** One stored rating, for a skill or for an atom on a skill ({@code atom} null for a skill row). */
    public record Rating(String skillCode, String atom, double rating, int attempts) {

        public int display() {
            return EloRule.display(rating);
        }
    }

    private final JdbcClient jdbc;

    Mastery(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Applies one graded answer to the skill rating and, when the item named one, to the atom rating. Call once per
     * new attempt, after the attempt row is written (fluency reads it), never on a retried one. An answer under
     * 2 seconds changes nothing.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String childSub, String skillCode, String atom, int difficulty, boolean correct,
                       boolean hintUsed, long durationMs) {
        if (!EloRule.counts(durationMs)) {
            return;
        }
        jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, last_practised_at) VALUES (?, ?, now())
                ON CONFLICT DO NOTHING
                """).params(childSub, skillCode).update();
        Rating skill = jdbc.sql("""
                SELECT skill_code, NULL AS atom, rating, attempts FROM learner.skill_mastery
                WHERE child_sub = ? AND skill_code = ? FOR UPDATE
                """).params(childSub, skillCode).query(Rating.class).single();
        double skillNext = next(skill, difficulty, correct, hintUsed, durationMs);
        jdbc.sql("""
                UPDATE learner.skill_mastery SET rating = ?, attempts = attempts + 1, last_practised_at = now(),
                  median_answer_ms = coalesce((
                    SELECT percentile_cont(0.5) WITHIN GROUP (ORDER BY duration_ms)::bigint FROM (
                      SELECT duration_ms FROM learner.attempt
                      WHERE child_sub = ? AND skill_code = ? AND correct AND NOT hint_used AND duration_ms >= ?
                      ORDER BY answered_at DESC, id LIMIT ?) recent), median_answer_ms)
                WHERE child_sub = ? AND skill_code = ?
                """)
            .params(skillNext, childSub, skillCode, EloRule.MIN_ANSWER_MS, FLUENCY_WINDOW, childSub, skillCode)
            .update();
        if (atom == null || atom.isBlank()) {
            return;
        }
        jdbc.sql("""
                INSERT INTO learner.atom_mastery (child_sub, skill_code, atom, last_practised_at)
                VALUES (?, ?, ?, now()) ON CONFLICT DO NOTHING
                """).params(childSub, skillCode, atom).update();
        Rating atomRow = jdbc.sql("""
                SELECT skill_code, atom, rating, attempts FROM learner.atom_mastery
                WHERE child_sub = ? AND skill_code = ? AND atom = ? FOR UPDATE
                """).params(childSub, skillCode, atom).query(Rating.class).single();
        double atomNext = next(atomRow, difficulty, correct, hintUsed, durationMs);
        jdbc.sql("""
                UPDATE learner.atom_mastery SET rating = ?, attempts = attempts + 1, last_practised_at = now(),
                  median_answer_ms = coalesce((
                    SELECT percentile_cont(0.5) WITHIN GROUP (ORDER BY duration_ms)::bigint FROM (
                      SELECT duration_ms FROM learner.attempt
                      WHERE child_sub = ? AND skill_code = ? AND atom = ? AND correct AND NOT hint_used
                        AND duration_ms >= ?
                      ORDER BY answered_at DESC, id LIMIT ?) recent), median_answer_ms)
                WHERE child_sub = ? AND skill_code = ? AND atom = ?
                """)
            .params(atomNext, childSub, skillCode, atom, EloRule.MIN_ANSWER_MS, FLUENCY_WINDOW, childSub, skillCode,
                atom)
            .update();
    }

    /** The child's skill ratings, sorted by skill code. */
    public List<Rating> skills(String childSub) {
        return jdbc.sql("""
                SELECT skill_code, NULL AS atom, rating, attempts FROM learner.skill_mastery
                WHERE child_sub = ? ORDER BY skill_code
                """).param(childSub).query(Rating.class).list();
    }

    /** The child's atom ratings, sorted by skill code, then atom. */
    public List<Rating> atoms(String childSub) {
        return jdbc.sql("""
                SELECT skill_code, atom, rating, attempts FROM learner.atom_mastery
                WHERE child_sub = ? ORDER BY skill_code, atom
                """).param(childSub).query(Rating.class).list();
    }

    private static double next(Rating r, int difficulty, boolean correct, boolean hintUsed, long durationMs) {
        OptionalDouble next = EloRule.next(r.rating(), r.attempts(), difficulty, correct, hintUsed, durationMs);
        return next.orElseThrow();
    }
}
