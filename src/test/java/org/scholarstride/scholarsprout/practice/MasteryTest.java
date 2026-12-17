package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.as;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.child;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.knownWrong;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.rightResponse;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.pack.ContentPackImporter;
import org.scholarstride.scholarsprout.mastery.EloRule;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.json.JsonMapper;

/**
 * Elo mastery (docs#33) through the real practice endpoints and {@code GET /me/mastery}. Synthetic child-g5
 * (Grade 5). Atom checks run on M.MUL.FACTS.3-4, which is generated only, so every item names its atom;
 * M.MUL.FACTS.6-9 also serves a static image item released without one in this pack. The server times answers
 * from served_at, so a test "thinks" by moving it back.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class MasteryTest {

    static final String MUL = PracticeSessionTest.MUL;
    static final String FACTS34 = "M.MUL.FACTS.3-4";
    static final String KID = "child-g5";

    @DynamicPropertySource
    static void packFolder(DynamicPropertyRegistry registry) {
        registry.add("scholarsprout.content.source", () -> "local");
        registry.add("scholarsprout.content.local-dir", PracticeSessionTest.PACKS::toString);
        registry.add("scholarsprout.content.media-local-dir", PracticeSessionTest.MEDIA::toString);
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
        importer.importPack("content-v0.2.0");
        jdbc.sql("DELETE FROM learner.skill_mastery").update();
        jdbc.sql("DELETE FROM learner.atom_mastery").update();
        jdbc.sql("DELETE FROM learner.points_ledger").update();
        jdbc.sql("DELETE FROM learner.points_guard").update();
        jdbc.sql("DELETE FROM learner.attempt").update();
        jdbc.sql("DELETE FROM learner.practice_session").update();
        jdbc.sql("DELETE FROM learner.skill_level").update();
        jdbc.sql("DELETE FROM learner.child_profile").update();
        jdbc.sql("""
            INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade) VALUES
              (gen_random_uuid(), 'child-g5', 'parent-1', 5),
              (gen_random_uuid(), 'child-g5b', 'parent-1', 5)
            """).update();
    }

    // ---- helpers ------------------------------------------------------------------------------------------

    String start() throws Exception {
        return start(MUL);
    }

    String start(String skill) throws Exception {
        String body = mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"skillCode\":\"" + skill + "\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    int next(String sessionId) throws Exception {
        String body = mvc.perform(get("/api/v1/sessions/" + sessionId + "/next").with(child(KID)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.slot");
    }

    PracticeItem current(String sessionId) {
        Map<String, Object> row = jdbc.sql("""
                SELECT current_item::text AS item, current_skill_code FROM learner.practice_session WHERE id = ?::uuid
                """).param(sessionId).query().singleRow();
        return items.build(json.readValue((String) row.get("item"), ItemRef.class),
            (String) row.get("current_skill_code"));
    }

    void think(String sessionId, int seconds) {
        jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - make_interval(secs => ?) WHERE id = ?::uuid")
            .params(seconds, sessionId).update();
    }

    ResultActions send(String sessionId, UUID attemptId, int slot, String response) throws Exception {
        return mvc.perform(post("/api/v1/sessions/" + sessionId + "/attempts").with(child(KID))
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("attemptId", attemptId.toString(), "slot", slot,
                "response", response))));
    }

    /** Serves the next item, waits {@code seconds}, answers it; returns the item's atom. */
    String play(String sessionId, boolean right, int seconds) throws Exception {
        int slot = next(sessionId);
        think(sessionId, seconds);
        PracticeItem item = current(sessionId);
        send(sessionId, UUID.randomUUID(), slot, right ? rightResponse(item) : knownWrong(item).getKey())
            .andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(right));
        return item.atom();
    }

    Map<String, Object> skillRow() {
        return skillRow(MUL);
    }

    Map<String, Object> skillRow(String skill) {
        return jdbc.sql("SELECT rating, attempts, median_answer_ms FROM learner.skill_mastery WHERE child_sub = ? AND skill_code = ?")
            .params(KID, skill).query().singleRow();
    }

    long rows(String table) {
        return jdbc.sql("SELECT count(*) FROM learner." + table).query(Long.class).single();
    }

    String mastery(String sub) throws Exception {
        return mvc.perform(get("/api/v1/me/mastery").with(child(sub)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    // ---- tests --------------------------------------------------------------------------------------------

    @Test
    void masteryMovesAfterASessionForTheSkillAndItsAtoms() throws Exception {
        String before = mastery(KID);
        List<Object> newMul = JsonPath.read(before, "$.skills[?(@.skillCode == '" + FACTS34 + "')].state");
        assertThat(newMul).containsExactly("NEW");
        List<Integer> startMastery = JsonPath.read(before, "$.skills[?(@.skillCode == '" + FACTS34 + "')].mastery");
        assertThat(startMastery).containsExactly(EloRule.display(EloRule.START));

        String session = start(FACTS34);
        String firstAtom = null;
        for (int i = 0; i < 6; i++) {
            String atom = play(session, true, 4);
            firstAtom = firstAtom == null ? atom : firstAtom;
        }
        mvc.perform(post("/api/v1/sessions/" + session + "/finish").with(child(KID))).andExpect(status().isOk());

        Map<String, Object> row = skillRow(FACTS34);
        assertThat(((Number) row.get("rating")).doubleValue()).isGreaterThan(EloRule.START);
        assertThat(row.get("attempts")).isEqualTo(6);
        assertThat(((Number) row.get("median_answer_ms")).longValue()).isBetween(4_000L, 5_000L);
        assertThat(firstAtom).isNotBlank();
        // Every answer counted on its atom too: the atom attempts add up to the skill's.
        assertThat(jdbc.sql("SELECT sum(attempts) FROM learner.atom_mastery WHERE child_sub = ? AND skill_code = ?")
            .params(KID, FACTS34).query(Long.class).single()).isEqualTo(6L);

        String after = mastery(KID);
        List<Object> state = JsonPath.read(after, "$.skills[?(@.skillCode == '" + FACTS34 + "')].state");
        assertThat(state).containsExactly("LEARNING");
        List<Integer> shown = JsonPath.read(after, "$.skills[?(@.skillCode == '" + FACTS34 + "')].mastery");
        assertThat(shown.getFirst()).isGreaterThan(EloRule.display(EloRule.START));
        List<String> atoms = JsonPath.read(after, "$.skills[?(@.skillCode == '" + FACTS34 + "')].atoms[*].atom");
        assertThat(atoms).contains(firstAtom).isSorted();
        // Skills not practised list no atoms.
        List<List<Object>> otherAtoms = JsonPath.read(after, "$.skills[?(@.skillCode != '" + FACTS34 + "')].atoms");
        assertThat(otherAtoms).isNotEmpty().allSatisfy(a -> assertThat(a).isEmpty());
        // Another child sees none of it.
        List<Object> otherChild = JsonPath.read(mastery("child-g5b"), "$.skills[?(@.state != 'NEW')]");
        assertThat(otherChild).isEmpty();
    }

    @Test
    void anItemWithoutAnAtomStillUpdatesTheSkill() throws Exception {
        String session = start();
        int atomless = 0;
        for (int i = 0; i < 40 && atomless == 0; i++) {
            if (play(session, true, 4) == null) {
                atomless++;
            }
        }
        assertThat(atomless).as("the 6-9 static image item is served within 40 items").isEqualTo(1);
        long atomAttempts = jdbc.sql("SELECT coalesce(sum(attempts), 0) FROM learner.atom_mastery WHERE child_sub = ?")
            .param(KID).query(Long.class).single();
        assertThat(((Number) skillRow().get("attempts")).longValue()).isEqualTo(atomAttempts + 1);
    }

    @Test
    void englishAtomsAreTheAnswerWordsSoTheyAreNeverShown() throws Exception {
        jdbc.sql("""
                INSERT INTO learner.atom_mastery (child_sub, skill_code, atom, attempts, last_practised_at)
                VALUES (?, 'E.SPELL.AI_AY', 'rain', 1, now()), (?, ?, '7x8', 1, now())
                """).params(KID, KID, MUL).update();
        String body = mastery(KID);
        assertThat(body).doesNotContain("rain").contains("7x8");
        assertThat(MasteryController.showsAtoms("E.PHON.VOWELTEAMS")).isFalse();
        assertThat(MasteryController.showsAtoms(FACTS34)).isTrue();
    }

    @Test
    void wrongAnswersLowerMastery() throws Exception {
        String session = start();
        for (int i = 0; i < 3; i++) {
            play(session, false, 4);
        }
        assertThat(((Number) skillRow().get("rating")).doubleValue()).isLessThan(EloRule.START);
    }

    @Test
    void anAnswerUnderTwoSecondsDoesNotCount() throws Exception {
        String session = start();
        play(session, true, 0);
        assertThat(rows("skill_mastery")).isZero();
        assertThat(rows("atom_mastery")).isZero();
        assertThat(rows("attempt")).isEqualTo(1);
    }

    @Test
    void aRetriedAttemptNeverUpdatesTwice() throws Exception {
        String session = start(FACTS34);
        int slot = next(session);
        think(session, 4);
        PracticeItem item = current(session);
        UUID attemptId = UUID.randomUUID();
        send(session, attemptId, slot, rightResponse(item)).andExpect(status().isOk());
        Map<String, Object> once = skillRow(FACTS34);
        double atomOnce = jdbc.sql("SELECT rating FROM learner.atom_mastery WHERE child_sub = ?").param(KID)
            .query(Double.class).single();

        send(session, attemptId, slot, rightResponse(item)).andExpect(status().isOk())
            .andExpect(jsonPath("$.attemptId").value(attemptId.toString()));

        assertThat(skillRow(FACTS34)).isEqualTo(once);
        assertThat(skillRow(FACTS34).get("attempts")).isEqualTo(1);
        assertThat(jdbc.sql("SELECT rating FROM learner.atom_mastery WHERE child_sub = ?").param(KID)
            .query(Double.class).single()).isEqualTo(atomOnce);
    }

    @Test
    void theAtomIsNeverInTheServedItem() throws Exception {
        String session = start();
        String body = mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("\"atom\"");
    }

    @Test
    void masteryNeedsAStudentWithAProfile() throws Exception {
        mvc.perform(get("/api/v1/me/mastery")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me/mastery").with(as("parent-1", "PARENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/me/mastery").with(child("child-without-profile"))).andExpect(status().isNotFound());
    }
}
