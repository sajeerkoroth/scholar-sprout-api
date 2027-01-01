package org.scholarstride.scholarsprout.reward;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

import org.scholarstride.scholarsprout.points.Points;

/** The arithmetic of a reward week (docs#158, docs#160; design doc, "Weekly real reward" and "Weekly Proof Round"). */
final class RewardRules {

    /** Amounts are rounded down to a multiple of the currency's step. */
    static final Map<String, BigDecimal> CURRENCY_STEP;

    static {
        Map<String, BigDecimal> steps = new LinkedHashMap<>();
        steps.put("QAR", new BigDecimal("1.00"));
        steps.put("INR", new BigDecimal("10.00"));
        steps.put("USD", new BigDecimal("0.50"));
        CURRENCY_STEP = java.util.Collections.unmodifiableMap(steps);
    }

    /** The factor of a Proof Round not taken; also the lowest one, so trying never pays less than skipping. */
    static final BigDecimal LOWEST_FACTOR = new BigDecimal("0.50");
    static final BigDecimal FULL = new BigDecimal("1.00");

    private RewardRules() {
    }

    /**
     * How much of the week's points the Proof Round confirms: its share of right answers divided by the share right in the
     * week's practice, from 0.50 to 1.00. When practice has no right answer without a hint to compare with, the Proof
     * Round's own share.
     */
    static BigDecimal factor(int right, int questions, int practiceRight, int practiceAnswers) {
        BigDecimal ratio = practiceRight == 0
            ? BigDecimal.valueOf(right).divide(BigDecimal.valueOf(questions), 2, RoundingMode.HALF_UP)
            : BigDecimal.valueOf((long) right * practiceAnswers)
                .divide(BigDecimal.valueOf((long) questions * practiceRight), 2, RoundingMode.HALF_UP);
        return ratio.max(LOWEST_FACTOR).min(FULL);
    }

    /** Points above the weekly cap pay nothing. */
    static int payable(int points, BigDecimal factor) {
        return BigDecimal.valueOf(Math.min(points, Points.WEEKLY_CAP)).multiply(factor)
            .setScale(0, RoundingMode.DOWN).intValueExact();
    }

    static BigDecimal amount(BigDecimal weeklyBudget, String currency, int payablePoints) {
        BigDecimal step = CURRENCY_STEP.get(currency);
        return weeklyBudget.multiply(BigDecimal.valueOf(payablePoints))
            .divide(step.multiply(BigDecimal.valueOf(Points.WEEKLY_CAP)), 0, RoundingMode.DOWN).multiply(step);
    }

    static boolean wholeSteps(BigDecimal amount, String currency) {
        return amount.remainder(CURRENCY_STEP.get(currency)).signum() == 0;
    }
}
