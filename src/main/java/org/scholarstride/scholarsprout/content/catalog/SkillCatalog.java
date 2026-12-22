package org.scholarstride.scholarsprout.content.catalog;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Which skills a child of a grade may see: every active skill whose first grade is at or below the child's grade
 * (DECISIONS 2026-12-16), so a Grade 5 child also reaches lower-grade skills such as times tables 6-9.
 */
@Service
public class SkillCatalog {

    private final JdbcClient jdbc;

    SkillCatalog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Matches {@code SkillCatalog} in the OpenAPI contract. */
    public record Catalog(int grade, List<SkillSummary> skills) {
    }

    /** Matches {@code SkillSummary} in the OpenAPI contract. */
    public record SkillSummary(String code, String title, String subject, int grade, Integer gradeTo) {
    }

    public Catalog forGrade(int grade) {
        List<SkillSummary> skills = jdbc.sql("""
                SELECT code, title, grade, grade_to FROM content.skill
                WHERE NOT retired AND grade <= ?
                ORDER BY substr(code, 1, 1) DESC, grade, code
                """)
            .param(grade)
            .query((rs, i) -> new SkillSummary(rs.getString("code"), rs.getString("title"), subject(rs.getString("code")),
                rs.getInt("grade"), (Integer) rs.getObject("grade_to")))
            .list();
        return new Catalog(grade, skills);
    }

    /** The subject a skill code belongs to, by its first letter. */
    public static String subject(String code) {
        return switch (code.charAt(0)) {
            case 'M' -> "MATHS";
            case 'E' -> "ENGLISH";
            case 'S' -> "SCIENCE";
            default -> throw new IllegalStateException("unknown subject in skill code " + code);
        };
    }
}
