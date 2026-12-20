package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.as;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.child;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.knownWrong;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.rightResponse;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.pack.ContentPackImporter;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.json.JsonMapper;

/**
 * The placement test (docs#36) through the real endpoints, on content-v0.3.0 (every pilot chain skill playable).
 * Synthetic children: child-g5 (Grade 5, maths chain 2-5-10 → 3-4 → 6-9) and child-g2 (Grade 2, English only).
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class PlacementTest {

    static final String G5 = "child-g5";
    static final String G2 = "child-g2";
    static final List<String> MATHS = Placement.CHAINS.get(Placement.Subject.MATHS);

    @DynamicPropertySource
    static void packFolder(DynamicPropertyRegistry registry) {
        registry.add("scholarsprout.content.source", () -> "local");
        registry.add("scholarsprout.content.local-dir", PrerequisiteSkillsTest.PACKS::toString);
        registry.add("scholarsprout.content.media-local-dir", PrerequisiteSkillsTest.MEDIA::toString);
    }

    @Autowired
    WebApplicationContext context;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ContentPackImporter importer;

    @Autowired
    PracticeItems items;

    @Autowired
    JsonMapper json;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        importer.importPack("content-v0.3.0");
        for (String table : List.of("placement", "skill_mastery", "atom_mastery", "points_ledger", "points_guard",
            "attempt", "practice_session", "skill_level", "focus_skill", "child_profile")) {
            jdbc.sql("DELETE FROM learner." + table).update();
        }
        jdbc.sql("""
            INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade) VALUES
              (gen_random_uuid(), 'child-g5', 'parent-1', 5),
              (gen_random_uuid(), 'child-g2', 'parent-1', 2)
            """).update();
    }

    MvcResult startPlacement(String sub, String subject) throws Exception {
        return mvc.perform(post("/api/v1/placement").with(child(sub)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"subject\":\"" + subject + "\"}")).andReturn();
    }

    String started(String sub, String subject) throws Exception {
        MvcResult r = startPlacement(sub, subject);
        assertThat(r.getResponse().getStatus()).isEqualTo(201);
        return JsonPath.read(r.getResponse().getContentAsString(), "$.id");
    }

    /**
     * Plays the placement until it is done, answering right when {@code right} says so for the item's skill.
     * Returns the skills of the items served, in order.
     */
    List<String> playOut(String sub, String session, Predicate<String> right) throws Exception {
        List<String> skills = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            String skill = answerOne(sub, session, right);
            if (skill == null) {
                return skills;
            }
            skills.add(skill);
        }
        throw new AssertionError("placement did not finish in 40 items");
    }

    /** Takes and answers the next placement item; returns its skill, or null when there is no next item. */
    String answerOne(String sub, String session, Predicate<String> right) throws Exception {
        MvcResult next = mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(sub))).andReturn();
        if (next.getResponse().getStatus() == 204) {
            return null;
        }
        int slot = JsonPath.read(next.getResponse().getContentAsString(), "$.slot");
        jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - interval '4 seconds' WHERE id = ?::uuid")
            .param(session).update();
        Map<String, Object> row = jdbc.sql("""
                SELECT current_item::text AS item, current_skill_code FROM learner.practice_session WHERE id = ?::uuid
                """).param(session).query().singleRow();
        String skill = (String) row.get("current_skill_code");
        PracticeItem item = items.build(json.readValue((String) row.get("item"), ItemRef.class), skill);
        assertThat(item.difficulty()).isEqualTo(Placement.ITEM_DIFFICULTY);
        mvc.perform(post("/api/v1/sessions/" + session + "/attempts").with(child(sub))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("attemptId", UUID.randomUUID().toString(), "slot", slot,
                    "response", right.test(skill) ? rightResponse(item) : knownWrong(item).getKey()))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.pointsAwarded").value(0));
        return skill;
    }

    ResultActions finish(String sub, String session) throws Exception {
        return mvc.perform(post("/api/v1/sessions/" + session + "/finish").with(child(sub)));
    }

    Map<String, Object> placementRow(String sub, String subject) {
        return jdbc.sql("SELECT status, placed_skill FROM learner.placement WHERE child_sub = ? AND subject = ? AND reset_at IS NULL")
            .params(sub, subject).query().singleRow();
    }

    String state(String sub, String skill) throws Exception {
        String body = mvc.perform(get("/api/v1/me/mastery").with(child(sub))).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        List<String> found = JsonPath.read(body, "$.skills[?(@.skillCode == '" + skill + "')].state");
        return found.getFirst();
    }

    Integer level(String sub, String skill) {
        return jdbc.sql("SELECT level FROM learner.skill_level WHERE child_sub = ? AND skill_code = ?")
            .params(sub, skill).query(Integer.class).optional().orElse(null);
    }

    @Test
    void aChildWhoAnswersEverythingRightEndsAtTheTopOfTheRange() throws Exception {
        String session = started(G5, "MATHS");
        List<String> served = playOut(G5, session, s -> true);
        assertThat(served).hasSize(Placement.PASS).containsOnly("M.MUL.FACTS.6-9");
        assertThat(placementRow(G5, "MATHS")).containsEntry("status", "DONE")
            .containsEntry("placed_skill", "M.MUL.FACTS.6-9");
        for (String skill : MATHS) {
            assertThat(state(G5, skill)).as(skill).isEqualTo("MASTERED");
            assertThat(level(G5, skill)).as(skill).isEqualTo(Placement.PLACED_LEVEL);
        }
        // No points, no guardrail rows.
        assertThat(jdbc.sql("SELECT count(*) FROM learner.points_ledger").query(Long.class).single()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM learner.points_guard").query(Long.class).single()).isZero();
        assertThat(jdbc.sql("SELECT DISTINCT role FROM learner.attempt").query(String.class).list())
            .containsExactly("PLACEMENT");
        mvc.perform(get("/api/v1/me/placement").with(child(G5))).andExpect(status().isOk())
            .andExpect(jsonPath("$.subjects[?(@.subject == 'MATHS')].status").value("DONE"));
    }

    @Test
    void aChildWhoAnswersWrongEndsAtTheBottom() throws Exception {
        String session = started(G5, "MATHS");
        List<String> served = playOut(G5, session, s -> false);
        assertThat(served).hasSize(Placement.FAIL_WRONG * MATHS.size());
        assertThat(served.subList(0, 2)).containsOnly("M.MUL.FACTS.6-9");
        assertThat(served.subList(4, 6)).containsOnly("M.MUL.FACTS.2-5-10");
        assertThat(placementRow(G5, "MATHS")).containsEntry("status", "DONE").containsEntry("placed_skill", null);
        for (String skill : MATHS) {
            assertThat(state(G5, skill)).as(skill).isNotEqualTo("MASTERED");
            assertThat(level(G5, skill)).as(skill).isEqualTo(1);
        }
    }

    @Test
    void failingTheTopAndPassingTheNextPlacesThere() throws Exception {
        String session = started(G5, "MATHS");
        playOut(G5, session, s -> !s.equals("M.MUL.FACTS.6-9"));
        assertThat(placementRow(G5, "MATHS")).containsEntry("placed_skill", "M.MUL.FACTS.3-4");
        assertThat(state(G5, "M.MUL.FACTS.3-4")).isEqualTo("MASTERED");
        assertThat(state(G5, "M.MUL.FACTS.2-5-10")).isEqualTo("MASTERED");
        assertThat(state(G5, "M.MUL.FACTS.6-9")).isNotEqualTo("MASTERED");
        assertThat(level(G5, "M.MUL.FACTS.6-9")).isEqualTo(1);
    }

    @Test
    void aSecondPlacementIsRefusedUnlessReset() throws Exception {
        String first = started(G5, "MATHS");
        assertThat(started(G5, "MATHS")).as("unfinished: resumed").isEqualTo(first);
        mvc.perform(get("/api/v1/me/placement").with(child(G5)))
            .andExpect(jsonPath("$.subjects[?(@.subject == 'MATHS')].status").value("IN_PROGRESS"))
            .andExpect(jsonPath("$.subjects[?(@.subject == 'MATHS')].sessionId").value(first));
        playOut(G5, first, s -> true);
        assertThat(startPlacement(G5, "MATHS").getResponse().getStatus()).isEqualTo(409);

        mvc.perform(delete("/api/v1/admin/children/" + G5 + "/placement/MATHS").with(child(G5)))
            .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/admin/children/" + G5 + "/placement/MATHS").with(as("admin-1", "ADMIN")))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/me/placement").with(child(G5)))
            .andExpect(jsonPath("$.subjects[?(@.subject == 'MATHS')].status").value("NOT_STARTED"));
        assertThat(started(G5, "MATHS")).isNotEqualTo(first);
        mvc.perform(delete("/api/v1/admin/children/nobody/placement/MATHS").with(as("admin-1", "ADMIN")))
            .andExpect(status().isNotFound());
    }

    @Test
    void finishingMidPlacementIsRefusedAndThePlacementCanStillBeCompleted() throws Exception {
        String session = started(G5, "MATHS");
        // Refused before any answer and after one: the session stays ACTIVE, the placement IN_PROGRESS.
        finish(G5, session).andExpect(status().isConflict());
        assertThat(answerOne(G5, session, s -> true)).isNotNull();
        finish(G5, session).andExpect(status().isConflict());
        assertThat(jdbc.sql("SELECT status FROM learner.practice_session WHERE id = ?::uuid").param(session)
            .query(String.class).single()).isEqualTo("ACTIVE");
        assertThat(placementRow(G5, "MATHS")).containsEntry("status", "IN_PROGRESS");

        // Resuming gives the same session, and the child can complete it.
        assertThat(started(G5, "MATHS")).isEqualTo(session);
        assertThat(playOut(G5, session, s -> true)).hasSize(Placement.PASS - 1);
        assertThat(placementRow(G5, "MATHS")).containsEntry("status", "DONE")
            .containsEntry("placed_skill", "M.MUL.FACTS.6-9");
        mvc.perform(get("/api/v1/me/placement").with(child(G5)))
            .andExpect(jsonPath("$.subjects[?(@.subject == 'MATHS')].status").value("DONE"));

        // Once DONE, finishing works as before, and again returns the same summary.
        finish(G5, session).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FINISHED"))
            .andExpect(jsonPath("$.attempts").value(Placement.PASS));
        finish(G5, session).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FINISHED"));
    }

    @Test
    void anAdminResetClearsAStuckPlacement() throws Exception {
        // The stuck state the guard now prevents (docs#55): session FINISHED, placement still IN_PROGRESS.
        String session = started(G5, "MATHS");
        answerOne(G5, session, s -> true);
        jdbc.sql("UPDATE learner.practice_session SET status = 'FINISHED', finished_at = now() WHERE id = ?::uuid")
            .param(session).update();
        assertThat(placementRow(G5, "MATHS")).containsEntry("status", "IN_PROGRESS");

        mvc.perform(delete("/api/v1/admin/children/" + G5 + "/placement/MATHS").with(as("admin-1", "ADMIN")))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/me/placement").with(child(G5)))
            .andExpect(jsonPath("$.subjects[?(@.subject == 'MATHS')].status").value("NOT_STARTED"));
        String fresh = started(G5, "MATHS");
        assertThat(fresh).isNotEqualTo(session);
        playOut(G5, fresh, s -> true);
        assertThat(placementRow(G5, "MATHS")).containsEntry("status", "DONE");
    }

    @Test
    void theGrade2ChildIsPlacedInEnglishOnly() throws Exception {
        String body = mvc.perform(get("/api/v1/me/placement").with(child(G2))).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        assertThat((List<String>) JsonPath.read(body, "$.subjects[*].subject")).containsExactly("ENGLISH");
        assertThat(startPlacement(G2, "MATHS").getResponse().getStatus()).isEqualTo(404);
        String session = started(G2, "ENGLISH");
        assertThat(playOut(G2, session, s -> true)).containsOnly("E.SPELL.AI_AY");
        assertThat(placementRow(G2, "ENGLISH")).containsEntry("placed_skill", "E.SPELL.AI_AY");
        assertThat(state(G2, "E.PHON.VOWELTEAMS")).isEqualTo("MASTERED");
    }

    @Test
    void placementIsForStudentsAndOnlyThroughItsOwnEndpoint() throws Exception {
        mvc.perform(post("/api/v1/placement").contentType(MediaType.APPLICATION_JSON).content("{\"subject\":\"MATHS\"}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/placement").with(as("parent-1", "PARENT")).contentType(MediaType.APPLICATION_JSON)
            .content("{\"subject\":\"MATHS\"}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/placement").with(child(G5)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"subject\":\"SCIENCE\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/sessions").with(child(G5)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"kind\":\"PLACEMENT\"}")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/me/placement").with(child("child-without-profile"))).andExpect(status().isNotFound());
    }
}
