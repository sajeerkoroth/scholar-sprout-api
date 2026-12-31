package org.scholarstride.scholarsprout.reward;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The arithmetic of docs#158 and docs#160, with the design doc's own examples. */
class RewardRulesTest {

    @ParameterizedTest
    @CsvSource({
        "10, QAR, 1000, 10.00", "10, QAR, 640, 6.00", "10, QAR, 699, 6.00", "10, QAR, 99, 0.00",
        "200, INR, 640, 120.00", "5, USD, 640, 3.00", "5, USD, 700, 3.50", "7, QAR, 1000, 7.00"})
    void theAmountIsTheBudgetsShareRoundedDownToTheStep(BigDecimal budget, String currency, int points, BigDecimal amount) {
        assertThat(RewardRules.amount(budget, currency, points)).isEqualByComparingTo(amount);
    }

    @ParameterizedTest
    @CsvSource({
        "9, 10, 90, 100, 1.00",    // the same share as in practice
        "10, 10, 70, 100, 1.00",   // better than practice never pays more
        "5, 10, 95, 100, 0.53",    // the design doc's example: practice 95%, proof 50%
        "0, 10, 95, 100, 0.50",    // trying never pays less than skipping
        "8, 10, 0, 0, 0.80",       // no practice to compare with
        "12, 15, 0, 20, 0.80",     // nothing right without a hint in practice: the proof's own share
        "0, 15, 0, 20, 0.50"})     // the same, and nothing right in the proof
    void theFactorComparesTheProofWithPractice(int right, int questions, int unaided, int answers, BigDecimal factor) {
        assertThat(RewardRules.factor(right, questions, unaided, answers)).isEqualTo(factor);
    }

    @Test
    void pointsAboveTheWeeklyCapPayNothing() {
        assertThat(RewardRules.payable(1400, RewardRules.FULL)).isEqualTo(1000);
        assertThat(RewardRules.payable(1400, RewardRules.LOWEST_FACTOR)).isEqualTo(500);
        assertThat(RewardRules.payable(333, new BigDecimal("0.53"))).isEqualTo(176);
    }
}
