package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.as;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.child;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.rightResponse;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.json.JsonMapper;

/**
 * Exam seasons (docs#63) through the real endpoints on the movable test clock (Wednesday 16 December 2026). In this
 * package for its session helpers. Synthetic family: parent-1 has child-g5 and child-g2, parent-2 has child-other.
 * Chapter one teaches the 3-4 tables (O1) and a skill without questions (O2); chapter two the 6-9 tables.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class ExamSeasonsTest {

    static final String FACTS34 = "M.MUL.FACTS.3-4";
    static final String FACTS69 = "M.MUL.FACTS.6-9";
    static final String UNPLAYABLE = "M.TEST.NOQUESTIONS";
    static final String ONE = "NCERT.TB5.C01";
    static final String TWO = "NCERT.TB5.C02";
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
    String kidId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        importer.importPack("content-v0.2.0");
        clock.now = PointsTest.WEDNESDAY;
        for (String table : List.of("carry_over", "exam_chapter", "exam_subject", "exam_season", "skill_mastery",
            "atom_mastery", "points_ledger", "points_guard", "attempt", "practice_session", "skill_level",
            "child_profile")) {
            jdbc.sql("DELETE FROM learner." + table).update();
        }
        kidId = profile(KID, "parent-1", 5);
        profile("child-g2", "parent-1", 2);
        profile("child-other", "parent-2", 5);
        jdbc.sql("DELETE FROM content.chapter").update();
        jdbc.sql("""
            INSERT INTO content.skill (code, title, grade) VALUES (?, 'Puzzles on paper', 5) ON CONFLICT DO NOTHING
            """).param(UNPLAYABLE).update();
        chapter(ONE, 5, "MATHS", 1, false, Map.of(FACTS34, "O1", UNPLAYABLE, "O2"));
        chapter(TWO, 5, "MATHS", 2, false, Map.of(FACTS69, "O1"));
        chapter("NCERT.TB5.C03", 5, "MATHS", 3, true, Map.of(FACTS69, "O1"));
        chapter("NCERT.TB2.C01", 2, "MATHS", 1, false, Map.of(FACTS34, "O1"));
        chapter("NCERT.TE5.C01", 5, "ENGLISH", 1, false, Map.of("E.SPELL.AI_AY", "O1"));
    }

    // ---- helpers ------------------------------------------------------------------------------------------

    String profile(String sub, String parent, int grade) {
        return jdbc.sql("""
                INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade)
                VALUES (gen_random_uuid(), ?, ?, ?) RETURNING id::text
                """).params(sub, parent, grade).query(String.class).single();
    }

    void chapter(String code, int grade, String subject, int number, boolean retired, Map<String, String> skills) {
        jdbc.sql("""
                INSERT INTO content.chapter (code, book, grade, subject, number, title, edition, source_url, outcomes,
                  offline_activities, retired)
                VALUES (?, 'test-book', ?, ?, ?, 'A chapter', 'Test', 'https://ncert.nic.in/test.pdf',
                  '[{"id":"O1","text":"First"},{"id":"O2","text":"Second"}]', '[]', ?)
                """).params(code, grade, subject, number, retired).update();
        skills.forEach((skill, outcome) -> jdbc.sql("""
                INSERT INTO content.chapter_skill (chapter_code, skill_code, outcomes) VALUES (?, ?, ?::jsonb)
                """).params(code, skill, "[\"" + outcome + "\"]").update());
    }

    static String subject(String subject, String date, String... chapters) {
        return "{\"subject\":\"%s\",\"examDate\":\"%s\",\"chapterCodes\":[%s]}".formatted(subject, date,
            Arrays.stream(chapters).map(c -> '"' + c + '"').collect(Collectors.joining(",")));
    }

    static String season(String... subjects) {
        return "{\"name\":\"Half-yearly\",\"subjects\":[" + String.join(",", subjects) + "]}";
    }

    ResultActions call(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(as("parent-1", "PARENT")).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    String url(String tail) {
        return "/api/v1/children/" + kidId + tail;
    }

    ResultActions create(String body) throws Exception {
        return call(post(url("/exam-seasons")), body);
    }

    String created(String... subjects) throws Exception {
        return JsonPath.read(create(season(subjects)).andExpect(status().isCreated()).andReturn().getResponse()
            .getContentAsString(), "$.id");
    }

    ResultActions parentSees(String tail) throws Exception {
        return mvc.perform(get(url(tail)).with(as("parent-1", "PARENT"))).andExpect(status().isOk());
    }

    ResultActions childSees(String path) throws Exception {
        return mvc.perform(get("/api/v1/me/" + path).with(child(KID))).andExpect(status().isOk());
    }

    /** Mastered at the test clock's now with a 100-day half-life; {@code rusty} makes it a failed review instead. */
    void seed(String skill, boolean rusty) {
        jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, rating, attempts, last_practised_at,
                  half_life_days, review_passes, ever_mastered, rusty)
                VALUES (?, ?, 1500, 30, ?, 100, 2, TRUE, ?)
                ON CONFLICT (child_sub, skill_code) DO UPDATE SET rusty = EXCLUDED.rusty
                """).params(KID, skill, Timestamp.from(clock.now), rusty).update();
    }

    void answerOneRight(String skill) throws Exception {
        String session = JsonPath.read(mvc.perform(post("/api/v1/sessions").with(child(KID))
                .contentType(MediaType.APPLICATION_JSON).content("{\"skillCode\":\"" + skill + "\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        int slot = JsonPath.read(mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.slot");
        jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - interval '4 seconds' WHERE id = ?::uuid")
            .param(session).update();
        String ref = jdbc.sql("SELECT current_item::text FROM learner.practice_session WHERE id = ?::uuid")
            .param(session).query(String.class).single();
        mvc.perform(post("/api/v1/sessions/" + session + "/attempts").with(child(KID))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("attemptId", UUID.randomUUID().toString(), "slot", slot,
                    "response", rightResponse(items.build(json.readValue(ref, ItemRef.class), skill))))))
            .andExpect(status().isOk());
    }

    // ---- who may do what ----------------------------------------------------------------------------------

    @Test
    void aParentCannotTouchAnotherFamilysChild() throws Exception {
        String id = created(subject("MATHS", "2026-12-20", ONE));
        String body = season(subject("MATHS", "2026-12-21", TWO));
        for (MockHttpServletRequestBuilder request : List.of(get(url("/exam-seasons")), get(url("/carry-over")),
            post(url("/exam-seasons")).content(body), put(url("/exam-seasons/" + id)).content(body),
            post(url("/exam-seasons/" + id + "/archive")),
            put(url("/exam-mode")).content("{\"enabled\":false}"))) {
            mvc.perform(request.with(as("parent-2", "PARENT")).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
        }
        // Nor reach it through a child of their own.
        String other = jdbc.sql("SELECT id::text FROM learner.child_profile WHERE child_sub = 'child-other'")
            .query(String.class).single();
        for (MockHttpServletRequestBuilder request : List.of(
            put("/api/v1/children/" + other + "/exam-seasons/" + id).content(body),
            post("/api/v1/children/" + other + "/exam-seasons/" + id + "/archive"))) {
            mvc.perform(request.with(as("parent-2", "PARENT")).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
        }
        parentSees("/exam-seasons").andExpect(jsonPath("$.examMode").value(true))
            .andExpect(jsonPath("$.seasons[0].status").value("ACTIVE"))
            .andExpect(jsonPath("$.seasons[0].subjects[0].examDate").value("2026-12-20"));
        mvc.perform(get("/api/v1/me/exam-seasons").with(child("child-other")))
            .andExpect(jsonPath("$.seasons.length()").value(0));
    }

    @Test
    void rolesAreEnforced() throws Exception {
        for (String path : List.of("/api/v1/me/exam-seasons", "/api/v1/me/carry-over")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).with(as("parent-1", "PARENT"))).andExpect(status().isForbidden());
            mvc.perform(get(path).with(child("no-profile"))).andExpect(status().isNotFound());
        }
        mvc.perform(post(url("/exam-seasons")).with(child(KID)).contentType(MediaType.APPLICATION_JSON)
            .content(season(subject("MATHS", "2026-12-20", ONE)))).andExpect(status().isForbidden());
    }

    // ---- setting up ---------------------------------------------------------------------------------------

    @Test
    void badInputIsRefusedAndStoresNothing() throws Exception {
        String good = subject("MATHS", "2026-12-20", ONE);
        for (String body : List.of(
            "{}", season(), season(good).replace("Half-yearly", " "),
            season(good).replace("Half-yearly", "x".repeat(61)),
            season(good, subject("MATHS", "2026-12-21", TWO)),      // the subject twice
            season(subject("MATHS", "2026-12-15", ONE)),            // yesterday
            season(subject("MATHS", "2028-12-17", ONE)),            // over two years ahead
            season(subject("MATHS", "+99999999-01-01", ONE)),
            season(subject("MATHS", "2026-12-20")),                 // no chapters
            season(subject("MATHS", "2026-12-20", ONE, ONE)),
            season(subject("MATHS", "2026-12-20", "NCERT.TB5.C99")), // unknown
            season(subject("MATHS", "2026-12-20", "NCERT.TB5.C03")), // retired
            season(subject("MATHS", "2026-12-20", "NCERT.TB2.C01")), // another grade
            season(subject("MATHS", "2026-12-20", "NCERT.TE5.C01")), // another subject
            season("null"), season(good.replace("MATHS", "ART")))) {
            create(body).andExpect(status().isBadRequest());
        }
        parentSees("/exam-seasons").andExpect(jsonPath("$.seasons.length()").value(0));
    }

    @Test
    void aSeasonIsEditedAndArchivedAndOnlyOneIsActive() throws Exception {
        String id = created(subject("MATHS", "2026-12-20", TWO, ONE));
        create(season(subject("MATHS", "2026-12-21", ONE))).andExpect(status().isConflict());

        call(put(url("/exam-seasons/" + id)), season(subject("MATHS", "2026-12-22", TWO),
                subject("ENGLISH", "2026-12-21", "NCERT.TE5.C01")).replace("Half-yearly", "Annual"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Annual"))
            .andExpect(jsonPath("$.subjects[*].subject", contains("ENGLISH", "MATHS")))
            .andExpect(jsonPath("$.subjects[1].chapters[*].code", contains(TWO)));

        for (int i = 0; i < 2; i++) { // archiving twice changes nothing
            call(post(url("/exam-seasons/" + id + "/archive")), "").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
        }
        call(put(url("/exam-seasons/" + id)), season(subject("MATHS", "2026-12-22", TWO)))
            .andExpect(status().isConflict());
        childSees("exam-seasons").andExpect(jsonPath("$.examMode").value(false))
            .andExpect(jsonPath("$.seasons.length()").value(0));
        created(subject("MATHS", "2026-12-21", ONE));
        parentSees("/exam-seasons").andExpect(jsonPath("$.seasons[*].status").value(
            org.hamcrest.Matchers.containsInAnyOrder("ACTIVE", "ARCHIVED")));
        // Archived before its exam: nothing is carried over.
        clock.now = Instant.parse("2026-12-20T09:00:00Z");
        parentSees("/carry-over").andExpect(jsonPath("$.skills.length()").value(0));
    }

    @Test
    void aChapterRetiredDuringTheSeasonMayStay() throws Exception {
        String id = created(subject("MATHS", "2026-12-20", ONE));
        jdbc.sql("UPDATE content.chapter SET retired = TRUE WHERE code = ?").param(ONE).update();
        call(put(url("/exam-seasons/" + id)), season(subject("MATHS", "2026-12-21", ONE, TWO)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.subjects[0].chapters[*].code", contains(ONE, TWO)));
    }

    @Test
    void theParentTurnsExamModeOffAndOnAndItEndsAfterTheLastExam() throws Exception {
        call(put(url("/exam-mode")), "{\"enabled\":true}").andExpect(status().isConflict());
        call(put(url("/exam-mode")), "{}").andExpect(status().isBadRequest());
        created(subject("MATHS", "2026-12-20", ONE));
        childSees("exam-seasons").andExpect(jsonPath("$.examMode").value(true));
        call(put(url("/exam-mode")), "{\"enabled\":false}").andExpect(jsonPath("$.enabled").value(false));
        childSees("exam-seasons").andExpect(jsonPath("$.examMode").value(false))
            .andExpect(jsonPath("$.seasons[0].status").value("ACTIVE"));
        call(put(url("/exam-mode")), "{\"enabled\":true}").andExpect(jsonPath("$.enabled").value(true));

        clock.now = Instant.parse("2026-12-20T20:59:00Z"); // 23:59 on exam day in Qatar
        childSees("exam-seasons").andExpect(jsonPath("$.examMode").value(true));
        clock.now = Instant.parse("2026-12-20T21:00:00Z"); // midnight
        childSees("exam-seasons").andExpect(jsonPath("$.examMode").value(false))
            .andExpect(jsonPath("$.seasons[0].status").value("FINISHED"));
        call(put(url("/exam-mode")), "{\"enabled\":true}").andExpect(status().isConflict());
        // The next season replaces the finished one.
        created(subject("MATHS", "2027-03-01", TWO));
        childSees("exam-seasons").andExpect(jsonPath("$.seasons.length()").value(1));
    }

    // ---- progress and carry-over --------------------------------------------------------------------------

    @Test
    void progressMovesAfterPractice() throws Exception {
        created(subject("MATHS", "2026-12-20", ONE, TWO));
        String chapter = "$.seasons[0].subjects[0].chapters[0]";
        childSees("exam-seasons")
            .andExpect(jsonPath(chapter + ".progress").value(0))
            .andExpect(jsonPath(chapter + ".skillsInApp").value(1))
            .andExpect(jsonPath(chapter + ".notInApp", contains("Puzzles on paper")))
            .andExpect(jsonPath(chapter + ".outcomes[0].progress").value(0))
            .andExpect(jsonPath(chapter + ".outcomes[1].progress").doesNotExist());

        answerOneRight(FACTS34);

        String body = childSees("exam-seasons").andReturn().getResponse().getContentAsString();
        int progress = JsonPath.read(body, chapter + ".progress");
        assertThat(progress).isBetween(1, 99);
        assertThat(JsonPath.<Integer>read(body, chapter + ".outcomes[0].progress")).isEqualTo(progress);
        assertThat(JsonPath.<Integer>read(body, "$.seasons[0].subjects[0].chapters[1].progress")).isZero();

        jdbc.sql("DELETE FROM learner.skill_mastery").update();
        seed(FACTS34, false);
        parentSees("/exam-seasons").andExpect(jsonPath(chapter + ".progress").value(100))
            .andExpect(jsonPath(chapter + ".skillsMastered").value(1));
    }

    @Test
    void onlyTheParentSeesTheRiskAndOnlyUntilTheExam() throws Exception {
        String exam = "$.seasons[0].subjects[0]";
        create(season(subject("MATHS", "2026-12-26", ONE, TWO))).andExpect(status().isCreated()) // 7 days, then 3
            .andExpect(jsonPath("$.subjects[0].behind").value(false))
            .andExpect(jsonPath("$.subjects[0].chapters[0].notReady").value(false));
        seed(FACTS34, false);
        clock.now = clock.now.plus(Duration.ofDays(4)); // pace 57, average 50
        parentSees("/exam-seasons").andExpect(jsonPath(exam + ".behind").value(false));
        clock.now = clock.now.plus(Duration.ofDays(3)); // revision starts
        parentSees("/exam-seasons").andExpect(jsonPath(exam + ".behind").value(true))
            .andExpect(jsonPath(exam + ".chapters[*].notReady", contains(false, true)));
        childSees("exam-seasons").andExpect(jsonPath("$..behind").isEmpty())
            .andExpect(jsonPath("$..notReady").isEmpty());
        clock.now = clock.now.plus(Duration.ofDays(4)); // the day after the exam
        parentSees("/exam-seasons").andExpect(jsonPath("$.seasons[0].status").value("FINISHED"))
            .andExpect(jsonPath("$..behind").isEmpty()).andExpect(jsonPath("$..notReady").isEmpty());
    }

    @Test
    void unmasteredSkillsAreCarriedOverAfterTheExamDayUntilMastered() throws Exception {
        String id = created(subject("MATHS", "2026-12-20", ONE, TWO), subject("ENGLISH", "2026-12-23", "NCERT.TE5.C01"));
        seed(FACTS69, true);
        clock.now = Instant.parse("2026-12-20T20:59:00Z");
        childSees("carry-over").andExpect(jsonPath("$.skills.length()").value(0));

        clock.now = Instant.parse("2026-12-20T21:00:00Z");
        // The skill without questions is left out; English is still to come.
        for (int i = 0; i < 2; i++) {
            childSees("carry-over").andExpect(jsonPath("$.skills[*].skillCode", contains(FACTS34, FACTS69)))
                .andExpect(jsonPath("$.skills[*].state", contains("NEW", "RUSTY")))
                .andExpect(jsonPath("$.skills[0].subject").value("MATHS"));
        }
        parentSees("/carry-over").andExpect(jsonPath("$.skills.length()").value(2));

        // The past exam is closed for changes, the coming one is not.
        String english = subject("ENGLISH", "2026-12-24", "NCERT.TE5.C01");
        call(put(url("/exam-seasons/" + id)), season(subject("MATHS", "2026-12-28", ONE, TWO), english))
            .andExpect(status().isConflict());
        call(put(url("/exam-seasons/" + id)), season(english)).andExpect(status().isConflict());
        call(put(url("/exam-seasons/" + id)), season(subject("MATHS", "2026-12-20", TWO, ONE), english))
            .andExpect(status().isOk()).andExpect(jsonPath("$.subjects[1].examDate").value("2026-12-24"));

        seed(FACTS69, false);
        childSees("carry-over").andExpect(jsonPath("$.skills[*].skillCode", contains(FACTS34)));
        // It left the list for good: turning Rusty later is the forgetting model's business.
        seed(FACTS69, true);
        childSees("carry-over").andExpect(jsonPath("$.skills[*].skillCode", contains(FACTS34)));
    }

    @Test
    void masteredAndDueSkillsAreNotCarriedOver() throws Exception {
        created(subject("MATHS", "2026-12-20", ONE, TWO));
        seed(FACTS34, false);
        seed(FACTS69, false);
        jdbc.sql("UPDATE learner.skill_mastery SET half_life_days = 1 WHERE skill_code = ?").param(FACTS34).update();
        clock.now = clock.now.plus(Duration.ofDays(6));
        childSees("carry-over").andExpect(jsonPath("$.skills.length()").value(0));
    }

    @Test
    void aRetiredSkillLeavesProgressAndTheCarryOverList() throws Exception {
        created(subject("MATHS", "2026-12-20", ONE, TWO));
        clock.now = clock.now.plus(Duration.ofDays(6));
        childSees("carry-over").andExpect(jsonPath("$.skills[*].skillCode", contains(FACTS34, FACTS69)));
        jdbc.sql("UPDATE content.skill SET retired = TRUE WHERE code = ?").param(FACTS34).update();
        try {
            childSees("carry-over").andExpect(jsonPath("$.skills[*].skillCode", contains(FACTS69)));
            childSees("exam-seasons")
                .andExpect(jsonPath("$.seasons[0].subjects[0].chapters[0].skillsInApp").value(0))
                .andExpect(jsonPath("$.seasons[0].subjects[0].chapters[0].progress").doesNotExist());
        } finally {
            jdbc.sql("UPDATE content.skill SET retired = FALSE WHERE code = ?").param(FACTS34).update();
        }
    }

    @Test
    void theCarryOverWaitsWhileAChapterIsMissingFromContent() throws Exception {
        String id = created(subject("MATHS", "2026-12-20", ONE, TWO), subject("ENGLISH", "2026-12-24", "NCERT.TE5.C01"));
        jdbc.sql("DELETE FROM content.chapter WHERE code = ?").param(ONE).update();
        clock.now = clock.now.plus(Duration.ofDays(6));
        childSees("carry-over").andExpect(jsonPath("$.skills.length()").value(0));
        call(post(url("/exam-seasons/" + id + "/archive")), "").andExpect(status().isOk());
        clock.now = clock.now.plus(Duration.ofDays(6)); // English was archived before its exam
        chapter(ONE, 5, "MATHS", 1, false, Map.of(FACTS34, "O1"));
        childSees("carry-over").andExpect(jsonPath("$.skills[*].skillCode", contains(FACTS34, FACTS69)));
    }

    @Test
    void archivingAfterTheExamStillCarriesOver() throws Exception {
        String id = created(subject("MATHS", "2026-12-20", ONE));
        clock.now = clock.now.plus(Duration.ofDays(6));
        call(post(url("/exam-seasons/" + id + "/archive")), "").andExpect(status().isOk());
        childSees("carry-over").andExpect(jsonPath("$.skills[*].skillCode", contains(FACTS34)));
    }
}
