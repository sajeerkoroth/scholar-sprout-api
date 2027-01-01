package org.scholarstride.scholarsprout.reward;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.scholarstride.scholarsprout.family.ChildProfiles.ChildProfile;
import org.scholarstride.scholarsprout.points.Points;
import org.scholarstride.scholarsprout.reward.RewardApi.ChildRewards;
import org.scholarstride.scholarsprout.reward.RewardApi.Decision;
import org.scholarstride.scholarsprout.reward.RewardApi.MyReward;
import org.scholarstride.scholarsprout.reward.RewardApi.MyRewardWeek;
import org.scholarstride.scholarsprout.reward.RewardApi.MyWeekStatus;
import org.scholarstride.scholarsprout.reward.RewardApi.ProofResult;
import org.scholarstride.scholarsprout.reward.RewardApi.ProofRound;
import org.scholarstride.scholarsprout.reward.RewardApi.ProofStatus;
import org.scholarstride.scholarsprout.reward.RewardApi.RewardCurrency;
import org.scholarstride.scholarsprout.reward.RewardApi.RewardDecision;
import org.scholarstride.scholarsprout.reward.RewardApi.RewardKind;
import org.scholarstride.scholarsprout.reward.RewardApi.RewardSetting;
import org.scholarstride.scholarsprout.reward.RewardApi.RewardSettingInput;
import org.scholarstride.scholarsprout.reward.RewardApi.RewardValue;
import org.scholarstride.scholarsprout.reward.RewardApi.RewardWeek;
import org.scholarstride.scholarsprout.reward.RewardApi.WeekStatus;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * What a week's points are worth (docs#158) and how the Proof Round changes it (docs#160). Weeks are Sunday to Saturday on
 * Asia/Qatar time, on the server {@link Clock}. A finished week is worked out each time it is read, from the ledger, the
 * setting it ran on and its Proof Round, none of which can change afterwards; the parent's decision then stores the
 * numbers it was made on. The app only records what a child is to be given: it never moves money.
 */
@Service
public class Rewards {

    /** The Proof Round can be taken this many days after its week: Sunday, Monday and Tuesday. */
    static final int PROOF_DAYS = 3;
    /** The time to answer one question; {@link #PROOF_GRACE_MS} more is allowed for a slow connection. */
    public static final int PROOF_SECONDS = 90;
    private static final long PROOF_GRACE_MS = 5000;
    /** An answer that took longer than this came too late to count. */
    public static final long IN_TIME_MS = PROOF_SECONDS * 1000L + PROOF_GRACE_MS;
    static final int WEEKS_SHOWN = 12;

    /** A skill that earned points in a week, with the fact or word asked, if any. */
    public record Earned(String skillCode, String atom) {
    }

    /** The Proof Round of the week that just ended; {@code done} once all its questions are answered. */
    public record ProofWeek(LocalDate weekStart, boolean done) {
    }

    /** What a finished Proof Round means for its week, both at most the weekly cap. */
    public record ProofOutcome(int points, int payablePoints) {
    }

    private record Setting(UUID id, LocalDate fromWeek, String kind, String currency, BigDecimal weeklyBudget,
                           String giftName, Integer giftPoints) {

        RewardSetting shown() {
            return new RewardSetting(fromWeek, RewardKind.valueOf(kind), currency, weeklyBudget, giftName, giftPoints);
        }

        boolean money() {
            return RewardKind.MONEY.name().equals(kind);
        }

        /** What this many payable points are worth. */
        RewardValue value(int payable) {
            return money() ? value(RewardRules.amount(weeklyBudget, currency, payable), null)
                : value(null, payable >= giftPoints);
        }

        RewardValue value(BigDecimal amount, Boolean giftEarned) {
            return new RewardValue(RewardKind.valueOf(kind), amount, currency, weeklyBudget, giftName, giftPoints, giftEarned);
        }
    }

    private record Decided(UUID settingId, String status, int points, BigDecimal factor, int payablePoints,
                           BigDecimal workedOut, BigDecimal amount, Boolean giftEarned, Boolean giftApproved,
                           OffsetDateTime givenAt) {
    }

    private record Taken(int questions, int answered, int inTimeAndRight) {
    }

