package org.scholarstride.scholarsprout.passage;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.scholarstride.scholarsprout.mastery.Mastery;
import org.scholarstride.scholarsprout.mission.Missions;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reading stories (docs#179): pages of text and pictures in one or more parts. The questions of a part are an ordinary
 * server-graded session of kind PASSAGE; the story itself never carries them.
 */
@Service
public class Passages {

    /** Matches {@code PassageOverview} in the OpenAPI contract, as the records below match their names there. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record PassageOverview(String next, List<PassageSummary> passages) {
    }

    record PassageSummary(String code, String title, String level, JsonNode cover, int parts, int partsDone) {
    }

    record Passage(String code, String title, String level, JsonNode cover, List<PassagePart> parts, JsonNode words,
                   JsonNode credit) {
    }

    record PassagePart(boolean done, JsonNode pages) {
    }

    record PassageOpened(long questionsInSeconds) {
    }

    /** One written question of a part, by its id. */
    public record Question(String skill, UUID item) {
    }

    private record Row(String code, String title, String level, String cover, String parts, String questions, String words,
                       String credit) {
    }

    private record Progress(Instant openedAt, boolean done) {
    }

    /**
     * A child gets the stories of their own grade and, as with topic lessons, {@link Missions#LESSON_GRADES_BELOW} below;
     * only those with every question in the active pack, because after going back to an older pack the others cannot be asked.
     */
    private static final String OPEN = """
        SELECT code, title, level, cover::text, parts::text, questions::text, words::text, credit::text FROM content.passage
        WHERE NOT retired AND grade BETWEEN :grade - %d AND :grade
          AND NOT EXISTS (SELECT 1 FROM jsonb_path_query(questions, '$[*][*].item') AS q (item) WHERE NOT EXISTS (
            SELECT 1 FROM content.pack_item i JOIN content.content_pack c ON c.id = i.pack_id AND c.active
            WHERE i.item_id = CAST(q.item #>> '{}' AS uuid)))
        """.formatted(Missions.LESSON_GRADES_BELOW);

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final Mastery mastery;

    Passages(JdbcClient jdbc, JsonMapper json, Mastery mastery) {
        this.jdbc = jdbc;
        this.json = json;
        this.mastery = mastery;
    }

    @Transactional(readOnly = true)
    PassageOverview overview(String childSub) {
        List<PassageSummary> found = new ArrayList<>();
        for (Row r : jdbc.sql(OPEN + " ORDER BY content.passage.grade DESC, level, code").param("grade", grade(childSub))
                .query(Row.class).list()) {
            int parts = json.readTree(r.parts()).size();
            long done = done(childSub, r.code()).stream().filter(p -> p <= parts).count();
            found.add(new PassageSummary(r.code(), r.title(), r.level(), json.readTree(r.cover()), parts, (int) done));
        }
        return new PassageOverview(found.stream().filter(p -> p.partsDone() < p.parts()).map(PassageSummary::code)
            .findFirst().orElse(null), found);
    }

    @Transactional(readOnly = true)
    Passage passage(String childSub, String code) {
        Row r = row(childSub, code);
        Set<Integer> done = done(childSub, code);
        List<PassagePart> parts = new ArrayList<>();
        for (JsonNode pages : json.readTree(r.parts())) {
            parts.add(new PassagePart(done.contains(parts.size() + 1), pages));
        }
        return new Passage(r.code(), r.title(), r.level(), json.readTree(r.cover()), parts, json.readTree(r.words()),
            json.readTree(r.credit()));
    }

    /** Remembers when the child first opened a part, and says how long its questions still wait. */
    @Transactional
    PassageOpened open(String childSub, String code, int part) {
        Row r = row(childSub, code);
        pages(r, part);
        jdbc.sql("""
                INSERT INTO learner.passage_progress (child_sub, passage_code, part, opened_at) VALUES (?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """).params(childSub, code, part, Timestamp.from(mastery.now())).update();
        return new PassageOpened(wait(childSub, r, part).orElseThrow());
    }

    /** The questions of a part the child may open; 404 for no such part, 409 while it cannot have been read yet. */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<Question> questions(String childSub, String code, int part) {
        Row r = row(childSub, code);
        pages(r, part);
        if (wait(childSub, r, part).filter(seconds -> seconds == 0).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Read this part first");
        }
        return List.of(json.readValue(json.readTree(r.questions()).path(part - 1).toString(), Question[].class));
    }

    /** After the answer that completes a part's questions, in its transaction; the first time is kept. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void completed(String childSub, String code, int part) {
        jdbc.sql("""
                UPDATE learner.passage_progress SET done_at = ? WHERE child_sub = ? AND passage_code = ? AND part = ?
                  AND done_at IS NULL
                """).params(Timestamp.from(mastery.now()), childSub, code, part).update();
    }

    /** Seconds until the questions open: about half the time the part takes to read. Empty when it was never opened. */
    private Optional<Long> wait(String childSub, Row r, int part) {
        return jdbc.sql("""
                SELECT opened_at, done_at IS NOT NULL AS done FROM learner.passage_progress
                WHERE child_sub = ? AND passage_code = ? AND part = ?
                """).params(childSub, r.code(), part)
            .query((rs, i) -> new Progress(rs.getTimestamp("opened_at").toInstant(), rs.getBoolean("done"))).optional()
            .map(p -> p.done() ? 0L : Math.max(0, readingSeconds(r.level(), words(pages(r, part))) / 2
                - Duration.between(p.openedAt(), mastery.now()).toSeconds()));
    }

    /** Design doc, Reading flow: 80 words a minute for R1 and R2, 100 for R3 and R4. */
    static long readingSeconds(String level, long words) {
        return words * 60 / (level.equals("R1") || level.equals("R2") ? 80 : 100);
    }

    private static long words(JsonNode pages) {
        return pages.valueStream().flatMap(p -> p.path("text").valueStream()).flatMap(JsonNode::valueStream)
            .mapToLong(s -> s.asString("").split("\\s+").length).sum();
    }

    private JsonNode pages(Row r, int part) {
        JsonNode pages = part < 1 ? null : json.readTree(r.parts()).get(part - 1);
        if (pages == null) {
            throw unknown();
        }
        return pages;
    }

    private Set<Integer> done(String childSub, String code) {
        return new HashSet<>(jdbc.sql("""
                SELECT part FROM learner.passage_progress WHERE child_sub = ? AND passage_code = ? AND done_at IS NOT NULL
                """).params(childSub, code).query(Integer.class).list());
    }

    private Row row(String childSub, String code) {
        return jdbc.sql(OPEN + " AND code = :code").param("grade", grade(childSub)).param("code", code).query(Row.class)
            .optional().orElseThrow(Passages::unknown);
    }

    private int grade(String childSub) {
        return jdbc.sql("SELECT grade FROM learner.child_profile WHERE child_sub = ?").param(childSub)
            .query(Integer.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile yet"));
    }

    private static ResponseStatusException unknown() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No such story for this child");
    }
}
