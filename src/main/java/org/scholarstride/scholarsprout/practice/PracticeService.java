package org.scholarstride.scholarsprout.practice;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.scholarstride.scholarsprout.practice.PracticeApi.AttemptRequest;
import org.scholarstride.scholarsprout.practice.PracticeApi.AttemptResult;
import org.scholarstride.scholarsprout.practice.PracticeApi.Feedback;
import org.scholarstride.scholarsprout.practice.PracticeApi.Hint;
import org.scholarstride.scholarsprout.practice.PracticeApi.PracticeSession;
import org.scholarstride.scholarsprout.practice.PracticeApi.ServedItem;
import org.scholarstride.scholarsprout.practice.PracticeApi.SessionSummary;
import org.scholarstride.scholarsprout.points.Points;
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
 */
@Service
class PracticeService {

    static final String ACTIVE = "ACTIVE";
    static final String FINISHED = "FINISHED";

    /** A row of learner.practice_session. */
    record SessionRow(UUID id, String childSub, String skillCode, String status, OffsetDateTime startedAt,
                      OffsetDateTime finishedAt, int nextSlot, Integer currentSlot, String currentItem,
                      OffsetDateTime currentServedAt, boolean currentHintUsed) {
    }

    /** The stored part of an attempt needed to answer a retry. */
    record AttemptRow(UUID id, UUID sessionId, int slot, String skillCode, String itemKind, UUID itemId,
                      Integer itemVersion, String generatorId, Integer generatorVersion, Long generatorSeed,
                      String generatorParams, int difficulty, boolean correct, String errorTag, boolean hintUsed,
                      int pointsAwarded) {
    }

    private static final String SESSION_COLUMNS = """
        id, child_sub, skill_code, status, started_at, finished_at, next_slot, current_slot,
        current_item::text AS current_item, current_served_at, current_hint_used
        """;

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final PracticeItems items;
    private final SkillLevels levels;
    private final Points points;

    PracticeService(JdbcClient jdbc, JsonMapper json, PracticeItems items, SkillLevels levels, Points points) {
        this.jdbc = jdbc;
        this.json = json;
        this.items = items;
        this.levels = levels;
        this.points = points;
    }