    private record Practice(int answers, int unaided) {
    }

    private record WeekPoints(LocalDate week, int points) {
    }

    private final JdbcClient jdbc;
    private final Clock clock;
    private final Points points;

    Rewards(JdbcClient jdbc, Clock clock, Points points) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.points = points;
    }

    // ---- the child ------------------------------------------------------------------------------------------

    /** What this week's points are worth so far, or empty when there is no reward this week. */
    @Transactional(readOnly = true)
    public Optional<RewardValue> soFar(String childSub, int weekPoints) {
        return settingFor(settings(childSub), thisWeek())
            .map(s -> s.value(RewardRules.payable(weekPoints, RewardRules.FULL)));
    }

    @Transactional(readOnly = true)
    MyReward mine(ChildProfile child) {
        LocalDate last = thisWeek().minusWeeks(1);
        Optional<RewardWeek> week = finished(child.childSub(), last, settings(child.childSub()));
        if (week.isEmpty()) {
            return new MyReward(null, null);
        }
        RewardWeek w = week.get();
        if (w.status() == WeekStatus.PROOF_OPEN) {
            Optional<Taken> taken = taken(child.childSub(), last);
            return new MyReward(new ProofRound(last, lastProofDay(last), taken.map(Taken::questions)
                .orElse(proofQuestions(child.grade())), taken.map(Taken::answered).orElse(0), PROOF_SECONDS), null);
        }
        MyWeekStatus status = switch (w.status()) {
            case APPROVED -> MyWeekStatus.APPROVED;
            case GIVEN -> MyWeekStatus.GIVEN;
            default -> MyWeekStatus.CHECKING;
        };
        return new MyReward(null, new MyRewardWeek(last, status, Math.min(w.points(), Points.WEEKLY_CAP),
            w.payablePoints(), w.approved()));
    }

    // ---- the Proof Round ------------------------------------------------------------------------------------

    /** 10 for Grades 0–3 and 15 for Grade 4 and up. */
    public static int proofQuestions(int grade) {
        return grade <= 3 ? 10 : 15;
    }

    /** The Proof Round the child can take or has just taken; empty when last week has none. */
    @Transactional(readOnly = true)
    public Optional<ProofWeek> proofWeek(String childSub) {
        LocalDate last = thisWeek().minusWeeks(1);
        return finished(childSub, last, settings(childSub)).filter(w -> !today().isAfter(lastProofDay(last)))
            .flatMap(w -> switch (w.proof().status()) {
                case OPEN -> Optional.of(new ProofWeek(last, false));
                case DONE -> Optional.of(new ProofWeek(last, true));
                default -> Optional.empty();
            });
    }

    public boolean proofOpen(LocalDate week) {
        return !today().isAfter(lastProofDay(week));
    }

    public static boolean late(long durationMs) {
        return durationMs > IN_TIME_MS;
    }

    /** What earned points on questions that week, each skill and fact once. */
    @Transactional(readOnly = true)
    public List<Earned> earned(String childSub, LocalDate week) {
        return jdbc.sql("""
                SELECT DISTINCT a.skill_code, a.atom FROM learner.points_ledger l
                JOIN learner.attempt a ON a.id = l.attempt_id
                WHERE l.child_sub = ? AND l.awarded_at >= ? AND l.awarded_at < ? AND NOT a.advanced
                ORDER BY a.skill_code, a.atom
                """).params(childSub, start(week), start(week.plusWeeks(1))).query(Earned.class).list();
    }

    @Transactional(readOnly = true)
    public Optional<ProofOutcome> outcome(String childSub, LocalDate week) {
        return finished(childSub, week, settings(childSub))
            .map(w -> new ProofOutcome(Math.min(w.points(), Points.WEEKLY_CAP), w.payablePoints()));
    }

    // ---- the parent -----------------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    ChildRewards ofChild(String childSub, boolean signInAgain) {
        List<Setting> settings = settings(childSub);
        LocalDate now = thisWeek();
        List<RewardWeek> weeks = new java.util.ArrayList<>();
        settingFor(settings, now).ifPresent(s -> weeks.add(current(childSub, now, s)));
        for (WeekPoints w : weeksWithPoints(childSub)) {
            if (w.week().isBefore(now) && weeks.size() < WEEKS_SHOWN) {
                finished(childSub, w.week(), settings).ifPresent(weeks::add);
            }
        }
        return new ChildRewards(inForce(settings, now).map(Setting::shown).orElse(null),
            settings.stream().filter(s -> s.fromWeek().isAfter(now)).findFirst().map(Setting::shown).orElse(null),
            weeks, RewardRules.CURRENCY_STEP.entrySet().stream()
                .map(e -> new RewardCurrency(e.getKey(), e.getValue())).toList(), signInAgain);
    }

    /** The first setting holds from this week; a change from the next one, and can be changed again until then. */
    @Transactional
    void set(String childSub, String parentSub, RewardSettingInput in) {
        String gift = in.giftName() == null ? null : in.giftName().strip();
        boolean money = in.currency() != null || in.weeklyBudget() != null;
        boolean present = in.giftName() != null || in.giftPoints() != null;
        boolean valid = switch (in.kind()) {
            case NONE -> !money && !present;
            case MONEY -> !present && in.weeklyBudget() != null && in.currency() != null
                && RewardRules.CURRENCY_STEP.containsKey(in.currency())
                && RewardRules.wholeSteps(in.weeklyBudget(), in.currency());
            case GIFT -> !money && gift != null && !gift.isEmpty() && in.giftPoints() != null;
        };
        if (!valid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The fields do not fit a " + in.kind() + " reward");
        }
        lock(childSub);
        LocalDate now = thisWeek();
        LocalDate from = settings(childSub).isEmpty() ? now : now.plusWeeks(1);
        jdbc.sql("""
                INSERT INTO learner.reward_setting (id, child_sub, from_week, kind, currency, weekly_budget, gift_name,
                  gift_points, set_by, set_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (child_sub, from_week) DO UPDATE SET kind = EXCLUDED.kind, currency = EXCLUDED.currency,
                  weekly_budget = EXCLUDED.weekly_budget, gift_name = EXCLUDED.gift_name,
                  gift_points = EXCLUDED.gift_points, set_by = EXCLUDED.set_by, set_at = EXCLUDED.set_at
                """).params(UUID.randomUUID(), childSub, from, in.kind().name(), in.currency(), in.weeklyBudget(), gift,
                in.giftPoints(), parentSub, Timestamp.from(clock.instant())).update();
    }

    @Transactional
    RewardWeek decide(String childSub, String parentSub, LocalDate week, RewardDecision decision) {
        lock(childSub);
        List<Setting> settings = settings(childSub);
        if (week.getDayOfWeek() != Points.WEEK_START) {
            throw noWeek();
        }
        if (!week.isBefore(thisWeek())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This week is not over");
        }
        RewardWeek now = finished(childSub, week, settings).orElseThrow(Rewards::noWeek);
        Setting setting = settingFor(settings, week).orElseThrow(Rewards::noWeek);
        boolean approve = decision.status() == Decision.APPROVED;
        if (decision.amount() != null && (!approve || !setting.money()
                || decision.amount().compareTo(setting.weeklyBudget()) > 0)
            || decision.giftApproved() != null && (!approve || setting.money())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This decision does not fit the week's reward");
        }
        if (now.status() == WeekStatus.PROOF_OPEN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The Proof Round is open until " + lastProofDay(week));
        }
        boolean given = decision.status() == Decision.GIVEN;
        if (now.status() == WeekStatus.GIVEN) {
            if (given) {
                return now;
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This week is already given");
        }
        if (given) {
            if (now.status() != WeekStatus.APPROVED) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Approve the week first");
            }
            Timestamp at = Timestamp.from(clock.instant());
            jdbc.sql("""
                    UPDATE learner.reward_week SET status = 'GIVEN', given_at = ?, decided_at = ?, decided_by = ?
                    WHERE child_sub = ? AND week_start = ?
                    """).params(at, at, parentSub, childSub, week).update();
        } else if (!approve || now.status() != WeekStatus.APPROVED || decision.amount() != null
                || decision.giftApproved() != null) {
            RewardValue rules = now.workedOut();
            BigDecimal amount = !approve ? null : decision.amount() != null ? decision.amount() : rules.amount();
            Boolean gift = !approve ? null : decision.giftApproved() != null ? decision.giftApproved() : rules.giftEarned();
            jdbc.sql("""
                    INSERT INTO learner.reward_week (child_sub, week_start, setting_id, status, points, factor, payable_points,
                      worked_out, amount, gift_earned, gift_approved, decided_by, decided_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (child_sub, week_start) DO UPDATE SET status = EXCLUDED.status, amount = EXCLUDED.amount,
                      gift_approved = EXCLUDED.gift_approved, decided_by = EXCLUDED.decided_by,
                      decided_at = EXCLUDED.decided_at
                    """).params(childSub, week, setting.id(), decision.status().name(), now.points(), now.proof().factor(),
                    now.payablePoints(), rules.amount(), amount, rules.giftEarned(), gift, parentSub,
                    Timestamp.from(clock.instant())).update();
        }
        return finished(childSub, week, settings).orElseThrow();
    }

    private static ResponseStatusException noWeek() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No such week with points and a reward");
    }

    // ---- working a week out ---------------------------------------------------------------------------------

    private RewardWeek current(String childSub, LocalDate week, Setting setting) {
        int earned = points.inWeek(childSub, week);
        int payable = RewardRules.payable(earned, RewardRules.FULL);
        return new RewardWeek(week, week.plusDays(6), WeekStatus.CURRENT, earned, Points.WEEKLY_CAP,
            new ProofResult(ProofStatus.NOT_YET, RewardRules.FULL, null, null, null, null), payable,
            setting.value(payable), null, null);
    }

    /** A week that is over, or empty when it had no reward or no points. */
    private Optional<RewardWeek> finished(String childSub, LocalDate week, List<Setting> settings) {
        Optional<Setting> setting = settingFor(settings, week);
        if (setting.isEmpty()) {
            return Optional.empty();
        }
        Setting s = setting.get();
        Optional<Decided> decided = jdbc.sql("""
                SELECT setting_id, status, points, factor, payable_points, worked_out, amount, gift_earned, gift_approved,
                  given_at FROM learner.reward_week WHERE child_sub = ? AND week_start = ?
                """).params(childSub, week).query(Decided.class).optional();
        int earned = decided.map(Decided::points).orElseGet(() -> points.inWeek(childSub, week));
        if (earned == 0) {
            return Optional.empty();
        }
        ProofResult proof = proof(childSub, week);
        if (decided.isEmpty()) {
            int payable = RewardRules.payable(earned, proof.factor());
            return Optional.of(new RewardWeek(week, week.plusDays(6),
                proof.status() == ProofStatus.OPEN ? WeekStatus.PROOF_OPEN : WeekStatus.WAITING, earned, Points.WEEKLY_CAP,
                proof, payable, s.value(payable), null, null));
        }
        Decided d = decided.get();
        WeekStatus status = WeekStatus.valueOf(d.status());
        return Optional.of(new RewardWeek(week, week.plusDays(6), status, earned, Points.WEEKLY_CAP,
            new ProofResult(proof.status(), d.factor(), proof.questions(), proof.right(), proof.proofPercent(),
                proof.practicePercent()), d.payablePoints(), s.value(d.workedOut(), d.giftEarned()),
            status == WeekStatus.HELD ? null : s.value(d.amount(), d.giftApproved()),
            d.givenAt() == null ? null : d.givenAt().toInstant()));
    }

    private ProofResult proof(String childSub, LocalDate week) {
        Optional<Taken> taken = taken(childSub, week);
        boolean open = proofOpen(week);
        if (taken.isEmpty()) {
            boolean askable = practised(childSub, week);
            return askable && !open
                ? new ProofResult(ProofStatus.MISSED, RewardRules.LOWEST_FACTOR, null, null, null, null)
                : new ProofResult(askable ? ProofStatus.OPEN : ProofStatus.NOT_NEEDED, RewardRules.FULL, null, null, null, null);
        }
        Taken t = taken.get();
        boolean done = t.answered() >= t.questions();
        if (!done && open) {
            return new ProofResult(ProofStatus.OPEN, RewardRules.FULL, null, null, null, null);
        }
        // A story read again asks the same questions, so its right answers would make practice look better than it was.
        Practice p = jdbc.sql("""
                SELECT count(*) AS answers, count(*) FILTER (WHERE a.correct AND NOT a.hint_used) AS unaided
                FROM learner.attempt a JOIN learner.practice_session s ON s.id = a.session_id
                WHERE a.child_sub = ? AND a.answered_at >= ? AND a.answered_at < ? AND NOT a.advanced
                  AND s.kind NOT IN ('PROOF', 'PLACEMENT', 'PASSAGE')
                """).params(childSub, start(week), start(week.plusWeeks(1))).query(Practice.class).single();
        return new ProofResult(done ? ProofStatus.DONE : ProofStatus.MISSED,
            RewardRules.factor(t.inTimeAndRight(), t.questions(), p.unaided(), p.answers()), t.questions(),
            t.inTimeAndRight(), percent(t.inTimeAndRight(), t.questions()),
            p.answers() == 0 ? null : percent(p.unaided(), p.answers()));
    }

    /**
     * Whether practice, not only lessons or reading stories, earned points that week. Both can ask about a skill that has
     * no practice questions, and which skills have some changes with the content, but a week that is over must not change with it.
     */
    private boolean practised(String childSub, LocalDate week) {
        return jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM learner.points_ledger l
                JOIN learner.attempt a ON a.id = l.attempt_id
                JOIN learner.practice_session s ON s.id = a.session_id
                WHERE l.child_sub = ? AND l.awarded_at >= ? AND l.awarded_at < ? AND NOT a.advanced AND s.kind NOT IN ('MISSION', 'PASSAGE'))
                """).params(childSub, start(week), start(week.plusWeeks(1))).query(Boolean.class).single();
    }

    private Optional<Taken> taken(String childSub, LocalDate week) {
        return jdbc.sql("""
                SELECT s.item_count AS questions, count(a.id) AS answered,
                  count(a.id) FILTER (WHERE a.correct AND a.duration_ms <= ?) AS in_time_and_right
                FROM learner.practice_session s LEFT JOIN learner.attempt a ON a.session_id = s.id
                WHERE s.child_sub = ? AND s.kind = 'PROOF' AND s.proof_week = ? GROUP BY s.id
                """).params(IN_TIME_MS, childSub, week).query(Taken.class).optional();
    }

    private static int percent(int part, int all) {
        return Math.round(100f * part / all);
    }

    private List<WeekPoints> weeksWithPoints(String childSub) {
        return jdbc.sql("""
                SELECT day - extract(dow FROM day)::int AS week, sum(points)::int AS points FROM (
                  SELECT (awarded_at AT TIME ZONE ?)::date AS day, points FROM learner.points_ledger WHERE child_sub = ?) l
                GROUP BY 1 ORDER BY 1 DESC
                """).params(Points.ZONE.getId(), childSub).query(WeekPoints.class).list();
    }

    private List<Setting> settings(String childSub) {
        return jdbc.sql("""
                SELECT id, from_week, kind, currency, weekly_budget, gift_name, gift_points FROM learner.reward_setting
                WHERE child_sub = ? ORDER BY from_week
                """).param(childSub).query(Setting.class).list();
    }

    /** The latest setting that had started by this week, a stopped one included. */
    private static Optional<Setting> inForce(List<Setting> settings, LocalDate week) {
        return settings.stream().filter(s -> !s.fromWeek().isAfter(week)).reduce((a, b) -> b);
    }

    private static Optional<Setting> settingFor(List<Setting> settings, LocalDate week) {
        return inForce(settings, week).filter(s -> !RewardKind.NONE.name().equals(s.kind()));
    }

    private void lock(String childSub) {
        jdbc.sql("SELECT 1 FROM learner.child_profile WHERE child_sub = ? FOR UPDATE").param(childSub).query().listOfRows();
    }

    private static LocalDate lastProofDay(LocalDate week) {
        return week.plusDays(6 + PROOF_DAYS);
    }

    private static Timestamp start(LocalDate day) {
        return Timestamp.from(day.atStartOfDay(Points.ZONE).toInstant());
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(Points.ZONE));
    }

    private LocalDate thisWeek() {
        return Points.weekOf(today());
    }
}
