package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.child;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.knownWrong;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.rightResponse;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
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
 * Review states (docs#34) through the real endpoints on the movable test clock: a mastered skill left alone turns
 * Due, and failing its review makes it Rusty. Synthetic child-g5 (Grade 5), on M.MUL.FACTS.3-4 (generated only).
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class ReviewStateTest {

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

    @Autowired
    MovableClock clock;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        importer.importPack("content-v0.2.0");
        clock.now = PointsTest.WEDNESDAY;
        for (String table : List.of("skill_mastery", "atom_mastery", "points_ledger", "points_guard", "attempt",
            "practice_session", "skill_level", "child_profile")) {
            jdbc.sql("DELETE FROM learner." + table).update();
        }
        jdbc.sql("INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade) VALUES (gen_random_uuid(), ?, 'parent-1', 5)")
            .param(KID).update();
    }

    /** A skill mastered at the test clock's now: two reviews passed at 80+, half-life 3 days. */
    void seedMastered() {
        jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, rating, attempts, last_practised_at,
                  half_life_days, review_passes, ever_mastered)
                VALUES (?, ?, 1500, 30, ?, 3.0, 2, TRUE)
                """).params(KID, FACTS34, Timestamp.from(clock.now)).update();
    }

    Map<String, Object> skill() throws Exception {
        String body = mvc.perform(get("/api/v1/me/mastery").with(child(KID)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> found = JsonPath.read(body, "$.skills[?(@.skillCode == '" + FACTS34 + "')]");
        return found.getFirst();
    }

    void answer(String session, boolean right) throws Exception {
        String body = mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int slot = JsonPath.read(body, "$.slot");
        jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - interval '4 seconds' WHERE id = ?::uuid")
            .param(session).update();
        Map<String, Object> row = jdbc.sql("SELECT current_item::text AS item FROM learner.practice_session WHERE id = ?::uuid")
            .param(session).query().singleRow();
        PracticeItem item = items.build(json.readValue((String) row.get("item"), ItemRef.class), FACTS34);
        mvc.perform(post("/api/v1/sessions/" + session + "/attempts").with(child(KID))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("attemptId", UUID.randomUUID().toString(), "slot", slot,
                    "response", right ? rightResponse(item) : knownWrong(item).getKey()))))
            .andExpect(status().isOk());
    }

    String start() throws Exception {
        String body = mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"skillCode\":\"" + FACTS34 + "\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    @Test
    void aMasteredSkillLeftAloneTurnsDueThenRustyWhenItsReviewIsFailed() throws Exception {
        seedMastered();
        Map<String, Object> mastered = skill();
        assertThat(mastered.get("state")).isEqualTo("MASTERED");
        Instant nextReview = Instant.parse((String) mastered.get("nextReviewAt"));
        assertThat(nextReview).isEqualTo(PointsTest.WEDNESDAY.plus(Duration.ofDays(3)));

        clock.now = nextReview.minusSeconds(60);
        assertThat(skill().get("state")).isEqualTo("MASTERED");
        clock.now = nextReview.plus(Duration.ofDays(1));
        assertThat(skill().get("state")).isEqualTo("DUE");

        String session = start();
        answer(session, false);
        answer(session, false);
        answer(session, false);
        Map<String, Object> rusty = skill();
        assertThat(rusty.get("state")).isEqualTo("RUSTY");
        // Half-life 3 ÷ 3 = 1 day from the last answer.
        assertThat(Instant.parse((String) rusty.get("nextReviewAt"))).isEqualTo(clock.now.plus(Duration.ofDays(1)));

        // Failing the refresher review again: Relearning.
        answer(session, false);
        answer(session, false);
        answer(session, false);
        assertThat(skill().get("state")).isEqualTo("RELEARNING");
    }

    @Test
    void aPassedReviewKeepsTheSkillMasteredAndPushesTheReviewDateOut() throws Exception {
        seedMastered();
        clock.now = clock.now.plus(Duration.ofDays(4));
        String session = start();
        answer(session, true);
        answer(session, true);
        answer(session, true);
        Map<String, Object> after = skill();
        assertThat(after.get("state")).isEqualTo("MASTERED");
        // Answered in 4 seconds, under the 6-second maths target: half-life 3 × 2.5.
        assertThat(Instant.parse((String) after.get("nextReviewAt")))
            .isEqualTo(clock.now.plus(Duration.ofMillis(Math.round(7.5 * Duration.ofDays(1).toMillis()))));
    }

    @Test
    void lastPractisedFollowsTheServerClockNotTheDatabaseClock() throws Exception {
        clock.now = Instant.parse("2027-03-01T08:00:00Z");
        answer(start(), true);
        Map<String, Object> s = skill();
        assertThat(s.get("state")).isEqualTo("LEARNING");
        assertThat(Instant.parse((String) s.get("nextReviewAt")))
            .isEqualTo(clock.now.plus(Duration.ofMillis(Math.round(1.2 * Duration.ofDays(1).toMillis()))));
    }
}
