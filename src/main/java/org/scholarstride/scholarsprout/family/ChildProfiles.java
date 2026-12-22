package org.scholarstride.scholarsprout.family;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Child profiles in {@code learner.child_profile}: who the child is (by sub), whose child, which grade. */
@Repository
public class ChildProfiles {

    /** A child profile. Holds no names: those stay in Keycloak. */
    public record ChildProfile(UUID id, String childSub, String parentSub, int grade) {
    }

    private final JdbcClient jdbc;

    ChildProfiles(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<ChildProfile> byChildSub(String childSub) {
        return jdbc.sql("SELECT id, child_sub, parent_sub, grade FROM learner.child_profile WHERE child_sub = ?")
            .param(childSub).query(ChildProfile.class).optional();
    }

    public Optional<ChildProfile> byIdForParent(UUID id, String parentSub) {
        return jdbc.sql("SELECT id, child_sub, parent_sub, grade FROM learner.child_profile WHERE id = ? AND parent_sub = ?")
            .params(id, parentSub).query(ChildProfile.class).optional();
    }

    List<ChildProfile> forParent(String parentSub) {
        return jdbc.sql("""
                SELECT id, child_sub, parent_sub, grade FROM learner.child_profile
                WHERE parent_sub = ? ORDER BY grade, created_at
                """).param(parentSub).query(ChildProfile.class).list();
    }

    /** Creates the profile or updates its parent and grade; the id never changes. */
    ChildProfile upsert(String childSub, String parentSub, int grade) {
        return jdbc.sql("""
                INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade) VALUES (?, ?, ?, ?)
                ON CONFLICT (child_sub) DO UPDATE SET parent_sub = EXCLUDED.parent_sub, grade = EXCLUDED.grade,
                  updated_at = now()
                RETURNING id, child_sub, parent_sub, grade
                """).params(UUID.randomUUID(), childSub, parentSub, grade).query(ChildProfile.class).single();
    }
}
