package org.scholarstride.scholarsprout.mastery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.mastery.Forgetting.Memory;
import org.scholarstride.scholarsprout.mastery.Forgetting.State;

/** The forgetting model (docs#34) on its own: spacing, states and fading. */
class ForgettingTest {

    static final Instant DAY0 = Instant.parse("2026-12-01T06:00:00Z");
    static final String MUL = "M.MUL.FACTS.6-9";

    static Instant day(double d) {
        return DAY0.plusMillis(Math.round(d * Duration.ofDays(1).toMillis()));
    }

    static double days(Instant from, Instant to) {
        return Duration.between(from, to).toMillis() / (double) Duration.ofDays(1).toMillis();
    }

    @Test
    void oneFactAnsweredRightOnEveryReviewFollowsTheDesignSpacing() {
        Memory m = Memory.first(DAY0);
        List<Double> intervals = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Instant review = m.dueAt();
            intervals.add(days(m.lastPractisedAt(), review));
            m = Forgetting.afterAtomAnswer(m, review, true, false, 90);
        }
        double[] design = {1, 3, 8, 20, 50, 120};
        for (int i = 0; i < design.length; i++) {
            assertThat(intervals.get(i)).as("interval %d", i + 1).isCloseTo(design[i], within(design[i] * 0.2));
        }
    }

    @Test
    void recallIsHalfAtTheReviewDate() {
        Memory m = Memory.first(DAY0);
        assertThat(m.recall(DAY0)).isEqualTo(1.0);
        assertThat(m.recall(m.dueAt())).isCloseTo(0.5, within(1e-6));
        assertThat(m.recall(day(10))).isLessThan(0.01);
    }

    @Test
    void practiceBeforeTheDueDateDoesNotGrowTheHalfLife() {
        Memory m = Memory.first(DAY0);
        m = Forgetting.afterAtomAnswer(m, day(0.5), true, false, 90);
        assertThat(m.halfLifeDays()).isEqualTo(Forgetting.FIRST_HALF_LIFE_DAYS);
        assertThat(m.lastPractisedAt()).isEqualTo(day(0.5));
    }

    /** A skill whose 3-answer reviews were passed at 80+ twice: mastered. */
    static Memory masteredSkill() {
        Memory m = Memory.first(DAY0);
        for (int review = 0; review < 2; review++) {
            Instant at = m.dueAt();
            for (int i = 0; i < Forgetting.SKILL_REVIEW_ITEMS; i++) {
                m = Forgetting.afterSkillAnswer(m, at.plusSeconds(10L * i), true, false, 85);
            }
        }
        return m;
    }

    @Test
    void aSkillIsMasteredAfterTwoPassedReviewsAt80Plus() {
        Memory m = masteredSkill();
        assertThat(m.reviewPasses()).isEqualTo(2);
        assertThat(m.everMastered()).isTrue();
        assertThat(Forgetting.state(m, 85, m.lastPractisedAt())).isEqualTo(State.MASTERED);
        // Under 80 shown is not mastered, even after the reviews.
        assertThat(Forgetting.state(m, 79, m.lastPractisedAt())).isEqualTo(State.LEARNING);
        // A review passed under 80 starts the count again.
        Memory low = Memory.first(DAY0);
        for (int i = 0; i < 3; i++) {
            low = Forgetting.afterSkillAnswer(low, low.reviewAnswers() == 0 ? low.dueAt() : low.lastPractisedAt(),
                true, false, 60);
        }
        assertThat(low.reviewPasses()).isZero();
    }

    @Test
    void aSkillLeftAloneTurnsDueThenRustyWhenItsReviewIsFailed() {
        Memory m = masteredSkill();
        Instant due = m.dueAt();
        assertThat(Forgetting.state(m, 85, due.minusSeconds(60))).isEqualTo(State.MASTERED);
        assertThat(Forgetting.state(m, 85, due)).isEqualTo(State.DUE);
        assertThat(Forgetting.state(m, 85, due.plus(Duration.ofDays(30)))).isEqualTo(State.DUE);

        double halfLife = m.halfLifeDays();
        Instant at = due.plus(Duration.ofDays(2));
        m = Forgetting.afterSkillAnswer(m, at, false, false, 70);
        assertThat(Forgetting.state(m, 70, at)).as("one answer into the review").isEqualTo(State.DUE);
        m = Forgetting.afterSkillAnswer(m, at.plusSeconds(10), false, false, 65);
        m = Forgetting.afterSkillAnswer(m, at.plusSeconds(20), true, false, 66);
        assertThat(Forgetting.state(m, 66, at.plusSeconds(20))).isEqualTo(State.RUSTY);
        assertThat(m.halfLifeDays()).isCloseTo(halfLife / 3, within(1e-9));
        assertThat(m.reviewPasses()).isZero();
    }

    @Test
    void aRustySkillThatFailsAgainIsRelearningAndAPassedReviewClearsIt() {
        Memory m = masteredSkill();
        Instant at = m.dueAt();
        for (int i = 0; i < 3; i++) {
            m = Forgetting.afterSkillAnswer(m, at.plusSeconds(i), false, false, 60);
        }
        assertThat(m.rusty()).isTrue();
        // Rusty: the next answers are a review straight away (the refresher), not after the due date.
        for (int i = 0; i < 3; i++) {
            m = Forgetting.afterSkillAnswer(m, at.plusSeconds(100 + i), false, false, 55);
        }
        assertThat(Forgetting.state(m, 55, at.plusSeconds(102))).isEqualTo(State.RELEARNING);
        for (int i = 0; i < 3; i++) {
            m = Forgetting.afterSkillAnswer(m, at.plusSeconds(200 + i), true, false, 62);
        }
        assertThat(m.rusty()).isFalse();
        assertThat(m.relearning()).isFalse();
        assertThat(Forgetting.state(m, 62, at.plusSeconds(202))).isEqualTo(State.LEARNING);
    }

    @Test
    void correctButSlowCountsAsFading() {
        Memory fast = Forgetting.afterAtomAnswer(Memory.first(DAY0), Memory.first(DAY0).dueAt(), true, false, 90);
        Memory slow = Forgetting.afterAtomAnswer(Memory.first(DAY0), Memory.first(DAY0).dueAt(), true, true, 90);
        assertThat(slow.halfLifeDays()).isLessThan(fast.halfLifeDays());
        assertThat(slow.halfLifeDays()).isCloseTo(Forgetting.FIRST_HALF_LIFE_DAYS * 1.5, within(1e-9));
        Instant later = fast.lastPractisedAt().plus(Duration.ofDays(2));
        assertThat(slow.recall(later)).isLessThan(fast.recall(later));
        assertThat(slow.dueAt()).isBefore(fast.dueAt());

        assertThat(Forgetting.slow(MUL, 6_001)).isTrue();
        assertThat(Forgetting.slow(MUL, 4_000)).isFalse();
        assertThat(Forgetting.slow("E.SPELL.AI_AY", 10_000)).isFalse();
        assertThat(Forgetting.slow("E.SPELL.AI_AY", 15_001)).isTrue();
        assertThat(Forgetting.slow("S.MAT.WATER", 20_000)).isFalse();
        assertThat(Forgetting.slow("S.MAT.WATER", 20_001)).isTrue();
    }

    @Test
    void aNewSkillIsNewAndAPractisedOneIsLearning() {
        assertThat(Forgetting.state(null, 24, DAY0)).isEqualTo(State.NEW);
        Memory m = Memory.first(DAY0);
        assertThat(Forgetting.state(m, 30, DAY0)).isEqualTo(State.LEARNING);
        // Never mastered: past its review date it is still LEARNING (in progress), not DUE.
        assertThat(Forgetting.state(m, 30, day(5))).isEqualTo(State.LEARNING);
    }
}
