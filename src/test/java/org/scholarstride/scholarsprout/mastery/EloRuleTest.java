package org.scholarstride.scholarsprout.mastery;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The mastery update rule (docs#33), without a database. */
class EloRuleTest {

    static final long THINK = 5_000;

    static double gain(double rating, int attempts, int difficulty, boolean correct, boolean hint, long ms) {
        return EloRule.next(rating, attempts, difficulty, correct, hint, ms).orElseThrow() - rating;
    }

    @Test
    void aCorrectAnswerOnAHardItemRaisesMoreThanOnAnEasyOne() {
        double hard = gain(EloRule.START, 0, 5, true, false, THINK);
        double easy = gain(EloRule.START, 0, 1, true, false, THINK);
        assertThat(easy).isPositive();
        assertThat(hard).isGreaterThan(easy);
    }

    @Test
    void aWrongAnswerOnAnEasyItemLowersMoreThanOnAHardOne() {
        double easy = gain(EloRule.START, 0, 1, false, false, THINK);
        double hard = gain(EloRule.START, 0, 5, false, false, THINK);
        assertThat(hard).isNegative();
        assertThat(easy).isLessThan(hard);
    }

    @Test
    void answersAfterTheHintCountForLess() {
        double plain = gain(EloRule.START, 0, 3, true, false, THINK);
        double hinted = gain(EloRule.START, 0, 3, true, true, THINK);
        assertThat(hinted).isPositive().isLessThan(plain);
        assertThat(Math.abs(gain(EloRule.START, 0, 3, false, true, THINK)))
            .isLessThan(Math.abs(gain(EloRule.START, 0, 3, false, false, THINK)));
    }

    @Test
    void answersUnderTwoSecondsDoNotCount() {
        assertThat(EloRule.next(EloRule.START, 0, 3, true, false, 1_999)).isEmpty();
        assertThat(EloRule.next(EloRule.START, 0, 3, false, false, 0)).isEmpty();
        assertThat(EloRule.next(EloRule.START, 0, 3, true, false, 2_000)).isPresent();
    }

    @Test
    void earlyAnswersMoveFasterThanLaterOnes() {
        assertThat(gain(EloRule.START, 0, 3, true, false, THINK))
            .isGreaterThan(gain(EloRule.START, 50, 3, true, false, THINK));
        assertThat(EloRule.k(1_000)).isEqualTo(EloRule.K_MIN);
    }

    @Test
    void displayIsTheChanceOfAHardestItemOnZeroToHundred() {
        assertThat(EloRule.display(EloRule.START)).isEqualTo(24);
        assertThat(EloRule.display(EloRule.itemRating(5))).isEqualTo(50);
        assertThat(EloRule.display(-10_000)).isZero();
        assertThat(EloRule.display(10_000)).isEqualTo(100);
        // A child who keeps answering hard items right climbs past 80, and never past 100.
        double r = EloRule.START;
        for (int i = 0; i < 40; i++) {
            r = EloRule.next(r, i, 5, true, false, THINK).orElseThrow();
        }
        assertThat(EloRule.display(r)).isBetween(80, 100);
    }
}
