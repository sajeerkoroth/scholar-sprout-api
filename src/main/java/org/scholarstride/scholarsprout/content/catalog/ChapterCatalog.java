package org.scholarstride.scholarsprout.content.catalog;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonInclude;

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
    public record Chapter(String code, String publisher, String book, int number, String title,
                          @JsonInclude(JsonInclude.Include.NON_NULL) String sourceUrl,
                          List<Outcome> outcomes, List<String> offlineActivities) {
    }

    /** Matches {@code ChapterOutcome} in the OpenAPI contract. */
    public record Outcome(String id, String text) {
    }

    /** NCERT first. Chapters of exactly this grade, unlike skills: a Grade 5 exam is on the Grade 5 book. */
    public List<Chapter> forGrade(int grade, Subject subject) {
        return jdbc.sql("""
                SELECT code, publisher, book, number, title, source_url, outcomes, offline_activities FROM content.chapter
                WHERE NOT retired AND grade = ? AND subject = ?
                ORDER BY publisher <> 'NCERT', publisher, book, number, code
                """)
            .params(grade, subject.name())
            .query((rs, i) -> chapter(rs))
            .list();
    }

    /** What the codes of a book's chapters share, e.g. NCERT.MM5: permanent, while the names shown may be corrected. */
    private static final String BOOK_CODE = "regexp_replace(code, '\\.C[0-9]+$', '')";

    /** The current chapters of one book, in book order (docs#118). */
    public List<Chapter> ofBook(int grade, Subject subject, String bookCode) {
        return jdbc.sql("""
                SELECT code, publisher, book, number, title, source_url, outcomes, offline_activities FROM content.chapter
                WHERE NOT retired AND grade = ? AND subject = ? AND %s = ?
                ORDER BY number, code
                """.formatted(BOOK_CODE))
            .params(grade, subject.name(), bookCode)
            .query((rs, i) -> chapter(rs))
            .list();
    }

    /** The code of a book shown as {@code name}, if it has current chapters for this grade and subject. */
    public Optional<String> bookCode(int grade, Subject subject, String publisher, String name) {
        return jdbc.sql("""
                SELECT DISTINCT book, %s AS code FROM content.chapter
                WHERE NOT retired AND grade = ? AND subject = ? AND publisher = ? ORDER BY code
                """.formatted(BOOK_CODE))
            .params(grade, subject.name(), publisher)
            .query((rs, i) -> Map.entry(rs.getString("code"), bookName(rs.getString("book")))).stream()
            .filter(b -> b.getValue().equals(name)).map(Map.Entry::getKey).findFirst();
    }

    /** A chapter with what an exam season needs (docs#63): where it belongs, and which skill teaches which outcome. */
    public record MappedChapter(Chapter chapter, int grade, Subject subject, boolean retired,
                                List<MappedSkill> skills) {
    }

    /**
     * One skill of a chapter; {@code outcomes} are ids of the chapter's outcomes, {@code limitsFrom} the chapters whose
     * question limits it follows (another publisher's chapter follows NCERT ones), empty for its own.
     */
    public record MappedSkill(String code, String title, List<String> outcomes, List<String> limitsFrom) {

        /** The chapters whose question limits hold for this skill of chapter {@code chapterCode} (docs#102). */
        public List<String> limits(String chapterCode) {
            return limitsFrom.isEmpty() ? List.of(chapterCode) : limitsFrom;
        }
    }

    /** The chapters with these codes, retired ones included, by book and number; unknown codes and retired skills are left out. */
    public Map<String, MappedChapter> mapped(Collection<String> codes) {
        Map<String, MappedChapter> found = new LinkedHashMap<>();
        if (codes.isEmpty()) {
            return found;
        }
        Map<String, List<MappedSkill>> skills = jdbc.sql("""
                SELECT cs.chapter_code, cs.skill_code, s.title, cs.outcomes, cs.limits_from
                FROM content.chapter_skill cs JOIN content.skill s ON s.code = cs.skill_code
                WHERE cs.chapter_code IN (:codes) AND NOT s.retired ORDER BY cs.skill_code
                """)
            .param("codes", codes)
            .query((rs, i) -> Map.entry(rs.getString("chapter_code"), new MappedSkill(rs.getString("skill_code"),
                rs.getString("title"), List.of(json.readValue(rs.getString("outcomes"), String[].class)),
                List.of(json.readValue(rs.getString("limits_from"), String[].class)))))
            .stream().collect(Collectors.groupingBy(Map.Entry::getKey,
                Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        jdbc.sql("""
                SELECT code, publisher, book, number, title, source_url, outcomes, offline_activities, grade, subject, retired
                FROM content.chapter WHERE code IN (:codes) ORDER BY book, number, code
                """)
            .param("codes", codes)
            .query((rs, i) -> new MappedChapter(chapter(rs), rs.getInt("grade"),
                Subject.valueOf(rs.getString("subject")), rs.getBoolean("retired"),
                skills.getOrDefault(rs.getString("code"), List.of())))
            .list().forEach(c -> found.put(c.chapter().code(), c));
        return found;
    }

    private Chapter chapter(ResultSet rs) throws SQLException {
        return new Chapter(rs.getString("code"), rs.getString("publisher"), bookName(rs.getString("book")), rs.getInt("number"),
            rs.getString("title"), rs.getString("source_url"),
            List.of(json.readValue(rs.getString("outcomes"), Outcome[].class)),
            List.of(json.readValue(rs.getString("offline_activities"), String[].class)));
    }

    /** maths-mela -> Maths Mela. */
    static String bookName(String slug) {
        return Arrays.stream(slug.split("-"))
            .map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1))
            .collect(Collectors.joining(" "));
    }
}
