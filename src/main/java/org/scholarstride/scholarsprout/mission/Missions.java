package org.scholarstride.scholarsprout.mission;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.scholarstride.scholarsprout.book.ChildBooks;
import org.scholarstride.scholarsprout.content.catalog.SkillCatalog;
import org.scholarstride.scholarsprout.exam.ExamSeasons;
import org.scholarstride.scholarsprout.mastery.Forgetting.State;
import org.scholarstride.scholarsprout.mastery.Mastery;
import org.scholarstride.scholarsprout.points.Points;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Chapter missions (docs#106): short lessons played on the device, each ending with a quick check. The steps are never
 * graded and earn nothing; only passing the check, an ordinary server-graded session, completes a mission.
 * A mission belongs to a textbook chapter or, as a topic lesson (docs#181), to a skill.
 */
@Service
public class Missions {

    /** Matches {@code MissionOverview} in the OpenAPI contract, as the records below match their names there. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record MissionOverview(String next, boolean doneToday, List<ChapterMissions> chapters) {
    }

    record ChapterMissions(String chapterCode, List<MissionSummary> missions) {
    }

    public record MissionSummary(String code, int number, String title, int minutes, boolean done, int points) {
    }

    /** The lessons of a subject's topics (docs#181), for a child with or without a book in it. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record LessonOverview(String next, List<TopicLessons> topics) {
    }

    record TopicLessons(String skillCode, String title, List<MissionSummary> lessons) {
    }

    /** Has a chapterCode or, for a topic lesson, a skillCode. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Mission(String code, String chapterCode, String skillCode, String title, int minutes, boolean done, int points,
                   int playedSteps, JsonNode steps) {
    }

    record MissionProgress(@NotNull @Min(1) Integer playedSteps) {
    }

    /** One question of the quick check: a generated one on {@code atom}, or the written question {@code item} (docs#184). */
    public record Check(String skill, String atom, UUID item) {
    }

    private record Row(String code, String chapterCode, int number, String title, int minutes, String checks) {
    }

    /**
     * A child gets the topic lessons of their own grade and this many grades below (docs#181), so that an older child does
     * not collect points from every easy lesson. Everything that opens or lists a topic lesson uses {@link #OPEN}.
     */
    public static final int LESSON_GRADES_BELOW = 1;

    /** Whether a child of {@code :grade} may open mission m, whose chapter is c (LEFT JOIN). */
    private static final String OPEN = """
        NOT m.retired AND (m.chapter_code IS NOT NULL AND c.grade <= :grade
          OR m.skill_code IS NOT NULL AND m.grade BETWEEN :grade - %d AND :grade)
        """.formatted(LESSON_GRADES_BELOW);

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final ExamSeasons exams;
    private final Mastery mastery;
    private final Points points;
    private final ChildBooks books;

    Missions(JdbcClient jdbc, JsonMapper json, ExamSeasons exams, Mastery mastery, Points points, ChildBooks books) {
        this.books = books;
        this.jdbc = jdbc;
        this.json = json;
        this.exams = exams;
        this.mastery = mastery;
        this.points = points;
    }

    /**
     * The missions of the chapters the child's coming exams are on, then of their textbooks (docs#120): the current
     * chapter first, then the rest in book order. {@code next} never comes from those other chapters.
     */
    @Transactional
    MissionOverview overview(String childSub) {
        int grade = grade(childSub);
        Set<String> chapters = new LinkedHashSet<>(exams.comingChapters(childSub));
        List<ChildBooks.Following> following = books.all(childSub);
        following.stream().filter(f -> f.current() != null).forEach(f -> chapters.add(f.current().code()));
        Set<String> nextFrom = Set.copyOf(chapters);
        following.forEach(f -> f.chapters().forEach(c -> chapters.add(c.code())));
        Map<String, Instant> done = new HashMap<>();
        // Topic lessons do not count here: one of them must not hide the exam lesson of the day.
        jdbc.sql("""
                SELECT d.mission_code, d.done_at FROM learner.mission_done d
                WHERE d.child_sub = ? AND NOT EXISTS (SELECT 1 FROM content.mission m
                  WHERE m.code = d.mission_code AND m.skill_code IS NOT NULL)
                """).param(childSub)
            .query(rs -> {
                done.put(rs.getString("mission_code"), rs.getTimestamp("done_at").toInstant());
            });
        LocalDate today = LocalDate.ofInstant(mastery.now(), Points.ZONE);
        boolean doneToday = done.values().stream().anyMatch(t -> LocalDate.ofInstant(t, Points.ZONE).equals(today));
        if (chapters.isEmpty()) {
            return new MissionOverview(null, doneToday, List.of());
        }
        Map<String, List<Row>> byChapter = jdbc.sql("""
                SELECT m.code, m.chapter_code, m.number, m.title, m.minutes, m.checks::text AS checks
                FROM content.mission m
                JOIN content.chapter c ON c.code = m.chapter_code
                WHERE NOT m.retired AND c.grade <= :grade AND m.chapter_code IN (:chapters) ORDER BY m.number, m.code
                """).param("grade", grade).param("chapters", chapters).query(Row.class).stream()
            .collect(Collectors.groupingBy(Row::chapterCode));
        Set<String> mastered = mastered(childSub);
        List<ChapterMissions> out = new ArrayList<>();
        String next = null;
        for (String chapter : chapters) {
            List<Row> rows = byChapter.getOrDefault(chapter, List.of());
            if (rows.isEmpty()) {
                continue;
            }
            for (Row r : rows) {
                if (next == null && nextFrom.contains(chapter) && !done.containsKey(r.code())) {
                    next = r.code();
                }
            }
            out.add(new ChapterMissions(chapter, rows.stream().map(r -> new MissionSummary(r.code(), r.number(),
                r.title(), r.minutes(), done.containsKey(r.code()),
                worth(done.containsKey(r.code()), r.checks(), mastered))).toList()));
        }
        return new MissionOverview(next, doneToday, out);
    }

    /**
     * The topic lessons of a subject the child may open: topics with lessons of the highest grade first, then by skill
     * code, each topic's lessons in their own order.
     */
    @Transactional(readOnly = true)
    LessonOverview lessons(String childSub, String subject) {
        record Lesson(String skillCode, String skillTitle, String code, int number, String title, int minutes,
                      String checks, boolean done) {
        }
        List<Lesson> found = jdbc.sql("""
                SELECT m.skill_code, s.title AS skill_title, m.code, m.number, m.title, m.minutes,
                  m.checks::text AS checks, d.done_at IS NOT NULL AS done
                FROM content.mission m
                JOIN content.skill s ON s.code = m.skill_code
                LEFT JOIN content.chapter c ON c.code = m.chapter_code
                LEFT JOIN learner.mission_done d ON d.mission_code = m.code AND d.child_sub = :child
                WHERE\s""" + OPEN + """
                ORDER BY max(m.grade) OVER (PARTITION BY m.skill_code) DESC, m.skill_code, m.number
                """).param("child", childSub).param("grade", grade(childSub)).query(Lesson.class).list().stream()
            .filter(l -> SkillCatalog.subject(l.skillCode()).equals(subject)).toList();
        Set<String> mastered = mastered(childSub);
        Map<String, TopicLessons> topics = new LinkedHashMap<>();
        for (Lesson l : found) {
            topics.computeIfAbsent(l.skillCode(), k -> new TopicLessons(k, l.skillTitle(), new ArrayList<>())).lessons()
                .add(new MissionSummary(l.code(), l.number(), l.title(), l.minutes(), l.done(),
                    worth(l.done(), l.checks(), mastered)));
        }
        return new LessonOverview(found.stream().filter(l -> !l.done()).map(Lesson::code).findFirst().orElse(null),
            List.copyOf(topics.values()));
    }

    /** The skills with a lesson the child may open (docs#190): a topic lesson, or a chapter mission that checks the skill. */
    @Transactional(readOnly = true)
    public Set<String> skillsTaught(String childSub) {
        return Set.copyOf(jdbc.sql("""
                SELECT DISTINCT coalesce(m.skill_code, k.value ->> 'skill')
                FROM content.mission m
                LEFT JOIN content.chapter c ON c.code = m.chapter_code
                CROSS JOIN LATERAL jsonb_array_elements(m.checks) k
                WHERE\s""" + OPEN).param("grade", grade(childSub)).query(String.class).list());
    }

    /** The lessons of {@link #skillsTaught} for one skill: its own first, then those of chapters, numbered as one path. */
    @Transactional(readOnly = true)
    public List<MissionSummary> lessonsOn(String childSub, String skillCode) {
        record Lesson(String code, String title, int minutes, String checks, boolean done) {
        }
        List<Lesson> found = jdbc.sql("""
                SELECT m.code, m.title, m.minutes, m.checks::text AS checks, d.done_at IS NOT NULL AS done
                FROM content.mission m
                LEFT JOIN content.chapter c ON c.code = m.chapter_code
                LEFT JOIN learner.mission_done d ON d.mission_code = m.code AND d.child_sub = :child
                WHERE (m.skill_code = :skill
                  OR m.skill_code IS NULL AND m.checks @> jsonb_build_array(jsonb_build_object('skill', :skill::text)))
                  AND\s""" + OPEN + """
                ORDER BY m.skill_code IS NULL, c.grade DESC, m.chapter_code, m.number
                """).param("child", childSub).param("skill", skillCode).param("grade", grade(childSub))
            .query(Lesson.class).list();
        Set<String> mastered = mastered(childSub);
        List<MissionSummary> path = new ArrayList<>();
        for (Lesson l : found) {
            path.add(new MissionSummary(l.code(), path.size() + 1, l.title(), l.minutes(), l.done(),
                worth(l.done(), l.checks(), mastered)));
        }
        return path;
    }

    @Transactional(readOnly = true)
    Mission mission(String childSub, String code) {
        return jdbc.sql("""
                SELECT m.code, m.chapter_code, m.skill_code, m.title, m.minutes, m.steps::text AS steps,
                  m.checks::text AS checks, d.done_at IS NOT NULL AS done,
                  coalesce(p.played_steps, 0) AS played_steps
                FROM content.mission m
                LEFT JOIN content.chapter c ON c.code = m.chapter_code
                LEFT JOIN learner.mission_done d ON d.mission_code = m.code AND d.child_sub = :child
                LEFT JOIN learner.mission_progress p ON p.mission_code = m.code AND p.child_sub = :child
                WHERE m.code = :code AND\s""" + OPEN).param("child", childSub).param("code", code).param("grade", grade(childSub))
            .query((rs, i) -> {
                JsonNode steps = json.readTree(rs.getString("steps"));
                boolean done = rs.getBoolean("done");
                // An import may have shortened the mission since.
                int played = done ? steps.size() : Math.min(rs.getInt("played_steps"), steps.size());
                return new Mission(rs.getString("code"), rs.getString("chapter_code"), rs.getString("skill_code"),
                    rs.getString("title"), rs.getInt("minutes"), done, worth(done, rs.getString("checks"), mastered(childSub)), played, steps);
            })
            .optional().orElseThrow(Missions::unknown);
    }

    /** Remembers how far the child has played the steps (docs#138); never goes back. It completes and pays nothing. */
    @Transactional
    void progress(String childSub, String code, int playedSteps) {
        int steps = mission(childSub, code).steps().size();
        jdbc.sql("""
                INSERT INTO learner.mission_progress (child_sub, mission_code, played_steps, updated_at) VALUES (?, ?, ?, ?)
                ON CONFLICT (child_sub, mission_code) DO UPDATE
                SET played_steps = EXCLUDED.played_steps, updated_at = EXCLUDED.updated_at
                WHERE mission_progress.played_steps < EXCLUDED.played_steps
                """).params(childSub, code, Math.min(playedSteps, steps), Timestamp.from(mastery.now())).update();
    }

    /** The questions of a mission a child of this grade may play; 404 otherwise. */
    public List<Check> checks(String code, int grade) {
        return jdbc.sql("""
                SELECT m.checks::text FROM content.mission m LEFT JOIN content.chapter c ON c.code = m.chapter_code
                WHERE m.code = :code AND\s""" + OPEN).param("code", code).param("grade", grade).query(String.class).optional()
            .map(this::parse).orElseThrow(Missions::unknown);
    }

    private List<Check> parse(String checks) {
        return List.of(json.readValue(checks, Check[].class));
    }

    /** The right answers that pass a quick check (docs#156): two thirds, rounded up, so 2 of 3. */
    public static int rightNeeded(int questions) {
        return (2 * questions + 2) / 3;
    }

    /** What completing the mission now would pay, before the daily cap (docs#156). */
    private int worth(boolean done, String checks, Set<String> mastered) {
        return done || mastered.containsAll(parse(checks).stream().map(Check::skill).toList()) ? 0 : Points.MISSION;
    }

    /** Whether the child has mastered all these skills: then a mission on them earns nothing (design doc guardrail). */
    public boolean allMastered(String childSub, List<String> skills) {
        return mastered(childSub).containsAll(skills);
    }

    private Set<String> mastered(String childSub) {
        Instant now = mastery.now();
        return mastery.skills(childSub).stream().filter(r -> r.attempts() > 0)
            .filter(r -> r.state(now) == State.MASTERED || r.state(now) == State.DUE)
            .map(Mastery.Rating::skillCode).collect(Collectors.toCollection(HashSet::new));
    }

    /**
     * After the last answer of a passed quick check (docs#156), in its transaction: marks the mission done and pays its
     * points, the first time only. {@code knewIt}: the child had mastered its skills when the check started, so it is done but pays nothing.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void completed(String childSub, String code, UUID sessionId, boolean knewIt) {
        int first = jdbc.sql("""
                INSERT INTO learner.mission_done (child_sub, mission_code, session_id, done_at) VALUES (?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """).params(childSub, code, sessionId, Timestamp.from(mastery.now())).update();
        if (first == 1 && !knewIt) {
            points.missionBonus(childSub, sessionId);
        }
    }

    private int grade(String childSub) {
        return jdbc.sql("SELECT grade FROM learner.child_profile WHERE child_sub = ?").param(childSub)
            .query(Integer.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile yet"));
    }

    private static ResponseStatusException unknown() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No such mission for this child");
    }
}
