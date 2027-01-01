package org.scholarstride.scholarsprout.points;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Points v1 (docs#15), from the design doc's points table and guardrails. The only place that knows the rules.
 * <ul>
 *   <li>Correct without the hint: 3, or 4 on a review item (a due review, a Rusty refresher or a hidden check; docs#35).
 *       Correct after the hint (asked for, or shown when the item opened): 1. Wrong: 0.</li>
 *   <li>An answer under 2 seconds (server-timed) earns 0.</li>
 *   <li>After 3 wrong answers in a row on a skill (hinted ones count), that skill's answers earn 0 until the child
 *       uses the hint on one; that answer earns as usual. Kept per child and skill in learner.points_guard, across
 *       sessions, so starting a new session does not reset it.</li>
 *   <li>A completed Daily Mix: 30, once per Asia/Qatar day per child (docs#16).</li>
 *   <li>An exam prepared on schedule: 50, once per exam (docs#64; ExamSeasons decides when).</li>
 *   <li>A chapter mission completed for the first time: 15 (docs#106; Missions decides when).</li>
 *   <li>At most 200 a day on the Asia/Qatar calendar day; an award that would pass it is cut to what is left.</li>
 * </ul>
 * Awards go to the append-only learner.points_ledger; totals are always summed from it.
 */
@Service
public class Points {

    public static final ZoneId ZONE = ZoneId.of("Asia/Qatar");
    public static final DayOfWeek WEEK_START = DayOfWeek.SUNDAY;
    public static final int DAILY_CAP = 200;
    public static final int WEEKLY_CAP = 1000;
    static final int FIRST_TRY = 3;
    static final int REVIEW = 4;
    static final int AFTER_HINT = 1;
    static final int DAILY_MIX = 30;
    static final int ON_SCHEDULE = 50;
    public static final int MISSION = 15;
    static final long MIN_ANSWER_MS = 2000;
    static final int WRONG_IN_A_ROW_LOCK = 3;

    public enum Reason { ITEM_FIRST_TRY, ITEM_AFTER_HINT, ITEM_REVIEW, DAILY_MIX_COMPLETE, EXAM_ON_SCHEDULE, MISSION_COMPLETE }

    /** A decided award for one answer; {@code points} may be 0, and then nothing is written. */
    public record Award(Reason reason, int points) {
        public static final Award NONE = new Award(null, 0);
    }

    /** Today's and this week's sums for a child. */
    public record Totals(int today, int thisWeek) {
    }

    private final JdbcClient jdbc;
    private final Clock clock;

    Points(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /**
     * The award for a graded answer, decided before the attempt is stored (so the attempt history does not
     * include it yet). Locks the child's profile row, so two answers of one child pass the cap one at a time.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Award forAnswer(String childSub, String skillCode, boolean correct, boolean hintUsed, long durationMs) {
        return forAnswer(childSub, skillCode, correct, hintUsed, durationMs, false);
    }

    /** As {@link #forAnswer(String, String, boolean, boolean, long)}; a review item earns 4 first try. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Award forAnswer(String childSub, String skillCode, boolean correct, boolean hintUsed, long durationMs,
                           boolean review) {
        boolean locked = guard(childSub, skillCode, correct, hintUsed);
        if (!correct || durationMs < MIN_ANSWER_MS || locked) {
            return Award.NONE;
        }
        if (hintUsed) {
            return new Award(Reason.ITEM_AFTER_HINT, capped(childSub, AFTER_HINT));
        }
        return review ? new Award(Reason.ITEM_REVIEW, capped(childSub, REVIEW))
            : new Award(Reason.ITEM_FIRST_TRY, capped(childSub, FIRST_TRY));
    }

    /**
     * As {@link #forAnswer}, for an advanced question (docs#131): the same points and caps, but outside the 3-wrong
     * guardrail both ways, so a child can try freely without locking the skill's ordinary points.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Award forAdvancedAnswer(String childSub, boolean correct, boolean hintUsed, long durationMs) {
        if (!correct || durationMs < MIN_ANSWER_MS) {
            return Award.NONE;
        }
        return hintUsed ? new Award(Reason.ITEM_AFTER_HINT, capped(childSub, AFTER_HINT))
            : new Award(Reason.ITEM_FIRST_TRY, capped(childSub, FIRST_TRY));
    }

    /** Writes a decided award for a stored attempt. An award of 0 writes nothing. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String childSub, UUID sessionId, UUID attemptId, Award award) {
        if (award.points() <= 0) {
            return;
        }
        jdbc.sql("""
                INSERT INTO learner.points_ledger (id, child_sub, attempt_id, session_id, reason, points, awarded_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """)
            .params(UUID.randomUUID(), childSub, attemptId, sessionId, award.reason().name(), award.points(),
                java.sql.Timestamp.from(clock.instant()))
            .update();
    }

    /**
     * The Daily Mix bonus (docs#16) for a completed Mix: {@value #DAILY_MIX} points, at most once per Asia/Qatar day
     * per child, cut by the daily cap like any award. Returns the points written (0 when the day's bonus was already
     * earned or the cap is reached; then nothing is written). Locks the child's profile row first, so two Mixes
     * completing at once cannot both earn it.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int dailyMixBonus(String childSub, UUID sessionId) {
        jdbc.sql("SELECT 1 FROM learner.child_profile WHERE child_sub = ? FOR UPDATE").param(childSub).query().listOfRows();
        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        boolean earnedToday = jdbc.sql("""
                SELECT count(*) FROM learner.points_ledger
                WHERE child_sub = ? AND reason = 'DAILY_MIX_COMPLETE' AND awarded_at >= ? AND awarded_at < ?
                """).params(childSub, java.sql.Timestamp.from(today.atStartOfDay(ZONE).toInstant()),
                java.sql.Timestamp.from(today.plusDays(1).atStartOfDay(ZONE).toInstant()))
            .query(Long.class).single() > 0;
        if (earnedToday) {
            return 0;
        }
        Award award = new Award(Reason.DAILY_MIX_COMPLETE, capped(childSub, DAILY_MIX));
        record(childSub, sessionId, null, award);
        return award.points();
    }

    /**
     * The on-schedule bonus for one exam (docs#64): {@value #ON_SCHEDULE} points, cut by the daily cap like any award.
     * Returns the points written; 0 when the cap is reached, and then nothing is written. The caller pays each exam once.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int onScheduleBonus(String childSub, UUID sessionId) {
        Award award = new Award(Reason.EXAM_ON_SCHEDULE, capped(childSub, ON_SCHEDULE));
        record(childSub, sessionId, null, award);
        return award.points();
    }

    /**
     * The points for a chapter mission (docs#106): {@value #MISSION}, cut by the daily cap like any award. The caller
     * pays each mission once.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int missionBonus(String childSub, UUID sessionId) {
        Award award = new Award(Reason.MISSION_COMPLETE, capped(childSub, MISSION));
        record(childSub, sessionId, null, award);
        return award.points();
    }

    /** Today's and this week's points on Asia/Qatar time, summed from the ledger. */
    @Transactional(readOnly = true)
    public Totals totals(String childSub) {
        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        return new Totals(sum(childSub, today, today.plusDays(1)), sum(childSub, weekOf(today), today.plusDays(1)));
    }

    /** The first day, a Sunday, of the week a day is in. */
    public static LocalDate weekOf(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(WEEK_START));
    }

    /** All points earned in the week that starts on this Sunday, before the weekly cap (docs#158). */
    @Transactional(readOnly = true)
    public int inWeek(String childSub, LocalDate weekStart) {
        return sum(childSub, weekStart, weekStart.plusWeeks(1));
    }

    /** {@code raw} cut to what is left of today's cap (never below 0). */
    private int capped(String childSub, int raw) {
        jdbc.sql("SELECT 1 FROM learner.child_profile WHERE child_sub = ? FOR UPDATE").param(childSub).query().listOfRows();
        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        int left = DAILY_CAP - sum(childSub, today, today.plusDays(1));
        return Math.max(0, Math.min(raw, left));
    }

    /**
     * Moves the 3-wrong guardrail on by one answer and returns whether this answer is locked out of points.
     * A lock starts after the 3rd wrong answer in a row; the first later answer with the hint used lifts it (and
     * earns as usual), and the run starts again from that answer.
     */
    private boolean guard(String childSub, String skillCode, boolean correct, boolean hintUsed) {
        jdbc.sql("""
                INSERT INTO learner.points_guard (child_sub, skill_code) VALUES (?, ?)
                ON CONFLICT (child_sub, skill_code) DO NOTHING
                """).params(childSub, skillCode).update();
        record Guard(int wrongRun, boolean locked) {
        }
        Guard g = jdbc.sql("""
                SELECT wrong_run, locked FROM learner.points_guard WHERE child_sub = ? AND skill_code = ? FOR UPDATE
                """).params(childSub, skillCode).query(Guard.class).single();
        boolean lockedOut = g.locked() && !hintUsed;
        int run = g.locked() && hintUsed ? 0 : g.wrongRun();
        run = correct ? 0 : run + 1;
        boolean lockAfter = lockedOut || run >= WRONG_IN_A_ROW_LOCK;
        jdbc.sql("""
                UPDATE learner.points_guard SET wrong_run = ?, locked = ?, updated_at = now()
                WHERE child_sub = ? AND skill_code = ?
                """).params(run, lockAfter, childSub, skillCode).update();
        return lockedOut;
    }

    private int sum(String childSub, LocalDate from, LocalDate to) {
        Instant start = from.atStartOfDay(ZONE).toInstant();
        Instant end = to.atStartOfDay(ZONE).toInstant();
        return jdbc.sql("""
                SELECT coalesce(sum(points), 0) FROM learner.points_ledger
                WHERE child_sub = ? AND awarded_at >= ? AND awarded_at < ?
                """).params(childSub, java.sql.Timestamp.from(start), java.sql.Timestamp.from(end))
            .query(Integer.class).single();
    }
}
