package org.scholarstride.scholarsprout.exam;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;

/**
 * The pace of an exam's plan and the risk wording for the parent (docs#65). The days run from when the subject joined
 * the season to its exam: learning first, then revision. Tracking only: it never blocks anything. Pure arithmetic.
 */
public final class ExamPace {

    /** The share of the days, at the end, kept for revision. */
    public static final int REVISION_PERCENT = 30;
    /** How far below the pace a subject may be before it is behind. */
    static final int BEHIND_MARGIN = 10;
    /** The progress a chapter needs once revision has started. */
    static final int READY_PROGRESS = 80;

    private ExamPace() {
    }

    /** Days at the end of a plan of {@code total} days that revise; the exam eve is the last of them. */
    public static long revisionDays(long total) {
        return Math.max(1, total * REVISION_PERCENT / 100);
    }

    /** The average progress that is on pace on {@code today}: 0 on the first day, 100 once revision starts. */
    static double expected(LocalDate from, LocalDate examDate, LocalDate today) {
        long total = ChronoUnit.DAYS.between(from, examDate);
        long learning = total - revisionDays(total);
        long gone = ChronoUnit.DAYS.between(from, today);
        return gone <= 0 ? 0 : gone >= learning ? 100 : 100.0 * gone / learning;
    }

    /** Whether the chapters' average is well below the pace; {@code progress} is not empty. */
    static boolean behind(Collection<Integer> progress, LocalDate from, LocalDate examDate, LocalDate today) {
        double average = progress.stream().mapToInt(Integer::intValue).average().orElseThrow();
        return average < expected(from, examDate, today) - BEHIND_MARGIN;
    }

    static boolean notReady(int progress, LocalDate from, LocalDate examDate, LocalDate today) {
        boolean revising = ChronoUnit.DAYS.between(today, examDate)
            <= revisionDays(ChronoUnit.DAYS.between(from, examDate));
        return revising && progress < READY_PROGRESS;
    }
}
