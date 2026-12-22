package org.scholarstride.scholarsprout.content.catalog;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import tools.jackson.databind.json.JsonMapper;

/** The textbook chapters imported with the content pack (docs#62). */
@Service
public class ChapterCatalog {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    ChapterCatalog(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** The subjects of the OpenAPI contract, as {@link SkillCatalog#subject} names them. */
    public enum Subject { MATHS, ENGLISH, SCIENCE }

    /** Matches {@code Chapter} in the OpenAPI contract. */
    public record Chapter(String code, String book, int number, String title, String sourceUrl,
                          List<Outcome> outcomes, List<String> offlineActivities) {
    }

    /** Matches {@code ChapterOutcome} in the OpenAPI contract. */
    public record Outcome(String id, String text) {
    }

    /** Chapters of exactly this grade, unlike skills: a Grade 5 exam is on the Grade 5 book. */
    public List<Chapter> forGrade(int grade, Subject subject) {
        return jdbc.sql("""
                SELECT code, book, number, title, source_url, outcomes, offline_activities FROM content.chapter
                WHERE NOT retired AND grade = ? AND subject = ?
                ORDER BY book, number, code
                """)
            .params(grade, subject.name())
            .query((rs, i) -> new Chapter(rs.getString("code"), bookName(rs.getString("book")), rs.getInt("number"),
                rs.getString("title"), rs.getString("source_url"),
                List.of(json.readValue(rs.getString("outcomes"), Outcome[].class)),
                List.of(json.readValue(rs.getString("offline_activities"), String[].class))))
            .list();
    }

    /** maths-mela -> Maths Mela. */
    static String bookName(String slug) {
        return Arrays.stream(slug.split("-"))
            .map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1))
            .collect(Collectors.joining(" "));
    }
}
