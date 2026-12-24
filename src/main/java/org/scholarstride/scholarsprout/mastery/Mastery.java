package org.scholarstride.scholarsprout.mastery;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalLong;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Elo mastery per child and skill, and per child, skill and atom (docs#33), stored in learner.skill_mastery and
 * learner.atom_mastery. The rule is {@link EloRule}; this service applies it inside the attempt's transaction.
 * The #14 working level (learner.skill_level) still sets item difficulty; mastery drives states (DECISIONS, M4).
 * Each row also carries its forgetting state ({@link Forgetting}, docs#34), timed on the server {@link Clock}.
 */
@Service
public class Mastery {

    /** Fluency looks at this many of the latest counted, correct, unhinted answers. */
    static final int FLUENCY_WINDOW = 10;

    /**
     * One stored rating, for a skill or for an atom on a skill ({@code atom} null for a skill row), with its
     * forgetting state (docs#34).
     */
    public record Rating(String skillCode, String atom, double rating, int attempts, Forgetting.Memory memory) {

        public int display() {
            return EloRule.display(rating);
        }

        public Forgetting.State state(Instant now) {
            return Forgetting.state(attempts > 0 ? memory : null, display(), now);
        }
    }

    private static final String COLUMNS = """
        rating, attempts, half_life_days, last_practised_at, review_passes, ever_mastered, rusty, relearning,
        review_answers, review_correct, review_slow
        """;

    private final JdbcClient jdbc;
    private final Clock clock;

    Mastery(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** The server time the rules run on: the real clock, a test clock, or the dev profile's offset clock. */
    public Instant now() {
        return clock.instant();
    }

    /**
     * Applies one graded answer to the skill rating and, when the item named one, to the atom rating, and moves
     * each one's forgetting state on (docs#34). Call once per new attempt, after the attempt row is written
     * (fluency reads it), never on a retried one. An answer under 2 seconds changes nothing.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String childSub, String skillCode, String atom, int difficulty, boolean correct,
                       boolean hintUsed, long durationMs) {
        if (!EloRule.counts(durationMs)) {
            return;
        }
        Timestamp now = Timestamp.from(clock.instant());
        boolean slow = correct && Forgetting.slow(skillCode, durationMs);
        boolean created = jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, last_practised_at) VALUES (?, ?, ?)
                ON CONFLICT DO NOTHING
                """).params(childSub, skillCode, now).update() > 0;
        Rating skill = jdbc.sql("SELECT skill_code, NULL AS atom, " + COLUMNS
                + " FROM learner.skill_mastery WHERE child_sub = ? AND skill_code = ? FOR UPDATE")
            .params(childSub, skillCode).query(Mastery::rating).single();
        double skillNext = next(skill, difficulty, correct, hintUsed, durationMs);
        Forgetting.Memory skillMemory = created || skill.attempts() == 0 ? Forgetting.Memory.first(clock.instant())
            : Forgetting.afterSkillAnswer(skill.memory(), clock.instant(), correct, slow, EloRule.display(skillNext));
        jdbc.sql("""
                UPDATE learner.skill_mastery SET rating = ?, attempts = attempts + 1,
                  median_answer_ms = coalesce((
                    SELECT percentile_cont(0.5) WITHIN GROUP (ORDER BY duration_ms)::bigint FROM (
                      SELECT duration_ms FROM learner.attempt
                      WHERE child_sub = ? AND skill_code = ? AND correct AND NOT advanced AND NOT hint_used AND duration_ms >= ?
                      ORDER BY answered_at DESC, id LIMIT ?) recent), median_answer_ms),
                """ + MEMORY_SET + " WHERE child_sub = ? AND skill_code = ?")
            .params(withMemory(List.of(skillNext, childSub, skillCode, EloRule.MIN_ANSWER_MS, FLUENCY_WINDOW),
                skillMemory, childSub, skillCode))
            .update();
        if (atom == null || atom.isBlank()) {
            return;
        }
        boolean atomCreated = jdbc.sql("""
                INSERT INTO learner.atom_mastery (child_sub, skill_code, atom, last_practised_at)
                VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING
                """).params(childSub, skillCode, atom, now).update() > 0;
        Rating atomRow = jdbc.sql("SELECT skill_code, atom, " + COLUMNS
                + " FROM learner.atom_mastery WHERE child_sub = ? AND skill_code = ? AND atom = ? FOR UPDATE")
            .params(childSub, skillCode, atom).query(Mastery::rating).single();
        double atomNext = next(atomRow, difficulty, correct, hintUsed, durationMs);
        Forgetting.Memory atomMemory = atomCreated || atomRow.attempts() == 0
            ? Forgetting.Memory.first(clock.instant())
            : Forgetting.afterAtomAnswer(atomRow.memory(), clock.instant(), correct, slow, EloRule.display(atomNext));
        jdbc.sql("""
                UPDATE learner.atom_mastery SET rating = ?, attempts = attempts + 1,
                  median_answer_ms = coalesce((
                    SELECT percentile_cont(0.5) WITHIN GROUP (ORDER BY duration_ms)::bigint FROM (
                      SELECT duration_ms FROM learner.attempt
                      WHERE child_sub = ? AND skill_code = ? AND atom = ? AND correct AND NOT advanced AND NOT hint_used
                        AND duration_ms >= ?
                      ORDER BY answered_at DESC, id LIMIT ?) recent), median_answer_ms),
                """ + MEMORY_SET + " WHERE child_sub = ? AND skill_code = ? AND atom = ?")
            .params(withMemory(List.of(atomNext, childSub, skillCode, atom, EloRule.MIN_ANSWER_MS, FLUENCY_WINDOW),
                atomMemory, childSub, skillCode, atom))
            .update();
    }

    /**
     * Applies one right answer to an advanced question (docs#131): it raises the skill rating as a top-difficulty answer
     * does and leaves the review schedule, the atoms and the median answer time alone. A skill never practised before
     * starts its schedule here. Wrong advanced answers change nothing, so there is no call for them.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordAdvancedRight(String childSub, String skillCode, boolean hintUsed, long durationMs) {
        if (!EloRule.counts(durationMs)) {
            return;
        }
        Timestamp now = Timestamp.from(clock.instant());
        jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, last_practised_at) VALUES (?, ?, ?)
                ON CONFLICT DO NOTHING
                """).params(childSub, skillCode, now).update();
        Rating skill = jdbc.sql("SELECT skill_code, NULL AS atom, " + COLUMNS
                + " FROM learner.skill_mastery WHERE child_sub = ? AND skill_code = ? FOR UPDATE")
            .params(childSub, skillCode).query(Mastery::rating).single();
        double next = next(skill, EloRule.TOP_DIFFICULTY, true, hintUsed, durationMs);
        Forgetting.Memory memory = skill.attempts() == 0 ? Forgetting.Memory.first(clock.instant()) : skill.memory();
        jdbc.sql("UPDATE learner.skill_mastery SET rating = ?, attempts = attempts + 1," + MEMORY_SET
                + " WHERE child_sub = ? AND skill_code = ?")
            .params(withMemory(List.of(next), memory, childSub, skillCode)).update();
    }

    /** The child's skill ratings, sorted by skill code. */
    public List<Rating> skills(String childSub) {
        return jdbc.sql("SELECT skill_code, NULL AS atom, " + COLUMNS
                + " FROM learner.skill_mastery WHERE child_sub = ? ORDER BY skill_code")
            .param(childSub).query(Mastery::rating).list();
    }

    /** The middle of the child's median answer times on these skills, or on every skill when they have none there. */
    public OptionalLong medianAnswerMs(String childSub, Collection<String> skills) {
        Long median = jdbc.sql("""
                SELECT coalesce(
                  percentile_cont(0.5) WITHIN GROUP (ORDER BY median_answer_ms) FILTER (WHERE skill_code IN (:skills)),
                  percentile_cont(0.5) WITHIN GROUP (ORDER BY median_answer_ms))::bigint AS median
                FROM learner.skill_mastery WHERE child_sub = :child AND median_answer_ms IS NOT NULL
                """).param("skills", skills).param("child", childSub)
            .query((rs, i) -> rs.getObject("median", Long.class)).list().getFirst();
        return median == null ? OptionalLong.empty() : OptionalLong.of(median);
    }

    /** The child's atom ratings, sorted by skill code, then atom. */
    public List<Rating> atoms(String childSub) {
        return jdbc.sql("SELECT skill_code, atom, " + COLUMNS
                + " FROM learner.atom_mastery WHERE child_sub = ? ORDER BY skill_code, atom")
            .param(childSub).query(Mastery::rating).list();
    }

    private static final String MEMORY_SET = """
          half_life_days = ?, last_practised_at = ?, review_passes = ?, ever_mastered = ?, rusty = ?,
          relearning = ?, review_answers = ?, review_correct = ?, review_slow = ?
        """;

    private static Object[] withMemory(List<Object> before, Forgetting.Memory m, Object... after) {
        List<Object> all = new ArrayList<>(before);
        all.addAll(List.of(m.halfLifeDays(), Timestamp.from(m.lastPractisedAt()), m.reviewPasses(),
            m.everMastered(), m.rusty(), m.relearning(), m.reviewAnswers(), m.reviewCorrect(), m.reviewSlow()));
        all.addAll(List.of(after));
        return all.toArray();
    }

    private static Rating rating(ResultSet rs, int row) throws SQLException {
        Forgetting.Memory memory = new Forgetting.Memory(rs.getDouble("half_life_days"),
            rs.getTimestamp("last_practised_at").toInstant(), rs.getInt("review_passes"),
            rs.getBoolean("ever_mastered"), rs.getBoolean("rusty"), rs.getBoolean("relearning"),
            rs.getInt("review_answers"), rs.getInt("review_correct"), rs.getInt("review_slow"));
        return new Rating(rs.getString("skill_code"), rs.getString("atom"), rs.getDouble("rating"),
            rs.getInt("attempts"), memory);
    }

    private static double next(Rating r, int difficulty, boolean correct, boolean hintUsed, long durationMs) {
        OptionalDouble next = EloRule.next(r.rating(), r.attempts(), difficulty, correct, hintUsed, durationMs);
        return next.orElseThrow();
    }
}
