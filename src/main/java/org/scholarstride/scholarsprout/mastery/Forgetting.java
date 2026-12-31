package org.scholarstride.scholarsprout.mastery;

import java.time.Duration;
import java.time.Instant;

/**
 * The forgetting model (docs#34; design doc, "Retention and forgetting"). Pure arithmetic on server time, no state.
 * <ul>
 *   <li>Recall chance today: {@code 2^(−days since last practised ÷ half-life)}. A skill or atom is due for review
 *       when it falls to 50%, so the next review date is last practised + half-life.</li>
 *   <li>The first counted answer sets the half-life to {@value #FIRST_HALF_LIFE_DAYS} days. A passed review
 *       multiplies it by {@value #CORRECT_FACTOR}, or by {@value #SLOW_FACTOR} when correct but slow (slower than the
 *       skill's target: fading); a failed review divides it by {@value #WRONG_DIVISOR} and makes the skill Rusty.
 *       One fact answered right on every review comes back after about 1, 3, 8, 19, 47 and 117 days (the design's
 *       "about day 1, 3, 8, 20, 50, 120").</li>
 *   <li>Practice before the due date resets "last practised" but does not grow the half-life.</li>
 *   <li>A review is the first answers given once due (or at any time while Rusty or Relearning): one answer for
 *       an atom, {@value #SKILL_REVIEW_ITEMS} for a skill, of which {@value #SKILL_REVIEW_PASS} must be right.</li>
 *   <li>Mastered: mastery 80+ at each of {@value #MASTERED_REVIEWS} passed reviews in a row. Once mastered, a skill
 *       past its review date is Due. A Rusty skill that fails its review again is Relearning; a passed review clears
 *       both.</li>
 * </ul>
 */
public final class Forgetting {

    static final double FIRST_HALF_LIFE_DAYS = 1.2;
    static final double CORRECT_FACTOR = 2.5;
    static final double SLOW_FACTOR = 1.5;
    static final double WRONG_DIVISOR = 3;
    static final double MIN_HALF_LIFE_DAYS = 0.5;
    static final double MAX_HALF_LIFE_DAYS = 365;
    public static final int SKILL_REVIEW_ITEMS = 3;
    static final int SKILL_REVIEW_PASS = 2;
    public static final int MASTERED = 80;
    static final int MASTERED_REVIEWS = 2;
    /** Fluency targets until content carries one per skill, server-timed. Science has whole sentences to read (docs#176). */
    static final long MATHS_TARGET_MS = 6_000;
    static final long ENGLISH_TARGET_MS = 15_000;
    static final long SCIENCE_TARGET_MS = 20_000;
    private static final double DAY_MS = Duration.ofDays(1).toMillis();

    /** Matches {@code MasteryState} in the OpenAPI contract. */
    public enum State { NEW, LEARNING, MASTERED, DUE, RUSTY, RELEARNING }

    /**
     * The forgetting part of one stored rating row.
     *
     * @param reviewAnswers answers given so far in an open review (0 when none is open); likewise the two counts
     */
    public record Memory(double halfLifeDays, Instant lastPractisedAt, int reviewPasses, boolean everMastered,
                         boolean rusty, boolean relearning, int reviewAnswers, int reviewCorrect, int reviewSlow) {

        /** The memory after the first counted answer. */
        public static Memory first(Instant now) {
            return new Memory(FIRST_HALF_LIFE_DAYS, now, 0, false, false, false, 0, 0, 0);
        }

        public Instant dueAt() {
            return lastPractisedAt.plusMillis(Math.round(halfLifeDays * DAY_MS));
        }

        /** The recall chance 0–1 at {@code now}. */
        public double recall(Instant now) {
            double days = Math.max(0, Duration.between(lastPractisedAt, now).toMillis()) / DAY_MS;
            return Math.pow(2, -days / halfLifeDays);
        }

        boolean isDue(Instant now) {
            return !now.isBefore(dueAt());
        }

        /** Whether an answer at {@code now} belongs to a review. */
        boolean reviewing(Instant now) {
            return reviewAnswers > 0 || rusty || relearning || isDue(now);
        }
    }

    private Forgetting() {
    }

    /** Whether a correct answer took longer than the skill's fluency target. */
    public static boolean slow(String skillCode, long durationMs) {
        long target = skillCode.startsWith("S.") ? SCIENCE_TARGET_MS
            : skillCode.startsWith("E.") ? ENGLISH_TARGET_MS : MATHS_TARGET_MS;
        return durationMs > target;
    }

    /** A skill's memory after one counted answer; {@code masteryAfter} is the shown mastery after this answer. */
    public static Memory afterSkillAnswer(Memory m, Instant now, boolean correct, boolean slow, int masteryAfter) {
        return after(m, now, correct, slow, masteryAfter, SKILL_REVIEW_ITEMS, SKILL_REVIEW_PASS);
    }

    /** An atom's memory after one counted answer: every review is a single answer. */
    public static Memory afterAtomAnswer(Memory m, Instant now, boolean correct, boolean slow, int masteryAfter) {
        return after(m, now, correct, slow, masteryAfter, 1, 1);
    }

    private static Memory after(Memory m, Instant now, boolean correct, boolean slow, int masteryAfter,
                                int reviewItems, int reviewPass) {
        if (!m.reviewing(now)) {
            return new Memory(m.halfLifeDays(), now, m.reviewPasses(), m.everMastered(), false, false, 0, 0, 0);
        }
        int answers = m.reviewAnswers() + 1;
        int right = m.reviewCorrect() + (correct ? 1 : 0);
        int slowRight = m.reviewSlow() + (correct && slow ? 1 : 0);
        if (answers < reviewItems) {
            return new Memory(m.halfLifeDays(), now, m.reviewPasses(), m.everMastered(), m.rusty(), m.relearning(),
                answers, right, slowRight);
        }
        if (right >= reviewPass) {
            // Most of the right answers slow: the skill is fading, so it comes back sooner.
            double factor = slowRight * 2 > right ? SLOW_FACTOR : CORRECT_FACTOR;
            int passes = masteryAfter >= MASTERED ? m.reviewPasses() + 1 : 0;
            boolean mastered = m.everMastered() || passes >= MASTERED_REVIEWS;
            return new Memory(clamp(m.halfLifeDays() * factor), now, passes, mastered, false, false, 0, 0, 0);
        }
        boolean again = m.rusty() || m.relearning();
        return new Memory(clamp(m.halfLifeDays() / WRONG_DIVISOR), now, 0, m.everMastered(), !again, again, 0, 0, 0);
    }

    /** The state shown for a rating row; {@code m} is null before the first counted answer. */
    public static State state(Memory m, int mastery, Instant now) {
        if (m == null) {
            return State.NEW;
        }
        if (m.relearning()) {
            return State.RELEARNING;
        }
        if (m.rusty()) {
            return State.RUSTY;
        }
        // A review once started stays Due until its answers are all in.
        if (m.isDue(now) || m.reviewAnswers() > 0) {
            return m.everMastered() ? State.DUE : State.LEARNING;
        }
        return m.reviewPasses() >= MASTERED_REVIEWS && mastery >= MASTERED ? State.MASTERED : State.LEARNING;
    }

    private static double clamp(double halfLifeDays) {
        return Math.min(MAX_HALF_LIFE_DAYS, Math.max(MIN_HALF_LIFE_DAYS, halfLifeDays));
    }
}
