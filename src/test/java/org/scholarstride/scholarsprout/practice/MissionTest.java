package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.scholarstride.scholarsprout.practice.ExamSeasonsTest.season;
import static org.scholarstride.scholarsprout.practice.ExamSeasonsTest.subject;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.scholarstride.scholarsprout.content.pack.ContentPackImporter;
import org.scholarstride.scholarsprout.mission.Missions;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.json.JsonMapper;

/** Chapter missions (docs#106) through the real endpoints. Synthetic child-g5 of parent-1 and synthetic missions. */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class MissionTest {

    static final String KID = "child-g5";
    static final String COMPARE = "M.FRAC.COMPARE";
    static final String PERIM = "M.MEAS.PERIM";
    static final String ONE = "NCERT.TB5.C01";
    static final String TWO = "NCERT.TB5.C02";
    static final String GRADE6 = "NCERT.TB6.C01";
    static final String CHECKS = """
        [{"skill":"M.FRAC.COMPARE","atom":"same-numerator"},{"skill":"M.FRAC.COMPARE","atom":"benchmark-half"},
         {"skill":"M.FRAC.COMPARE","atom":"no-such-atom"}]""";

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
        clean();
        kidId = jdbc.sql("""
                INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade)
                VALUES (gen_random_uuid(), ?, 'parent-1', 5) RETURNING id::text
                """).param(KID).query(String.class).single();
        jdbc.sql("DELETE FROM content.chapter").update();
        chapter(ONE, 5, 1);
        chapter(TWO, 5, 2);
        chapter(GRADE6, 6, 1);
        mission(ONE, 2, false);
        mission(ONE, 1, false);
        mission(ONE, 3, true);
        mission(TWO, 1, false);
        mission(GRADE6, 1, false);
    }

    /** Also afterwards: other test classes on this database do not know the new tables. */
    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM learner.mission_done").update();
        jdbc.sql("DELETE FROM learner.mission_progress").update();
        jdbc.sql("DELETE FROM content.mission WHERE skill_code IS NOT NULL").update();
        ExamQuestTest.TABLES.forEach(t -> jdbc.sql("DELETE FROM learner." + t).update());
    }

    void chapter(String code, int grade, int number) {
        jdbc.sql("""
                INSERT INTO content.chapter (code, book, grade, subject, number, title, edition, source_url, outcomes,
                  offline_activities, retired)
                VALUES (?, 'test-book', ?, 'MATHS', ?, 'A chapter', 'Test', 'https://ncert.nic.in/test.pdf',
                  '[{"id":"O1","text":"First"}]', '[]', FALSE)
                """).params(code, grade, number).update();
        for (String s : List.of(COMPARE, PERIM)) {
            jdbc.sql("INSERT INTO content.chapter_skill (chapter_code, skill_code, outcomes) VALUES (?, ?, '[\"O1\"]')")
                .params(code, s).update();
        }
    }

    void mission(String chapter, int number, boolean retired) {
        jdbc.sql("""
                INSERT INTO content.mission (code, chapter_code, number, title, minutes, checks, steps, retired)
                VALUES (?, ?, ?, 'A mission', 4, ?::jsonb, '[{"kind":"recap","say":"All done!"}]', ?)
                """).params(chapter + ".M" + number, chapter, number, CHECKS, retired).update();
    }

    void lesson(String skill, int number, int grade, boolean retired) {
        jdbc.sql("""
                INSERT INTO content.mission (code, skill_code, grade, number, title, minutes, checks, steps, retired)
                VALUES (?, ?, ?, ?, 'A topic lesson', 4, ?::jsonb, '[{"kind":"recap","say":"All done!"}]', ?)
                """).params(skill + ".L" + number, skill, grade, number, CHECKS, retired).update();
    }

    ResultActions lessons(String subject) throws Exception {
        return mvc.perform(get("/api/v1/me/lessons/" + subject).with(child(KID)));
    }

    /** No book and no exam: docs#181. */
    @Test
    void topicLessonsNeedNoBookAndPayOnceAsAnyMission() throws Exception {
        lessons("MATHS").andExpect(status().isOk()).andExpect(jsonPath("$.topics.length()").value(0))
            .andExpect(jsonPath("$.next").doesNotExist());
        lesson(PERIM, 1, 5, false);
        lesson(COMPARE, 1, 4, false);
        lesson(PERIM, 2, 4, false);
        lesson(PERIM, 3, 5, true);
        lessons("MATHS").andExpect(jsonPath("$.topics[*].skillCode", contains(PERIM, COMPARE))) // highest grade first
            .andExpect(jsonPath("$.topics[0].lessons[*].code", contains(PERIM + ".L1", PERIM + ".L2")))
            .andExpect(jsonPath("$.topics[0].title").isNotEmpty())
            .andExpect(jsonPath("$.next").value(PERIM + ".L1"));
        lessons("SCIENCE").andExpect(jsonPath("$.topics.length()").value(0));
        mission(PERIM + ".L1").andExpect(jsonPath("$.skillCode").value(PERIM))
            .andExpect(jsonPath("$.chapterCode").doesNotExist()).andExpect(jsonPath("$.points").value(15));
        played(PERIM + ".L1", "{\"playedSteps\":1}").andExpect(status().isNoContent());

        String session = started(PERIM + ".L1");
        answer(session, 3, true);
        finish(session).andExpect(jsonPath("$.passed").value(true)).andExpect(jsonPath("$.bonusPoints").value(15));
        lessons("MATHS").andExpect(jsonPath("$.topics[0].lessons[*].done", contains(true, false)))
            .andExpect(jsonPath("$.topics[0].lessons[0].points").value(0))
            .andExpect(jsonPath("$.next").value(PERIM + ".L2"));
        String again = started(PERIM + ".L1");
        answer(again, 3, true);
        finish(again).andExpect(jsonPath("$.bonusPoints").value(0));

        // The chapter lessons do not see them: the exam's lesson of the day is still to do.
        exam(ONE);
        missions().andExpect(jsonPath("$.doneToday").value(false)).andExpect(jsonPath("$.chapters.length()").value(1))
            .andExpect(jsonPath("$.next").value(ONE + ".M1"));
    }

    @Test
    void aChildGetsTopicLessonsOfTheirOwnGradeAndOneBelow() throws Exception {
        for (int grade = 3; grade <= 6; grade++) {
            lesson(COMPARE, grade, grade, false);
        }
        lessons("MATHS").andExpect(jsonPath("$.topics[0].lessons[*].code", contains(COMPARE + ".L4", COMPARE + ".L5")));
        for (int grade : List.of(3, 6)) {
            String code = COMPARE + ".L" + grade;
            mvc.perform(get("/api/v1/me/missions/" + code).with(child(KID))).andExpect(status().isNotFound());
            start("{\"kind\":\"MISSION\",\"missionCode\":\"" + code + "\"}").andExpect(status().isNotFound());
            played(code, "{\"playedSteps\":1}").andExpect(status().isNotFound());
        }
    }

    ResultActions missions() throws Exception {
        return mvc.perform(get("/api/v1/me/missions").with(child(KID)));
    }

    ResultActions start(String body) throws Exception {
        return mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    String started(String code) throws Exception {
        return JsonPath.read(start("{\"kind\":\"MISSION\",\"missionCode\":\"" + code + "\"}")
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    /** Answers {@code n} questions, right or wrong, in 18 s each; returns their atoms. */
    List<String> answer(String session, int n, boolean right) throws Exception {
        List<String> atoms = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int slot = JsonPath.read(mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.slot");
            jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - interval '18 seconds' WHERE id = ?::uuid")
                .param(session).update();
            PracticeItem item = items.build(json.readValue(jdbc.sql(
                    "SELECT current_item::text FROM learner.practice_session WHERE id = ?::uuid").param(session)
                .query(String.class).single(), ItemRef.class), COMPARE);
            mvc.perform(post("/api/v1/sessions/" + session + "/attempts").with(child(KID))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("attemptId", UUID.randomUUID().toString(), "slot", slot,
                        "response", right ? rightResponse(item) : wrongResponse(item)))))
                .andExpect(status().isOk());
            atoms.add(item.atom());
        }
        return atoms;
    }

    static String wrongResponse(PracticeItem item) {
        return item.type().equals("MCQ")
            ? item.choices().stream().filter(c -> !c.correct()).findFirst().orElseThrow().id() : "999999";
    }

    ResultActions finish(String session) throws Exception {
        return mvc.perform(post("/api/v1/sessions/" + session + "/finish").with(child(KID))).andExpect(status().isOk());
    }

    void exam(String... chapters) throws Exception {
        mvc.perform(post("/api/v1/children/" + kidId + "/exam-seasons").with(as("parent-1", "PARENT"))
            .contentType(MediaType.APPLICATION_JSON).content(season(subject("MATHS", "2026-12-26", chapters))))
            .andExpect(status().isCreated());
    }

    @Test
    void theListFollowsTheComingExamsAndSaysWhatIsNext() throws Exception {
        missions().andExpect(status().isOk()).andExpect(jsonPath("$.chapters.length()").value(0))
            .andExpect(jsonPath("$.next").doesNotExist());
        exam(TWO, ONE);
        missions().andExpect(jsonPath("$.chapters[*].chapterCode", contains(ONE, TWO)))
            .andExpect(jsonPath("$.chapters[0].missions[*].code", contains(ONE + ".M1", ONE + ".M2"))) // M3 is retired
            .andExpect(jsonPath("$.next").value(ONE + ".M1"))
            .andExpect(jsonPath("$.doneToday").value(false));

        answer(started(ONE + ".M1"), 3, true);
        missions().andExpect(jsonPath("$.chapters[0].missions[*].done", contains(true, false)))
            .andExpect(jsonPath("$.next").value(ONE + ".M2"))
            .andExpect(jsonPath("$.doneToday").value(true));
        clock.now = clock.now.plus(Duration.ofDays(1));
        missions().andExpect(jsonPath("$.doneToday").value(false));
    }

    @Test
    void theCheckAsksTheMissionsOwnQuestionsAndPaysOnce() throws Exception {
        String first = started(ONE + ".M1");
        assertThat(answer(first, 3, true).subList(0, 2)).containsExactly("same-numerator", "benchmark-half");
        mvc.perform(get("/api/v1/sessions/" + first + "/next").with(child(KID))).andExpect(status().isNoContent());
        finish(first).andExpect(jsonPath("$.kind").value("MISSION")).andExpect(jsonPath("$.complete").value(true))
            .andExpect(jsonPath("$.pointsAwarded").value(9)).andExpect(jsonPath("$.bonusPoints").value(15));

        String again = started(ONE + ".M1");
        answer(again, 3, true);
        finish(again).andExpect(jsonPath("$.complete").value(true)).andExpect(jsonPath("$.bonusPoints").value(0));
    }

    long done() {
        return jdbc.sql("SELECT count(*) FROM learner.mission_done").query(Long.class).single();
    }

    @ParameterizedTest
    @CsvSource({"0, false", "1, false", "2, true", "3, true"})
    void onlyTwoOfThreeRightCompletesAndPays(int right, boolean passes) throws Exception {
        exam(ONE);
        String id = started(ONE + ".M1");
        answer(id, 3 - right, false); // the wrong ones first, so the last answer never decides alone
        answer(id, right, true);
        finish(id).andExpect(jsonPath("$.complete").value(true)).andExpect(jsonPath("$.correct").value(right))
            .andExpect(jsonPath("$.rightNeeded").value(2)).andExpect(jsonPath("$.passed").value(passes))
            .andExpect(jsonPath("$.bonusPoints").value(passes ? 15 : 0));
        assertThat(done()).isEqualTo(passes ? 1 : 0);
        missions().andExpect(jsonPath("$.next").value(ONE + (passes ? ".M2" : ".M1")))
            .andExpect(jsonPath("$.doneToday").value(passes));
    }

    @Test
    void twoRightThenAWrongOnePassesToo() throws Exception {
        String id = started(ONE + ".M1");
        answer(id, 2, true);
        assertThat(done()).isZero(); // not before the last answer
        answer(id, 1, false);
        finish(id).andExpect(jsonPath("$.passed").value(true)).andExpect(jsonPath("$.bonusPoints").value(15));
    }

    @Test
    void stoppingEarlyDoesNotCompleteIt() throws Exception {
        String stopped = started(ONE + ".M1");
        answer(stopped, 2, true);
        finish(stopped).andExpect(jsonPath("$.complete").value(false)).andExpect(jsonPath("$.passed").value(false))
            .andExpect(jsonPath("$.bonusPoints").value(0));
        assertThat(done()).isZero();
    }

    List<Long> seeds(String session) {
        return jdbc.sql("SELECT generator_seed FROM learner.attempt WHERE session_id = ?::uuid").param(session)
            .query(Long.class).list();
    }

    @Test
    void aRetryDrawsNewQuestionsPaysOnceAndAFailedReplayTakesNothingBack() throws Exception {
        String failed = started(ONE + ".M1");
        answer(failed, 3, false);
        String retry = started(ONE + ".M1");
        answer(retry, 1, false);
        answer(retry, 2, true);
        finish(retry).andExpect(jsonPath("$.passed").value(true)).andExpect(jsonPath("$.bonusPoints").value(15));
        assertThat(seeds(retry)).hasSize(3).doesNotContainNull().doesNotContainAnyElementsOf(seeds(failed));

        String replay = started(ONE + ".M1");
        answer(replay, 3, false);
        finish(replay).andExpect(jsonPath("$.passed").value(false)).andExpect(jsonPath("$.bonusPoints").value(0));
        mission(ONE + ".M1").andExpect(jsonPath("$.done").value(true));
        String again = started(ONE + ".M1");
        answer(again, 3, true);
        assertThat(jdbc.sql("SELECT points FROM learner.points_ledger WHERE reason = 'MISSION_COMPLETE'")
            .query(Integer.class).list()).containsExactly(15);
    }

    @Test
    void aMissionSaysWhatItIsWorthNow() throws Exception {
        exam(ONE);
        mission(ONE + ".M1").andExpect(jsonPath("$.points").value(15));
        answer(started(ONE + ".M1"), 3, true);
        mission(ONE + ".M1").andExpect(jsonPath("$.points").value(0));
        missions().andExpect(jsonPath("$.chapters[0].missions[*].points", contains(0, 15)));
        master();
        mission(ONE + ".M2").andExpect(jsonPath("$.points").value(0)).andExpect(jsonPath("$.done").value(false));
        missions().andExpect(jsonPath("$.chapters[0].missions[*].points", contains(0, 0)));
    }

    @Test
    void twoThirdsRoundedUpPass() {
        assertThat(List.of(1, 2, 3, 4).stream().map(Missions::rightNeeded).toList()).containsExactly(1, 2, 2, 3);
    }

    void master() {
        jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, rating, attempts, last_practised_at,
                  half_life_days, review_passes, ever_mastered)
                VALUES (?, ?, 1700, 30, ?, 30, 3, TRUE)
                ON CONFLICT (child_sub, skill_code) DO UPDATE SET rating = EXCLUDED.rating, attempts = EXCLUDED.attempts,
                  half_life_days = EXCLUDED.half_life_days, review_passes = EXCLUDED.review_passes, ever_mastered = TRUE
                """).params(KID, COMPARE, Timestamp.from(clock.now)).update();
    }

    @Test
    void aMissionOnMasteredSkillsIsDoneWithoutItsPoints() throws Exception {
        master();
        String id = started(ONE + ".M1");
        answer(id, 3, true);
        finish(id).andExpect(jsonPath("$.complete").value(true)).andExpect(jsonPath("$.bonusPoints").value(0));
        assertThat(jdbc.sql("SELECT mission_code FROM learner.mission_done").query(String.class).list())
            .containsExactly(ONE + ".M1");
    }

    /** Becoming mastered during the check must not cost the child the points. */
    @Test
    void masteryReachedDuringTheCheckStillPays() throws Exception {
        String id = started(ONE + ".M1");
        answer(id, 2, true);
        jdbc.sql("UPDATE learner.skill_mastery SET rating = 1700, half_life_days = 30, ever_mastered = TRUE").update();
        answer(id, 1, true);
        finish(id).andExpect(jsonPath("$.bonusPoints").value(15));
    }

    @Test
    void theListLeavesOutMissionsAboveTheChildsGrade() throws Exception {
        exam(ONE);
        jdbc.sql("UPDATE learner.child_profile SET grade = 4").update();
        missions().andExpect(jsonPath("$.chapters.length()").value(0)).andExpect(jsonPath("$.next").doesNotExist());
    }

    @Test
    void theDailyCapCutsTheMissionsPoints() throws Exception {
        String id = started(ONE + ".M1");
        jdbc.sql("""
                INSERT INTO learner.points_ledger (id, child_sub, session_id, reason, points, awarded_at)
                VALUES (gen_random_uuid(), ?, ?::uuid, 'DAILY_MIX_COMPLETE', 185, ?)
                """).params(KID, id, Timestamp.from(clock.now)).update();
        answer(id, 3, true); // 9 points, so 6 are left
        assertThat(jdbc.sql("SELECT points FROM learner.points_ledger WHERE reason = 'MISSION_COMPLETE'")
            .query(Integer.class).single()).isEqualTo(6);
    }

    @Test
    void aMissionCanBePlayedInExamMode() throws Exception {
        exam(ONE);
        answer(started(ONE + ".M2"), 3, true);
    }

    @Test
    void oneMissionComesWithItsStepsButNotOfAHigherGradeOrRetired() throws Exception {
        mvc.perform(get("/api/v1/me/missions/" + ONE + ".M1").with(child(KID))).andExpect(status().isOk())
            .andExpect(jsonPath("$.chapterCode").value(ONE)).andExpect(jsonPath("$.steps[0].say").value("All done!"))
            .andExpect(jsonPath("$.checks").doesNotExist());
        for (String code : List.of(ONE + ".M3", ONE + ".M9", GRADE6 + ".M1")) {
            mvc.perform(get("/api/v1/me/missions/" + code).with(child(KID))).andExpect(status().isNotFound());
            start("{\"kind\":\"MISSION\",\"missionCode\":\"" + code + "\"}").andExpect(status().isNotFound());
        }
    }

    ResultActions played(String code, String body) throws Exception {
        return mvc.perform(put("/api/v1/me/missions/" + code + "/progress").with(child(KID))
            .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions mission(String code) throws Exception {
        return mvc.perform(get("/api/v1/me/missions/" + code).with(child(KID))).andExpect(status().isOk());
    }

    @Test
    void aMissionRemembersItsPlayedStepsButTheyCompleteNothing() throws Exception {
        String code = ONE + ".M1";
        jdbc.sql("""
                UPDATE content.mission SET steps = '[{"kind":"story","say":"1"},{"kind":"story","say":"2"},
                  {"kind":"recap","say":"3"}]' WHERE code = ?
                """).param(code).update();
        mission(code).andExpect(jsonPath("$.playedSteps").value(0)).andExpect(jsonPath("$.done").value(false));
        played(code, "{\"playedSteps\":2}").andExpect(status().isNoContent());
        played(code, "{\"playedSteps\":1}").andExpect(status().isNoContent()); // never goes back
        mission(code).andExpect(jsonPath("$.playedSteps").value(2));
        mission(ONE + ".M2").andExpect(jsonPath("$.playedSteps").value(0));
        played(code, "{\"playedSteps\":99}").andExpect(status().isNoContent());
        mission(code).andExpect(jsonPath("$.playedSteps").value(3)).andExpect(jsonPath("$.done").value(false));
        assertThat(jdbc.sql("SELECT count(*) FROM learner.points_ledger").query(Long.class).single()).isZero();

        // Done without any saved progress (played before docs#138): every step is open.
        jdbc.sql("DELETE FROM learner.mission_progress").update();
        answer(started(code), 3, true);
        mission(code).andExpect(jsonPath("$.playedSteps").value(3)).andExpect(jsonPath("$.done").value(true));

        for (String body : List.of("{}", "{\"playedSteps\":0}")) {
            played(code, body).andExpect(status().isBadRequest());
        }
        played(ONE + ".M3", "{\"playedSteps\":1}").andExpect(status().isNotFound()); // retired
        mvc.perform(put("/api/v1/me/missions/" + code + "/progress").with(as("parent-1", "PARENT"))
            .contentType(MediaType.APPLICATION_JSON).content("{\"playedSteps\":1}")).andExpect(status().isForbidden());
    }

    static final String STATIC = "S.TEST.WRITTEN";

    /** A written question that is in no pool, so only a lesson asks it; the right answer comes first in the pack. */
    String question(int version, String options) {
        String id = "00000000-0000-4000-8000-000000000184";
        jdbc.sql("""
                INSERT INTO content.item (id, version, skill_code, type, difficulty, body)
                VALUES (?::uuid, ?, ?, 'MCQ', 2, ?::jsonb)
                """).params(id, version, STATIC, """
                {"stem":{"text":"Which one, version %d?"},"hint":"Look again.","explanation":"It is the first.",
                 "body":{"shuffle":true,"options":[%s]}}""".formatted(version, options)).update();
        jdbc.sql("""
                INSERT INTO content.pack_item (pack_id, item_id, item_version)
                SELECT id, ?::uuid, ? FROM content.content_pack WHERE active
                """).params(id, version).update();
        return id;
    }

    void removeWritten() {
        jdbc.sql("DELETE FROM content.pack_item WHERE item_id IN (SELECT id FROM content.item WHERE skill_code = ?)")
            .param(STATIC).update();
        clean();
        jdbc.sql("DELETE FROM content.item WHERE skill_code = ?").param(STATIC).update();
        jdbc.sql("DELETE FROM content.skill WHERE code = ?").param(STATIC).update();
    }

    /** docs#184 */
    @Test
    void aCheckAsksWrittenQuestionsWithPicturesAndSendsNoAnswerFirst() throws Exception {
        String sha = jdbc.sql("SELECT sha256 FROM content.media LIMIT 1").query(String.class).single();
        String alt = jdbc.sql("SELECT alt_text FROM content.media WHERE sha256 = ?").param(sha).query(String.class).single();
        jdbc.sql("INSERT INTO content.skill (code, title, grade) VALUES (?, 'Written only', 5)").param(STATIC).update();
        try {
            question(1, "{\"text\":\"Old\",\"correct\":true},{\"text\":\"Older\",\"correct\":false}");
            String id = question(2, """
                {"media":{"id":"x","sha256":"%s"},"correct":true},{"text":"B","correct":false,"errorTag":"SECRET_TAG"},
                {"text":"C","correct":false},{"text":"D","correct":false}""".formatted(sha));
            lesson(STATIC, 1, 5, false);
            jdbc.sql("UPDATE content.mission SET checks = ?::jsonb WHERE skill_code = ?").params("""
                [{"skill":"%1$s","item":"%2$s"},{"skill":"%1$s","item":"%2$s"},{"skill":"%1$s","item":"%2$s"},
                 {"skill":"%1$s","item":"00000000-0000-4000-8000-000000000999"},{"skill":"%1$s","atom":"none"}]"""
                .formatted(STATIC, id), STATIC).update();

            List<List<String>> orders = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                String body = start("{\"kind\":\"MISSION\",\"missionCode\":\"" + STATIC + ".L1\"}")
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.itemCount").value(3)) // the last two cannot be asked
                    .andExpect(jsonPath("$.item.stem.text").value("Which one, version 2?"))
                    .andExpect(jsonPath("$.item.difficulty").value(2)).andExpect(jsonPath("$.item.readOptions").value(true))
                    .andReturn().getResponse().getContentAsString();
                assertThat(body).doesNotContain("correct", "SECRET_TAG", "Look again", "It is the first");
                assertThat(JsonPath.<List<Map<String, Object>>>read(body, "$.item.options[?(@.text == '')].media"))
                    .containsExactly(Map.of("url", "/api/v1/media/" + sha, "alt", alt, "mime", "image/svg+xml"));
                orders.add(JsonPath.read(body, "$.item.options[*].id"));
            }
            assertThat(orders.stream().distinct().count()).isGreaterThan(1);

            String session = started(STATIC + ".L1");
            // A new pack without the question does not take it away from an open check.
            jdbc.sql("DELETE FROM content.pack_item WHERE item_id = ?::uuid").param(id).update();
            answer(session, 1, false);
            answer(session, 2, true);
            finish(session).andExpect(jsonPath("$.passed").value(true)).andExpect(jsonPath("$.bonusPoints").value(15));
            mvc.perform(get("/api/v1/sessions/" + session + "/attempts").with(child(KID))).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].result.feedback.correctAnswer").value(alt))
                .andExpect(jsonPath("$[0].result.feedback.correctMedia.alt").value(alt));
            start("{\"kind\":\"MISSION\",\"missionCode\":\"" + STATIC + ".L1\"}").andExpect(status().isNotFound());
        } finally {
            removeWritten();
        }
    }

    @Test
    void aWrittenQuestionWaitsForItsOwnSlotUnlessNothingElseIsLeft() throws Exception {
        String options = "{\"text\":\"A\",\"correct\":true},{\"text\":\"B\",\"correct\":false}";
        jdbc.sql("INSERT INTO content.skill (code, title, grade) VALUES (?, 'Written only', 5)").param(STATIC).update();
        try {
            String named = question(1, options);
            jdbc.sql("UPDATE content.item SET body = body || '{\"pools\":[\"PRACTICE\"]}' WHERE id = ?::uuid").param(named).update();
            UUID other = UUID.randomUUID();
            lesson(STATIC, 1, 5, false);
            jdbc.sql("UPDATE content.mission SET checks = ?::jsonb WHERE skill_code = ?").params("""
                [{"skill":"%1$s","atom":"none"},{"skill":"%1$s","item":"%2$s"}]""".formatted(STATIC, named), STATIC).update();
            String alone = started(STATIC + ".L1");
            answer(alone, 2, true); // the only question of the skill: asked twice rather than never finished
            finish(alone).andExpect(jsonPath("$.complete").value(true));

            jdbc.sql("""
                    INSERT INTO content.item (id, version, skill_code, type, difficulty, body)
                    SELECT ?, 1, skill_code, type, 5, body FROM content.item WHERE id = ?::uuid
                    """).params(other, named).update();
            jdbc.sql("INSERT INTO content.pack_item (pack_id, item_id, item_version) SELECT id, ?, 1 FROM content.content_pack WHERE active")
                .param(other).update();
            String both = started(STATIC + ".L1");
            answer(both, 2, true);
            assertThat(jdbc.sql("SELECT item_id FROM learner.attempt WHERE session_id = ?::uuid ORDER BY slot").param(both)
                .query(UUID.class).list()).containsExactly(other, UUID.fromString(named));
        } finally {
            removeWritten();
        }
    }

    /** docs#213: across sessions, lesson checks included, and whatever the level. */
    @Test
    void aWrittenQuestionWaitsUntilTheOthersOfItsSkillHaveBeenAsked() throws Exception {
        jdbc.sql("INSERT INTO content.skill (code, title, grade) VALUES (?, 'Written only', 5)").param(STATIC).update();
        try {
            UUID first = UUID.fromString(question(1, "{\"text\":\"A\",\"correct\":true},{\"text\":\"B\",\"correct\":false}"));
            jdbc.sql("UPDATE content.item SET body = body || '{\"pools\":[\"PRACTICE\"]}' WHERE id = ?").param(first).update();
            UUID easy = UUID.fromString("00000000-0000-4000-8000-000000000185");
            UUID hard = UUID.fromString("00000000-0000-4000-8000-000000000186");
            copy(first, easy, 1, 2);
            copy(first, hard, 1, 5);
            lesson(STATIC, 1, 5, false);
            jdbc.sql("UPDATE content.mission SET checks = ?::jsonb WHERE skill_code = ?")
                .params("[{\"skill\":\"%s\",\"item\":\"%s\"}]".formatted(STATIC, first), STATIC).update();
            answer(started(STATIC + ".L1"), 1, true);

            assertThat(List.of(practised(), practised())).containsExactly(easy, hard);
            List<UUID> again = List.of(practised(), practised(), practised());
            assertThat(again).containsExactlyInAnyOrder(first, easy, hard);
            assertThat(again.indexOf(first)).isLessThan(again.indexOf(easy)); // same level: the one asked longest ago

            // A corrected version is the same question, so it does not jump the queue.
            jdbc.sql("DELETE FROM content.pack_item WHERE item_id = ?").param(again.getLast()).update();
            copy(first, again.getLast(), 2, 2);
            assertThat(List.of(practised(), practised(), practised())).containsExactlyInAnyOrder(first, easy, hard);
        } finally {
            removeWritten();
        }
    }

    /** A copy of a question, in the active pack. */
    void copy(UUID from, UUID to, int version, int difficulty) {
        jdbc.sql("""
                INSERT INTO content.item (id, version, skill_code, type, difficulty, body)
                SELECT ?, ?, skill_code, type, ?, body FROM content.item WHERE id = ? AND version = 1
                """).params(to, version, difficulty, from).update();
        jdbc.sql("INSERT INTO content.pack_item (pack_id, item_id, item_version) SELECT id, ?, ? FROM content.content_pack WHERE active")
            .params(to, version).update();
    }

    /** The one question answered in a new practice of the skill. */
    UUID practised() throws Exception {
        String session = JsonPath.read(start("{\"skillCode\":\"" + STATIC + "\"}").andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString(), "$.id");
        answer(session, 1, true);
        return jdbc.sql("SELECT item_id FROM learner.attempt WHERE session_id = ?::uuid").param(session)
            .query(UUID.class).single();
    }

    /** Nothing but the lesson could ever serve the skill, so a Power-up on it would stay open for good. */
    @Test
    void wrongAnswersOnASkillOnlyALessonAsksOpenNoPowerUp() throws Exception {
        jdbc.sql("INSERT INTO content.skill (code, title, grade) VALUES (?, 'Written only', 5)").param(STATIC).update();
        try {
            String id = question(1, "{\"text\":\"A\",\"correct\":true},{\"text\":\"B\",\"correct\":false}");
            lesson(STATIC, 1, 5, false);
            jdbc.sql("UPDATE content.mission SET checks = ?::jsonb WHERE skill_code = ?").params("""
                [{"skill":"%1$s","item":"%2$s"},{"skill":"%1$s","item":"%2$s"},{"skill":"%1$s","item":"%2$s"}]"""
                .formatted(STATIC, id), STATIC).update();
            for (int i = 0; i < 3; i++) {
                answer(started(STATIC + ".L1"), 3, false);
            }
            assertThat(jdbc.sql("SELECT count(*) FROM learner.power_up").query(Long.class).single()).isZero();
        } finally {
            removeWritten();
        }
    }

    @Test
    void onlyStudentsWithAProfileAndTheRightBodyGetIn() throws Exception {
        for (String path : List.of("/api/v1/me/missions", "/api/v1/me/missions/" + ONE + ".M1",
            "/api/v1/me/lessons/SCIENCE")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).with(as("parent-1", "PARENT"))).andExpect(status().isForbidden());
            mvc.perform(get(path).with(child("no-profile"))).andExpect(status().isNotFound());
        }
        for (String body : List.of("{\"kind\":\"MISSION\"}",
            "{\"kind\":\"MISSION\",\"missionCode\":\"" + ONE + ".M1\",\"skillCode\":\"" + COMPARE + "\"}",
            "{\"kind\":\"DAILY_MIX\",\"missionCode\":\"" + ONE + ".M1\"}",
            "{\"skillCode\":\"" + COMPARE + "\",\"missionCode\":\"" + ONE + ".M1\"}")) {
            start(body).andExpect(status().isBadRequest());
        }
    }
}
