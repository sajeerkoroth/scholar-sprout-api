package org.scholarstride.scholarsprout.exam;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog;
import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog.MappedChapter;
import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog.MappedSkill;
import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog.Subject;
import org.scholarstride.scholarsprout.content.catalog.SkillCatalog;
import org.scholarstride.scholarsprout.exam.ExamProgress.Standing;
import org.scholarstride.scholarsprout.family.ChildProfiles.ChildProfile;
import org.scholarstride.scholarsprout.mastery.Forgetting;
import org.scholarstride.scholarsprout.mastery.Mastery;
import org.scholarstride.scholarsprout.points.Points;
import org.scholarstride.scholarsprout.practice.PracticeItems;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exam seasons, chapter progress and the carry-over list (docs#63). Callers pass a child they may act for.
 * Days are Asia/Qatar days on the server clock. There is no scheduled job: every call first settles the subjects
 * whose exam day has passed ({@link #settle}), so the reads write too.
 */
@Service
@Transactional
public class ExamSeasons {

    private static final Logger log = LoggerFactory.getLogger(ExamSeasons.class);

    /** On schedule: quests completed on this share of the days from the exam's plan start to its eve (docs#64). */
    static final int ON_SCHEDULE_PERCENT = 80;

    /** Catches a mistyped year. */
    static final int MAX_YEARS_AHEAD = 2;

    enum Status { ACTIVE, FINISHED, ARCHIVED }

    record SubjectPlan(Subject subject, LocalDate examDate, List<String> chapterCodes) {
    }

    /** Matches {@code QuestToday} in the contract. */
    enum QuestToday { NOT_STARTED, IN_PROGRESS, DONE }

    /** {@code questToday} is for the child only (docs#103), while exam mode is on: null otherwise. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ExamOverview(boolean examMode, QuestToday questToday, List<ExamSeason> seasons) {
    }

    record ExamSeason(UUID id, String name, Status status, List<ExamSubject> subjects) {
    }

    /** {@code behind} is for the parent only (docs#65), as is {@code notReady} below: null for the child. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ExamSubject(Subject subject, LocalDate examDate, Boolean behind, List<ChapterProgress> chapters) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ChapterProgress(String code, String publisher, String book, int number, String title, String sourceUrl,
                           Integer progress, Boolean notReady, Instant readyAt, int skillsMastered, int skillsInApp, List<String> notInApp, boolean advanced,
                           List<OutcomeProgress> outcomes) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OutcomeProgress(String id, String text, Integer progress) {
    }

    record CarryOver(List<CarryOverSkill> skills) {
    }

    record CarryOverSkill(String skillCode, String title, String subject, Forgetting.State state, int mastery) {
    }

    /**
     * One exam still to come, for the exam quest (docs#64); its playable skills are in chapter order, each once.
     * {@code chapters} has the chapters whose question limits hold for each skill (docs#102): the chosen ones that map
     * it, or for another publisher's chapter those it follows.
     */
    public record QuestSubject(UUID seasonId, Subject subject, LocalDate from, LocalDate examDate,
                               List<String> skills, Map<String, List<String>> chapters) {
    }

    private record SeasonRow(UUID id, String name, String status, boolean examMode) {
        boolean archived() {
            return "ARCHIVED".equals(status);
        }
    }

    private record SubjectRow(UUID seasonId, Subject subject, LocalDate examDate, LocalDate planFrom, boolean settled) {
    }

    private record Season(SeasonRow row, List<SubjectRow> subjects, Map<Subject, List<String>> chapters) {
        Status status(LocalDate today) {
            if (row.archived()) {
                return Status.ARCHIVED;
            }
            return subjects.stream().allMatch(s -> s.examDate().isBefore(today)) ? Status.FINISHED : Status.ACTIVE;
        }

        boolean examMode(LocalDate today) {
            return row.examMode() && status(today) == Status.ACTIVE;
        }
    }

    private final JdbcClient jdbc;
    private final ChapterCatalog catalog;
    private final PracticeItems items;
    private final Mastery mastery;
    private final Points points;

    ExamSeasons(JdbcClient jdbc, ChapterCatalog catalog, PracticeItems items, Mastery mastery, Points points) {
        this.points = points;
        this.jdbc = jdbc;
        this.catalog = catalog;
        this.items = items;
        this.mastery = mastery;
    }

    /** The parent also sees the archived seasons and the risk wording. */
    ExamOverview overview(String childSub, boolean forParent) {
        settle(childSub);
        award(childSub, unbadged(childSub, null)); // skills mastered before the season was made
        List<Season> seasons = seasons(childSub).stream().filter(s -> forParent || !s.row().archived()).toList();
        boolean examMode = seasons.stream().anyMatch(s -> s.examMode(today()));
        return new ExamOverview(examMode, examMode && !forParent ? questToday(childSub) : null,
            views(childSub, seasons, forParent));
    }

    ExamSeason create(ChildProfile child, String parentSub, String name, List<SubjectPlan> plans) {
        settle(child.childSub());
        for (Season s : seasons(child.childSub())) {
            if (s.status(today()) == Status.ACTIVE) {
                throw conflict("This child already has an active exam season");
            }
            if (!s.row().archived()) {
                archive(s.row().id());
            }
        }
        check(child, plans, Set.of());
        UUID id = UUID.randomUUID();
        Timestamp now = Timestamp.from(mastery.now());
        try {
            jdbc.sql("""
                    INSERT INTO learner.exam_season (id, child_sub, created_by, name, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """).params(id, child.childSub(), parentSub, name.strip(), now, now).update();
        } catch (DuplicateKeyException e) { // two requests at once
            throw conflict("This child already has an active exam season");
        }
        plans.forEach(p -> insert(id, p, today()));
        return view(child.childSub(), id);
    }

    ExamSeason update(ChildProfile child, UUID seasonId, String name, List<SubjectPlan> plans) {
        settle(child.childSub());
        Season season = lock(child.childSub(), seasonId);
        if (season.row().archived()) {
            throw conflict("This exam season is archived");
        }
        List<Subject> settled = season.subjects().stream().filter(SubjectRow::settled).map(SubjectRow::subject).toList();
        for (SubjectRow s : season.subjects()) {
            if (s.settled() && plans.stream().noneMatch(p -> p.subject() == s.subject()
                    && p.examDate().equals(s.examDate())
                    && p.chapterCodes().size() == season.chapters().get(s.subject()).size()
                    && Set.copyOf(p.chapterCodes()).equals(Set.copyOf(season.chapters().get(s.subject()))))) {
                throw conflict("The " + s.subject() + " exam has passed, so it cannot be changed");
            }
        }
        requireOnce(plans.stream().map(SubjectPlan::subject).toList(), "subject");
        List<SubjectPlan> open = plans.stream().filter(p -> !settled.contains(p.subject())).toList();
        check(child, open, season.chapters().values().stream().flatMap(List::stream).collect(Collectors.toSet()));
        jdbc.sql("UPDATE learner.exam_season SET name = ?, updated_at = ? WHERE id = ?")
            .params(name.strip(), Timestamp.from(mastery.now()), seasonId).update();
        jdbc.sql("DELETE FROM learner.exam_subject WHERE season_id = ? AND carried_over_at IS NULL")
            .param(seasonId).update();
        Map<Subject, LocalDate> planFrom = season.subjects().stream()
            .collect(Collectors.toMap(SubjectRow::subject, SubjectRow::planFrom));
        open.forEach(p -> insert(seasonId, p, planFrom.getOrDefault(p.subject(), today())));
        return view(child.childSub(), seasonId);
    }

    ExamSeason archive(ChildProfile child, UUID seasonId) {
        settle(child.childSub());
        if (!lock(child.childSub(), seasonId).row().archived()) {
            archive(seasonId);
        }
        return view(child.childSub(), seasonId);
    }

    /** Sets the parent's switch and returns whether exam mode is on now. */
    boolean setExamMode(String childSub, boolean on) {
        settle(childSub);
        List<Season> active = seasons(childSub).stream().filter(s -> s.status(today()) == Status.ACTIVE).toList();
        if (active.isEmpty()) {
            if (on) {
                throw conflict("Exam mode needs an active exam season");
            }
            return false;
        }
        jdbc.sql("UPDATE learner.exam_season SET exam_mode = ?, updated_at = ? WHERE id = ?")
            .params(on, Timestamp.from(mastery.now()), active.getFirst().row().id()).update();
        return on;
    }

    /** The skills still to master after past exams; a skill seen mastered now leaves the list. */
    CarryOver carryOver(String childSub) {
        settle(childSub);
        Map<String, Standing> standings = standings(childSub);
        List<CarryOverSkill> all = jdbc.sql("""
                SELECT c.skill_code, s.title FROM learner.carry_over c JOIN content.skill s ON s.code = c.skill_code
                WHERE c.child_sub = ? AND c.mastered_at IS NULL AND NOT s.retired ORDER BY c.skill_code
                """).param(childSub)
            .query((rs, i) -> {
                String code = rs.getString("skill_code");
                Standing now = standings.getOrDefault(code, Standing.NEW);
                return new CarryOverSkill(code, rs.getString("title"), SkillCatalog.subject(code), now.state(),
                    now.mastery());
            }).list();
        Map<Boolean, List<CarryOverSkill>> byMastered = all.stream().collect(Collectors.partitioningBy(
            s -> standings.getOrDefault(s.skillCode(), Standing.NEW).mastered()));
        if (!byMastered.get(true).isEmpty()) {
            jdbc.sql("""
                    UPDATE learner.carry_over SET mastered_at = :now
                    WHERE child_sub = :child AND mastered_at IS NULL AND skill_code IN (:codes)
                    """)
                .param("now", Timestamp.from(mastery.now())).param("child", childSub)
                .param("codes", byMastered.get(true).stream().map(CarryOverSkill::skillCode).toList()).update();
        }
        return new CarryOver(byMastered.get(false));
    }

    // ---- exam quest (docs#64) -----------------------------------------------------------------------------

    /** Whether the child's Daily Mix gives way to the exam quest now; as {@link Season#examMode}, in one query. */
    public boolean examModeOn(String childSub) {
        return jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM learner.exam_season s JOIN learner.exam_subject x ON x.season_id = s.id
                  WHERE s.child_sub = ? AND s.status = 'ACTIVE' AND s.exam_mode AND x.exam_date >= ?)
                """).params(childSub, today()).query(Boolean.class).single();
    }

    /** Today's quest as PracticeService.startQuest sees it: done once every item is answered, whatever its status. */
    private QuestToday questToday(String childSub) {
        return jdbc.sql("""
                SELECT (SELECT count(*) FROM learner.attempt a WHERE a.session_id = p.id) >= p.item_count
                FROM learner.practice_session p WHERE p.child_sub = ? AND p.kind = 'EXAM' AND p.quest_day = ?
                """).params(childSub, today()).query(Boolean.class).optional()
            .map(done -> done ? QuestToday.DONE : QuestToday.IN_PROGRESS).orElse(QuestToday.NOT_STARTED);
    }

    /** The exams from today on, by date, or empty when exam mode is off. */
    public Optional<List<QuestSubject>> coming(String childSub) {
        return seasons(childSub).stream().filter(s -> s.examMode(today())).findFirst()
            .map(s -> s.subjects().stream().filter(x -> !x.examDate().isBefore(today()))
                .map(x -> quest(s.row().id(), x, s.chapters().getOrDefault(x.subject(), List.of()))).toList());
    }

    private QuestSubject quest(UUID seasonId, SubjectRow exam, List<String> chosen) {
        Map<String, Set<String>> limits = new LinkedHashMap<>();
        catalog.mapped(chosen).forEach((code, chapter) -> chapter.skills()
            .forEach(k -> limits.computeIfAbsent(k.code(), c -> new TreeSet<>())
                .addAll(k.limits(code))));
        Map<String, List<String>> chapters = new LinkedHashMap<>();
        limits.forEach((skill, codes) -> chapters.put(skill, List.copyOf(codes)));
        return new QuestSubject(seasonId, exam.subject(), exam.planFrom(), exam.examDate(),
            items.playableAmong(List.copyOf(chapters.keySet())), chapters);
    }

    /** Chapters of the active season's exams still to come, by exam date, book and number; exam mode may be off (docs#106). */
    public List<String> comingChapters(String childSub) {
        return seasons(childSub).stream().filter(s -> s.status(today()) == Status.ACTIVE)
            .flatMap(s -> s.subjects().stream().filter(x -> !x.examDate().isBefore(today()))
                .flatMap(x -> catalog.mapped(s.chapters().getOrDefault(x.subject(), List.of())).keySet().stream()))
            .distinct().toList();
    }

    /** The open carry-over skills, those never practised or practised longest ago first. */
    public List<String> carryOverSkills(String childSub) {
        List<String> open = carryOver(childSub).skills().stream().map(CarryOverSkill::skillCode).toList();
        Map<String, Instant> last = mastery.skills(childSub).stream().filter(r -> r.attempts() > 0)
            .collect(Collectors.toMap(Mastery.Rating::skillCode, r -> r.memory().lastPractisedAt()));
        return open.stream().sorted(Comparator.comparing((String c) -> last.getOrDefault(c, Instant.MIN))
            .thenComparing(Comparator.naturalOrder())).toList();
    }

    /**
     * Marks the quest completed and pays the on-schedule bonus of every coming exam that has now had a completed quest
     * on {@value #ON_SCHEDULE_PERCENT}% of its days, once per exam. An exam is
     * coming if it is after {@code questDay}: the last answer may arrive just past midnight. Call it inside the completing answer's transaction.
     */
    public void questCompleted(String childSub, UUID sessionId, LocalDate questDay) {
        Timestamp now = Timestamp.from(mastery.now());
        jdbc.sql("UPDATE learner.practice_session SET quest_completed_at = ? WHERE id = ?")
            .params(now, sessionId).update();
        for (Season season : seasons(childSub)) {
            if (season.status(questDay) != Status.ACTIVE) {
                continue;
            }
            for (SubjectRow exam : season.subjects()) {
                long days = ChronoUnit.DAYS.between(exam.planFrom(), exam.examDate());
                if (!exam.examDate().isAfter(questDay) || completedQuests(childSub, exam.planFrom(), exam.examDate())
                        < Math.ceilDiv(days * ON_SCHEDULE_PERCENT, 100L) || bonusPaid(childSub, exam)) {
                    continue;
                }
                if (points.onScheduleBonus(childSub, sessionId) > 0) {
                    jdbc.sql("""
                            INSERT INTO learner.exam_bonus (season_id, subject, child_sub, exam_date, session_id, earned_at)
                            VALUES (?, ?, ?, ?, ?, ?)
                            """).params(exam.seasonId(), exam.subject().name(), childSub, exam.examDate(), sessionId, now)
                        .update();
                }
            }
        }
    }

    private long completedQuests(String childSub, LocalDate from, LocalDate examDate) {
        return jdbc.sql("""
                SELECT count(*) FROM learner.practice_session WHERE child_sub = ? AND kind = 'EXAM'
                  AND quest_completed_at IS NOT NULL AND quest_day >= ? AND quest_day < ?
                """).params(childSub, from, examDate).query(Long.class).single();
    }

    /** Paid for this exam, even if its date moved since, or for the same exam in a season since archived. */
    private boolean bonusPaid(String childSub, SubjectRow exam) {
        return jdbc.sql("""
                SELECT count(*) FROM learner.exam_bonus
                WHERE child_sub = ? AND subject = ? AND (season_id = ? OR exam_date = ?)
                """).params(childSub, exam.subject().name(), exam.seasonId(), exam.examDate())
            .query(Long.class).single() > 0;
    }

    /** After an answer on {@code skill}: gives the "Chapter ready" badge to the chapters it completed. */
    public void awardBadges(String childSub, String skill) {
        award(childSub, unbadged(childSub, skill));
    }

    /** Chapters without a badge in the child's seasons that are not archived; only those teaching {@code skill} if set. */
    private List<String> unbadged(String childSub, String skill) {
        return jdbc.sql("""
                SELECT DISTINCT c.chapter_code FROM learner.exam_chapter c
                JOIN learner.exam_season s ON s.id = c.season_id
                WHERE s.child_sub = :child AND s.status = 'ACTIVE'
                  AND NOT EXISTS (SELECT 1 FROM learner.chapter_badge b
                    WHERE b.child_sub = s.child_sub AND b.chapter_code = c.chapter_code)
                  AND (:skill::text IS NULL OR EXISTS (SELECT 1 FROM content.chapter_skill k
                    WHERE k.chapter_code = c.chapter_code AND k.skill_code = :skill))
                """).param("child", childSub).param("skill", skill).query(String.class).list();
    }

    /** Badges those of the chapters whose every skill with questions is mastered now. */
    private void award(String childSub, List<String> chapters) {
        if (chapters.isEmpty()) {
            return;
        }
        Map<String, Standing> standings = standings(childSub);
        catalog.mapped(chapters).forEach((code, chapter) -> {
            List<String> inApp = items.playableAmong(chapter.skills().stream().map(MappedSkill::code).toList());
            if (!inApp.isEmpty() && inApp.stream()
                    .allMatch(s -> standings.getOrDefault(s, Standing.NEW).mastered())) {
                jdbc.sql("""
                        INSERT INTO learner.chapter_badge (child_sub, chapter_code, earned_at) VALUES (?, ?, ?)
                        ON CONFLICT DO NOTHING
                        """).params(childSub, code, Timestamp.from(mastery.now())).update();
            }
        });
    }

    private Map<String, Instant> badges(String childSub) {
        Map<String, Instant> badges = new HashMap<>();
        jdbc.sql("SELECT chapter_code, earned_at FROM learner.chapter_badge WHERE child_sub = ?").param(childSub)
            .query(rs -> {
                badges.put(rs.getString("chapter_code"), rs.getTimestamp("earned_at").toInstant());
            });
        return badges;
    }

    /** The exam was held: its season was still open when its day ended. An exam archived before that never counts. */
    private static final String HELD = " AND (s.archived_at IS NULL OR x.exam_date < (s.archived_at AT TIME ZONE '"
        + Points.ZONE.getId() + "')::date) ";

    /**
     * Puts the unmastered skills of every subject whose exam day has passed on the carry-over list, once. Locks the
     * season row, so a concurrent call waits and then finds nothing left to do.
     */
    private void settle(String childSub) {
        List<UUID> due = jdbc.sql("""
                SELECT s.id FROM learner.exam_season s
                WHERE s.child_sub = ? AND EXISTS (SELECT 1 FROM learner.exam_subject x
                  WHERE x.season_id = s.id AND x.carried_over_at IS NULL AND x.exam_date < ?
                """ + HELD + """
                ) FOR UPDATE OF s
                """).params(childSub, today()).query(UUID.class).list();
        for (UUID seasonId : due) {
            Timestamp now = Timestamp.from(mastery.now());
            Map<String, Standing> standings = standings(childSub);
            Set<String> skills = new TreeSet<>();
            // A new statement after the lock: it sees what a concurrent call has just settled.
            for (String subject : jdbc.sql("""
                    SELECT x.subject FROM learner.exam_subject x JOIN learner.exam_season s ON s.id = x.season_id
                    WHERE s.id = ? AND x.carried_over_at IS NULL AND x.exam_date < ?
                    """ + HELD).params(seasonId, today()).query(String.class).list()) {
                List<String> chapters = jdbc.sql("""
                        SELECT chapter_code FROM learner.exam_chapter WHERE season_id = ? AND subject = ?
                        """).params(seasonId, subject).query(String.class).list();
                Map<String, MappedChapter> known = catalog.mapped(chapters);
                if (known.size() < chapters.size()) {
                    log.warn("Carry-over waits: {} exam chapters are not in the imported content", subject);
                    continue; // content is rebuildable: settle once the chapters are back
                }
                known.values().forEach(c -> c.skills().forEach(k -> skills.add(k.code())));
                jdbc.sql("UPDATE learner.exam_subject SET carried_over_at = ? WHERE season_id = ? AND subject = ?")
                    .params(now, seasonId, subject).update();
            }
            for (String skill : items.playableAmong(List.copyOf(skills))) {
                if (!standings.getOrDefault(skill, Standing.NEW).mastered()) {
                    jdbc.sql("""
                            INSERT INTO learner.carry_over (id, child_sub, skill_code, season_id, created_at)
                            VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
                            """).params(UUID.randomUUID(), childSub, skill, seasonId, now).update();
                }
            }
        }
    }

    /** Refuses plans that break the contract's rules; {@code kept} chapters may be retired or of an earlier grade. */
    private void check(ChildProfile child, List<SubjectPlan> plans, Set<String> kept) {
        requireOnce(plans.stream().map(SubjectPlan::subject).toList(), "subject");
        Map<String, MappedChapter> known = catalog.mapped(plans.stream()
            .flatMap(p -> p.chapterCodes().stream()).collect(Collectors.toSet()));
        for (SubjectPlan plan : plans) {
            if (plan.examDate().isBefore(today())) {
                throw invalid("The exam date has passed");
            }
            if (plan.examDate().isAfter(today().plusYears(MAX_YEARS_AHEAD))) {
                throw invalid("The exam date is more than " + MAX_YEARS_AHEAD + " years ahead");
            }
            requireOnce(plan.chapterCodes(), "chapter");
            for (String code : plan.chapterCodes()) {
                MappedChapter c = known.get(code);
                if (c == null || c.subject() != plan.subject()
                        || !kept.contains(code) && (c.retired() || c.grade() != child.grade())) {
                    throw invalid("Not a current chapter of this subject and the child's grade: " + code);
                }
            }
        }
    }

    private static void requireOnce(Collection<?> values, String what) {
        if (new HashSet<>(values).size() < values.size()) {
            throw invalid("Each " + what + " may be named once");
        }
    }

    private void insert(UUID seasonId, SubjectPlan plan, LocalDate planFrom) {
        jdbc.sql("INSERT INTO learner.exam_subject (season_id, subject, exam_date, plan_from) VALUES (?, ?, ?, ?)")
            .params(seasonId, plan.subject().name(), plan.examDate(), planFrom).update();
        for (String code : plan.chapterCodes()) {
            jdbc.sql("INSERT INTO learner.exam_chapter (season_id, subject, chapter_code) VALUES (?, ?, ?)")
                .params(seasonId, plan.subject().name(), code).update();
        }
    }

    private void archive(UUID seasonId) {
        Timestamp now = Timestamp.from(mastery.now());
        jdbc.sql("UPDATE learner.exam_season SET status = 'ARCHIVED', archived_at = ?, updated_at = ? WHERE id = ?")
            .params(now, now, seasonId).update();
    }

    /** Locks one season of this child against concurrent changes, then reads it; another child's is a 404. */
    private Season lock(String childSub, UUID seasonId) {
        jdbc.sql("SELECT id FROM learner.exam_season WHERE id = ? AND child_sub = ? FOR UPDATE")
            .params(seasonId, childSub).query(UUID.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such exam season"));
        return season(childSub, seasonId);
    }

    private Season season(String childSub, UUID seasonId) {
        return seasons(childSub).stream().filter(s -> s.row().id().equals(seasonId)).findFirst().orElseThrow();
    }

    /** The child's seasons, newest first. */
    private List<Season> seasons(String childSub) {
        List<SeasonRow> rows = jdbc.sql("""
                SELECT id, name, status, exam_mode FROM learner.exam_season WHERE child_sub = ?
                ORDER BY created_at DESC, id
                """).param(childSub).query(SeasonRow.class).list();
        Map<UUID, List<SubjectRow>> subjects = jdbc.sql("""
                SELECT x.season_id, x.subject, x.exam_date, x.plan_from, x.carried_over_at IS NOT NULL AS settled
                FROM learner.exam_subject x JOIN learner.exam_season s ON s.id = x.season_id
                WHERE s.child_sub = ? ORDER BY x.exam_date, x.subject
                """).param(childSub).query(SubjectRow.class).stream()
            .collect(Collectors.groupingBy(SubjectRow::seasonId));
        Map<UUID, Map<Subject, List<String>>> chapters = new HashMap<>();
        jdbc.sql("""
                SELECT c.season_id, c.subject, c.chapter_code FROM learner.exam_chapter c
                JOIN learner.exam_season s ON s.id = c.season_id WHERE s.child_sub = ? ORDER BY c.chapter_code
                """).param(childSub)
            .query(rs -> {
                chapters.computeIfAbsent(rs.getObject("season_id", UUID.class), k -> new TreeMap<>())
                    .computeIfAbsent(Subject.valueOf(rs.getString("subject")), k -> new ArrayList<>())
                    .add(rs.getString("chapter_code"));
            });
        return rows.stream().map(r -> new Season(r, subjects.getOrDefault(r.id(), List.of()),
            chapters.getOrDefault(r.id(), Map.of()))).toList();
    }

    /** As the parent sees it: only parents change seasons. */
    private ExamSeason view(String childSub, UUID seasonId) {
        return views(childSub, List.of(season(childSub, seasonId)), true).getFirst();
    }

    private List<ExamSeason> views(String childSub, List<Season> seasons, boolean forParent) {
        Map<String, MappedChapter> known = catalog.mapped(seasons.stream()
            .flatMap(s -> s.chapters().values().stream()).flatMap(List::stream).collect(Collectors.toSet()));
        Set<String> playable = Set.copyOf(items.playableAmong(known.values().stream()
            .flatMap(c -> c.skills().stream()).map(MappedSkill::code).distinct().toList()));
        Map<String, Standing> standings = standings(childSub);
        Map<String, Instant> badges = badges(childSub);
        return seasons.stream().map(s -> new ExamSeason(s.row().id(), s.row().name(), s.status(today()),
            s.subjects().stream().map(x -> {
                boolean risk = forParent && s.status(today()) == Status.ACTIVE && !x.examDate().isBefore(today());
                List<ChapterProgress> chapters = known.values().stream()
                    .filter(c -> s.chapters().getOrDefault(x.subject(), List.of()).contains(c.chapter().code()))
                    .map(c -> progress(c, playable, standings, badges, risk ? x : null)).toList();
                List<Integer> measured = chapters.stream().map(ChapterProgress::progress).filter(Objects::nonNull)
                    .toList();
                Boolean behind = risk && !measured.isEmpty()
                    ? (Boolean) ExamPace.behind(measured, x.planFrom(), x.examDate(), today()) : null;
                return new ExamSubject(x.subject(), x.examDate(), behind, chapters);
            }).toList())).toList();
    }

    /** A child's progress on these chapters, in the order given, with no exam season needed (docs#120). */
    public List<ChapterProgress> progress(String childSub, List<String> chapterCodes) {
        Map<String, MappedChapter> known = catalog.mapped(chapterCodes);
        Set<String> playable = Set.copyOf(items.playableAmong(known.values().stream()
            .flatMap(c -> c.skills().stream()).map(MappedSkill::code).distinct().toList()));
        Map<String, Standing> standings = standings(childSub);
        Map<String, Instant> badges = badges(childSub);
        return chapterCodes.stream().map(known::get).filter(Objects::nonNull)
            .map(c -> progress(c, playable, standings, badges, null)).toList();
    }

    /** {@code exam} is set when the parent is to see the risk for it, else null. */
    private ChapterProgress progress(MappedChapter mapped, Set<String> playable,
                                     Map<String, Standing> standings, Map<String, Instant> badges,
                                     SubjectRow exam) {
        ChapterCatalog.Chapter c = mapped.chapter();
        List<MappedSkill> inApp = mapped.skills().stream().filter(s -> playable.contains(s.code())).toList();
        List<Standing> all = inApp.stream().map(s -> standings.getOrDefault(s.code(), Standing.NEW)).toList();
        Integer progress = ExamProgress.of(all);
        Boolean notReady = exam != null && progress != null
            ? (Boolean) ExamPace.notReady(progress, exam.planFrom(), exam.examDate(), today()) : null;
        return new ChapterProgress(c.code(), c.publisher(), c.book(), c.number(), c.title(), c.sourceUrl(), progress,
            notReady,
            badges.get(c.code()),
            (int) all.stream().filter(Standing::mastered).count(), all.size(),
            mapped.skills().stream().filter(s -> !playable.contains(s.code())).map(MappedSkill::title).toList(),
            !items.advancedKinds(mapped).isEmpty(),
            c.outcomes().stream().map(o -> new OutcomeProgress(o.id(), o.text(), ExamProgress.of(inApp.stream()
                .filter(s -> s.outcomes().contains(o.id()))
                .map(s -> standings.getOrDefault(s.code(), Standing.NEW)).toList()))).toList());
    }

    /** The child's practised skills by code; a skill that is not in here is {@link Standing#NEW}. */
    private Map<String, Standing> standings(String childSub) {
        Instant now = mastery.now();
        return mastery.skills(childSub).stream().filter(r -> r.attempts() > 0)
            .collect(Collectors.toMap(Mastery.Rating::skillCode, r -> new Standing(r.state(now), r.display())));
    }

    private LocalDate today() {
        return LocalDate.ofInstant(mastery.now(), Points.ZONE);
    }

    private static ResponseStatusException conflict(String why) {
        return new ResponseStatusException(HttpStatus.CONFLICT, why);
    }

    private static ResponseStatusException invalid(String why) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, why);
    }
}
