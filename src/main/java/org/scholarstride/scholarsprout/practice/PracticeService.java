package org.scholarstride.scholarsprout.practice;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.scholarstride.scholarsprout.practice.PracticeApi.AnsweredItem;
import org.scholarstride.scholarsprout.practice.PracticeApi.AttemptRequest;
import org.scholarstride.scholarsprout.practice.PracticeApi.AttemptResult;
import org.scholarstride.scholarsprout.practice.PracticeApi.Feedback;
import org.scholarstride.scholarsprout.practice.PracticeApi.Hint;
import org.scholarstride.scholarsprout.practice.PracticeApi.Kind;
import org.scholarstride.scholarsprout.practice.PracticeApi.PracticeSession;
import org.scholarstride.scholarsprout.practice.PracticeApi.ServedItem;
import org.scholarstride.scholarsprout.practice.PracticeApi.SessionSummary;
import org.scholarstride.scholarsprout.book.ChildBooks;
import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog;
import org.scholarstride.scholarsprout.content.generator.GeneratorRegistry.AdvancedKind;
import org.scholarstride.scholarsprout.exam.ExamSeasons;
import org.scholarstride.scholarsprout.exam.ExamSeasons.QuestSubject;
import org.scholarstride.scholarsprout.mastery.Mastery;
import org.scholarstride.scholarsprout.mission.Missions;
import org.scholarstride.scholarsprout.passage.Passages;
import org.scholarstride.scholarsprout.points.Points;
import org.scholarstride.scholarsprout.reward.Rewards;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Practice sessions (docs#13). A child reaches only their own sessions: every lookup is by session id and the
 * caller's sub, so another child's session is a 404. Each call locks the session row, so answers to one session
 * are graded one at a time. Items follow the child's working level for the skill ({@link SkillLevels}, docs#14).
 * Points come from {@link Points} (docs#15), decided once per answer and stored with it.
 * A Daily Mix (docs#16) takes turns between its skills and is complete once {@code item_count} items are answered;
 * the answer that completes it writes the Daily Mix bonus. Each item's skill is kept with it (current_skill_code),
 * so levels, guardrails and grading follow the item's own skill. Each new answer also updates the child's Elo mastery
 * for the skill and the item's atom ({@link Mastery}, docs#33) in the same transaction; a retried answer does not.
 */
@Service
class PracticeService {

    static final String ACTIVE = "ACTIVE";
    static final String FINISHED = "FINISHED";

    /** Questions in an advanced practice (docs#131): fewer than ordinary ones, because each has several steps. */
    static final int ADVANCED_ITEMS = 5;

    /** A row of learner.practice_session. */
    record SessionRow(UUID id, String childSub, String kind, String skillCode, String mixSkills, Integer itemCount,
                      String status, OffsetDateTime startedAt, OffsetDateTime finishedAt, int nextSlot,
                      Integer currentSlot, String currentItem, String currentSkillCode,
                      OffsetDateTime currentServedAt, boolean currentHintUsed, String slotPlan,
                      String currentRole, LocalDate questDay, String questPhase, String missionCode, boolean missionKnown,
                      String chapterCode, boolean advanced, String passageCode, Integer passagePart, LocalDate proofWeek) {

        boolean isMix() {
            return Kind.DAILY_MIX.name().equals(kind);
        }

        boolean isQuest() {
            return Kind.EXAM.name().equals(kind);
        }

        boolean isMission() {
            return Kind.MISSION.name().equals(kind);
        }

        boolean isBook() {
            return Kind.BOOK.name().equals(kind);
        }

        boolean isPassage() {
            return Kind.PASSAGE.name().equals(kind);
        }

        /** Several skills, complete after item_count answers. */
        boolean isFixedLength() {
            return isMix() || isQuest() || isMission() || isBook() || isPassage() || isProof();
        }

        boolean isProof() {
            return Kind.PROOF.name().equals(kind);
        }

        boolean isPlacement() {
            return Kind.PLACEMENT.name().equals(kind);
        }

        /** The skills of a Mix, quest, mission, chapter or story in serving order; the one skill of a SKILL session. */
        List<String> skills() {
            return isFixedLength() ? Arrays.asList(mixSkills.split(",")) : List.of(skillCode);
        }

        /** The planned slots (docs#35), or null when the session has none. */
        List<String> plan() {
            return slotPlan == null ? null : Arrays.asList(slotPlan.split(",", -1));
        }

        SlotPlan.Role role() {
            return currentRole == null ? SlotPlan.Role.PRACTICE : SlotPlan.Role.valueOf(currentRole);
        }
    }

    /** The stored part of an attempt needed to answer a retry or to look back at it. */
    record AttemptRow(UUID id, UUID sessionId, int slot, String skillCode, String itemKind, UUID itemId,
                      Integer itemVersion, String generatorId, Integer generatorVersion, Long generatorSeed,
                      String generatorParams, int difficulty, boolean correct, String errorTag, boolean hintUsed,
                      int pointsAwarded, String response, String role, long durationMs) {
    }

    private static final String ATTEMPT_COLUMNS = """
        id, session_id, slot, skill_code, item_kind, item_id, item_version, generator_id, generator_version,
        generator_seed, generator_params::text AS generator_params, difficulty, correct, error_tag, hint_used,
        points_awarded, response, role, duration_ms
        """;

    private static final String SESSION_COLUMNS = """
        id, child_sub, kind, skill_code, array_to_string(mix_skills, ',') AS mix_skills, item_count, status,
        started_at, finished_at, next_slot, current_slot, current_item::text AS current_item, current_skill_code,
        current_served_at, current_hint_used, array_to_string(slot_plan, ',') AS slot_plan, current_slot_role AS current_role,
        quest_day, quest_phase, mission_code, mission_known, chapter_code, advanced,
        passage_code, passage_part, proof_week
        """;

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final PracticeItems items;
    private final SkillLevels levels;
    private final Points points;
    private final DailyMix mix;
    private final Mastery mastery;
    private final Placement placement;
    private final PowerUps powerUps;
    private final ExamSeasons exams;
    private final ExamQuest quests;
    private final Missions missions;
    private final Passages passages;
    private final ChildBooks books;
    private final BookPractice bookPractice;
    private final ChapterCatalog chapters;
    private final Rewards rewards;
    private final ProofPlan proofs;

    PracticeService(JdbcClient jdbc, JsonMapper json, PracticeItems items, SkillLevels levels, Points points,
                    DailyMix mix, Mastery mastery, Placement placement, PowerUps powerUps,
                    ExamSeasons exams, ExamQuest quests, Missions missions, Passages passages, ChildBooks books,
                    BookPractice bookPractice, ChapterCatalog chapters, Rewards rewards, ProofPlan proofs) {
        this.rewards = rewards;
        this.proofs = proofs;
        this.books = books;
        this.bookPractice = bookPractice;
        this.chapters = chapters;
        this.missions = missions;
        this.passages = passages;
        this.exams = exams;
        this.quests = quests;
        this.placement = placement;
        this.powerUps = powerUps;
        this.jdbc = jdbc;
        this.json = json;
        this.items = items;
        this.levels = levels;
        this.points = points;
        this.mix = mix;
        this.mastery = mastery;
    }

    @Transactional
    public PracticeSession start(String childSub, String skillCode) {
        int grade = grade(childSub);
        boolean visible = jdbc.sql("SELECT count(*) FROM content.skill WHERE code = ? AND NOT retired AND grade <= ?")
            .params(skillCode, grade).query(Long.class).single() > 0;
        if (!visible || !items.playable(skillCode)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No playable skill " + skillCode + " for this child");
        }
        UUID id = UUID.randomUUID();
        List<String> check = mix.hiddenCheck(childSub, grade, skillCode);
        jdbc.sql("""
                INSERT INTO learner.practice_session (id, child_sub, skill_code, slot_plan)
                VALUES (?, ?, ?, string_to_array(?, ','))
                """).params(id, childSub, skillCode, check == null ? null : String.join(",", check)).update();
        SessionRow row = lock(childSub, id);
        ServedItem first = serve(row).orElse(null);
        return new PracticeSession(id, Kind.SKILL, skillCode, null, null, null, null, null, null, row.status(), row.startedAt(),
            first);
    }

    /** Starts a Daily Mix (docs#16) on the child's focus skills, or every playable skill up to their grade. */
    @Transactional
    public PracticeSession startMix(String childSub) {
        requireMixOn(childSub);
        DailyMix.Plan plan = mix.plan(childSub, grade(childSub))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No playable skill for this child"));
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO learner.practice_session (id, child_sub, kind, mix_skills, item_count, slot_plan)
                VALUES (?, ?, 'DAILY_MIX', string_to_array(?, ','), ?, string_to_array(?, ','))
                """).params(id, childSub, String.join(",", plan.skills()), plan.itemCount(),
                plan.slotPlan() == null ? null : String.join(",", plan.slotPlan())).update();
        SessionRow row = lock(childSub, id);
        ServedItem first = serve(row).orElse(null);
        return new PracticeSession(id, Kind.DAILY_MIX, null, null, null, plan.skills(), plan.itemCount(), null, null,
            row.status(), row.startedAt(), first);
    }

    /**
     * Starts the day's exam quest (docs#64) or resumes it; 409 when exam mode is off or today's quest is done, 404 when
     * the exams have no playable skill. Two starts at once meet on the one-quest-a-day index and get the same quest.
     */
    @Transactional
    public PracticeSession startQuest(String childSub) {
        int grade = grade(childSub);
        List<QuestSubject> coming = comingExams(childSub);
        LocalDate today = today();
        Optional<UUID> existing = questOf(childSub, today);
        if (existing.isEmpty()) {
            ExamQuest.Plan plan = quests.plan(childSub, grade, coming, null).orElseThrow(PracticeService::noQuest);
            jdbc.sql("""
                    INSERT INTO learner.practice_session (id, child_sub, kind, mix_skills, item_count, slot_plan,
                      quest_day, quest_phase)
                    VALUES (?, ?, 'EXAM', string_to_array(?, ','), ?, string_to_array(?, ','), ?, ?)
                    ON CONFLICT DO NOTHING
                    """).params(UUID.randomUUID(), childSub, String.join(",", plan.skills()), plan.itemCount(),
                    String.join(",", plan.slotPlan()), today, plan.phase().name()).update();
        }
        UUID id = existing.or(() -> questOf(childSub, today)).orElseThrow();
        SessionRow row = lock(childSub, id);
        int answered = answered(id);
        if (answered >= row.itemCount()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Today's exam quest is done");
        }
        if (!ACTIVE.equals(row.status())) { // stopped early: the same quest goes on
            jdbc.sql("UPDATE learner.practice_session SET status = 'ACTIVE', finished_at = NULL WHERE id = ?")
                .param(id).update();
        }
        row = inChosenChapters(lock(childSub, id), coming);
        ServedItem first = serve(row, ExamQuest.chapters(coming)).orElse(null);
        return new PracticeSession(id, Kind.EXAM, null, null, null, row.skills(), row.itemCount(), answered,
            ExamQuest.Phase.valueOf(row.questPhase()), row.status(), row.startedAt(), first);
    }

    /**
     * Starts the quick check of a chapter mission (docs#106): one slot per question it names, each on its own skill and
     * atom, or a written question (docs#184). A question this API cannot ask is left out; 404 when none is left.
     */
    @Transactional
    public PracticeSession startMission(String childSub, String missionCode) {
        List<Missions.Check> checks = missions.checks(missionCode, grade(childSub));
        List<String> playable = items.playableAmong(checks.stream().map(Missions.Check::skill).distinct().toList());
        List<SlotPlan.Planned> planned = checks.stream().flatMap(c -> c.item() != null
            ? items.written(c.item(), c.skill())
                .map(w -> new SlotPlan.Planned(SlotPlan.Role.PRACTICE, c.skill(), null, false, w)).stream()
            : Stream.of(new SlotPlan.Planned(SlotPlan.Role.PRACTICE, c.skill(), c.atom(), false))
                .filter(p -> playable.contains(p.skillCode()))).toList();
        List<String> skills = planned.stream().map(SlotPlan.Planned::skillCode).distinct().toList();
        List<String> slots = planned.stream().map(SlotPlan.Planned::encode).toList();
        if (slots.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No playable question in this mission");
        }
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO learner.practice_session (id, child_sub, kind, mission_code, mission_known, mix_skills,
                  item_count, slot_plan)
                VALUES (?, ?, 'MISSION', ?, ?, string_to_array(?, ','), ?, string_to_array(?, ','))
                """).params(id, childSub, missionCode, missions.allMastered(childSub, skills),
                String.join(",", skills), slots.size(),
                String.join(",", slots)).update();
        SessionRow row = lock(childSub, id);
        ServedItem first = serve(row).orElse(null);
        return new PracticeSession(id, Kind.MISSION, null, missionCode, null, skills, slots.size(), null, null,
            row.status(), row.startedAt(), first);
    }

    /**
     * Starts the questions of one part of a reading story (docs#179), in story order. 404 when the child has no such part
     * or the active pack none of its questions, 409 while the part cannot have been read yet.
     */
    @Transactional
    public PracticeSession startPassage(String childSub, String passageCode, int part) {
        List<SlotPlan.Planned> planned = passages.questions(childSub, passageCode, part).stream()
            .flatMap(q -> items.written(q.item(), q.skill())
                .map(w -> new SlotPlan.Planned(SlotPlan.Role.PRACTICE, q.skill(), null, false, w)).stream()).toList();
        if (planned.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No question on this part of the story");
        }
        List<String> skills = planned.stream().map(SlotPlan.Planned::skillCode).distinct().toList();
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO learner.practice_session (id, child_sub, kind, passage_code, passage_part, mix_skills,
                  item_count, slot_plan)
                VALUES (?, ?, 'PASSAGE', ?, ?, string_to_array(?, ','), ?, string_to_array(?, ','))
                """).params(id, childSub, passageCode, part, String.join(",", skills), planned.size(),
                planned.stream().map(SlotPlan.Planned::encode).collect(Collectors.joining(","))).update();
        SessionRow row = lock(childSub, id);
        ServedItem first = serve(row).orElse(null);
        return new PracticeSession(id, Kind.PASSAGE, null, null, null, passageCode, part, skills, planned.size(), null, null,
            row.status(), row.startedAt(), first);
    }

    /**
     * Starts practice on one chapter of the child's textbook (docs#120), exam mode or not; 404 when the chapter is not in
     * their book or has no questions in this API. Every item stays inside the chapter's question limits (docs#102).
     */
    @Transactional
    public PracticeSession startBook(String childSub, String chapterCode) {
        int grade = grade(childSub);
        if (!books.follows(childSub, chapterCode)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No such chapter in this child's book");
        }
        Map<String, List<String>> limits = chapterLimits(chapterCode);
        BookPractice.Plan plan = bookPractice.plan(childSub, grade, List.copyOf(limits.keySet()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No playable question in this chapter"));
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO learner.practice_session (id, child_sub, kind, chapter_code, mix_skills, item_count, slot_plan)
                VALUES (?, ?, 'BOOK', ?, string_to_array(?, ','), ?, string_to_array(?, ','))
                """).params(id, childSub, chapterCode, String.join(",", plan.skills()), plan.itemCount(),
                String.join(",", plan.slotPlan())).update();
        SessionRow row = lock(childSub, id);
        ServedItem first = serve(row, limits).orElse(null);
        return new PracticeSession(id, Kind.BOOK, null, null, chapterCode, plan.skills(), plan.itemCount(), null, null,
            row.status(), row.startedAt(), first);
    }

    /**
     * Starts the advanced practice of a chapter of the child's textbook (docs#131); 404 when the chapter is not in their
     * book or has no advanced questions. Kinds the child has not answered yet come first, then those answered longest ago.
     */
    @Transactional
    public PracticeSession startAdvanced(String childSub, String chapterCode) {
        grade(childSub);
        if (!books.follows(childSub, chapterCode)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No such chapter in this child's book");
        }
        ChapterCatalog.MappedChapter chapter = chapters.mapped(List.of(chapterCode)).get(chapterCode);
        List<AdvancedKind> kinds = new ArrayList<>(chapter == null ? List.of() : items.advancedKinds(chapter));
        if (kinds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No advanced question in this chapter");
        }
        List<AdvancedKind> answered = jdbc.sql("""
                SELECT skill_code AS skill, atom FROM learner.attempt WHERE child_sub = ? AND advanced
                GROUP BY skill_code, atom ORDER BY max(answered_at), atom
                """).param(childSub).query(AdvancedKind.class).list();
        UUID id = UUID.randomUUID();
        Collections.shuffle(kinds, new Random(id.getMostSignificantBits()));
        kinds.sort(Comparator.comparingInt(answered::indexOf)); // -1, not answered yet, sorts first
        List<AdvancedKind> asked = kinds.subList(0, Math.min(ADVANCED_ITEMS, kinds.size()));
        List<String> skills = asked.stream().map(AdvancedKind::skill).distinct().toList();
        jdbc.sql("""
                INSERT INTO learner.practice_session (id, child_sub, kind, advanced, chapter_code, mix_skills, item_count,
                  slot_plan)
                VALUES (?, ?, 'BOOK', TRUE, ?, string_to_array(?, ','), ?, string_to_array(?, ','))
                """).params(id, childSub, chapterCode, String.join(",", skills), asked.size(),
                asked.stream().map(k -> new SlotPlan.Planned(SlotPlan.Role.PRACTICE, k.skill(), k.atom(), false).encode())
                    .collect(Collectors.joining(","))).update();
        SessionRow row = lock(childSub, id);
        ServedItem first = serve(row).orElse(null);
        return new PracticeSession(id, Kind.BOOK, null, null, chapterCode, skills, asked.size(), null, null,
            row.status(), row.startedAt(), first);
    }

    /**
     * Starts the Proof Round of the week that just ended (docs#160) or goes on with it; 404 when there is none to take, 409
     * once it is done. Two starts at once meet on the one-a-week index and get the same questions.
     */
    @Transactional
    public PracticeSession startProof(String childSub) {
        int grade = grade(childSub);
        Rewards.ProofWeek week = rewards.proofWeek(childSub)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No Proof Round to take now"));
        if (week.done()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This week's Proof Round is done");
        }
        Optional<UUID> existing = proofOf(childSub, week.weekStart());
        if (existing.isEmpty()) {
            ProofPlan.Plan plan = proofs.plan(childSub, grade, rewards.earned(childSub, week.weekStart()));
            if (plan.slotPlan().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No Proof Round to take now");
            }
            jdbc.sql("""
                    INSERT INTO learner.practice_session (id, child_sub, kind, mix_skills, item_count, slot_plan, proof_week)
                    VALUES (?, ?, 'PROOF', string_to_array(?, ','), ?, string_to_array(?, ','), ?)
                    ON CONFLICT DO NOTHING
                    """).params(UUID.randomUUID(), childSub, String.join(",", plan.skills()), plan.slotPlan().size(),
                    String.join(",", plan.slotPlan()), week.weekStart()).update();
        }
        UUID id = existing.or(() -> proofOf(childSub, week.weekStart())).orElseThrow();
        SessionRow row = lock(childSub, id);
        ServedItem first = serveProof(row).orElse(null);
        row = lock(childSub, id);
        return new PracticeSession(id, Kind.PROOF, null, null, null, row.skills(), row.itemCount(), answered(id), null,
            row.status(), row.startedAt(), first);
    }

    private Optional<UUID> proofOf(String childSub, LocalDate week) {
        return jdbc.sql("SELECT id FROM learner.practice_session WHERE child_sub = ? AND kind = 'PROOF' AND proof_week = ?")
            .params(childSub, week).query(UUID.class).optional();
    }

    /**
     * The next question with its clock. A round the content has no more questions for (a new pack may hold fewer) ends with
     * the ones answered, so the child is not stuck and what could not be asked does not count as wrong.
     */
    private Optional<ServedItem> serveProof(SessionRow row) {
        Optional<ServedItem> item = serve(row).map(i -> timed(row.id(), i));
        int answered = answered(row.id());
        if (item.isEmpty() && answered > 0 && answered < row.itemCount()) {
            jdbc.sql("UPDATE learner.practice_session SET item_count = ? WHERE id = ?").params(answered, row.id()).update();
        }
        return item;
    }

    /** The open question with the time left on it, from the database clock as {@link #attempt} times it. */
    private ServedItem timed(UUID sessionId, ServedItem item) {
        return item.timed(jdbc.sql("""
                SELECT GREATEST(0, ceil(? - EXTRACT(EPOCH FROM (now() - current_served_at))))::int
                FROM learner.practice_session WHERE id = ?
                """).params(Rewards.PROOF_SECONDS, sessionId).query(Integer.class).single());
    }

    private void requireProofOpen(SessionRow row) {
        if (!rewards.proofOpen(row.proofWeek())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This Proof Round is over");
        }
    }

    /** The chapters whose question limits hold for each skill of a chapter; 409 while it is not in the content. */
    private Map<String, List<String>> chapterLimits(String chapterCode) {
        ChapterCatalog.MappedChapter chapter = chapters.mapped(List.of(chapterCode)).get(chapterCode);
        if (chapter == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This chapter is not available now");
        }
        Map<String, List<String>> limits = new LinkedHashMap<>();
        chapter.skills().forEach(k -> limits.put(k.code(), k.limits(chapterCode)));
        return limits;
    }

    private Optional<UUID> questOf(String childSub, LocalDate day) {
        return jdbc.sql("SELECT id FROM learner.practice_session WHERE child_sub = ? AND kind = 'EXAM' AND quest_day = ?")
            .params(childSub, day).query(UUID.class).optional();
    }

    private List<QuestSubject> comingExams(String childSub) {
        return exams.coming(childSub)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Exam mode is off"));
    }

    /** The parent may change the chapters during the day: a quest with a skill no longer chosen is planned again. */
    private SessionRow inChosenChapters(SessionRow row, List<QuestSubject> coming) {
        Set<String> chosen = coming.stream().flatMap(s -> s.skills().stream()).collect(Collectors.toSet());
        if (chosen.containsAll(row.skills())) {
            return row;
        }
        ExamQuest.Plan plan = quests.plan(row.childSub(), grade(row.childSub()), coming, row.itemCount())
            .orElseThrow(PracticeService::noQuest);
        jdbc.sql("""
                UPDATE learner.practice_session SET mix_skills = string_to_array(?, ','),
                  slot_plan = string_to_array(?, ','), quest_phase = ?, item_count = ? WHERE id = ?
                """).params(String.join(",", plan.skills()), String.join(",", plan.slotPlan()), plan.phase().name(),
                Math.min(row.itemCount(), answered(row.id()) + plan.itemCount()), row.id()).update();
        if (row.currentSkillCode() != null && !chosen.contains(row.currentSkillCode())) {
            clearCurrent(row.id());
        }
        return lock(row.childSub(), row.id());
    }

    private static ResponseStatusException noQuest() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No playable skill in the exam's chapters");
    }

    /** While exam mode is on, the Daily Mix is paused completely (DECISIONS, Exam Prep, answer D). */
    private void requireMixOn(String childSub) {
        if (exams.examModeOn(childSub)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The Daily Mix is paused while exam mode is on");
        }
    }

    private LocalDate today() {
        return LocalDate.ofInstant(mastery.now(), Points.ZONE);
    }

    /**
     * Starts the placement test for a subject (docs#36), or resumes the unfinished one; 409 once it is done, 404
     * when the child's grade has no placement skill in the subject.
     */
    @Transactional
    public PracticeSession startPlacement(String childSub, Placement.Subject subject) {
        int grade = grade(childSub);
        List<String> ladder = placement.ladder(subject, grade);
        if (ladder.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No placement in " + subject + " for this grade");
        }
        Optional<Placement.Row> live = placement.live(childSub, subject);
        UUID id;
        if (live.isPresent()) {
            if (live.get().done()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Placement in " + subject + " is already done");
            }
            id = live.get().sessionId();
        } else {
            id = UUID.randomUUID();
            jdbc.sql("INSERT INTO learner.practice_session (id, child_sub, kind) VALUES (?, ?, 'PLACEMENT')")
                .params(id, childSub).update();
            placement.create(childSub, subject, id, ladder);
        }
        SessionRow row = lock(childSub, id);
        ServedItem first = serve(row).orElse(null);
        return new PracticeSession(id, Kind.PLACEMENT, null, null, null, null, null, answered(id), null, row.status(), row.startedAt(),
            first);
    }

    private int grade(String childSub) {
        return jdbc.sql("SELECT grade FROM learner.child_profile WHERE child_sub = ?").param(childSub)
            .query(Integer.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile yet"));
    }

    @Transactional
    public Optional<ServedItem> next(String childSub, UUID sessionId) {
        SessionRow row = active(childSub, sessionId);
        if (row.isMix()) {
            requireMixOn(childSub);
        } else if (row.isQuest()) {
            List<QuestSubject> coming = comingExams(childSub);
            if (!row.questDay().equals(today())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This exam quest's day is over");
            }
            return serve(inChosenChapters(row, coming), ExamQuest.chapters(coming));
        } else if (row.isBook() && !row.advanced()) {
            return serve(row, chapterLimits(row.chapterCode()));
        } else if (row.isProof()) {
            requireProofOpen(row);
            return serveProof(row);
        }
        return serve(row);
    }

    @Transactional
    public Hint hint(String childSub, UUID sessionId) {
        SessionRow row = active(childSub, sessionId);
        if (row.isProof()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A Proof Round has no hints");
        }
        if (row.currentItem() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No item to give a hint for");
        }
        PracticeItem item = rebuildCurrent(row).orElseThrow(PracticeService::gone);
        jdbc.sql("UPDATE learner.practice_session SET current_hint_used = TRUE WHERE id = ?").param(sessionId).update();
        return new Hint(row.currentSlot(), item.hint());
    }

    /**
     * The answered questions of a session with their answers and feedback (docs#138), to look back at. Only answered ones:
     * the open item stays hidden. One that can no longer be built is left out, and the others keep their numbers.
     */
    @Transactional(readOnly = true)
    public List<AnsweredItem> answers(String childSub, UUID sessionId) {
        String kind = jdbc.sql("SELECT kind FROM learner.practice_session WHERE id = ? AND child_sub = ?")
            .params(sessionId, childSub).query(String.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such session"));
        List<AttemptRow> rows = jdbc.sql("SELECT " + ATTEMPT_COLUMNS
            + " FROM learner.attempt WHERE session_id = ? ORDER BY slot").param(sessionId).query(AttemptRow.class).list();
        List<AnsweredItem> out = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            AttemptRow a = rows.get(i);
            try {
                // A static item's options were shuffled by the slot's seed, which the attempt does not store.
                ItemRef ref = ItemRef.STATIC.equals(a.itemKind()) ? ItemRef.ofStatic(a.itemId(), a.itemVersion(),
                    PracticeItems.seed(childSub, sessionId, a.slot()), a.difficulty()) : ref(a);
                PracticeItem item = items.build(ref, a.skillCode());
                out.add(new AnsweredItem(i + 1, item.served(a.slot(), false, SlotPlan.Role.valueOf(a.role()).shown()),
                    a.response(), result(a.id(), a.slot(), a.correct(), a.errorTag(), a.hintUsed(), a.pointsAwarded(),
                    late(Kind.PROOF.name().equals(kind), a.durationMs()), item)));
            } catch (IllegalStateException | IllegalArgumentException e) {
                // Its content or generator changed since (as in rebuildCurrent).
            }
        }
        return out;
    }

    @Transactional
    public AttemptResult attempt(String childSub, UUID sessionId, AttemptRequest req) {
        SessionRow row = lock(childSub, sessionId);
        Optional<AttemptRow> earlier = jdbc.sql("SELECT " + ATTEMPT_COLUMNS + " FROM learner.attempt WHERE id = ?")
            .param(req.attemptId()).query(AttemptRow.class).optional();
        if (earlier.isPresent()) {
            AttemptRow a = earlier.get();
            if (!a.sessionId().equals(sessionId) || a.slot() != req.slot()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This attemptId was used for another answer");
            }
            PracticeItem item = items.build(ref(a), a.skillCode());
            return result(a.id(), a.slot(), a.correct(), a.errorTag(), a.hintUsed(), a.pointsAwarded(),
                late(row.isProof(), a.durationMs()), item);
        }
        if (!ACTIVE.equals(row.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The session is finished");
        }
        if (row.currentItem() == null || row.currentSlot() != req.slot().intValue()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Slot " + req.slot() + " is not the current item");
        }
        if (row.isProof()) {
            requireProofOpen(row);
        }
        ItemRef ref = ref(row.currentItem());
        PracticeItem item = rebuildCurrent(row).orElseThrow(PracticeService::gone);
        Grader.Grade grade = Grader.grade(item, req.response());
        // Time on item from the database clock only: now() is fixed for the transaction, so it is also answered_at.
        long durationMs = jdbc.sql("SELECT GREATEST(0, (EXTRACT(EPOCH FROM (now() - ?::timestamptz)) * 1000)::bigint)")
            .param(row.currentServedAt()).query(Long.class).single();
        String skill = row.currentSkillCode();
        SlotPlan.Role role = row.role();
        Boolean late = late(row.isProof(), durationMs);
        // Placement answers earn no points and leave the guardrails alone (DECISIONS, M4 mastery, answer B), and so do
        // the answers of a Proof Round: they confirm points already earned (docs#160).
        // A story read again asks the same questions: each pays once, and only its first answer says what the child knows.
        if (row.isPassage()) { // one answer at a time per child, or two sessions on a part could both be the first
            jdbc.sql("SELECT 1 FROM learner.child_profile WHERE child_sub = ? FOR UPDATE").param(childSub).query().listOfRows();
        }
        boolean askedBefore = row.isPassage() && earlierAnswers(childSub, ref.id(), false);
        Points.Award award = row.isPlacement() || row.isProof()
            || askedBefore && earlierAnswers(childSub, ref.id(), true) ? Points.Award.NONE
            : row.advanced() ? points.forAdvancedAnswer(childSub, grade.correct(), row.currentHintUsed(), durationMs)
            : points.forAnswer(childSub, skill, grade.correct(), row.currentHintUsed(), durationMs, role.isReview());
        jdbc.sql("""
                INSERT INTO learner.attempt (id, session_id, child_sub, slot, skill_code, item_kind, item_id,
                  item_version, generator_id, generator_version, generator_seed, generator_params, item_type,
                  difficulty, response, correct, error_tag, hint_used, served_at, duration_ms, points_awarded, atom,
                  role, advanced)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
            .params(req.attemptId(), sessionId, childSub, row.currentSlot(), skill, ref.kind(), ref.id(),
                ref.version(), ref.generator(), ref.generatorVersion(), ref.isStatic() ? null : ref.seed(),
                ref.isStatic() ? null : json.writeValueAsString(ref.params()), item.type(), ref.difficulty(),
                req.response(), grade.correct(), grade.errorTag(), row.currentHintUsed(), row.currentServedAt(),
                durationMs, award.points(), item.atom(), role.name(), row.advanced())
            .update();
        points.record(childSub, sessionId, req.attemptId(), award);
        if (!row.isPlacement() && !row.advanced() && !row.isProof() && !askedBefore) {
            levels.record(childSub, skill, grade.correct());
        }
        // A late answer in a Proof Round may have been looked up, so it says nothing about what the child knows.
        if (!row.advanced() && !askedBefore && !Boolean.TRUE.equals(late)) {
            mastery.record(childSub, skill, item.atom(), ref.difficulty(), grade.correct(), row.currentHintUsed(),
                durationMs);
        } else if (row.advanced() && grade.correct()) { // a child tries advanced questions freely: a wrong answer changes nothing
            mastery.recordAdvancedRight(childSub, skill, row.currentHintUsed(), durationMs);
        }
        clearCurrent(sessionId);
        exams.awardBadges(childSub, skill);
        // The answer that completes a Daily Mix earns its bonus (once a day: Points decides). The session row is
        // locked, so the count reaches item_count on exactly one answer.
        if (row.isFixedLength() && answered(sessionId) == row.itemCount()) {
            if (row.isMix()) {
                points.dailyMixBonus(childSub, sessionId);
            } else if (row.isMission() && right(sessionId) >= Missions.rightNeeded(row.itemCount())) {
                missions.completed(childSub, row.missionCode(), sessionId, row.missionKnown());
            } else if (row.isQuest()) { // chapter practice pays no bonus
                exams.questCompleted(childSub, sessionId, row.questDay());
            } else if (row.isPassage()) {
                passages.completed(childSub, row.passageCode(), row.passagePart());
            }
        }
        if (row.isPlacement()) {
            placement.forSession(sessionId)
                .ifPresent(p -> placement.afterAnswer(p, grade.correct() && !row.currentHintUsed()));
        } else if (role == SlotPlan.Role.POWER_UP) {
            powerUps.afterPowerUpAnswer(childSub, grade.correct() && !row.currentHintUsed());
        } else if (!row.advanced() && !row.isProof() && !askedBefore) {
            powerUps.afterPractice(childSub, skill, grade.errorTag());
        }
        return result(req.attemptId(), row.currentSlot(), grade.correct(), grade.errorTag(), row.currentHintUsed(),
            award.points(), late, item);
    }

    @Transactional
    public SessionSummary finish(String childSub, UUID sessionId) {
        SessionRow row = lock(childSub, sessionId);
        if (ACTIVE.equals(row.status())) {
            // docs#55: a placement in progress is paused, never finished; POST /placement resumes this session.
            if (row.isPlacement() && placement.forSession(sessionId).filter(p -> !p.done()).isPresent()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Placement is still in progress; resume it with POST /placement");
            }
            // docs#160: ending it early would drop the open question, so a child could skip the hard ones.
            if (row.isProof() && answered(sessionId) < row.itemCount() && rewards.proofOpen(row.proofWeek())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "The Proof Round has questions left");
            }
            jdbc.sql("""
                    UPDATE learner.practice_session SET status = 'FINISHED', finished_at = now(), current_slot = NULL,
                      current_item = NULL, current_skill_code = NULL, current_served_at = NULL,
                      current_hint_used = FALSE, current_slot_role = NULL WHERE id = ?
                    """).param(sessionId).update();
            row = lock(childSub, sessionId);
        }
        Map<String, Object> totals = jdbc.sql("""
                SELECT count(*) AS attempts, count(*) FILTER (WHERE correct AND duration_ms <= ?) AS correct,
                  coalesce(sum(points_awarded), 0) AS points
                FROM learner.attempt WHERE session_id = ?
                """).params(row.isProof() ? Rewards.IN_TIME_MS : Long.MAX_VALUE, sessionId).query().singleRow();
        int attempts = ((Number) totals.get("attempts")).intValue();
        int bonus = jdbc.sql("""
                SELECT coalesce(sum(points), 0) FROM learner.points_ledger
                WHERE session_id = ? AND reason IN ('DAILY_MIX_COMPLETE', 'EXAM_ON_SCHEDULE', 'MISSION_COMPLETE')
                """).param(sessionId).query(Integer.class).single();
        int correct = ((Number) totals.get("correct")).intValue();
        Boolean complete = row.isFixedLength() ? attempts >= row.itemCount() : null;
        Integer rightNeeded = row.isMission() ? Missions.rightNeeded(row.itemCount()) : null;
        return new SessionSummary(row.id(), Kind.valueOf(row.kind()), row.skillCode(), row.itemCount(), complete,
            rightNeeded, row.isMission() ? complete && correct >= rightNeeded : null,
            row.isProof() ? rewards.outcome(childSub, row.proofWeek()).orElse(null) : null, row.status(), row.startedAt(),
            row.finishedAt(), attempts, correct, ((Number) totals.get("points")).intValue(), bonus);
    }

    /** The item being served is over: answered, or no longer allowed. */
    private void clearCurrent(UUID sessionId) {
        jdbc.sql("""
                UPDATE learner.practice_session SET current_slot = NULL, current_item = NULL, current_skill_code = NULL,
                  current_served_at = NULL, current_hint_used = FALSE, current_slot_role = NULL WHERE id = ?
                """).param(sessionId).update();
    }

    private int answered(UUID sessionId) {
        return jdbc.sql("SELECT count(*) FROM learner.attempt WHERE session_id = ?").param(sessionId)
            .query(Integer.class).single();
    }

    /** Whether the child has answered a written question before, or has been paid for it. */
    private boolean earlierAnswers(String childSub, UUID itemId, boolean paid) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM learner.attempt WHERE child_sub = ? AND item_id = ? AND points_awarded >= ?)")
            .params(childSub, itemId, paid ? 1 : 0).query(Boolean.class).single();
    }

    private int right(UUID sessionId) {
        return jdbc.sql("SELECT count(*) FROM learner.attempt WHERE session_id = ? AND correct").param(sessionId)
            .query(Integer.class).single();
    }

    private Optional<ServedItem> serve(SessionRow row) {
        return serve(row, Map.of());
    }

    /**
     * The current unanswered item, or a new one; empty when the skill has nothing more to serve.
     *
     * @param chapters for an exam quest or chapter practice, the chapters whose limits hold for each skill: items stay inside their scope
     *                 (docs#102), so an open item that may be outside it is replaced
     */
    private Optional<ServedItem> serve(SessionRow row, Map<String, List<String>> chapters) {
        boolean skippedWithHint = false;
        if (row.currentItem() != null) {
            Optional<PracticeItem> current = items.inScope(row.childSub(), ref(row.currentItem()),
                row.currentSkillCode(), chapters.getOrDefault(row.currentSkillCode(), List.of()))
                ? rebuildCurrent(row) : Optional.empty();
            if (current.isPresent()) {
                // Asking again shows the hint if it opened shown or the child asked for it.
                return Optional.of(current.get().served(row.currentSlot(), row.currentHintUsed(), row.role().shown()));
            }
            // The current item can no longer be rebuilt (content or generator changed) or served: its slot is skipped, and
            // a hint it opened with (or the child asked for) carries to the item replacing it.
            skippedWithHint = row.currentHintUsed();
        }
        if (row.isFixedLength() && answered(row.id()) >= row.itemCount()) {
            return Optional.empty();
        }
        int slot = row.nextSlot();
        Set<String> servedStatic = Set.copyOf(jdbc.sql("""
                SELECT item_id::text || '/' || item_version FROM learner.attempt
                WHERE session_id = ? AND item_kind = 'STATIC'
                """).param(row.id()).query(String.class).list());
        if (row.isPlacement()) {
            return servePlacement(row, slot, servedStatic, skippedWithHint);
        }
        if (row.advanced()) {
            return serveAdvanced(row, slot, skippedWithHint);
        }
        // A planned slot (docs#35) serves its skill for its role; otherwise, or when the planned skill has nothing
        // left, skills take turns, and a skill with nothing left to serve passes its turn to the next one.
        List<String> plan = row.plan();
        Optional<SlotPlan.Planned> planned = SlotPlan.at(plan, slot);
        if (row.isPassage() && planned.isEmpty()) {
            return Optional.empty(); // a story asks its own questions only
        }
        // A written question the plan names (docs#184) is kept for its own slot, so no check asks it twice.
        Set<String> notNow = new HashSet<>(servedStatic);
        notNow.addAll(SlotPlan.written(plan));
        if (row.isProof()) {
            // docs#160: a written question seen in practice, with its answer, proves little; it waits until nothing else is left.
            notNow.addAll(jdbc.sql("""
                    SELECT DISTINCT item_id::text || '/' || item_version FROM learner.attempt
                    WHERE child_sub = ? AND item_kind = 'STATIC'
                    """).param(row.childSub()).query(String.class).list());
        }
        SlotPlan.Role role = SlotPlan.Role.PRACTICE;
        boolean hintFirst = false;
        String skill = null;
        SkillLevels.Serving level = null;
        Optional<ItemRef> ref = Optional.empty();
        if (planned.isPresent() && planned.get().role() == SlotPlan.Role.POWER_UP) {
            // A Power-up slot (docs#37) serves what the open Power-up practises now, if one is still open.
            Optional<PowerUps.Target> target = powerUps.target(row.childSub());
            if (target.isPresent() && items.playable(target.get().skillCode())) {
                skill = target.get().skillCode();
                level = levels.forNextItem(row.childSub(), skill);
                ref = target.get().atom() == null ? Optional.empty()
                    : items.refForAtom(row.childSub(), row.id(), skill, slot, level.level(), target.get().atom());
                if (ref.isEmpty()) {
                    ref = items.refFor(row.childSub(), row.id(), skill, slot, level.level(), servedStatic);
                }
                if (ref.isPresent()) {
                    role = SlotPlan.Role.POWER_UP;
                    hintFirst = target.get().hintFirst();
                }
            }
        } else if (planned.isPresent() && planned.get().written() != null) {
            skill = planned.get().skillCode();
            level = levels.forNextItem(row.childSub(), skill);
            ref = Optional.of(items.refForWritten(row.childSub(), row.id(), slot, planned.get().written()));
        } else if (planned.isPresent() && items.playable(planned.get().skillCode())) {
            skill = planned.get().skillCode();
            level = levels.forNextItem(row.childSub(), skill);
            if (planned.get().atom() != null) {
                ref = items.refForAtom(row.childSub(), row.id(), skill, slot, level.level(), planned.get().atom(),
                    chapters.getOrDefault(skill, List.of()));
            }
            if (ref.isEmpty()) {
                ref = items.refFor(row.childSub(), row.id(), skill, slot, level.level(), notNow,
                    chapters.getOrDefault(skill, List.of()));
            }
            if (ref.isEmpty() && row.isProof()) {
                ref = items.refFor(row.childSub(), row.id(), skill, slot, level.level(), servedStatic);
            }
            if (ref.isPresent()) {
                role = planned.get().role();
                hintFirst = planned.get().hintFirst();
            }
        }
        List<String> skills = row.skills();
        int turn = SlotPlan.turn(plan, slot);
        for (int i = 0; i < skills.size() && ref.isEmpty(); i++) {
            skill = skills.get((turn + i) % skills.size());
            level = levels.forNextItem(row.childSub(), skill);
            ref = items.refFor(row.childSub(), row.id(), skill, slot, level.level(), notNow,
                chapters.getOrDefault(skill, List.of()));
        }
        if (ref.isEmpty() && notNow.size() > servedStatic.size() && planned.isPresent()) {
            // Nothing else is left: asking one early is better than a check that cannot be finished.
            skill = planned.get().skillCode();
            level = levels.forNextItem(row.childSub(), skill);
            ref = items.refFor(row.childSub(), row.id(), skill, slot, level.level(), servedStatic);
        }
        if (ref.isEmpty()) {
            return Optional.empty();
        }
        PracticeItem item = items.build(ref.get(), skill);
        // An item that opens with its hint shown counts as hint used, like asking for it. No hint text, no hint.
        // A refresher opens with its hint until worked examples exist (DECISIONS, M4 mastery, answer G).
        // A Proof Round never shows one, and leaves a hint that is due for the child's next practice.
        boolean showHint = !row.isProof() && (level.showHint() || skippedWithHint || hintFirst) && !item.hint().isBlank();
        open(row, slot, ref.get(), skill, showHint, role);
        if (level.showHint() && !row.isProof()) {
            levels.hintShown(row.childSub(), skill);
        }
        return Optional.of(item.served(slot, showHint, role.shown()));
    }

    /** The next placement item (docs#36): the ladder's current skill at the placement difficulty, never a hint. */
    private Optional<ServedItem> servePlacement(SessionRow row, int slot, Set<String> servedStatic,
                                                boolean skippedWithHint) {
        Optional<String> skill = placement.forSession(row.id()).flatMap(Placement::currentSkill);
        if (skill.isEmpty()) {
            return Optional.empty();
        }
        Optional<ItemRef> ref = items.refFor(row.childSub(), row.id(), skill.get(), slot, Placement.ITEM_DIFFICULTY,
            servedStatic);
        if (ref.isEmpty()) {
            return Optional.empty();
        }
        PracticeItem item = items.build(ref.get(), skill.get());
        boolean showHint = skippedWithHint && !item.hint().isBlank();
        open(row, slot, ref.get(), skill.get(), showHint, SlotPlan.Role.PLACEMENT);
        return Optional.of(item.served(slot, showHint));
    }

    /** The next advanced item (docs#131): the first planned kind not answered yet, so a skipped slot loses none. */
    private Optional<ServedItem> serveAdvanced(SessionRow row, int slot, boolean skippedWithHint) {
        Set<String> answered = Set.copyOf(jdbc.sql("SELECT atom FROM learner.attempt WHERE session_id = ?")
            .param(row.id()).query(String.class).list());
        for (String entry : row.plan()) {
            SlotPlan.Planned planned = SlotPlan.Planned.decode(entry).orElseThrow();
            if (answered.contains(planned.atom())) {
                continue;
            }
            Optional<ItemRef> ref = items.refForAdvanced(row.childSub(), row.id(), slot, row.chapterCode(),
                new AdvancedKind(planned.skillCode(), planned.atom()));
            if (ref.isPresent()) {
                PracticeItem item = items.build(ref.get(), planned.skillCode());
                open(row, slot, ref.get(), planned.skillCode(), skippedWithHint, SlotPlan.Role.PRACTICE);
                return Optional.of(item.served(slot, skippedWithHint));
            }
        }
        return Optional.empty();
    }

    /** Makes an item the session's open one. */
    private void open(SessionRow row, int slot, ItemRef ref, String skill, boolean showHint, SlotPlan.Role role) {
        jdbc.sql("""
                UPDATE learner.practice_session SET current_slot = ?, current_item = ?::jsonb, current_skill_code = ?,
                  current_served_at = now(), current_hint_used = ?, next_slot = ?, current_slot_role = ? WHERE id = ?
                """).params(slot, json.writeValueAsString(ref), skill, showHint, slot + 1, role.name(), row.id())
            .update();
    }

    /** The current item, or empty when the content or generator it came from has changed so it cannot be rebuilt. */
    private Optional<PracticeItem> rebuildCurrent(SessionRow row) {
        try {
            return Optional.of(items.build(ref(row.currentItem()), row.currentSkillCode()));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static ResponseStatusException gone() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "This item is no longer available; ask for the next one");
    }

    private SessionRow active(String childSub, UUID sessionId) {
        SessionRow row = lock(childSub, sessionId);
        if (!ACTIVE.equals(row.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The session is finished");
        }
        return row;
    }

    private SessionRow lock(String childSub, UUID sessionId) {
        return jdbc.sql("SELECT " + SESSION_COLUMNS + " FROM learner.practice_session WHERE id = ? AND child_sub = ? FOR UPDATE")
            .params(sessionId, childSub).query(SessionRow.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such session"));
    }

    private ItemRef ref(String currentItem) {
        return json.readValue(currentItem, ItemRef.class);
    }

    private ItemRef ref(AttemptRow a) {
        if (ItemRef.STATIC.equals(a.itemKind())) {
            // The display order is not needed to rebuild feedback, only the answers.
            return ItemRef.ofStatic(a.itemId(), a.itemVersion(), 0L, a.difficulty());
        }
        Map<String, String> params = a.generatorParams() == null ? Map.of()
            : json.readValue(a.generatorParams(), new TypeReference<Map<String, String>>() { });
        return ItemRef.ofGenerated(a.generatorId(), a.generatorVersion(), a.generatorSeed(), params, a.difficulty());
    }

    /** Whether a Proof Round's answer came after its time; null for any other session. */
    private static Boolean late(boolean proof, long durationMs) {
        return proof ? Rewards.late(durationMs) : null;
    }

    private static AttemptResult result(UUID attemptId, int slot, boolean correct, String errorTag, boolean hintUsed,
                                        int points, Boolean late, PracticeItem item) {
        return new AttemptResult(attemptId, slot, correct, errorTag, hintUsed, points, late,
            new Feedback(item.hint(), item.explanation(), item.correctAnswer(), item.correctMedia(),
                item.evidence()));
    }
}
