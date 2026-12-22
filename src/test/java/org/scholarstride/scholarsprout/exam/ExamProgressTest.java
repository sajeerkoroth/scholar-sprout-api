package org.scholarstride.scholarsprout.exam;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.scholarstride.scholarsprout.exam.ExamProgress.Standing;
import org.scholarstride.scholarsprout.mastery.Forgetting.State;

class ExamProgressTest {

    @ParameterizedTest
    @CsvSource({"NEW,24,0", "LEARNING,40,40", "LEARNING,100,99", "RUSTY,90,50", "RUSTY,30,30", "RELEARNING,90,50",
        "MASTERED,80,100", "DUE,85,100"})
    void aSkillCountsByItsState(State state, int mastery, int percent) {
        assertThat(ExamProgress.of(List.of(new Standing(state, mastery)))).isEqualTo(percent);
    }

    @Test
    void theAverageIsRoundedDownSoOnlyFullMasteryIs100() {
        Standing mastered = new Standing(State.MASTERED, 90);
        assertThat(ExamProgress.of(List.of(mastered, new Standing(State.LEARNING, 99)))).isEqualTo(99);
        assertThat(ExamProgress.of(Collections.nCopies(3, mastered))).isEqualTo(100);
    }

    @Test
    void noSkillsMeansNoProgressRatherThanZero() {
        assertThat(ExamProgress.of(List.of())).isNull();
    }
}
