package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.child;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.knownWrong;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.rightResponse;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
import org.scholarstride.scholarsprout.config.KeycloakRealmRoleConverter;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.json.JsonMapper;

/**
 * Reward weeks (docs#158, #159) and the Proof Round (docs#160) through the real endpoints. Synthetic child-g5 of
 * parent-1. The week under test is Sunday 2026-12-13 to Saturday 2026-12-19 (Asia/Qatar).
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class RewardTest {

    static final String KID = "child-g5";
    static final String WRITTEN = "M.TEST.PROOF";
    static final String WEEK = "2026-12-13";
    static final Instant WEDNESDAY = PointsTest.WEDNESDAY;
    static final Instant SUNDAY_AFTER = Instant.parse("2026-12-20T07:00:00Z");
    static final Instant TUESDAY_NIGHT = Instant.parse("2026-12-22T20:59:00Z");
    static final Instant WEDNESDAY_AFTER = Instant.parse("2026-12-22T21:00:00Z");
    static final String TEN_QAR = "{\"kind\":\"MONEY\",\"currency\":\"QAR\",\"weeklyBudget\":10}";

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
    PointsTest.MovableClock clock;

    MockMvc mvc;
    UUID childId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        importer.importPack("content-v0.2.0");
        clock.now = WEDNESDAY;
        for (String table : List.of("reward_week", "reward_setting", "points_ledger", "points_guard", "attempt",
                "practice_session", "skill_level", "skill_mastery", "atom_mastery", "child_profile")) {
            jdbc.sql("DELETE FROM learner." + table).update();
        }
        childId = UUID.randomUUID();
        jdbc.sql("INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade) VALUES (?, ?, 'parent-1', 5)")
            .params(childId, KID).update();
    }

    // ---- helpers ------------------------------------------------------------------------------------------

    static RequestPostProcessor parent(String sub, Duration sinceSignIn) {
        return jwt().jwt(t -> {
            t.subject(sub).claim("realm_access", Map.of("roles", List.of("PARENT")));
            if (sinceSignIn != null) {
                t.claim("auth_time", Instant.now().minus(sinceSignIn).getEpochSecond());
            }
        }).authorities(new KeycloakRealmRoleConverter());
    }

    static RequestPostProcessor parent() {
        return parent("parent-1", Duration.ofSeconds(20));
    }

    ResultActions set(String body) throws Exception {
        return mvc.perform(put("/api/v1/children/" + childId + "/rewards/setting").with(parent())
            .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions decide(String body) throws Exception {
        return mvc.perform(put("/api/v1/children/" + childId + "/rewards/weeks/" + WEEK).with(parent())
            .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions overview() throws Exception {
        return mvc.perform(get("/api/v1/children/" + childId + "/rewards").with(parent())).andExpect(status().isOk());
    }

    ResultActions mine() throws Exception {
        return mvc.perform(get("/api/v1/me/reward").with(child(KID))).andExpect(status().isOk());
    }

    ResultActions startSession(String body) throws Exception {
        return mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions startProof() throws Exception {
        return startSession("{\"kind\":\"PROOF\"}");
    }

    static String id(ResultActions started) throws Exception {
        return JsonPath.read(started.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    /** Points that come from no question, such as a bonus. */
    void bonus(int points, Instant at) throws Exception {
        String session = id(startSession("{\"skillCode\":\"" + PracticeSessionTest.MUL + "\"}"));
        jdbc.sql("""
                INSERT INTO learner.points_ledger (id, child_sub, session_id, reason, points, awarded_at)
                VALUES (gen_random_uuid(), ?, ?::uuid, 'DAILY_MIX_COMPLETE', ?, ?)
                """).params(KID, session, points, Timestamp.from(at)).update();
    }

    /** Answers the next question of a session after {@code seconds}; returns the result, or null when none is left. */
    String answer(String session, boolean right, int seconds) throws Exception {
        var next = mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID))).andReturn().getResponse();
        if (next.getStatus() == 204) {
            return null;
        }
        assertThat(next.getStatus()).isEqualTo(200);
        int slot = JsonPath.read(next.getContentAsString(), "$.slot");
        jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - make_interval(secs => ?) WHERE id = ?::uuid")
            .params(seconds, session).update();
        Map<String, Object> row = jdbc.sql("""
                SELECT current_item::text AS item, current_skill_code AS skill FROM learner.practice_session WHERE id = ?::uuid
                """).param(session).query().singleRow();
        PracticeItem item = items.build(json.readValue((String) row.get("item"), ItemRef.class), (String) row.get("skill"));
        return mvc.perform(post("/api/v1/sessions/" + session + "/attempts").with(child(KID))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("attemptId",
                    UUID.randomUUID().toString(), "slot", slot, "response",
                    right ? rightResponse(item) : knownWrong(item).getKey()))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    /** A week's practice on one skill: {@code right} right answers, and {@code wrong} wrong ones spread between them. */
    void practise(int right, int wrong) throws Exception {
        String session = id(startSession("{\"skillCode\":\"" + PracticeSessionTest.MUL + "\"}"));
        for (int i = 0; i < right; i++) {
            answer(session, true, 5);
            if (i < wrong) {
                answer(session, false, 5);
            }
        }
        // Attempts are stamped by the database clock; this week happens on the test's.
        jdbc.sql("UPDATE learner.attempt SET answered_at = ?").param(Timestamp.from(clock.now)).update();
    }

    /** Plays the whole Proof Round with this many right answers. */
    String proof(int right, int questions) throws Exception {
        String session = id(startProof().andExpect(jsonPath("$.itemCount").value(questions)));
        for (int i = 0; i < questions; i++) {
            assertThat(answer(session, i < right, 5)).isNotNull();
        }
        assertThat(answer(session, true, 5)).isNull();
        return session;
    }

    // ---- the week -----------------------------------------------------------------------------------------

    @Test
    void aWeekOfPointsGivesTheRightAmountAndALaterBudgetLeavesItAlone() throws Exception {
        set(TEN_QAR).andExpect(status().isOk())
            .andExpect(jsonPath("$.setting.fromWeek").value(WEEK))
            .andExpect(jsonPath("$.weeks[0].status").value("CURRENT"));
        bonus(640, WEDNESDAY);
        mvc.perform(get("/api/v1/me/points").with(child(KID)))
            .andExpect(jsonPath("$.thisWeek").value(640))
            .andExpect(jsonPath("$.reward.amount").value(6.0))
            .andExpect(jsonPath("$.reward.currency").value("QAR"));

        set("{\"kind\":\"MONEY\",\"currency\":\"QAR\",\"weeklyBudget\":50}")
            .andExpect(jsonPath("$.setting.weeklyBudget").value(10.0))
            .andExpect(jsonPath("$.nextSetting.fromWeek").value("2026-12-20"))
            .andExpect(jsonPath("$.nextSetting.weeklyBudget").value(50.0));

        clock.now = SUNDAY_AFTER;
        overview().andExpect(jsonPath("$.setting.weeklyBudget").value(50.0))
            .andExpect(jsonPath("$.nextSetting").doesNotExist())
            .andExpect(jsonPath("$.weeks.length()").value(2))
            .andExpect(jsonPath("$.weeks[1].weekStart").value(WEEK))
            // Bonus points only: there is no question to ask again.
            .andExpect(jsonPath("$.weeks[1].proof.status").value("NOT_NEEDED"))
            .andExpect(jsonPath("$.weeks[1].status").value("WAITING"))
            .andExpect(jsonPath("$.weeks[1].workedOut.amount").value(6.0));
    }

    @Test
    void aWeekEndsAtMidnightOnSaturdayInDoha() throws Exception {
        set(TEN_QAR);
        bonus(300, Instant.parse("2026-12-19T20:59:59Z"));
        bonus(400, Instant.parse("2026-12-19T21:00:00Z"));
        clock.now = SUNDAY_AFTER;
        overview().andExpect(jsonPath("$.weeks[0].points").value(400)).andExpect(jsonPath("$.weeks[1].points").value(300));
    }

    @Test
    void pointsAboveTheWeeklyCapPayNothing() throws Exception {
        set(TEN_QAR);
        bonus(1300, WEDNESDAY);
        overview().andExpect(jsonPath("$.weeks[0].points").value(1300))
            .andExpect(jsonPath("$.weeks[0].payablePoints").value(1000))
            .andExpect(jsonPath("$.weeks[0].workedOut.amount").value(10.0));
    }

    @Test
    void aGiftIsEarnedAtItsPoints() throws Exception {
        set("{\"kind\":\"GIFT\",\"giftName\":\" A trip to the pool \",\"giftPoints\":600}")
            .andExpect(jsonPath("$.setting.giftName").value("A trip to the pool"))
            .andExpect(jsonPath("$.weeks[0].workedOut.giftEarned").value(false));
        bonus(600, WEDNESDAY);
        clock.now = SUNDAY_AFTER;
        decide("{\"status\":\"APPROVED\",\"amount\":3}").andExpect(status().isBadRequest());
        decide("{\"status\":\"APPROVED\"}").andExpect(status().isOk())
            .andExpect(jsonPath("$.approved.giftEarned").value(true));
        decide("{\"status\":\"APPROVED\",\"giftApproved\":false}")
            .andExpect(jsonPath("$.approved.giftEarned").value(false))
            .andExpect(jsonPath("$.workedOut.giftEarned").value(true));
    }

    @Test
    void stoppingRewardsStartsNextWeek() throws Exception {
        set(TEN_QAR);
        set("{\"kind\":\"NONE\"}").andExpect(status().isOk());
        bonus(500, WEDNESDAY);
        bonus(500, SUNDAY_AFTER);
        clock.now = SUNDAY_AFTER;
        overview().andExpect(jsonPath("$.weeks.length()").value(1)).andExpect(jsonPath("$.weeks[0].weekStart").value(WEEK))
            .andExpect(jsonPath("$.setting.kind").value("NONE"));
        mvc.perform(get("/api/v1/me/points").with(child(KID))).andExpect(jsonPath("$.reward").doesNotExist());
    }

    @Test
    void aSettingThatDoesNotFitIsRefused() throws Exception {
        for (String body : List.of("{}", "{\"kind\":\"MONEY\"}", "{\"kind\":\"MONEY\",\"currency\":\"XXX\",\"weeklyBudget\":10}",
                "{\"kind\":\"MONEY\",\"currency\":\"QAR\",\"weeklyBudget\":10.5}",
                "{\"kind\":\"MONEY\",\"currency\":\"QAR\",\"weeklyBudget\":0}",
                "{\"kind\":\"MONEY\",\"currency\":\"QAR\",\"weeklyBudget\":10,\"giftName\":\"x\"}",
                "{\"kind\":\"GIFT\",\"giftName\":\"  \",\"giftPoints\":500}", "{\"kind\":\"GIFT\",\"giftName\":\"x\"}",
                "{\"kind\":\"NONE\",\"weeklyBudget\":10}")) {
            set(body).andExpect(status().isBadRequest());
        }
        overview().andExpect(jsonPath("$.setting").doesNotExist()).andExpect(jsonPath("$.weeks").isEmpty());
    }

    // ---- the parent's decision ----------------------------------------------------------------------------

    @Test
    void theParentHoldsApprovesAdjustsAndGives() throws Exception {
        set(TEN_QAR);
        bonus(640, WEDNESDAY);
        decide("{\"status\":\"APPROVED\"}").andExpect(status().isConflict()); // not over yet
        clock.now = SUNDAY_AFTER;
        mine().andExpect(jsonPath("$.lastWeek.status").value("CHECKING")).andExpect(jsonPath("$.lastWeek.reward").doesNotExist());
        decide("{\"status\":\"GIVEN\"}").andExpect(status().isConflict()); // not approved yet
        decide("{\"status\":\"HELD\"}").andExpect(status().isOk()).andExpect(jsonPath("$.approved").doesNotExist());
        mine().andExpect(jsonPath("$.lastWeek.status").value("CHECKING"));
        decide("{\"status\":\"APPROVED\",\"amount\":11}").andExpect(status().isBadRequest()); // above the budget
        decide("{\"status\":\"APPROVED\",\"amount\":8}").andExpect(jsonPath("$.approved.amount").value(8.0))
            .andExpect(jsonPath("$.workedOut.amount").value(6.0));
        decide("{\"status\":\"APPROVED\"}").andExpect(jsonPath("$.approved.amount").value(8.0)); // sent twice
        decide("{\"status\":\"GIVEN\"}").andExpect(jsonPath("$.status").value("GIVEN")).andExpect(jsonPath("$.givenAt").exists());
        decide("{\"status\":\"GIVEN\"}").andExpect(status().isOk());
        decide("{\"status\":\"HELD\"}").andExpect(status().isConflict());
        mine().andExpect(jsonPath("$.lastWeek.status").value("GIVEN")).andExpect(jsonPath("$.lastWeek.reward.amount").value(8.0));
    }

    @Test
    void aWeekWithoutPointsOrRewardIsNotFound() throws Exception {
        clock.now = SUNDAY_AFTER;
        decide("{\"status\":\"APPROVED\"}").andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/children/" + childId + "/rewards/weeks/2026-12-14").with(parent())
            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"HELD\"}")).andExpect(status().isNotFound());
        mine().andExpect(jsonPath("$.lastWeek").doesNotExist()).andExpect(jsonPath("$.proof").doesNotExist());
    }

    @Test
    void changesNeedARecentSignIn() throws Exception {
        for (Duration old : new Duration[] {Duration.ofMinutes(6), null}) {
            mvc.perform(put("/api/v1/children/" + childId + "/rewards/setting").with(parent("parent-1", old))
                    .contentType(MediaType.APPLICATION_JSON).content(TEN_QAR))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("insufficient_user_authentication")));
            mvc.perform(get("/api/v1/children/" + childId + "/rewards").with(parent("parent-1", old)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.signInAgain").value(true));
        }
        mvc.perform(put("/api/v1/children/" + childId + "/rewards/weeks/" + WEEK)
            .with(parent("parent-1", Duration.ofMinutes(6))).contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"HELD\"}")).andExpect(status().isUnauthorized());
        overview().andExpect(jsonPath("$.signInAgain").value(false)).andExpect(jsonPath("$.setting").doesNotExist());
    }

    @Test
    void onlyTheChildsOwnParentGetsIn() throws Exception {
        String url = "/api/v1/children/" + childId + "/rewards";
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me/reward")).andExpect(status().isUnauthorized());
        mvc.perform(get(url).with(child(KID))).andExpect(status().isForbidden());
        mvc.perform(put(url + "/setting").with(child(KID)).contentType(MediaType.APPLICATION_JSON).content(TEN_QAR))
            .andExpect(status().isForbidden());
        mvc.perform(put(url + "/weeks/" + WEEK).with(child(KID)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"APPROVED\"}")).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/me/reward").with(parent())).andExpect(status().isForbidden());
        RequestPostProcessor other = parent("parent-2", Duration.ZERO);
        mvc.perform(get(url).with(other)).andExpect(status().isNotFound());
        mvc.perform(put(url + "/setting").with(other).contentType(MediaType.APPLICATION_JSON).content(TEN_QAR))
            .andExpect(status().isNotFound());
        mvc.perform(put(url + "/weeks/" + WEEK).with(other).contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"APPROVED\"}")).andExpect(status().isNotFound());
    }

    // ---- the Proof Round ----------------------------------------------------------------------------------

    @Test
    void aProofRoundAsGoodAsPracticeKeepsEveryPoint() throws Exception {
        set(TEN_QAR);
        practise(12, 3); // 80% right; 12 x 3 points at most
        bonus(600, WEDNESDAY);
        startProof().andExpect(status().isNotFound()); // the week is not over
        clock.now = SUNDAY_AFTER;
        mine().andExpect(jsonPath("$.proof.questions").value(15)).andExpect(jsonPath("$.proof.answered").value(0))
            .andExpect(jsonPath("$.proof.lastDay").value("2026-12-22")).andExpect(jsonPath("$.lastWeek").doesNotExist());
        decide("{\"status\":\"APPROVED\"}").andExpect(status().isConflict()); // the child can still take it
        int before = ledger();
        String session = proof(13, 15);
        assertThat(ledger()).isEqualTo(before); // it confirms points and earns none
        overview().andExpect(jsonPath("$.weeks[1].proof.status").value("DONE"))
            .andExpect(jsonPath("$.weeks[1].proof.right").value(13))
            .andExpect(jsonPath("$.weeks[1].proof.practicePercent").value(80))
            .andExpect(jsonPath("$.weeks[1].proof.factor").value(1.0))
            .andExpect(jsonPath("$.weeks[1].status").value("WAITING"));
        mvc.perform(post("/api/v1/sessions/" + session + "/finish").with(child(KID))).andExpect(status().isOk())
            .andExpect(jsonPath("$.complete").value(true))
            .andExpect(jsonPath("$.proof.payablePoints").value(before));
        startProof().andExpect(status().isConflict()); // once a week
        decide("{\"status\":\"APPROVED\"}").andExpect(status().isOk());
    }

    @Test
    void guessingPaysLessThanLearning() throws Exception {
        set(TEN_QAR);
        practise(10, 0);
        bonus(970, WEDNESDAY); // a full week of points, however it was got
        clock.now = SUNDAY_AFTER;
        proof(4, 15);
        overview().andExpect(jsonPath("$.weeks[1].points").value(1000))
            .andExpect(jsonPath("$.weeks[1].proof.factor").value(0.5))
            .andExpect(jsonPath("$.weeks[1].payablePoints").value(500))
            .andExpect(jsonPath("$.weeks[1].workedOut.amount").value(5.0));
    }

    @Test
    void aSkippedProofRoundHalvesTheWeek() throws Exception {
        set(TEN_QAR);
        practise(10, 0);
        bonus(970, WEDNESDAY);
        clock.now = TUESDAY_NIGHT;
        overview().andExpect(jsonPath("$.weeks[1].status").value("PROOF_OPEN"));
        clock.now = WEDNESDAY_AFTER;
        mine().andExpect(jsonPath("$.proof").doesNotExist()).andExpect(jsonPath("$.lastWeek.payablePoints").value(500));
        startProof().andExpect(status().isNotFound());
        overview().andExpect(jsonPath("$.weeks[1].proof.status").value("MISSED"))
            .andExpect(jsonPath("$.weeks[1].workedOut.amount").value(5.0));
        decide("{\"status\":\"APPROVED\"}").andExpect(jsonPath("$.approved.amount").value(5.0));
    }

    @Test
    void leavingAProofRoundKeepsTheQuestionAndItsClock() throws Exception {
        set(TEN_QAR);
        practise(10, 0);
        clock.now = SUNDAY_AFTER;
        String session = id(startProof().andExpect(jsonPath("$.item.secondsLeft").value(90))
            .andExpect(jsonPath("$.item.hint").doesNotExist()));
        answer(session, true, 5);
        mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID))).andExpect(status().isOk());
        String open = openItem(session);
        jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - interval '60 seconds' WHERE id = ?::uuid")
            .param(session).update();
        mvc.perform(post("/api/v1/sessions/" + session + "/hint").with(child(KID))).andExpect(status().isConflict());
        mvc.perform(post("/api/v1/sessions/" + session + "/finish").with(child(KID))).andExpect(status().isConflict());
        startProof().andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(session))
            .andExpect(jsonPath("$.answered").value(1)).andExpect(jsonPath("$.item.secondsLeft").value(30));
        assertThat(openItem(session)).isEqualTo(open);
        mine().andExpect(jsonPath("$.proof.answered").value(1));

        // After the last day it is over, and the questions left count as wrong.
        clock.now = WEDNESDAY_AFTER;
        mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID))).andExpect(status().isConflict());
        overview().andExpect(jsonPath("$.weeks[1].proof.status").value("MISSED"))
            .andExpect(jsonPath("$.weeks[1].proof.right").value(1))
            .andExpect(jsonPath("$.weeks[1].proof.factor").value(0.5));
    }

    @Test
    void aLateAnswerDoesNotCount() throws Exception {
        set(TEN_QAR);
        practise(10, 0);
        clock.now = SUNDAY_AFTER;
        String session = id(startProof());
        double rating = rating();
        String late = answer(session, true, 120);
        assertThat(JsonPath.<Boolean>read(late, "$.correct")).isTrue();
        assertThat(JsonPath.<Boolean>read(late, "$.late")).isTrue();
        assertThat(rating()).isEqualTo(rating);
        assertThat(JsonPath.<Boolean>read(answer(session, true, 80), "$.late")).isFalse();
        for (int i = 2; i < 15; i++) {
            answer(session, true, 5);
        }
        overview().andExpect(jsonPath("$.weeks[1].proof.right").value(14));
        mvc.perform(post("/api/v1/sessions/" + session + "/finish").with(child(KID))).andExpect(status().isOk())
            .andExpect(jsonPath("$.correct").value(14)); // the same number the parent sees
    }

    @Test
    void writtenQuestionsComeUnseenFirstAndOlderSkillsNeverFillTheGap() throws Exception {
        try {
            List<UUID> written = writtenSkill(4);
            set(TEN_QAR);
            String practice = id(startSession("{\"skillCode\":\"" + WRITTEN + "\"}"));
            answer(practice, true, 5);
            answer(practice, true, 5);
            jdbc.sql("""
                    INSERT INTO learner.skill_mastery (child_sub, skill_code, rating, attempts, last_practised_at,
                      half_life_days, review_passes, ever_mastered, rusty)
                    VALUES (?, ?, 1500, 30, ?, 30.0, 2, TRUE, FALSE)
                    """).params(KID, PracticeSessionTest.MUL, Timestamp.from(WEDNESDAY)).update();
            List<UUID> seen = served(practice);
            clock.now = SUNDAY_AFTER;
            String session = proof(5, 5); // the four there are and one older question, not fifteen
            List<UUID> asked = served(session);
            assertThat(asked).hasSize(4).containsExactlyInAnyOrderElementsOf(written);
            assertThat(asked.subList(2, 4)).containsExactlyInAnyOrderElementsOf(seen);
        } finally {
            removeWritten();
        }
    }

    @Test
    void newContentNeitherChangesAFinishedWeekNorTrapsAProofRound() throws Exception {
        try {
            writtenSkill(4);
            set(TEN_QAR);
            String practice = id(startSession("{\"skillCode\":\"" + WRITTEN + "\"}"));
            answer(practice, true, 5);
            bonus(600, WEDNESDAY);
            clock.now = SUNDAY_AFTER;
            String session = id(startProof().andExpect(jsonPath("$.itemCount").value(4)));
            answer(session, true, 5);
            jdbc.sql("DELETE FROM content.pack_item WHERE item_id IN (SELECT id FROM content.item WHERE skill_code = ?)")
                .param(WRITTEN).update();
            assertThat(answer(session, true, 5)).isNull();
            mvc.perform(post("/api/v1/sessions/" + session + "/finish").with(child(KID))).andExpect(status().isOk())
                .andExpect(jsonPath("$.itemCount").value(1)).andExpect(jsonPath("$.complete").value(true));
            overview().andExpect(jsonPath("$.weeks[1].proof.status").value("DONE"))
                .andExpect(jsonPath("$.weeks[1].proof.factor").value(1.0));

            // The same week, never taken: skipped stays skipped although nothing could be asked today.
            jdbc.sql("DELETE FROM learner.attempt WHERE session_id = ?::uuid").param(session).update();
            jdbc.sql("DELETE FROM learner.practice_session WHERE id = ?::uuid").param(session).update();
            startProof().andExpect(status().isNotFound());
            clock.now = WEDNESDAY_AFTER;
            overview().andExpect(jsonPath("$.weeks[1].proof.status").value("MISSED"));
        } finally {
            removeWritten();
        }
    }

    @Test
    void aProofRoundLeavesTheWorkingLevelAndThePointsLockAlone() throws Exception {
        set(TEN_QAR);
        practise(10, 0);
        String level = jdbc.sql("SELECT level || ':' || correct_streak || ':' || wrong_streak FROM learner.skill_level")
            .query(String.class).single();
        clock.now = SUNDAY_AFTER;
        proof(0, 15);
        assertThat(jdbc.sql("SELECT level || ':' || correct_streak || ':' || wrong_streak FROM learner.skill_level")
            .query(String.class).single()).isEqualTo(level);
        assertThat(jdbc.sql("SELECT locked FROM learner.points_guard").query(Boolean.class).single()).isFalse();
    }

    @Test
    void storyAnswersDoNotRaiseThePracticeTheProofRoundIsComparedWith() throws Exception {
        set(TEN_QAR);
        practise(10, 0);
        jdbc.sql("""
                UPDATE learner.practice_session SET kind = 'PASSAGE', passage_code = 'E.PASSAGE.TEST', passage_part = 1,
                  mix_skills = ARRAY[skill_code], item_count = 10, skill_code = NULL
                """).update();
        practise(5, 5);
        clock.now = SUNDAY_AFTER;
        proof(8, 15);
        overview().andExpect(jsonPath("$.weeks[1].proof.practicePercent").value(50))
            .andExpect(jsonPath("$.weeks[1].proof.factor").value(1.0));
    }

    @Test
    void withoutARewardThereIsNoProofRound() throws Exception {
        practise(10, 0);
        clock.now = SUNDAY_AFTER;
        startProof().andExpect(status().isNotFound());
        mine().andExpect(jsonPath("$.proof").doesNotExist());
        startSession("{\"kind\":\"PROOF\",\"skillCode\":\"" + PracticeSessionTest.MUL + "\"}").andExpect(status().isBadRequest());
    }

    /** Story questions are asked nowhere else (docs#179), so there would be nothing to ask and the week would be halved. */
    @Test
    void aWeekOfStoriesOnlyNeedsNoProofRound() throws Exception {
        set(TEN_QAR);
        practise(10, 0);
        jdbc.sql("""
                UPDATE learner.practice_session SET kind = 'PASSAGE', passage_code = 'E.PASSAGE.TEST', passage_part = 1,
                  mix_skills = ARRAY[skill_code], item_count = 10, skill_code = NULL
                """).update();
        clock.now = SUNDAY_AFTER;
        mine().andExpect(jsonPath("$.proof").doesNotExist());
        startProof().andExpect(status().isNotFound());
        clock.now = WEDNESDAY_AFTER;
        overview().andExpect(jsonPath("$.weeks[1].proof.status").value("NOT_NEEDED"))
            .andExpect(jsonPath("$.weeks[1].proof.factor").value(1.0));
    }

    /** A skill with this many written questions and no generator. */
    List<UUID> writtenSkill(int questions) {
        jdbc.sql("INSERT INTO content.skill (code, title, grade) VALUES (?, 'Written only', 5)").param(WRITTEN).update();
        List<UUID> ids = java.util.stream.Stream.generate(UUID::randomUUID).limit(questions).toList();
        for (UUID id : ids) {
            jdbc.sql("""
                    INSERT INTO content.item (id, version, skill_code, type, difficulty, body)
                    SELECT ?, 1, ?, type, 1, body FROM content.item
                    WHERE type = 'MCQ' AND body -> 'pools' @> '["PRACTICE"]'::jsonb AND skill_code <> ? LIMIT 1
                    """).params(id, WRITTEN, WRITTEN).update();
            jdbc.sql("""
                    INSERT INTO content.pack_item (pack_id, item_id, item_version)
                    SELECT id, ?, 1 FROM content.content_pack WHERE active
                    """).param(id).update();
        }
        return ids;
    }

    void removeWritten() {
        jdbc.sql("DELETE FROM content.pack_item WHERE item_id IN (SELECT id FROM content.item WHERE skill_code = ?)")
            .param(WRITTEN).update();
        jdbc.sql("DELETE FROM content.item WHERE skill_code = ?").param(WRITTEN).update();
        jdbc.sql("DELETE FROM content.skill WHERE code = ?").param(WRITTEN).update();
    }

    /** The written questions of {@link #WRITTEN} a session asked, in order. */
    List<UUID> served(String session) {
        return jdbc.sql("SELECT item_id FROM learner.attempt WHERE session_id = ?::uuid AND skill_code = ? ORDER BY slot")
            .params(session, WRITTEN).query(UUID.class).list();
    }

    int ledger() {
        return jdbc.sql("SELECT sum(points) FROM learner.points_ledger").query(Integer.class).single();
    }

    double rating() {
        return jdbc.sql("SELECT rating FROM learner.skill_mastery WHERE skill_code = ?").param(PracticeSessionTest.MUL)
            .query(Double.class).single();
    }

    String openItem(String session) {
        return jdbc.sql("SELECT current_item::text FROM learner.practice_session WHERE id = ?::uuid").param(session)
            .query(String.class).single();
    }
}
