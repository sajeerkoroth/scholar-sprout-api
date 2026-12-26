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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.json.JsonMapper;

/**
 * My book and chapter practice (docs#120) through the real endpoints, with no exam season unless a test makes one.
 * Synthetic child-g5 of parent-1 on a synthetic book: C01 fractions, C02 weight, C03 five skills, C04 nothing in the app.
 * C02 follows the question limits of Weight and Capacity (NCERT.MM5.C08), which has no lengths.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class BookPracticeTest {

    static final String KID = "child-g5";
    static final String COMPARE = "M.FRAC.COMPARE";
    static final String EQUIV = "M.FRAC.EQUIV";
    static final String CONVERT = "M.MEAS.CONVERT";
    static final String FACTS69 = "M.MUL.FACTS.6-9";
    static final String ELAPSED = "M.TIME.ELAPSED";
    static final String SPELLING = "E.SPELL.AI_AY";
    static final String UNPLAYABLE = "M.TEST.NOQUESTIONS";
    static final String WEIGHT = "NCERT.MM5.C08";
    static final List<String> FIVE = List.of("M.DIV.FACTS", "M.DIV.LONG", "M.GEO.ANGLES", "M.GEO.CIRCLE", "M.MEAS.PERIM");
    static final String C1 = "TP.TB5.C01";
    static final String C2 = "TP.TB5.C02";
    static final String C3 = "TP.TB5.C03";
    static final String C4 = "TP.TB5.C04";
    static final String PERIM = "M.MEAS.PERIM";
    static final String AREA = "M.MEAS.AREA";
    /** The one chapter with advanced questions (docs#131), here in a book of its own. */
    static final String ADVANCED = "CORDOVA.MME5.C12";
    static final String ELSEWHERE = "NCERT.OB5.C01";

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

    record Served(String skill, String role, PracticeItem item) {
    }

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        importer.importPack("content-v0.2.0");
        clock.now = PointsTest.WEDNESDAY;
        clean();
        kidId = jdbc.sql("""
                INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade)
                VALUES (gen_random_uuid(), ?, 'parent-1', 5) RETURNING id::text
                """).param(KID).query(String.class).single();
        jdbc.sql("INSERT INTO content.skill (code, title, grade) VALUES (?, 'Puzzles on paper', 5) ON CONFLICT DO NOTHING")
            .param(UNPLAYABLE).update();
        chapter(C1, "Test Press", "test-book", 1, List.of(COMPARE, EQUIV));
        chapter(C2, "Test Press", "test-book", 2, List.of(CONVERT));
        jdbc.sql("UPDATE content.chapter_skill SET limits_from = jsonb_build_array(?::text) WHERE chapter_code = ?")
            .params(WEIGHT, C2).update();
        chapter(C3, "Test Press", "test-book", 3, FIVE);
        chapter(C4, "Test Press", "test-book", 4, List.of(UNPLAYABLE));
        chapter(ELSEWHERE, "NCERT", "other-book", 1, List.of(COMPARE));
        follow("/MATHS", "{\"publisher\":\"Test Press\",\"book\":\"Test Book\"}");
    }

    /** Also afterwards: other test classes on this database do not know the new tables and chapters. */
    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM learner.mission_done").update();
        jdbc.sql("DELETE FROM learner.child_book").update();
        ExamQuestTest.TABLES.forEach(t -> jdbc.sql("DELETE FROM learner." + t).update());
        jdbc.sql("DELETE FROM content.chapter").update();
    }

    void chapter(String code, String publisher, String book, int number, List<String> skills) {
        jdbc.sql("""
                INSERT INTO content.chapter (code, publisher, book, grade, subject, number, title, edition, outcomes,
                  offline_activities)
                VALUES (?, ?, ?, 5, 'MATHS', ?, 'A chapter', 'Test', '[{"id":"O1","text":"First"}]', '[]')
                """).params(code, publisher, book, number).update();
        skills.forEach(s -> jdbc.sql("""
                INSERT INTO content.chapter_skill (chapter_code, skill_code, outcomes) VALUES (?, ?, '["O1"]')
                """).params(code, s).update());
    }

    void mission(String chapter) {
        jdbc.sql("""
                INSERT INTO content.mission (code, chapter_code, number, title, minutes, checks, steps)
                VALUES (?, ?, 1, 'A mission', 4, '[]', '[]')
                """).params(chapter + ".M1", chapter).update();
    }

    void follow(String tail, String body) throws Exception {
        mvc.perform(put("/api/v1/children/" + kidId + "/books" + tail).with(as("parent-1", "PARENT"))
            .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
    }

    void current(String chapter) throws Exception {
        follow("/MATHS/current-chapter", "{\"chapterCode\":\"" + chapter + "\"}");
    }

    void exam(String chapter) throws Exception {
        mvc.perform(post("/api/v1/children/" + kidId + "/exam-seasons").with(as("parent-1", "PARENT"))
            .contentType(MediaType.APPLICATION_JSON).content(season(subject("MATHS", "2026-12-26", chapter))))
            .andExpect(status().isCreated());
    }

    /** Practised {@code daysAgo} with a ten-day half-life: Mastered today, Due after ten days. */
    void practised(String skill, double rating, int daysAgo) {
        jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, rating, attempts, last_practised_at,
                  half_life_days, review_passes, ever_mastered)
                VALUES (?, ?, ?, 30, ?, 10, 3, ?)
                """).params(KID, skill, rating, Timestamp.from(clock.now.minus(Duration.ofDays(daysAgo))), rating > 1400)
            .update();
    }

    ResultActions start(String body) throws Exception {
        return mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions practise(String chapter) throws Exception {
        return start("{\"kind\":\"BOOK\",\"chapterCode\":\"" + chapter + "\"}");
    }

    String started(String chapter) throws Exception {
        return JsonPath.read(practise(chapter).andExpect(status().isCreated()).andReturn().getResponse()
            .getContentAsString(), "$.id");
    }

    /** Answers {@code n} items right in 18 s each. */
    List<Served> play(String session, int n) throws Exception {
        List<Served> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int slot = JsonPath.read(mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.slot");
            Map<String, Object> row = jdbc.sql("""
                    UPDATE learner.practice_session SET current_served_at = now() - interval '18 seconds'
                    WHERE id = ?::uuid
                    RETURNING current_item::text AS item, current_skill_code AS skill, current_slot_role AS role
                    """).param(session).query().singleRow();
            String skill = (String) row.get("skill");
            PracticeItem item = items.build(json.readValue((String) row.get("item"), ItemRef.class), skill);
            mvc.perform(post("/api/v1/sessions/" + session + "/attempts").with(child(KID))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("attemptId", UUID.randomUUID().toString(), "slot", slot,
                        "response", rightResponse(item)))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(true));
            out.add(new Served(skill, (String) row.get("role"), item));
        }
        return out;
    }

    ResultActions myBook() throws Exception {
        return mvc.perform(get("/api/v1/me/books/MATHS").with(child(KID)));
    }

    @Test
    void theBookShowsEveryChapterWithProgressAndNoExam() throws Exception {
        practised(COMPARE, 1500, 0);
        current(C2);
        myBook().andExpect(status().isOk()).andExpect(jsonPath("$.book").value("Test Book"))
            .andExpect(jsonPath("$.currentChapter.code").value(C2))
            .andExpect(jsonPath("$.chapters[*].code", contains(C1, C2, C3, C4)))
            .andExpect(jsonPath("$.chapters[0].progress").value(50)) // one of its two skills mastered
            .andExpect(jsonPath("$.chapters[0].outcomes[0].progress").value(50))
            .andExpect(jsonPath("$.chapters[0].notReady").doesNotExist())
            .andExpect(jsonPath("$.chapters[1].progress").value(0))
            .andExpect(jsonPath("$.chapters[3].skillsInApp").value(0))
            .andExpect(jsonPath("$.chapters[3].progress").doesNotExist())
            .andExpect(jsonPath("$.chapters[3].notInApp", contains("Puzzles on paper")));
        mvc.perform(get("/api/v1/me/books/ENGLISH").with(child(KID))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/me/books/MATHS")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me/books/MATHS").with(as("parent-1", "PARENT"))).andExpect(status().isForbidden());
    }

    @Test
    void tenQuestionsOnTheChaptersSkillsOnlyAndNoBonus() throws Exception {
        String session = JsonPath.read(practise(C1).andExpect(status().isCreated())
            .andExpect(jsonPath("$.kind").value("BOOK")).andExpect(jsonPath("$.chapterCode").value(C1))
            .andExpect(jsonPath("$.itemCount").value(10)).andReturn().getResponse().getContentAsString(), "$.id");
        List<Served> served = play(session, 10);
        assertThat(served).extracting(Served::skill).containsOnly(COMPARE, EQUIV);
        mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID))).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/sessions/" + session + "/finish").with(child(KID)))
            .andExpect(jsonPath("$.kind").value("BOOK")).andExpect(jsonPath("$.complete").value(true))
            .andExpect(jsonPath("$.correct").value(10)).andExpect(jsonPath("$.bonusPoints").value(0));
        assertThat(jdbc.sql("SELECT quest_completed_at FROM learner.practice_session").query().singleRow())
            .containsEntry("quest_completed_at", null);
    }

    @Test
    void theWeakestSkillsComeFirst() throws Exception {
        practised("M.DIV.FACTS", 1500, 0);  // mastered: the strongest of the five
        practised("M.DIV.LONG", 1000, 0);
        List<Served> served = play(started(C3), 10);
        assertThat(served.subList(0, 4)).extracting(Served::skill)
            .containsExactly("M.GEO.ANGLES", "M.GEO.CIRCLE", "M.MEAS.PERIM", "M.DIV.LONG");
        assertThat(served).extracting(Served::skill).doesNotContain("M.DIV.FACTS");
    }

    @Test
    void itemsStayInsideTheLimitsTheChapterFollows() throws Exception {
        for (int i = 0; i < 4; i++) {
            assertThat(play(started(C2), 10)).allSatisfy(s -> {
                assertThat(s.skill()).isEqualTo(CONVERT);
                assertThat(s.item().ref().params()).containsEntry("chapters", WEIGHT);
                assertThat(s.item().stemText()).doesNotContainPattern("\\b(mm|cm|m|km)\\b");
            });
        }
    }

    @Test
    void aDueSkillFromElsewhereIsTheHiddenFourthQuestion() throws Exception {
        practised(FACTS69, 1500, 11);
        List<Served> served = play(started(C1), 10);
        assertThat(served.get(3)).extracting(Served::skill, Served::role).containsExactly(FACTS69, "HIDDEN_CHECK");
        served.remove(3);
        assertThat(served).extracting(Served::skill).containsOnly(COMPARE, EQUIV);
    }

    @Test
    void theHiddenQuestionIsNeverFromAnotherSubject() throws Exception {
        practised(SPELLING, 1500, 11); // no skill depends on either: by code, English is first
        practised(ELAPSED, 1500, 11);
        List<Served> served = play(started(C1), 10);
        assertThat(served.get(3)).extracting(Served::skill, Served::role).containsExactly(ELAPSED, "HIDDEN_CHECK");
    }

    @Test
    void withOnlyAnotherSubjectDueThereIsNoHiddenQuestion() throws Exception {
        practised(SPELLING, 1500, 11);
        List<Served> served = play(started(C1), 10);
        assertThat(served).extracting(Served::skill).containsOnly(COMPARE, EQUIV);
    }

    @Test
    void theChaptersOwnDueSkillCountsAsAReview() throws Exception {
        practised(COMPARE, 1500, 11);
        assertThat(play(started(C1), 10)).filteredOn(s -> s.skill().equals(COMPARE)).extracting(Served::role)
            .containsExactly("REVIEW", "REVIEW", "REVIEW", "PRACTICE", "PRACTICE");
    }

    @Test
    void examModeDoesNotStopChapterPractice() throws Exception {
        exam(C2);
        assertThat(play(started(C1), 2)).extracting(Served::skill).containsOnly(COMPARE, EQUIV);
    }

    @Test
    void onlyChaptersOfTheBookWithQuestionsCanBePractised() throws Exception {
        practise(ELSEWHERE).andExpect(status().isNotFound());
        practise("TP.TB5.C99").andExpect(status().isNotFound());
        practise(C4).andExpect(status().isNotFound());
        jdbc.sql("DELETE FROM learner.child_book").update();
        practise(C1).andExpect(status().isNotFound());
    }

    @Test
    void theBodyMustFitTheKind() throws Exception {
        for (String body : List.of("{\"kind\":\"BOOK\"}",
            "{\"kind\":\"BOOK\",\"chapterCode\":\"" + C1 + "\",\"skillCode\":\"" + COMPARE + "\"}",
            "{\"kind\":\"BOOK\",\"chapterCode\":\"" + C1 + "\",\"missionCode\":\"" + C1 + ".M1\"}",
            "{\"kind\":\"DAILY_MIX\",\"chapterCode\":\"" + C1 + "\"}",
            "{\"skillCode\":\"" + COMPARE + "\",\"chapterCode\":\"" + C1 + "\"}")) {
            start(body).andExpect(status().isBadRequest());
        }
    }

    @Test
    void theBooksMissionsAreOpenAndNextFollowsTheCurrentChapter() throws Exception {
        mission(C1);
        mission(C3);
        mission(ELSEWHERE);
        missions().andExpect(jsonPath("$.chapters[*].chapterCode", contains(C1, C3)))
            .andExpect(jsonPath("$.next").doesNotExist()); // no current chapter
        current(C3);
        missions().andExpect(jsonPath("$.chapters[*].chapterCode", contains(C3, C1)))
            .andExpect(jsonPath("$.next").value(C3 + ".M1"));
        exam(C1);
        missions().andExpect(jsonPath("$.chapters[*].chapterCode", contains(C1, C3)))
            .andExpect(jsonPath("$.next").value(C1 + ".M1"));
    }

    ResultActions missions() throws Exception {
        return mvc.perform(get("/api/v1/me/missions").with(child(KID))).andExpect(status().isOk());
    }

    void advancedBook() throws Exception {
        chapter("CORDOVA.MME5.C11", "Cordova", "made-easy", 11, List.of("M.GEO.ANGLES"));
        chapter(ADVANCED, "Cordova", "made-easy", 12, List.of(PERIM, AREA));
        follow("/MATHS", "{\"publisher\":\"Cordova\",\"book\":\"Made Easy\"}");
    }

    ResultActions advanced(String chapter) throws Exception {
        return start("{\"kind\":\"BOOK\",\"advanced\":true,\"chapterCode\":\"" + chapter + "\"}");
    }

    String startedAdvanced() throws Exception {
        return JsonPath.read(advanced(ADVANCED).andExpect(status().isCreated())
            .andExpect(jsonPath("$.itemCount").value(5)).andReturn().getResponse().getContentAsString(), "$.id");
    }

    /** Answers the open item wrong in 18 s. */
    void miss(String session) throws Exception {
        int slot = JsonPath.read(mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.slot");
        Map<String, Object> row = jdbc.sql("""
                UPDATE learner.practice_session SET current_served_at = now() - interval '18 seconds'
                WHERE id = ?::uuid RETURNING current_item::text AS item, current_skill_code AS skill
                """).param(session).query().singleRow();
        String wrong = items.build(json.readValue((String) row.get("item"), ItemRef.class), (String) row.get("skill"))
            .choices().stream().filter(c -> !c.correct()).map(PracticeItem.Choice::id).findFirst().orElse("999999");
        mvc.perform(post("/api/v1/sessions/" + session + "/attempts").with(child(KID))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("attemptId",
                    UUID.randomUUID().toString(), "slot", slot, "response", wrong))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(false))
            .andExpect(jsonPath("$.pointsAwarded").value(0))
            .andExpect(jsonPath("$.feedback.explanation").isNotEmpty());
    }

    List<Map<String, Object>> rows(String table) {
        return jdbc.sql("SELECT * FROM learner." + table + " WHERE child_sub = ? ORDER BY skill_code").param(KID).query()
            .listOfRows();
    }

    @Test
    void advancedPracticeAsksFiveKindsAndThenTheOthers() throws Exception {
        advancedBook();
        practised(FACTS69, 1500, 11); // Due, but an advanced practice has no hidden check
        String session = startedAdvanced();
        List<Served> first = play(session, 5);
        assertThat(first).allSatisfy(s -> {
            assertThat(s.item().ref().generator()).startsWith("advanced-");
            assertThat(s.item().difficulty()).isEqualTo(5);
            assertThat(s.role()).isEqualTo("PRACTICE");
        }).extracting(s -> s.item().atom()).doesNotHaveDuplicates();
        mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID))).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/sessions/" + session + "/finish").with(child(KID)))
            .andExpect(jsonPath("$.complete").value(true)).andExpect(jsonPath("$.pointsAwarded").value(15))
            .andExpect(jsonPath("$.bonusPoints").value(0));
        // The chapter's two skills have eight kinds: the three not asked yet come first.
        List<Served> second = play(startedAdvanced(), 5);
        assertThat(second.subList(0, 3)).extracting(s -> s.item().atom())
            .doesNotContainAnyElementsOf(first.stream().map(s -> s.item().atom()).toList());
    }

    @Test
    void anAdvancedItemThatCannotBeRebuiltCostsNoKind() throws Exception {
        advancedBook();
        String session = startedAdvanced();
        jdbc.sql("""
                UPDATE learner.practice_session
                SET current_item = jsonb_set(current_item, '{generatorVersion}', '99') WHERE id = ?::uuid
                """).param(session).update();
        assertThat(play(session, 5)).allSatisfy(s -> assertThat(s.item().ref().generator()).startsWith("advanced-"))
            .extracting(s -> s.item().atom()).doesNotHaveDuplicates();
    }

    @Test
    void wrongAdvancedAnswersChangeNothing() throws Exception {
        advancedBook();
        practised(AREA, 1500, 11); // Due: wrong ordinary answers would fail this review
        practised(PERIM, 1200, 0);
        List<Map<String, Object>> mastery = rows("skill_mastery");
        for (int practice = 0; practice < 3; practice++) { // enough low answers to open a Power-up
            String session = startedAdvanced();
            for (int i = 0; i < 5; i++) {
                miss(session);
            }
        }
        assertThat(rows("skill_mastery")).isEqualTo(mastery);
        assertThat(rows("skill_level")).isEmpty();
        assertThat(rows("atom_mastery")).isEmpty();
        assertThat(rows("power_up")).isEmpty();
        assertThat(rows("points_guard")).isEmpty();
        assertThat(jdbc.sql("SELECT count(*) FROM learner.attempt WHERE advanced").query(Integer.class).single())
            .isEqualTo(15);
        // Nor do they count when an ordinary answer is checked for a Power-up afterwards.
        play(started(ADVANCED), 1);
        assertThat(rows("power_up")).isEmpty();
    }

    @Test
    void rightAdvancedAnswersRaiseMasteryOnly() throws Exception {
        advancedBook();
        practised(AREA, 1300, 11);
        practised(PERIM, 1300, 11);
        List<Map<String, Object>> before = rows("skill_mastery");
        play(startedAdvanced(), 5);
        play(startedAdvanced(), 5);
        List<Map<String, Object>> after = rows("skill_mastery");
        for (int i = 0; i < before.size(); i++) {
            assertThat(((Number) after.get(i).get("rating")).doubleValue())
                .isGreaterThan(((Number) before.get(i).get("rating")).doubleValue());
            for (String same : List.of("half_life_days", "last_practised_at", "review_passes", "review_answers", "rusty")) {
                assertThat(after.get(i).get(same)).as(same).isEqualTo(before.get(i).get(same));
            }
            assertThat(after.get(i).get("median_answer_ms")).isNull();
        }
        assertThat(rows("skill_level")).isEmpty();
        assertThat(rows("atom_mastery")).isEmpty();
    }

    @Test
    void aPointsLockFromOrdinaryPracticeDoesNotHoldBackAdvancedAnswers() throws Exception {
        advancedBook();
        jdbc.sql("INSERT INTO learner.points_guard (child_sub, skill_code, wrong_run, locked) VALUES (?, ?, 3, TRUE), (?, ?, 3, TRUE)")
            .params(KID, AREA, KID, PERIM).update();
        String session = startedAdvanced();
        play(session, 5);
        mvc.perform(post("/api/v1/sessions/" + session + "/finish").with(child(KID)))
            .andExpect(jsonPath("$.pointsAwarded").value(15));
        assertThat(rows("points_guard")).allSatisfy(g -> assertThat(g).containsEntry("locked", true));
    }

    @Test
    void aFirstRightAdvancedAnswerStartsTheSkill() throws Exception {
        advancedBook();
        Served s = play(startedAdvanced(), 1).getFirst();
        assertThat(rows("skill_mastery")).singleElement().satisfies(r -> {
            assertThat(r).containsEntry("skill_code", s.skill()).containsEntry("attempts", 1);
            assertThat(((Timestamp) r.get("last_practised_at")).toInstant()).isEqualTo(clock.now);
        });
    }

    @Test
    void ordinaryPracticeOfTheChapterHasNoAdvancedQuestions() throws Exception {
        advancedBook();
        jdbc.sql("INSERT INTO learner.skill_level (child_sub, skill_code, level) VALUES (?, ?, 5), (?, ?, 5)")
            .params(KID, AREA, KID, PERIM).update();
        assertThat(play(started(ADVANCED), 10)).extracting(s -> s.item().ref().generator())
            .containsOnly("area-perimeter");
    }

    @Test
    void theBookSaysWhichChaptersHaveAdvancedQuestions() throws Exception {
        advancedBook();
        myBook().andExpect(jsonPath("$.chapters[*].advanced", contains(false, true)));
        exam(ADVANCED);
        mvc.perform(get("/api/v1/me/exam-seasons").with(child(KID))).andExpect(status().isOk())
            .andExpect(jsonPath("$.seasons[0].subjects[0].chapters[0].advanced").value(true));
        advanced("CORDOVA.MME5.C11").andExpect(status().isNotFound());
        advanced(C1).andExpect(status().isNotFound());
        start("{\"kind\":\"DAILY_MIX\",\"advanced\":true}").andExpect(status().isBadRequest());
        start("{\"skillCode\":\"" + AREA + "\",\"advanced\":true}").andExpect(status().isBadRequest());
        follow("/MATHS", "{\"publisher\":\"Test Press\",\"book\":\"Test Book\"}");
        advanced(ADVANCED).andExpect(status().isNotFound());
    }
}
