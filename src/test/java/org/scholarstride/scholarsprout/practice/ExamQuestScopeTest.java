package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.json.JsonMapper;

/**
 * Every exam quest path stays inside the scope of the chosen chapters (docs#102), through the real endpoints on the
 * movable test clock (Wednesday 16 December 2026). Synthetic child-g5; the chapters have the real codes and skills of
 * Far and Near (C05) and Weight and Capacity (C08), which share M.MEAS.CONVERT.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class ExamQuestScopeTest {

    static final String KID = ExamQuestTest.KID;
    static final String CONVERT = "M.MEAS.CONVERT";
    static final String FAR = "NCERT.MM5.C05";
    static final String WEIGHT = "NCERT.MM5.C08";
    static final String NEW = "NCERT.TB5.C09";
    static final Pattern LENGTH = Pattern.compile("\\b(mm|cm|m|km)\\b|metre|cloth|rope|ribbon|cable");

    @DynamicPropertySource
    static void packFolder(DynamicPropertyRegistry registry) {
        ExamQuestTest.packFolder(registry);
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

    /** An item as served, with what was stored to rebuild it. */
    record Served(String skill, PracticeItem item) {
        String words() {
            return item.stemText() + " " + item.choices().stream().map(PracticeItem.Choice::text)
                .collect(Collectors.joining(" ; ")) + " " + item.hint() + " " + item.explanation();
        }

        String chapters() {
            return item.ref().params().get("chapters");
        }
    }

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
    }

    /** Also afterwards: other test classes share this database. */
    @AfterEach
    void clean() {
        ExamQuestTest.TABLES.forEach(t -> jdbc.sql("DELETE FROM learner." + t).update());
        jdbc.sql("DELETE FROM content.chapter").update();
    }

    // ---- helpers ------------------------------------------------------------------------------------------

    void chapter(String code, int number, String... skills) {
        jdbc.sql("""
                INSERT INTO content.chapter (code, book, grade, subject, number, title, edition, source_url, outcomes,
                  offline_activities, retired)
                VALUES (?, 'test-book', 5, 'MATHS', ?, 'A chapter', 'Test', 'https://ncert.nic.in/test.pdf',
                  '[{"id":"O1","text":"First"}]', '[]', FALSE)
                """).params(code, number).update();
        for (String s : skills) {
            jdbc.sql("INSERT INTO content.chapter_skill (chapter_code, skill_code, outcomes) VALUES (?, ?, '[\"O1\"]')")
                .params(code, s).update();
        }
    }

    String exam(String date, String... chapters) throws Exception {
        return JsonPath.read(mvc.perform(post("/api/v1/children/" + kidId + "/exam-seasons")
                .with(as("parent-1", "PARENT")).contentType(MediaType.APPLICATION_JSON)
                .content(season(subject("MATHS", date, chapters))))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    void change(String season, String date, String... chapters) throws Exception {
        mvc.perform(put("/api/v1/children/" + kidId + "/exam-seasons/" + season).with(as("parent-1", "PARENT"))
            .contentType(MediaType.APPLICATION_JSON).content(season(subject("MATHS", date, chapters))))
            .andExpect(status().isOk());
    }

    void examModeOff() throws Exception {
        mvc.perform(put("/api/v1/children/" + kidId + "/exam-mode").with(as("parent-1", "PARENT"))
            .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}")).andExpect(status().isOk());
    }

    String start(String body) throws Exception {
        return mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
            .content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    }

    String quest() throws Exception {
        return start("{\"kind\":\"EXAM\"}");
    }

    /** The item now open in the session, rebuilt from what is stored. */
    Served open(String session) {
        Map<String, Object> row = jdbc.sql("""
                SELECT current_item::text AS item, current_skill_code AS skill FROM learner.practice_session
                WHERE id = ?::uuid
                """).param(session).query().singleRow();
        String skill = (String) row.get("skill");
        return new Served(skill, items.build(json.readValue((String) row.get("item"), ItemRef.class), skill));
    }

    /** Serves and answers {@code n} items right; the answer is graded and a retry shows the same explanation. */
    List<Served> play(String session, int n) throws Exception {
        List<Served> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String shown = mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            Served served = open(session);
            String answer = json.writeValueAsString(Map.of("attemptId", UUID.randomUUID().toString(),
                "slot", JsonPath.<Integer>read(shown, "$.slot"), "response", rightResponse(served.item())));
            for (int time = 0; time < 2; time++) {
                mvc.perform(post("/api/v1/sessions/" + session + "/attempts").with(child(KID))
                        .contentType(MediaType.APPLICATION_JSON).content(answer)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.correct").value(true))
                    .andExpect(jsonPath("$.feedback.explanation").value(served.item().explanation()));
            }
            out.add(served);
        }
        return out;
    }

    void weak(String atom, double rating) {
        jdbc.sql("""
                INSERT INTO learner.atom_mastery (child_sub, skill_code, atom, rating, attempts, last_practised_at)
                VALUES (?, ?, ?, ?, 5, ?)
                """).params(KID, CONVERT, atom, rating, Timestamp.from(clock.now)).update();
    }

    List<String> plan() {
        return jdbc.sql("SELECT unnest(slot_plan) FROM learner.practice_session WHERE kind = 'EXAM'")
            .query(String.class).list();
    }

    // ---- the phases ---------------------------------------------------------------------------------------

    @Test
    void withOnlyWeightAndCapacityNoPhaseOfTheQuestUsesLength() throws Exception {
        chapter(FAR, 5, "M.MEAS.LEN", CONVERT, "M.MULDIV.WORD", "M.ADDSUB.WORD2");
        chapter(WEIGHT, 8, "M.MEAS.WEIGHT", "M.MEAS.CAPACITY", CONVERT, "M.MULDIV.WORD", "M.ADDSUB.WORD2");
        exam("2026-12-23", WEIGHT); // 7 days: revision is the last 2, the eve among them
        weak("cm-m", 600); // the weakest fact is not in the chapter
        weak("kg-g", 700);
        List<String> phases = new ArrayList<>();
        for (int day = 0; day <= 7; day++) {
            String quest = quest();
            phases.add(JsonPath.read(quest, "$.questPhase"));
            List<Served> served = play(JsonPath.read(quest, "$.id"), JsonPath.read(quest, "$.itemCount"));
            assertThat(served).allSatisfy(s -> assertThat(s.words()).doesNotContainPattern(LENGTH));
            assertThat(served).filteredOn(s -> Set.of(CONVERT, "M.MULDIV.WORD", "M.ADDSUB.WORD2").contains(s.skill()))
                .allSatisfy(s -> assertThat(s.chapters()).isEqualTo(WEIGHT));
            clock.now = clock.now.plus(Duration.ofDays(1));
        }
        assertThat(phases).contains("LEARNING", "REVISION", "EXAM_EVE", "WARM_UP");
        assertThat(jdbc.sql("SELECT count(*) FROM learner.attempt WHERE NOT correct").query(Long.class).single()).isZero();
        assertThat(jdbc.sql("""
                SELECT DISTINCT generator_params ->> 'chapters' FROM learner.attempt WHERE skill_code = ?
                """).param(CONVERT).query(String.class).list()).containsExactly(WEIGHT);
    }

    @Test
    void theEveRoundPlansOnlyWeakFactsInsideTheChapters() throws Exception {
        chapter(FAR, 5, CONVERT);
        chapter(WEIGHT, 8, CONVERT);
        exam("2026-12-17", WEIGHT);
        weak("cm-m", 600);
        weak("kg-g", 700);
        weak("add-mixed", 750); // in both chapters: asked in this one's units
        String id = JsonPath.read(quest(), "$.id");
        assertThat(plan()).isNotEmpty().noneMatch(e -> e.endsWith("@cm-m")).anyMatch(e -> e.endsWith("@kg-g"));
        List<Served> served = play(id, 6);
        assertThat(served).extracting(s -> s.item().atom()).startsWith("kg-g", "add-mixed");
        assertThat(served).allSatisfy(s -> assertThat(s.words()).doesNotContainPattern(LENGTH));
        // A quest planned before this rule may still name a fact outside the chapters.
        jdbc.sql("UPDATE learner.practice_session SET slot_plan = array_fill(?::text, ARRAY[60])")
            .param("PRACTICE:" + CONVERT + "@cm-m").update();
        assertThat(play(id, 6)).allSatisfy(s -> assertThat(s.words()).doesNotContainPattern(LENGTH));
    }

    // ---- resuming -----------------------------------------------------------------------------------------

    @Test
    void changingToAnotherChapterOfTheSameSkillReplacesTheOpenItem() throws Exception {
        chapter(FAR, 5, CONVERT);
        chapter(WEIGHT, 8, CONVERT);
        String season = exam("2026-12-26", FAR);
        String id = JsonPath.read(quest(), "$.id");
        Served length = open(id);
        assertThat(length.words()).containsPattern(LENGTH);
        assertThat(length.chapters()).isEqualTo(FAR);

        change(season, "2026-12-26", FAR, WEIGHT); // wider: the open item is still inside
        quest();
        assertThat(open(id)).isEqualTo(length);

        change(season, "2026-12-26", WEIGHT);
        assertThat(JsonPath.<String>read(quest(), "$.id")).isEqualTo(id);
        assertThat(open(id).chapters()).isEqualTo(WEIGHT);
        assertThat(play(id, 5)).allSatisfy(s -> assertThat(s.words()).doesNotContainPattern(LENGTH));
    }

    @Test
    void anOpenItemFromBeforeTheLimitsIsReplacedButItsAnswerStillCounts() throws Exception {
        chapter(FAR, 5, CONVERT);
        chapter(WEIGHT, 8, CONVERT);
        exam("2026-12-26", WEIGHT);
        String id = JsonPath.read(quest(), "$.id");
        String old = "UPDATE learner.practice_session SET current_item = jsonb_set(current_item, '{params}', '{\"atom\":\"cm-m\"}')";
        jdbc.sql(old).update();
        Served onScreen = open(id);
        assertThat(onScreen.words()).containsPattern(LENGTH);
        mvc.perform(post("/api/v1/sessions/" + id + "/attempts").with(child(KID))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("attemptId",
                    UUID.randomUUID().toString(), "slot", 0, "response", rightResponse(onScreen.item())))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(true));

        play(id, 1);
        mvc.perform(get("/api/v1/sessions/" + id + "/next").with(child(KID))).andExpect(status().isOk());
        jdbc.sql(old).update();
        jdbc.sql("UPDATE learner.practice_session SET current_hint_used = TRUE").update();
        mvc.perform(get("/api/v1/sessions/" + id + "/next").with(child(KID))).andExpect(status().isOk())
            .andExpect(jsonPath("$.hint").isNotEmpty()); // a hint already shown carries over
        assertThat(open(id).words()).doesNotContainPattern(LENGTH);
    }

    // ---- everything else is as before ---------------------------------------------------------------------

    @Test
    void aChapterTheGeneratorDoesNotKnowServesTheWholeSkill() throws Exception {
        chapter(NEW, 9, CONVERT);
        exam("2026-12-26", NEW);
        List<Served> served = play(JsonPath.read(quest(), "$.id"), 25);
        assertThat(served).allSatisfy(s -> assertThat(s.item().ref().params()).isEmpty());
        assertThat(served).anyMatch(s -> LENGTH.matcher(s.words()).find())
            .anyMatch(s -> !LENGTH.matcher(s.words()).find());
    }

    @Test
    void aChapterOfAnotherPublisherKeepsTheLimitsOfTheNcertChaptersItFollows() throws Exception {
        String other = "ACME.AM5.C03";
        chapter(other, 3, CONVERT);
        jdbc.sql("UPDATE content.chapter SET publisher = 'Acme Books', source_url = NULL").update();
        jdbc.sql("UPDATE content.chapter_skill SET limits_from = jsonb_build_array(?::text)").param(WEIGHT).update();
        exam("2026-12-26", other);
        mvc.perform(get("/api/v1/me/exam-seasons").with(child(KID))).andExpect(status().isOk())
            .andExpect(jsonPath("$.seasons[0].subjects[0].chapters[0].publisher").value("Acme Books"))
            .andExpect(jsonPath("$.seasons[0].subjects[0].chapters[0].sourceUrl").doesNotExist());
        List<Served> served = play(JsonPath.read(quest(), "$.id"), 25);
        assertThat(served).allSatisfy(s -> assertThat(s.chapters()).isEqualTo(WEIGHT))
            .allSatisfy(s -> assertThat(s.words()).doesNotContainPattern(LENGTH));
    }

    @Test
    void theDailyMixAndSingleSkillPracticeKeepTheWholeSkill() throws Exception {
        chapter(FAR, 5, CONVERT);
        chapter(WEIGHT, 8, CONVERT);
        exam("2026-12-26", WEIGHT);
        String skill = JsonPath.read(start("{\"skillCode\":\"" + CONVERT + "\"}"), "$.id");
        assertThat(play(skill, 12)).allSatisfy(s -> assertThat(s.item().ref().params()).isEmpty())
            .anyMatch(s -> LENGTH.matcher(s.words()).find());

        examModeOff();
        jdbc.sql("DELETE FROM learner.skill_level").update();
        clock.now = clock.now.plus(Duration.ofDays(11)); // the exam is over, so the skill is carried over
        String mix = JsonPath.read(start("{\"kind\":\"DAILY_MIX\"}"), "$.id");
        List<Served> carried = play(mix, 15).stream().filter(s -> s.skill().equals(CONVERT)).toList();
        assertThat(carried).isNotEmpty().allSatisfy(s -> assertThat(s.item().ref().params()).isEmpty());
    }
}
