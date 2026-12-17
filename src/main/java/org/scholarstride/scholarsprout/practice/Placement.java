package org.scholarstride.scholarsprout.practice;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.scholarstride.scholarsprout.mastery.Mastery;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * The placement test (docs#36), one per child and subject, stored in learner.placement and played as a PLACEMENT
 * practice session. The only place that knows the ladder rule.
 * <ul>
 *   <li>Ladder: the pilot chain of the subject (DECISIONS, M4 mastery), keeping active, playable skills at or below
 *       the child's grade, lowest first. It starts at the highest one of the enrolled grade.</li>
 *   <li>{@value #PASS} of {@value #RUNG_ITEMS} right without the hint passes a skill: up to the next one when there
 *       is one not yet failed, otherwise done, placed at that skill. {@value #FAIL_WRONG} wrong fails it: down to the
 *       next one below, or done (placed below the ladder) at the bottom.</li>
 *   <li>Items are served at difficulty {@value #ITEM_DIFFICULTY}; placement answers earn no points and do not move
 *       the working level. They do update Elo mastery like any graded answer.</li>
 *   <li>When done: the skill placed at and every skill below it start mastered (rating {@value #PLACED_RATING},
 *       shown about 81; due for review after {@value #PLACED_HALF_LIFE_DAYS} days) at working level
 *       {@value #PLACED_LEVEL}. Failed skills start at working level 1.</li>
 * </ul>
 */
@Service
class Placement {

    enum Subject { MATHS, ENGLISH }

    /** The pilot chains, lowest first (DECISIONS, M4 mastery, answer C). */
    static final Map<Subject, List<String>> CHAINS = Map.of(
        Subject.MATHS, List.of("M.MUL.FACTS.2-5-10", "M.MUL.FACTS.3-4", "M.MUL.FACTS.6-9"),
        Subject.ENGLISH, List.of("E.PHON.VOWELTEAMS", "E.SPELL.AI_AY"));
    static final int RUNG_ITEMS = 5;
    static final int PASS = 4;
    static final int FAIL_WRONG = RUNG_ITEMS - PASS + 1;
    static final int ITEM_DIFFICULTY = 3;
    static final double PLACED_RATING = 1450;
    static final double PLACED_HALF_LIFE_DAYS = 3;
    static final int PLACED_LEVEL = 4;

    /** A row of learner.placement. */
    record Row(UUID id, String childSub, String subject, UUID sessionId, String status, String ladder, int rung,
               int rungAnswers, int rungCorrect, Integer failedRung, String placedSkill) {

        List<String> rungs() {
            return Arrays.asList(ladder.split(","));
        }

        boolean done() {
            return "DONE".equals(status);
        }
    }

    private static final String COLUMNS = """
        id, child_sub, subject, session_id, status, array_to_string(ladder, ',') AS ladder, rung, rung_answers,
        rung_correct, failed_rung, placed_skill
        """;

    private final JdbcClient jdbc;
    private final PracticeItems items;
    private final Mastery mastery;

    Placement(JdbcClient jdbc, PracticeItems items, Mastery mastery) {
        this.jdbc = jdbc;
        this.items = items;
        this.mastery = mastery;
    }

    /** The skills a child of this grade is placed on in a subject, lowest first; empty when none. */
    List<String> ladder(Subject subject, int grade) {
        List<String> active = jdbc.sql("SELECT code FROM content.skill WHERE NOT retired AND grade <= ?")
            .param(grade).query(String.class).list();
        return items.playableAmong(CHAINS.get(subject).stream().filter(active::contains).toList());
    }

    /** The child's placement for a subject that still counts (not reset), locked. */
    @Transactional(propagation = Propagation.MANDATORY)
    Optional<Row> live(String childSub, Subject subject) {
        return jdbc.sql("SELECT " + COLUMNS
                + " FROM learner.placement WHERE child_sub = ? AND subject = ? AND reset_at IS NULL FOR UPDATE")
            .params(childSub, subject.name()).query(Row.class).optional();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    Optional<Row> forSession(UUID sessionId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM learner.placement WHERE session_id = ? FOR UPDATE")
            .param(sessionId).query(Row.class).optional();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    void create(String childSub, Subject subject, UUID sessionId, List<String> ladder) {
        jdbc.sql("""
                INSERT INTO learner.placement (id, child_sub, subject, session_id, ladder, rung, started_at)
                VALUES (?, ?, ?, ?, string_to_array(?, ','), ?, ?)
                """).params(UUID.randomUUID(), childSub, subject.name(), sessionId, String.join(",", ladder),
                ladder.size() - 1, Timestamp.from(mastery.now()))
            .update();
    }

    /** The skill the next placement item tests, or empty once placement is done. */
    static Optional<String> currentSkill(Row row) {
        return row.done() ? Optional.empty() : Optional.of(row.rungs().get(row.rung()));
    }

    /** Moves the ladder on by one graded answer ({@code right}: correct without the hint); finishes it when done. */
    @Transactional(propagation = Propagation.MANDATORY)
    void afterAnswer(Row row, boolean right) {
        if (row.done()) {
            return;
        }
        int answers = row.rungAnswers() + 1;
        int correct = row.rungCorrect() + (right ? 1 : 0);
        int rung = row.rung();
        Integer failed = row.failedRung();
        if (correct >= PASS) {
            boolean up = rung + 1 < row.rungs().size() && (failed == null || rung + 1 < failed);
            if (up) {
                move(row, rung + 1, failed);
            } else {
                finish(row, rung, failed);
            }
        } else if (answers - correct >= FAIL_WRONG) {
            failed = failed == null ? rung : Math.min(failed, rung);
            if (rung > 0) {
                move(row, rung - 1, failed);
            } else {
                finish(row, -1, failed);
            }
        } else {
            jdbc.sql("UPDATE learner.placement SET rung_answers = ?, rung_correct = ? WHERE id = ?")
                .params(answers, correct, row.id()).update();
        }
    }

    private void move(Row row, int rung, Integer failed) {
        jdbc.sql("""
                UPDATE learner.placement SET rung = ?, rung_answers = 0, rung_correct = 0, failed_rung = ? WHERE id = ?
                """).params(rung, failed, row.id()).update();
    }

    /** Placement is done at {@code placed} (an index into the ladder; −1 below it): sets the starting levels. */
    private void finish(Row row, int placed, Integer failed) {
        Timestamp now = Timestamp.from(mastery.now());
        List<String> rungs = row.rungs();
        jdbc.sql("""
                UPDATE learner.placement SET status = 'DONE', rung_answers = 0, rung_correct = 0, failed_rung = ?,
                  placed_skill = ?, finished_at = ? WHERE id = ?
                """).params(failed, placed < 0 ? null : rungs.get(placed), now, row.id()).update();
        for (int i = 0; i < rungs.size(); i++) {
            String skill = rungs.get(i);
            if (i <= placed) {
                jdbc.sql("""
                        INSERT INTO learner.skill_mastery (child_sub, skill_code, rating, attempts, last_practised_at,
                          half_life_days, review_passes, ever_mastered)
                        VALUES (?, ?, ?, 1, ?, ?, 2, TRUE)
                        ON CONFLICT (child_sub, skill_code) DO UPDATE SET
                          rating = GREATEST(skill_mastery.rating, EXCLUDED.rating),
                          attempts = GREATEST(skill_mastery.attempts, 1), last_practised_at = EXCLUDED.last_practised_at,
                          half_life_days = GREATEST(skill_mastery.half_life_days, EXCLUDED.half_life_days),
                          review_passes = GREATEST(skill_mastery.review_passes, 2), ever_mastered = TRUE, rusty = FALSE,
                          relearning = FALSE, review_answers = 0, review_correct = 0, review_slow = 0
                        """).params(row.childSub(), skill, PLACED_RATING, now, PLACED_HALF_LIFE_DAYS).update();
                setLevel(row.childSub(), skill, PLACED_LEVEL);
            } else if (failed != null && i >= failed) {
                setLevel(row.childSub(), skill, SkillLevels.MIN);
            }
        }
    }

    private void setLevel(String childSub, String skill, int level) {
        jdbc.sql("""
                INSERT INTO learner.skill_level (child_sub, skill_code, level) VALUES (?, ?, ?)
                ON CONFLICT (child_sub, skill_code) DO UPDATE SET level = EXCLUDED.level, correct_streak = 0,
                  wrong_streak = 0, hint_next = FALSE, updated_at = now()
                """).params(childSub, skill, level).update();
    }

    /** Matches {@code PlacementStatus}. */
    record Status(Subject subject, String status, UUID sessionId) {
    }

    /** Status per subject that has placement skills at the child's grade. */
    @Transactional(readOnly = true)
    List<Status> overview(String childSub, int grade) {
        List<Status> out = new ArrayList<>();
        for (Subject subject : Subject.values()) {
            if (ladder(subject, grade).isEmpty()) {
                continue;
            }
            Optional<Row> row = jdbc.sql("SELECT " + COLUMNS
                    + " FROM learner.placement WHERE child_sub = ? AND subject = ? AND reset_at IS NULL")
                .params(childSub, subject.name()).query(Row.class).optional();
            out.add(row.map(r -> r.done() ? new Status(subject, "DONE", null)
                    : new Status(subject, "IN_PROGRESS", r.sessionId()))
                .orElse(new Status(subject, "NOT_STARTED", null)));
        }
        return out;
    }

    /** Resets the child's live placement for a subject (kept for history); its open session is finished. */
    @Transactional
    void reset(String childSub, Subject subject, String adminSub) {
        if (jdbc.sql("SELECT count(*) FROM learner.child_profile WHERE child_sub = ?").param(childSub)
            .query(Long.class).single() == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile for this sub");
        }
        live(childSub, subject).ifPresent(row -> {
            jdbc.sql("UPDATE learner.placement SET reset_at = ?, reset_by = ? WHERE id = ?")
                .params(Timestamp.from(mastery.now()), adminSub, row.id()).update();
            jdbc.sql("""
                    UPDATE learner.practice_session SET status = 'FINISHED', finished_at = now(), current_slot = NULL,
                      current_item = NULL, current_skill_code = NULL, current_served_at = NULL,
                      current_hint_used = FALSE, current_slot_role = NULL
                    WHERE id = ? AND status = 'ACTIVE'
                    """).param(row.sessionId()).update();
        });
    }
}
