package org.scholarstride.scholarsprout.mastery;

import java.util.OptionalDouble;

/**
 * The mastery update rule (docs#33; DECISIONS, M4 mastery): an Elo rating per child and skill (and atom), rated
 * against the difficulty of the item answered, stored as a rating and shown on 0–100. Pure arithmetic, no state.
 * <ul>
 *   <li>Item rating: difficulty 1–5 maps to 800, 900, 1000, 1100, 1200. A new child or atom starts at 1000.</li>
 *   <li>Expected score: {@code 1 / (1 + 10^((item - rating) / 400))}; the update is {@code K × (score − expected)},
 *       so a correct answer on a hard item raises the rating more than one on an easy item.</li>
 *   <li>K starts at 96 and falls by 4 per counted answer down to 32, so the first answers move fast.</li>
 *   <li>An answer given after the hint (asked for or shown when the item opened) counts half (K × 0.5).</li>
 *   <li>An answer under 2 seconds (server-timed) does not count at all, like points (docs#15).</li>
 *   <li>Shown mastery: the chance, in percent, of answering a difficulty-5 item right. 80 is "mastered" (docs#34).</li>
 * </ul>
 */
public final class EloRule {

    public static final double START = 1000;
    static final double SCALE = 400;
    static final double ITEM_MID = 1000;
    static final double ITEM_STEP = 100;
    static final int MID_DIFFICULTY = 3;
    static final int TOP_DIFFICULTY = 5;
    static final double K_START = 96;
    static final double K_STEP = 4;
    static final double K_MIN = 32;
    static final double HINT_WEIGHT = 0.5;
    public static final long MIN_ANSWER_MS = 2000;

    private EloRule() {
    }

    /** The rating an item of this difficulty (1–5) is rated at. */
    static double itemRating(int difficulty) {
        return ITEM_MID + ITEM_STEP * (difficulty - MID_DIFFICULTY);
    }

    /** The chance a child with {@code rating} answers an item of {@code difficulty} right. */
    static double expected(double rating, int difficulty) {
        return 1.0 / (1.0 + Math.pow(10, (itemRating(difficulty) - rating) / SCALE));
    }

    /** K for the next answer, after {@code countedAttempts} counted answers. */
    static double k(int countedAttempts) {
        return Math.max(K_MIN, K_START - K_STEP * countedAttempts);
    }

    /** Whether an answer counts towards mastery at all. */
    public static boolean counts(long durationMs) {
        return durationMs >= MIN_ANSWER_MS;
    }

    /** The rating after one answer, or empty when the answer does not count (under 2 seconds). */
    public static OptionalDouble next(double rating, int countedAttempts, int difficulty, boolean correct,
                                      boolean hintUsed, long durationMs) {
        if (!counts(durationMs)) {
            return OptionalDouble.empty();
        }
        double weight = hintUsed ? HINT_WEIGHT : 1.0;
        double score = correct ? 1.0 : 0.0;
        return OptionalDouble.of(rating + weight * k(countedAttempts) * (score - expected(rating, difficulty)));
    }

    /** The rating shown on 0–100: the chance, in percent, of answering a hardest-level item right. */
    public static int display(double rating) {
        return (int) Math.round(100 * expected(rating, TOP_DIFFICULTY));
    }
}