    @Transactional
    public PracticeSession start(String childSub, String skillCode) {
        Integer grade = jdbc.sql("SELECT grade FROM learner.child_profile WHERE child_sub = ?").param(childSub)
            .query(Integer.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile yet"));
        boolean visible = jdbc.sql("SELECT count(*) FROM content.skill WHERE code = ? AND NOT retired AND grade <= ?")
            .params(skillCode, grade).query(Long.class).single() > 0;
        if (!visible || !items.playable(skillCode)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No playable skill " + skillCode + " for this child");
        }
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO learner.practice_session (id, child_sub, skill_code) VALUES (?, ?, ?)")
            .params(id, childSub, skillCode).update();
        SessionRow row = lock(childSub, id);
        ServedItem first = serve(row).orElse(null);
        return new PracticeSession(id, skillCode, row.status(), row.startedAt(), first);
    }

    @Transactional
    public Optional<ServedItem> next(String childSub, UUID sessionId) {
        return serve(active(childSub, sessionId));
    }

    @Transactional
    public Hint hint(String childSub, UUID sessionId) {
        SessionRow row = active(childSub, sessionId);
        if (row.currentItem() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No item to give a hint for");
        }
        PracticeItem item = rebuildCurrent(row).orElseThrow(PracticeService::gone);
        jdbc.sql("UPDATE learner.practice_session SET current_hint_used = TRUE WHERE id = ?").param(sessionId).update();
        return new Hint(row.currentSlot(), item.hint());
    }

    @Transactional
    public AttemptResult attempt(String childSub, UUID sessionId, AttemptRequest req) {
        SessionRow row = lock(childSub, sessionId);
        Optional<AttemptRow> earlier = jdbc.sql("""
                SELECT id, session_id, slot, skill_code, item_kind, item_id, item_version, generator_id,
                  generator_version, generator_seed, generator_params::text AS generator_params, difficulty,
                  correct, error_tag, hint_used, points_awarded
                FROM learner.attempt WHERE id = ?
                """).param(req.attemptId()).query(AttemptRow.class).optional();
        if (earlier.isPresent()) {
            AttemptRow a = earlier.get();
            if (!a.sessionId().equals(sessionId) || a.slot() != req.slot()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This attemptId was used for another answer");
            }
            PracticeItem item = items.build(ref(a), a.skillCode());
            return result(a.id(), a.slot(), a.correct(), a.errorTag(), a.hintUsed(), a.pointsAwarded(), item);
        }
        if (!ACTIVE.equals(row.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The session is finished");
        }
        if (row.currentItem() == null || row.currentSlot() != req.slot().intValue()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Slot " + req.slot() + " is not the current item");
        }
        ItemRef ref = ref(row.currentItem());
        PracticeItem item = rebuildCurrent(row).orElseThrow(PracticeService::gone);
        Grader.Grade grade = Grader.grade(item, req.response());
        // Time on item from the database clock only: now() is fixed for the transaction, so it is also answered_at.
        long durationMs = jdbc.sql("SELECT GREATEST(0, (EXTRACT(EPOCH FROM (now() - ?::timestamptz)) * 1000)::bigint)")
            .param(row.currentServedAt()).query(Long.class).single();
        Points.Award award = points.forAnswer(childSub, row.skillCode(), grade.correct(), row.currentHintUsed(),
            durationMs);
        jdbc.sql("""
                INSERT INTO learner.attempt (id, session_id, child_sub, slot, skill_code, item_kind, item_id,
                  item_version, generator_id, generator_version, generator_seed, generator_params, item_type,
                  difficulty, response, correct, error_tag, hint_used, served_at, duration_ms, points_awarded)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
            .params(req.attemptId(), sessionId, childSub, row.currentSlot(), row.skillCode(), ref.kind(), ref.id(),
                ref.version(), ref.generator(), ref.generatorVersion(), ref.isStatic() ? null : ref.seed(),
                ref.isStatic() ? null : json.writeValueAsString(ref.params()), item.type(), ref.difficulty(),
                req.response(), grade.correct(), grade.errorTag(), row.currentHintUsed(), row.currentServedAt(),
                durationMs, award.points())
            .update();
        points.record(childSub, sessionId, req.attemptId(), award);
        levels.record(childSub, row.skillCode(), grade.correct());
        jdbc.sql("""
                UPDATE learner.practice_session SET current_slot = NULL, current_item = NULL,
                  current_served_at = NULL, current_hint_used = FALSE WHERE id = ?
                """).param(sessionId).update();
        return result(req.attemptId(), row.currentSlot(), grade.correct(), grade.errorTag(), row.currentHintUsed(),
            award.points(), item);
    }

    @Transactional
    public SessionSummary finish(String childSub, UUID sessionId) {
        SessionRow row = lock(childSub, sessionId);
        if (ACTIVE.equals(row.status())) {
            jdbc.sql("""
                    UPDATE learner.practice_session SET status = 'FINISHED', finished_at = now(), current_slot = NULL,
                      current_item = NULL, current_served_at = NULL, current_hint_used = FALSE WHERE id = ?
                    """).param(sessionId).update();
            row = lock(childSub, sessionId);
        }
        Map<String, Object> totals = jdbc.sql("""
                SELECT count(*) AS attempts, count(*) FILTER (WHERE correct) AS correct,
                  coalesce(sum(points_awarded), 0) AS points
                FROM learner.attempt WHERE session_id = ?
                """).param(sessionId).query().singleRow();
        return new SessionSummary(row.id(), row.skillCode(), row.status(), row.startedAt(), row.finishedAt(),
            ((Number) totals.get("attempts")).intValue(), ((Number) totals.get("correct")).intValue(),
            ((Number) totals.get("points")).intValue());
    }

    /** The current unanswered item, or a new one; empty when the skill has nothing more to serve. */
    private Optional<ServedItem> serve(SessionRow row) {
        boolean skippedWithHint = false;
        if (row.currentItem() != null) {
            Optional<PracticeItem> current = rebuildCurrent(row);
            if (current.isPresent()) {
                // Asking again shows the hint if it opened shown or the child asked for it.
                return Optional.of(current.get().served(row.currentSlot(), row.currentHintUsed()));
            }
            // The current item can no longer be rebuilt (content or generator changed): its slot is skipped, and
            // a hint it opened with (or the child asked for) carries to the item replacing it.
            skippedWithHint = row.currentHintUsed();
        }
        int slot = row.nextSlot();
        SkillLevels.Serving level = levels.forNextItem(row.childSub(), row.skillCode());
        Set<String> servedStatic = Set.copyOf(jdbc.sql("""
                SELECT item_id::text || '/' || item_version FROM learner.attempt
                WHERE session_id = ? AND item_kind = 'STATIC'
                """).param(row.id()).query(String.class).list());
        Optional<ItemRef> ref = items.refFor(row.childSub(), row.id(), row.skillCode(), slot, level.level(),
            servedStatic);
        if (ref.isEmpty()) {
            return Optional.empty();
        }
        PracticeItem item = items.build(ref.get(), row.skillCode());
        // An item that opens with its hint shown counts as hint used, like asking for it. No hint text, no hint.
        boolean showHint = (level.showHint() || skippedWithHint) && !item.hint().isBlank();
        jdbc.sql("""
                UPDATE learner.practice_session SET current_slot = ?, current_item = ?::jsonb,
                  current_served_at = now(), current_hint_used = ?, next_slot = ? WHERE id = ?
                """).params(slot, json.writeValueAsString(ref.get()), showHint, slot + 1, row.id()).update();
        if (level.showHint()) {
            levels.hintShown(row.childSub(), row.skillCode());
        }
        return Optional.of(item.served(slot, showHint));
    }

    /** The current item, or empty when the content or generator it came from has changed so it cannot be rebuilt. */
    private Optional<PracticeItem> rebuildCurrent(SessionRow row) {
        try {
            return Optional.of(items.build(ref(row.currentItem()), row.skillCode()));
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

    private static AttemptResult result(UUID attemptId, int slot, boolean correct, String errorTag, boolean hintUsed,
                                        int points, PracticeItem item) {
        return new AttemptResult(attemptId, slot, correct, errorTag, hintUsed, points,
            new Feedback(item.hint(), item.explanation(), item.correctAnswer()));
    }
}
