package org.scholarstride.scholarsprout.exam;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** A 20-day plan: 14 learning days, then 6 of revision. */
class ExamPaceTest {

    static final LocalDate FROM = LocalDate.of(2026, 12, 1);
    static final LocalDate EXAM = FROM.plusDays(20);

    @ParameterizedTest
    @CsvSource({"0,0,false", "1,0,false", "2,0,true", "7,39,true", "7,40,false", "14,89,true", "14,90,false",
        "20,89,true"})
    void behindIsMoreThanTenPointsUnderThePace(int day, int progress, boolean behind) {
        assertThat(ExamPace.behind(List.of(progress), FROM, EXAM, FROM.plusDays(day))).isEqualTo(behind);
    }

    @ParameterizedTest
    @CsvSource({"13,0,false", "14,79,true", "14,80,false", "20,79,true"})
    void notReadyStartsWithRevision(int day, int progress, boolean notReady) {
        assertThat(ExamPace.notReady(progress, FROM, EXAM, FROM.plusDays(day))).isEqualTo(notReady);
    }

    @ParameterizedTest
    @CsvSource({"0,0,false,true", "1,0,false,true", "1,1,true,true"})
    void shortPlans(int total, int day, boolean behind, boolean notReady) {
        LocalDate exam = FROM.plusDays(total);
        assertThat(ExamPace.behind(List.of(0), FROM, exam, FROM.plusDays(day))).isEqualTo(behind);
        assertThat(ExamPace.notReady(0, FROM, exam, FROM.plusDays(day))).isEqualTo(notReady);
    }
}
