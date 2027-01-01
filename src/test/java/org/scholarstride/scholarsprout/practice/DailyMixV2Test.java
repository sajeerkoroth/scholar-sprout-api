package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.as;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.child;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.rightResponse;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.pack.ContentPackImporter;
import org.scholarstride.scholarsprout.practice.PointsTest.MovableClock;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.json.JsonMapper;

/**
 * Daily Mix v2 (docs#35) on the movable test clock: review slots for Due skills, a refresher block for a Rusty skill,
 * focus skills keeping the new/in-progress share, the hidden check in a skill session, and review points.
 * Synthetic child-g5 (Grade 5); M.MUL.FACTS.3-4 is the skill made Due or Rusty.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class DailyMixV2Test {

    static final String FACTS34 = "M.MUL.FACTS.3-4";
    static final String MUL = PracticeSessionTest.MUL;
    static final String SPELLING = "E.SPELL.AI_AY";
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

    @Autowired
    MovableClock clock;

    MockMvc mvc;

    /** One served item as the child saw it. */
    record Served(int slot, String skillCode, String role, boolean hintShown) {
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        importer.importPack("content-v0.2.0");
        clock.now = PointsTest.WEDNESDAY;
        for (String table : List.of("skill_mastery", "atom_mastery", "points_ledger", "points_guard", "attempt",
            "practice_session", "skill_level", "focus_skill", "child_profile")) {
            jdbc.sql("DELETE FROM learner." + table).update();
        }
        jdbc.sql("INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade) VALUES (gen_random_uuid(), ?, 'parent-1', 5)")
            .param(KID).update();
    }

    /** FACTS34 mastered at the clock's now (half-life 3 days); {@code rusty} makes it Rusty instead. */
    void seed(boolean rusty) {
        seed(FACTS34, rusty);
    }

    void seed(String skill, boolean rusty) {
        jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, rating, attempts, last_practised_at,
                  half_life_days, review_passes, ever_mastered, rusty)
                VALUES (?, ?, 1500, 30, ?, 3.0, ?, TRUE, ?)
                """).params(KID, skill, Timestamp.from(clock.now), rusty ? 0 : 2, rusty).update();
    }

    String start(String body) throws Exception {
        String res = mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(res, "$.id");
    }

    /** Serves and answers right (4 s) {@code n} items; returns what was served and the points each earned. */
    List<Map.Entry<Served, Integer>> play(String session, int n) throws Exception {
        List<Map.Entry<Served, Integer>> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String body = mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            Map<String, Object> served = JsonPath.read(body, "$");
            jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - interval '4 seconds' WHERE id = ?::uuid")
                .param(session).update();
            Map<String, Object> row = jdbc.sql("""
                    SELECT current_item::text AS item, current_skill_code FROM learner.practice_session WHERE id = ?::uuid
                    """).param(session).query().singleRow();
            PracticeItem item = items.build(json.readValue((String) row.get("item"), ItemRef.class),
                (String) row.get("current_skill_code"));
            String res = mvc.perform(post("/api/v1/sessions/" + session + "/attempts").with(child(KID))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("attemptId", UUID.randomUUID().toString(),
                        "slot", served.get("slot"), "response", rightResponse(item)))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            out.add(Map.entry(new Served((Integer) served.get("slot"), (String) served.get("skillCode"),
                (String) served.get("role"), served.get("hint") != null), JsonPath.read(res, "$.pointsAwarded")));
        }
        return out;
    }

    @Test
    void aMasteredSkillLeftAloneComesBackInTheReviewSlotWhenDue() throws Exception {
        seed(false);
        // Not yet due: no review slots, and the mastered skill is out of the turn-taking.
        String earlyBody = mvc.perform(post("/api/v1/sessions").with(child(KID))
                .contentType(MediaType.APPLICATION_JSON).content("{\"kind\":\"DAILY_MIX\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertThat((List<String>) JsonPath.read(earlyBody, "$.skills")).doesNotContain(FACTS34);
        assertThat(jdbc.sql("SELECT array_to_string(slot_plan, ',') FROM learner.practice_session WHERE id = ?::uuid")
            .param((String) JsonPath.read(earlyBody, "$.id")).query(String.class).single())
            .doesNotContain("REVIEW", "REFRESHER", FACTS34);

        clock.now = clock.now.plus(Duration.ofDays(4));
        String body = mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\":\"DAILY_MIX\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        List<String> turnSkills = JsonPath.read(body, "$.skills");
        assertThat(turnSkills).doesNotContain(FACTS34).contains(MUL);
        String mix = JsonPath.read(body, "$.id");
        int itemCount = JsonPath.read(body, "$.itemCount");
        assertThat(itemCount).isEqualTo(30);

        List<Map.Entry<Served, Integer>> played = play(mix, itemCount);
        List<Map.Entry<Served, Integer>> reviews = played.stream().filter(e -> "REVIEW".equals(e.getKey().role()))
            .toList();
        assertThat(reviews).hasSize(9).allSatisfy(e -> assertThat(e.getKey().skillCode()).isEqualTo(FACTS34));
        // A review answered right first try earns 4 (DECISIONS, M4 mastery); practice items earn 3.
        assertThat(reviews.getFirst().getValue()).isEqualTo(4);
        assertThat(played.stream().filter(e -> "PRACTICE".equals(e.getKey().role()) && !e.getKey().hintShown())
            .map(Map.Entry::getValue).distinct().toList()).containsOnly(3);
        assertThat(jdbc.sql("SELECT count(*) FROM learner.attempt WHERE session_id = ?::uuid AND role = 'REVIEW'")
            .param(mix).query(Long.class).single()).isEqualTo(9L);
        assertThat(jdbc.sql("SELECT count(*) FROM learner.points_ledger WHERE session_id = ?::uuid AND reason = 'ITEM_REVIEW'")
            .param(mix).query(Long.class).single()).isPositive();
    }

    @Test
    void aRustySkillGetsARefresherBlockWithTheHintFirst() throws Exception {
        seed(true);
        String mix = start("{\"kind\":\"DAILY_MIX\"}");
        List<Map.Entry<Served, Integer>> played = play(mix, 4);
        for (int i = 0; i < 3; i++) {
            Served s = played.get(i).getKey();
            assertThat(s.skillCode()).isEqualTo(FACTS34);
            assertThat(s.role()).isEqualTo("REFRESHER");
            assertThat(s.hintShown()).isEqualTo(i == 0);
        }
        assertThat(played.get(0).getValue()).as("after the hint").isEqualTo(1);
        assertThat(played.get(1).getValue()).isEqualTo(4);
        assertThat(played.get(3).getKey().role()).isEqualTo("PRACTICE");
        // Three right in the refresher: the review passed, so the skill is no longer Rusty.
        assertThat(jdbc.sql("SELECT rusty FROM learner.skill_mastery WHERE child_sub = ? AND skill_code = ?")
            .params(KID, FACTS34).query(Boolean.class).single()).isFalse();
    }

    @Test
    void focusSkillsStillTakeTheNewAndInProgressShare() throws Exception {
        seed(false);
        mvc.perform(put("/api/v1/admin/children/" + KID + "/focus-skills").with(as("admin-1", "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"skillCodes\":[\"" + MUL + "\"]}"))
            .andExpect(status().isOk());
        clock.now = clock.now.plus(Duration.ofDays(4));
        String body = mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\":\"DAILY_MIX\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertThat((List<String>) JsonPath.read(body, "$.skills")).containsExactly(MUL);
        List<Map.Entry<Served, Integer>> played = play(JsonPath.read(body, "$.id"), 30);
        assertThat(played).allSatisfy(e -> assertThat(e.getKey().skillCode())
            .isEqualTo("REVIEW".equals(e.getKey().role()) ? FACTS34 : MUL));
        assertThat(played.stream().filter(e -> "REVIEW".equals(e.getKey().role()))).hasSize(9);
    }

    @Test
    void aSkillSessionGetsOneHiddenCheckFromADueSkill() throws Exception {
        seed(false);
        clock.now = clock.now.plus(Duration.ofDays(4));
        String session = start("{\"skillCode\":\"" + MUL + "\"}");
        List<Map.Entry<Served, Integer>> played = play(session, 6);
        for (Map.Entry<Served, Integer> e : played) {
            Served s = e.getKey();
            assertThat(s.role()).as("a hidden check looks like any other item").isEqualTo("PRACTICE");
            assertThat(s.skillCode()).isEqualTo(s.slot() == DailyMix.HIDDEN_CHECK_SLOT ? FACTS34 : MUL);
        }
        assertThat(jdbc.sql("SELECT role FROM learner.attempt WHERE session_id = ?::uuid AND slot = ?")
            .params(session, DailyMix.HIDDEN_CHECK_SLOT).query(String.class).single()).isEqualTo("HIDDEN_CHECK");
        assertThat(played.get(DailyMix.HIDDEN_CHECK_SLOT).getValue()).isEqualTo(4);
    }

    @Test
    void theHiddenCheckIsNeverFromAnotherSubject() throws Exception {
        seed(SPELLING, false);
        clock.now = clock.now.plus(Duration.ofDays(4));
        assertThat(play(start("{\"skillCode\":\"" + MUL + "\"}"), 5))
            .allSatisfy(e -> assertThat(e.getKey().skillCode()).isEqualTo(MUL));
    }

    @Test
    void withNothingDueASkillSessionHasNoHiddenCheck() throws Exception {
        String session = start("{\"skillCode\":\"" + MUL + "\"}");
        assertThat(play(session, 5)).allSatisfy(e -> assertThat(e.getKey().skillCode()).isEqualTo(MUL));
    }
}
