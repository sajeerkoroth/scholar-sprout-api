package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.as;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.child;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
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

/** Reading stories (docs#179) through the real endpoints. Synthetic child-g5 of parent-1 and synthetic stories. */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class PassageTest {

    static final String KID = "child-g5";
    static final String SKILL = "E.TEST.STORY";
    static final String CODE = "E.PASSAGE.TEST";
    static final List<String> QUESTIONS = List.of("00000000-0000-4000-8000-000000001791",
        "00000000-0000-4000-8000-000000001792", "00000000-0000-4000-8000-000000001793");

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
    MovableClock clock;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        importer.importPack("content-v0.2.0");
        clock.now = PointsTest.WEDNESDAY;
        clean();
        jdbc.sql("INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade) VALUES (gen_random_uuid(), ?, 'parent-1', 5)")
            .param(KID).update();
        jdbc.sql("INSERT INTO content.skill (code, title, grade) VALUES (?, 'Stories', 2)").param(SKILL).update();
        for (int i = 0; i < QUESTIONS.size(); i++) {
            jdbc.sql("""
                    INSERT INTO content.item (id, version, skill_code, type, difficulty, body)
                    VALUES (?::uuid, 1, ?, 'MCQ', 2, ?::jsonb)
                    """).params(QUESTIONS.get(i), SKILL, """
                    {"stem":{"text":"Question %d?"},"hint":"Look again.","explanation":"It says so.",
                     "evidence":{"page":1,"sentences":[2,%d]},"body":{"shuffle":true,"options":[
                       {"text":"A","correct":true},{"text":"B","correct":false,"errorTag":"SECRET_TAG"}]}}"""
                    .formatted(i + 1, i + 3)).update();
            jdbc.sql("""
                    INSERT INTO content.pack_item (pack_id, item_id, item_version)
                    SELECT id, ?::uuid, 1 FROM content.content_pack WHERE active
                    """).param(QUESTIONS.get(i)).update();
        }
        story(CODE, "R1", 5, false);
    }

    /** Also afterwards: other test classes on this database do not know the new tables. */
    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM learner.passage_progress").update();
        jdbc.sql("DELETE FROM content.passage").update();
        ExamQuestTest.TABLES.forEach(t -> jdbc.sql("DELETE FROM learner." + t).update());
        jdbc.sql("DELETE FROM content.pack_item WHERE item_id IN (SELECT id FROM content.item WHERE skill_code = ?)")
            .param(SKILL).update();
        jdbc.sql("DELETE FROM content.item WHERE skill_code = ?").param(SKILL).update();
        jdbc.sql("DELETE FROM content.skill WHERE code = ?").param(SKILL).update();
    }

    /** Two parts: 160 words with questions 1 and 2, and one sentence of two words with question 3. */
    void story(String code, String level, int grade, boolean retired) {
        String picture = "{\"type\":\"image\",\"url\":\"/api/v1/media/x\",\"alt\":\"A test.\"}";
        String page = "{\"picture\":" + picture + ",\"text\":[[\"%s\"]]}";
        jdbc.sql("""
                INSERT INTO content.passage (code, title, level, grade, cover, parts, questions, words, credit, retired)
                VALUES (?, 'A story', ?, ?, ?::jsonb, ?::jsonb, ?::jsonb, '[{"word":"grove","meaning":"some trees"}]',
                  '{"text":"By A. Test","licence":"CC BY 4.0","sourceUrl":"https://example.org/s"}', ?)
                """).params(code, level, grade, picture,
                "[[" + page.formatted("word ".repeat(160).strip()) + "],[" + page.formatted("The end.") + "]]", """
                [[{"skill":"%1$s","item":"%2$s"},{"skill":"%1$s","item":"%3$s"}],[{"skill":"%1$s","item":"%4$s"}]]"""
                .formatted(SKILL, QUESTIONS.get(0), QUESTIONS.get(1), QUESTIONS.get(2)), retired).update();
    }

    ResultActions read(String path) throws Exception {
        return mvc.perform(get("/api/v1/me/passages" + path).with(child(KID)));
    }

    ResultActions open(String code, int part) throws Exception {
        return mvc.perform(post("/api/v1/me/passages/" + code + "/parts/" + part + "/open").with(child(KID)));
    }

    ResultActions start(String body) throws Exception {
        return mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions start(int part) throws Exception {
        return start("{\"kind\":\"PASSAGE\",\"passageCode\":\"" + CODE + "\",\"part\":" + part + "}");
    }

    /** Answers the open question, option 0 being the right one, after ten seconds. */
    ResultActions answer(String session, int slot, boolean right) throws Exception {
        jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - interval '10 seconds' WHERE id = ?::uuid")
            .param(session).update();
        return mvc.perform(post("/api/v1/sessions/" + session + "/attempts").with(child(KID))
            .contentType(MediaType.APPLICATION_JSON).content("{\"attemptId\":\"" + UUID.randomUUID() + "\",\"slot\":" + slot
                + ",\"response\":\"" + (right ? 0 : 1) + "\"}")).andExpect(status().isOk());
    }

    /** A new session on part 1 with both questions answered. */
    String played(boolean first, boolean second) throws Exception {
        String session = JsonPath.read(start(1).andExpect(status().isCreated()).andReturn().getResponse()
            .getContentAsString(), "$.id");
        answer(session, 0, first);
        mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID))).andExpect(status().isOk())
            .andExpect(jsonPath("$.stem.text").value("Question 2?"));
        answer(session, 1, second);
        mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID))).andExpect(status().isNoContent());
        return session;
    }

    int points() {
        return jdbc.sql("SELECT coalesce(sum(points), 0) FROM learner.points_ledger").query(Integer.class).single();
    }

    @Test
    void aStoryIsReadThenItsQuestionsAreAskedInOrderWithTheProofAfterTheAnswer() throws Exception {
        String story = read("/" + CODE).andExpect(status().isOk()).andExpect(jsonPath("$.parts.length()").value(2))
            .andExpect(jsonPath("$.parts[1].pages[0].text[0][0]").value("The end."))
            .andExpect(jsonPath("$.parts[0].done").value(false)).andExpect(jsonPath("$.words[0].word").value("grove"))
            .andExpect(jsonPath("$.credit.licence").value("CC BY 4.0")).andReturn().getResponse().getContentAsString();
        assertThat(story).doesNotContain(QUESTIONS);

        start(1).andExpect(status().isConflict()); // never opened
        open(CODE, 1).andExpect(status().isOk()).andExpect(jsonPath("$.questionsInSeconds").value(60)); // half of 160 words at 80
        clock.now = clock.now.plus(Duration.ofSeconds(59));
        open(CODE, 1).andExpect(jsonPath("$.questionsInSeconds").value(1)); // opening again does not start over
        start(1).andExpect(status().isConflict());
        clock.now = clock.now.plus(Duration.ofSeconds(1));
        open(CODE, 1).andExpect(jsonPath("$.questionsInSeconds").value(0));
        String body = start(1).andExpect(status().isCreated()).andExpect(jsonPath("$.kind").value("PASSAGE"))
            .andExpect(jsonPath("$.passageCode").value(CODE)).andExpect(jsonPath("$.part").value(1))
            .andExpect(jsonPath("$.itemCount").value(2)).andExpect(jsonPath("$.item.stem.text").value("Question 1?"))
            .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("correct", "SECRET_TAG", "evidence", "It says so");

        String session = JsonPath.read(body, "$.id");
        answer(session, 0, false).andExpect(jsonPath("$.feedback.evidence.page").value(1))
            .andExpect(jsonPath("$.feedback.evidence.sentences", contains(2, 3)));
        read("/" + CODE).andExpect(jsonPath("$.parts[0].done").value(false));
        mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID))).andExpect(status().isOk());
        answer(session, 1, true).andExpect(jsonPath("$.pointsAwarded").value(3));
        mvc.perform(post("/api/v1/sessions/" + session + "/finish").with(child(KID))).andExpect(status().isOk())
            .andExpect(jsonPath("$.complete").value(true)).andExpect(jsonPath("$.bonusPoints").value(0))
            .andExpect(jsonPath("$.passed").doesNotExist());
        mvc.perform(get("/api/v1/sessions/" + session + "/attempts").with(child(KID)))
            .andExpect(jsonPath("$[1].result.feedback.evidence.sentences", contains(2, 4)));
        read("/" + CODE).andExpect(jsonPath("$.parts[0].done").value(true))
            .andExpect(jsonPath("$.parts[1].done").value(false));
        read("").andExpect(jsonPath("$.next").value(CODE)).andExpect(jsonPath("$.passages[0].partsDone").value(1))
            .andExpect(jsonPath("$.passages[0].parts").value(2));
    }

    @Test
    void eachQuestionPaysOnceAndOnlyItsFirstAnswerCountsForMastery() throws Exception {
        open(CODE, 1);
        clock.now = clock.now.plus(Duration.ofMinutes(2));
        played(true, false);
        assertThat(points()).isEqualTo(3);
        String mastery = mastery();
        played(true, true); // the second question is right for the first time
        assertThat(points()).isEqualTo(6);
        played(true, true);
        assertThat(points()).isEqualTo(6);
        assertThat(mastery()).isEqualTo(mastery);
        assertThat(jdbc.sql("SELECT count(*) FROM learner.attempt").query(Long.class).single()).isEqualTo(6);
    }

    String mastery() {
        return jdbc.sql("SELECT string_agg(m::text, ';') FROM learner.skill_mastery m").query(String.class).single();
    }

    @Test
    void storyQuestionsAreServedNowhereElse() throws Exception {
        assertThat(items.playable(SKILL)).isFalse();
        start("{\"skillCode\":\"" + SKILL + "\"}").andExpect(status().isNotFound());
        open(CODE, 1);
        clock.now = clock.now.plus(Duration.ofMinutes(2));
        for (int i = 0; i < 3; i++) {
            played(false, false);
        }
        assertThat(jdbc.sql("SELECT count(*) FROM learner.power_up").query(Long.class).single()).isZero();
        mvc.perform(get("/api/v1/me/mastery").with(child(KID))).andExpect(status().isOk())
            .andExpect(jsonPath("$.skills[?(@.skillCode == '" + SKILL + "')].playable", contains(false)))
            .andExpect(jsonPath("$.skills[?(@.skillCode == 'M.MUL.FACTS.6-9')].playable", contains(true)));
    }

    @Test
    void aChildGetsStoriesOfTheirOwnGradeAndOneBelow() throws Exception {
        story("E.PASSAGE.BELOW", "R3", 4, false);
        story("E.PASSAGE.EASIER", "R3", 3, false);
        story("E.PASSAGE.HARDER", "R4", 6, false);
        story("E.PASSAGE.OLD", "R1", 5, true);
        story("E.PASSAGE.LONG", "R3", 5, false);
        read("").andExpect(status().isOk())
            .andExpect(jsonPath("$.passages[*].code", contains(CODE, "E.PASSAGE.LONG", "E.PASSAGE.BELOW")));
        for (String code : List.of("E.PASSAGE.EASIER", "E.PASSAGE.HARDER", "E.PASSAGE.OLD", "E.PASSAGE.NONE")) {
            read("/" + code).andExpect(status().isNotFound());
            open(code, 1).andExpect(status().isNotFound());
        }
        open("E.PASSAGE.LONG", 1).andExpect(jsonPath("$.questionsInSeconds").value(48)); // 100 words a minute
        for (int part : List.of(0, 3)) {
            open(CODE, part).andExpect(status().isNotFound());
        }
        start(3).andExpect(status().isNotFound());
        // An older pack without one of its questions is active again.
        jdbc.sql("DELETE FROM content.pack_item WHERE item_id = ?::uuid").param(QUESTIONS.get(2)).update();
        read("/" + CODE).andExpect(status().isNotFound());
        read("").andExpect(jsonPath("$.passages.length()").value(0)).andExpect(jsonPath("$.next").doesNotExist());
    }

    @Test
    void onlyStudentsWithAProfileAndTheRightBodyGetIn() throws Exception {
        for (String path : List.of("/api/v1/me/passages", "/api/v1/me/passages/" + CODE)) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).with(as("parent-1", "PARENT"))).andExpect(status().isForbidden());
            mvc.perform(get(path).with(child("no-profile"))).andExpect(status().isNotFound());
        }
        String story = "\"passageCode\":\"" + CODE + "\"";
        for (String body : List.of("{\"kind\":\"PASSAGE\"}", "{\"kind\":\"PASSAGE\"," + story + "}",
            "{\"kind\":\"PASSAGE\"," + story + ",\"part\":0}", "{\"kind\":\"DAILY_MIX\"," + story + "}",
            "{\"kind\":\"PASSAGE\"," + story + ",\"part\":1,\"skillCode\":\"" + SKILL + "\"}",
            "{\"kind\":\"DAILY_MIX\",\"part\":1}")) {
            start(body).andExpect(status().isBadRequest());
        }
    }
}
