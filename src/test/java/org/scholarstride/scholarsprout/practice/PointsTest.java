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

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.pack.ContentPackImporter;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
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
 * Points v1 (docs#15) through the real practice endpoints. Synthetic child-g5 (Grade 5) on M.MUL.FACTS.6-9.
 * The server times answers from served_at, so a test "thinks" by moving served_at back; calendar rules run on
 * a settable {@link Clock}. Asia/Qatar is UTC+3 all year (no daylight saving).
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class PointsTest {

    static final String MUL = PracticeSessionTest.MUL;
    static final String KID = "child-g5";
    /** Wednesday 2026-12-16 10:00 in Doha. */
    static final Instant WEDNESDAY = Instant.parse("2026-12-16T07:00:00Z");

    /** A clock the tests move. */
    static final class MovableClock extends Clock {
        volatile Instant now = WEDNESDAY;

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(now, zone);
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestClock {
        @Bean
        @Primary
        MovableClock movableClock() {
            return new MovableClock();
        }
    }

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
        clock.now = WEDNESDAY;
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
        String body = mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"skillCode\":\"" + MUL + "\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    /** Serves the next item and returns its slot. */
    int next(String sessionId) throws Exception {
        String body = mvc.perform(get("/api/v1/sessions/" + sessionId + "/next").with(child(KID)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.slot");
    }

    PracticeItem current(String sessionId) {
        Map<String, Object> row = jdbc.sql("""
                SELECT current_item::text AS item, skill_code FROM learner.practice_session WHERE id = ?::uuid
                """).param(sessionId).query().singleRow();
        return items.build(json.readValue((String) row.get("item"), ItemRef.class), (String) row.get("skill_code"));
    }

    /** The child has been looking at the current item for {@code seconds}. */
    void think(String sessionId, int seconds) {
        jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - make_interval(secs => ?) WHERE id = ?::uuid")
            .params(seconds, sessionId).update();
    }

    void hint(String sessionId) throws Exception {
        mvc.perform(post("/api/v1/sessions/" + sessionId + "/hint").with(child(KID))).andExpect(status().isOk());
    }

    ResultActions send(String sessionId, UUID attemptId, int slot, String response) throws Exception {
        return mvc.perform(post("/api/v1/sessions/" + sessionId + "/attempts").with(child(KID))
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("attemptId", attemptId.toString(), "slot", slot,
                "response", response))));
    }

    /** Serves the next item, waits 5 s (and opens the hint if asked), answers it; returns pointsAwarded. */
    int play(String sessionId, boolean right, boolean askHint) throws Exception {
        int slot = next(sessionId);
        think(sessionId, 5);
        if (askHint) {
            hint(sessionId);
        }
        PracticeItem item = current(sessionId);
        String body = send(sessionId, UUID.randomUUID(), slot, right ? rightResponse(item) : knownWrong(item).getKey())
            .andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(right))
            .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.pointsAwarded");
    }

    int[] myPoints() throws Exception {
        String body = mvc.perform(get("/api/v1/me/points").with(child(KID)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dailyCap").value(200))
            .andExpect(jsonPath("$.weeklyCap").value(1000))
            .andReturn().getResponse().getContentAsString();
        return new int[] {JsonPath.read(body, "$.today"), JsonPath.read(body, "$.thisWeek")};
    }

    /** A ledger row earned in another session (a Daily Mix bonus stands in for earlier answers). */
    void earned(int points, Instant at) throws Exception {
        String session = start();
        jdbc.sql("""
                INSERT INTO learner.points_ledger (id, child_sub, session_id, reason, points, awarded_at)
                VALUES (gen_random_uuid(), ?, ?::uuid, 'DAILY_MIX_COMPLETE', ?, ?)
                """).params(KID, session, points, Timestamp.from(at)).update();
    }

    long ledgerRows() {
        return jdbc.sql("SELECT count(*) FROM learner.points_ledger").query(Long.class).single();
    }

    // ---- rules --------------------------------------------------------------------------------------------

    @Test
    void correctOnTheFirstTryEarnsThreeAndIsWrittenToTheLedger() throws Exception {
        String id = start();
        assertThat(play(id, true, false)).isEqualTo(3);
        assertThat(jdbc.sql("SELECT reason || ':' || points FROM learner.points_ledger").query(String.class).single())
            .isEqualTo("ITEM_FIRST_TRY:3");
        assertThat(jdbc.sql("SELECT points_awarded FROM learner.attempt").query(Integer.class).single()).isEqualTo(3);
        assertThat(myPoints()).containsExactly(3, 3);
        mvc.perform(post("/api/v1/sessions/" + id + "/finish").with(child(KID)))
            .andExpect(jsonPath("$.pointsAwarded").value(3));
    }

    @Test
    void correctAfterTheHintEarnsOne() throws Exception {
        String id = start();
        assertThat(play(id, true, true)).isEqualTo(1);
        assertThat(jdbc.sql("SELECT reason FROM learner.points_ledger").query(String.class).single())
            .isEqualTo("ITEM_AFTER_HINT");
    }

    @Test
    void aWrongAnswerEarnsNothingAndWritesNoRow() throws Exception {
        assertThat(play(start(), false, false)).isZero();
        assertThat(ledgerRows()).isZero();
        assertThat(myPoints()).containsExactly(0, 0);
    }

    @Test
    void anAnswerUnderTwoSecondsEarnsNothing() throws Exception {
        String id = start();
        int slot = next(id);
        think(id, 1);
        send(id, UUID.randomUUID(), slot, rightResponse(current(id)))
            .andExpect(jsonPath("$.correct").value(true))
            .andExpect(jsonPath("$.pointsAwarded").value(0));
        assertThat(ledgerRows()).isZero();
        // Just over two seconds counts.
        slot = next(id);
        think(id, 3);
        send(id, UUID.randomUUID(), slot, rightResponse(current(id))).andExpect(jsonPath("$.pointsAwarded").value(3));
    }

    @Test
    void threeWrongInARowLockPointsUntilTheHintIsUsed() throws Exception {
        String id = start();
        assertThat(play(id, false, false)).isZero();
        assertThat(play(id, false, false)).isZero();
        // After two wrong, the adaptive rule opens the next item with its hint; a hinted wrong still counts.
        assertThat(play(id, false, false)).isZero();
        assertThat(guard()).isEqualTo("3:true");
        // Locked: a right answer without the hint earns nothing, and does not lift the lock.
        assertThat(play(id, true, false)).isZero();
        assertThat(play(id, true, false)).isZero();
        // The lock holds in a new session on the same skill.
        String again = start();
        assertThat(play(again, true, false)).isZero();
        // Using the hint lifts it: that answer earns the after-hint 1, the next one 3 again.
        assertThat(play(again, true, true)).isEqualTo(1);
        assertThat(play(again, true, false)).isEqualTo(3);
        assertThat(guard()).isEqualTo("0:false");
    }

    @Test
    void aRightAnswerBreaksTheWrongRun() throws Exception {
        String id = start();
        play(id, false, false);
        play(id, false, false);
        assertThat(play(id, true, false)).isEqualTo(1); // opened with its hint after two wrong
        play(id, false, false);
        play(id, false, false);
        assertThat(guard()).isEqualTo("2:false");
    }

    String guard() {
        return jdbc.sql("SELECT wrong_run || ':' || locked FROM learner.points_guard WHERE child_sub = ? AND skill_code = ?")
            .params(KID, MUL).query(String.class).single();
    }

    // ---- daily cap ----------------------------------------------------------------------------------------

    @Test
    void anAwardThatWouldPassTheDailyCapIsCutToWhatIsLeft() throws Exception {
        earned(199, WEDNESDAY.minusSeconds(3600));
        String id = start();
        assertThat(play(id, true, false)).isEqualTo(1);
        assertThat(play(id, true, false)).isZero();
        assertThat(jdbc.sql("SELECT sum(points) FROM learner.points_ledger").query(Integer.class).single())
            .isEqualTo(200);
        assertThat(ledgerRows()).isEqualTo(2); // the cut award; the zero one writes no row
        assertThat(myPoints()).containsExactly(200, 200);
    }

    @Test
    void exactlyAtTheCapEarnsNothing() throws Exception {
        earned(200, WEDNESDAY.minusSeconds(60));
        assertThat(play(start(), true, false)).isZero();
        assertThat(myPoints()).containsExactly(200, 200);
    }

    @Test
    void theCapIsPerChild() throws Exception {
        String other = start();
        jdbc.sql("""
                INSERT INTO learner.points_ledger (id, child_sub, session_id, reason, points, awarded_at)
                VALUES (gen_random_uuid(), 'child-g5b', ?::uuid, 'DAILY_MIX_COMPLETE', 200, ?)
                """).params(other, Timestamp.from(WEDNESDAY)).update();
        assertThat(play(start(), true, false)).isEqualTo(3);
    }

    // ---- day and week boundaries (Asia/Qatar, week starts Sunday) ------------------------------------------

    @Test
    void theDailyCapResetsAtMidnightInDohaNotUtc() throws Exception {
        // Saturday 2026-12-19 23:59 in Doha = 20:59 UTC.
        Instant saturdayLate = Instant.parse("2026-12-19T20:59:00Z");
        clock.now = saturdayLate;
        earned(198, saturdayLate.minusSeconds(600));
        String id = start();
        assertThat(play(id, true, false)).isEqualTo(2);
        // 00:00:30 on Sunday in Doha (still Saturday in UTC): a new day and a new week.
        clock.now = Instant.parse("2026-12-19T21:00:30Z");
        assertThat(play(id, true, false)).isEqualTo(3);
        assertThat(myPoints()).containsExactly(3, 3);
        clock.now = saturdayLate;
        assertThat(myPoints()).containsExactly(200, 200);
    }

    @Test
    void theWeekRunsFromSundayMidnightInDoha() throws Exception {
        earned(50, Instant.parse("2026-12-12T20:59:59Z")); // Saturday 23:59:59 Doha: last week
        earned(10, Instant.parse("2026-12-12T21:00:00Z")); // Sunday 00:00 Doha: this week
        earned(20, Instant.parse("2026-12-15T12:00:00Z")); // Tuesday
        earned(5, Instant.parse("2026-12-15T21:00:00Z"));  // Wednesday 00:00 Doha: today
        earned(7, Instant.parse("2026-12-16T21:00:00Z"));  // Thursday 00:00 Doha: tomorrow, not counted yet
        assertThat(myPoints()).containsExactly(5, 35);
        clock.now = Instant.parse("2026-12-19T20:59:59Z"); // Saturday 23:59:59 Doha
        assertThat(myPoints()).containsExactly(0, 42);
        clock.now = Instant.parse("2026-12-19T21:00:00Z"); // next Sunday 00:00 Doha
        assertThat(myPoints()).containsExactly(0, 0);
    }

    @Test
    void thisWeekIsNotCutAtTheWeeklyCapInM3() throws Exception {
        Instant sunday = Instant.parse("2026-12-13T09:00:00Z");
        for (int day = 0; day < 6; day++) {
            earned(200, sunday.plusSeconds(day * 86_400L));
        }
        clock.now = sunday.plusSeconds(5 * 86_400L + 3600);
        assertThat(myPoints()).containsExactly(200, 1200);
    }

    // ---- idempotency and trust ----------------------------------------------------------------------------

    @Test
    void aRetriedAttemptNeverAwardsTwice() throws Exception {
        String id = start();
        int slot = next(id);
        think(id, 5);
        PracticeItem item = current(id);
        UUID attempt = UUID.randomUUID();
        for (int i = 0; i < 3; i++) {
            send(id, attempt, slot, rightResponse(item)).andExpect(status().isOk())
                .andExpect(jsonPath("$.pointsAwarded").value(3));
        }
        assertThat(ledgerRows()).isEqualTo(1);
        assertThat(myPoints()).containsExactly(3, 3);
    }

    @Test
    void pointsSentByTheClientAreIgnored() throws Exception {
        String id = start();
        int slot = next(id);
        PracticeItem item = current(id);
        mvc.perform(post("/api/v1/sessions/" + id + "/attempts").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("attemptId", UUID.randomUUID().toString(), "slot", slot,
                    "response", knownWrong(item).getKey(), "pointsAwarded", 999, "correct", true,
                    "durationMs", 60_000))))
            .andExpect(jsonPath("$.correct").value(false))
            .andExpect(jsonPath("$.pointsAwarded").value(0));
        assertThat(ledgerRows()).isZero();
        mvc.perform(post("/api/v1/me/points").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"today\":200}"))
            .andExpect(status().isMethodNotAllowed());
        assertThat(myPoints()).containsExactly(0, 0);
    }

    // ---- access -------------------------------------------------------------------------------------------

    @Test
    void onlyStudentsReadTheirPoints() throws Exception {
        mvc.perform(get("/api/v1/me/points")).andExpect(status().isUnauthorized());
        for (String role : List.of("PARENT", "ADMIN")) {
            mvc.perform(get("/api/v1/me/points").with(as("user-" + role, role))).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/v1/me/points").with(child("child-with-no-profile")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.today").value(0));
    }

    @Test
    void aChildSeesOnlyTheirOwnPoints() throws Exception {
        earned(40, WEDNESDAY);
        mvc.perform(get("/api/v1/me/points").with(child("child-g5b")))
            .andExpect(jsonPath("$.today").value(0)).andExpect(jsonPath("$.thisWeek").value(0));
        assertThat(myPoints()).containsExactly(40, 40);
    }
}
