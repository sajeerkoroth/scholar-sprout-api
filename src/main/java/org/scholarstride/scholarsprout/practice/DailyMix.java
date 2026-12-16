package org.scholarstride.scholarsprout.practice;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Daily Mix v1 (docs#16): which skills a child's Mix uses, how many items complete it, and the ADMIN focus skills.
 * <ul>
 *   <li>Skills: the child's focus skills when an ADMIN set them (those still active, in grade and playable),
 *       otherwise every active, playable skill at or below the child's grade (DECISIONS, M3 practice). Sorted by
 *       code. The 50/30/20 new/review/challenge mix waits for M4 reviews.</li>
 *   <li>Length, counted in items: {@value #JUNIOR_ITEMS} for Grades 0–3 (Junior, about 10 minutes) and
 *       {@value #EXPLORER_ITEMS} for Grade 4 and up (Explorer, about 15–20 minutes); fewer only when the skills
 *       hold fewer items than that (static-only skills).</li>
 * </ul>
 */
@Component
class DailyMix {

    static final int JUNIOR_ITEMS = 15;
    static final int EXPLORER_ITEMS = 30;
    static final int JUNIOR_MAX_GRADE = 3;

    /** A Mix about to start: its skills in serving order and its length. */
    record Plan(List<String> skills, int itemCount) {
    }

    private final JdbcClient jdbc;
    private final PracticeItems items;

    DailyMix(JdbcClient jdbc, PracticeItems items) {
        this.jdbc = jdbc;
        this.items = items;
    }

    /** The plan for a new Mix, or empty when the child has no playable skill at all. */
    Optional<Plan> plan(String childSub, int grade) {
        List<String> inGrade = items.playableAmong(skillsUpTo(grade));
        List<String> focus = focusSkills(childSub).stream().filter(inGrade::contains).toList();
        List<String> skills = focus.isEmpty() ? inGrade : focus;
        if (skills.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Plan(skills, itemCount(grade, skills)));
    }

    static int lengthFor(int grade) {
        return grade <= JUNIOR_MAX_GRADE ? JUNIOR_ITEMS : EXPLORER_ITEMS;
    }

    private int itemCount(int grade, List<String> skills) {
        int length = lengthFor(grade);
        long capacity = 0;
        for (String skill : skills) {
            Optional<Integer> c = items.sessionCapacity(skill);
            if (c.isEmpty()) {
                return length;
            }
            capacity += c.get();
        }
        return (int) Math.min(length, capacity);
    }

    /** The child's focus skills, sorted by code; empty when none are set. */
    List<String> focusSkills(String childSub) {
        return jdbc.sql("SELECT skill_code FROM learner.focus_skill WHERE child_sub = ? ORDER BY skill_code")
            .param(childSub).query(String.class).list();
    }

    /**
     * Replaces the child's focus skills; an empty list clears them. Every code must exist, be active, be at or
     * below the child's grade and be playable, otherwise 400 naming each refused code.
     */
    @Transactional
    List<String> setFocusSkills(String childSub, List<String> codes, String adminSub) {
        Integer grade = jdbc.sql("SELECT grade FROM learner.child_profile WHERE child_sub = ? FOR UPDATE")
            .param(childSub).query(Integer.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile for this sub"));
        List<String> wanted = List.copyOf(new TreeSet<>(codes));
        List<String> refused = new ArrayList<>();
        for (String code : wanted) {
            refusal(code, grade).ifPresent(why -> refused.add(code + " (" + why + ")"));
        }
        if (!refused.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Not a focus skill for this child: " + String.join(", ", refused));
        }
        jdbc.sql("DELETE FROM learner.focus_skill WHERE child_sub = ?").param(childSub).update();
        for (String code : wanted) {
            jdbc.sql("INSERT INTO learner.focus_skill (child_sub, skill_code, set_by) VALUES (?, ?, ?)")
                .params(childSub, code, adminSub).update();
        }
        return wanted;
    }

    /** The child's focus skills for an admin; 404 when the child has no profile. */
    @Transactional(readOnly = true)
    List<String> focusSkillsForAdmin(String childSub) {
        if (jdbc.sql("SELECT count(*) FROM learner.child_profile WHERE child_sub = ?").param(childSub)
            .query(Long.class).single() == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile for this sub");
        }
        return focusSkills(childSub);
    }

    private Optional<String> refusal(String code, int grade) {
        Optional<Map<String, Object>> skill = jdbc.sql("SELECT grade, retired FROM content.skill WHERE code = ?")
            .param(code).query().listOfRows().stream().findFirst();
        if (skill.isEmpty()) {
            return Optional.of("unknown");
        }
        if (Boolean.TRUE.equals(skill.get().get("retired"))) {
            return Optional.of("retired");
        }
        if (((Number) skill.get().get("grade")).intValue() > grade) {
            return Optional.of("above the child's grade");
        }
        if (!items.playable(code)) {
            return Optional.of("not playable");
        }
        return Optional.empty();
    }

    private List<String> skillsUpTo(int grade) {
        return jdbc.sql("SELECT code FROM content.skill WHERE NOT retired AND grade <= ? ORDER BY code")
            .param(grade).query(String.class).list();
    }
}
