package org.scholarstride.scholarsprout.topic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.config.KeycloakRealmRoleConverter;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Topic search and the topic page (docs#190) through the real endpoints. A synthetic Grade 5 child and synthetic lessons. */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class TopicTest {

    static final String KID = "topic-child-g5";
    /** Playable: they have generators, which need no content pack. */
    static final String COMPARE = "M.FRAC.COMPARE";
    static final String EQUIV = "M.FRAC.EQUIV";
    static final String PERIM = "M.MEAS.PERIM";
    /** Nothing in the app yet. */
    static final String SECRET = "M.TEST.PUZZLES";
    static final String GRADE6 = "M.TEST.GRADE6";
    static final String OLD = "M.TEST.OLD";
    static final String WATER = "S.TEST.WATER";
    static final List<String> SKILLS = List.of(COMPARE, EQUIV, PERIM, SECRET, GRADE6, OLD, WATER);

    @Autowired
    WebApplicationContext context;

    @Autowired
    JdbcClient jdbc;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        clean();
        jdbc.sql("INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade) VALUES (gen_random_uuid(), ?, 'parent-1', 5)")
            .param(KID).update();
        skill(COMPARE, "Compare and order fractions", 5, "bigger fraction");
        skill(EQUIV, "Equivalent fractions", 4, "same fractions");
        skill(PERIM, "Perimeter", 4, "distance around");
        skill(SECRET, "Logic puzzles", 5, "brain games");
        skill(GRADE6, "Logic puzzles for older children", 6);
        skill(OLD, "Logic puzzles of last year", 5);
        jdbc.sql("UPDATE content.skill SET retired = TRUE WHERE code = ?").param(OLD).update();
        skill(WATER, "Water cycle", 5, "rain");
        for (String before : List.of(EQUIV, SECRET)) {
            jdbc.sql("INSERT INTO content.skill_prerequisite (skill_code, prerequisite_code, strength) VALUES (?, ?, 'S')")
                .params(COMPARE, before).update();
        }
        jdbc.sql("INSERT INTO content.skill_prerequisite (skill_code, prerequisite_code, strength) VALUES (?, ?, 'W')")
            .params(COMPARE, PERIM).update();
    }

    /** Also afterwards: other test classes share this database. */
    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM learner.mission_done WHERE child_sub = ?").param(KID).update();
        jdbc.sql("DELETE FROM learner.practice_session WHERE child_sub = ?").param(KID).update();
        jdbc.sql("DELETE FROM learner.skill_mastery WHERE child_sub = ?").param(KID).update();
        jdbc.sql("DELETE FROM learner.child_profile WHERE child_sub = ?").param(KID).update();
        jdbc.sql("DELETE FROM content.mission WHERE title LIKE 'Topic test%'").update();
        jdbc.sql("DELETE FROM content.chapter WHERE code = 'NCERT.TT5.C01'").update();
        jdbc.sql("DELETE FROM content.skill_prerequisite WHERE skill_code IN (:codes) OR prerequisite_code IN (:codes)")
            .param("codes", SKILLS).update();
        jdbc.sql("DELETE FROM content.skill WHERE code LIKE '_.TEST.%'").update();
        jdbc.sql("UPDATE content.skill SET search_words = '{}'").update();
    }

    void skill(String code, String title, int grade, String... words) {
        jdbc.sql("""
                INSERT INTO content.skill (code, title, grade, search_words) VALUES (?, ?, ?, ?)
                ON CONFLICT (code) DO UPDATE SET title = EXCLUDED.title, grade = EXCLUDED.grade,
                  search_words = EXCLUDED.search_words
                """).params(code, title, grade, words).update();
    }

    void topicLesson(String skill, int number, int grade) {
        jdbc.sql("""
                INSERT INTO content.mission (code, skill_code, grade, number, title, minutes, checks, steps, retired)
                VALUES (?, ?, ?, ?, 'Topic test lesson', 4, jsonb_build_array(jsonb_build_object('skill', ?::text, 'atom', 'x')), '[{"kind":"recap","say":"Done!"}]', FALSE)
                """).params(skill + ".L" + number, skill, grade, number, skill).update();
    }

    void chapterMission(int number, String checked) {
        jdbc.sql("""
                INSERT INTO content.chapter (code, book, grade, subject, number, title, edition, source_url, outcomes, offline_activities, retired)
                VALUES ('NCERT.TT5.C01', 'topic-test', 5, 'MATHS', 1, 'A chapter', 'Test', 'https://ncert.nic.in/test.pdf', '[{"id":"O1","text":"First"}]', '[]', FALSE)
                ON CONFLICT DO NOTHING
                """).update();
        jdbc.sql("""
                INSERT INTO content.mission (code, chapter_code, number, title, minutes, checks, steps, retired)
                VALUES (?, 'NCERT.TT5.C01', ?, 'Topic test mission', 4, jsonb_build_array(jsonb_build_object('skill', ?::text, 'atom', 'x')), '[{"kind":"recap","say":"Done!"}]', FALSE)
                """).params("NCERT.TT5.C01.M" + number, number, checked).update();
    }

    /** A practised skill; {@code rating} 2500 shows as well over 80, 800 as well under. */
    void practised(String skill, double rating, int passes, double halfLifeDays, Duration ago) {
        jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, rating, attempts, half_life_days, last_practised_at, review_passes, ever_mastered)
                VALUES (?, ?, ?, 9, ?, ?, ?, ?)
                """).params(KID, skill, rating, halfLifeDays, Timestamp.from(Instant.now().minus(ago)), passes, passes >= 2).update();
    }

    static JwtRequestPostProcessor as(String sub, String role) {
        return jwt().jwt(t -> t.subject(sub).claim("realm_access", Map.of("roles", List.of(role))))
            .authorities(new KeycloakRealmRoleConverter());
    }

    ResultActions find(String subject, String q) throws Exception {
        var request = get("/api/v1/me/subjects/" + subject + "/topics").with(as(KID, "STUDENT"));
        return mvc.perform(q == null ? request : request.param("q", q));
    }

    ResultActions topic(String code) throws Exception {
        return mvc.perform(get("/api/v1/me/topics/" + code).with(as(KID, "STUDENT")));
    }

    @Test
    void findsTopicsOfTheSubjectByTitleAndSearchWords() throws Exception {
        find("MATHS", "distance around").andExpect(status().isOk())
            .andExpect(jsonPath("$.topics[0].skillCode").value(PERIM))
            .andExpect(jsonPath("$.topics[0].title").value("Perimeter"))
            .andExpect(jsonPath("$.topics[0].ready").value(true))
            .andExpect(jsonPath("$.topics[0].mastery").value(0))
            .andExpect(jsonPath("$.topics[0].state").value("NEW"));
        find("MATHS", "frakshuns").andExpect(jsonPath("$.topics[*].skillCode", hasItem(COMPARE)))
            .andExpect(jsonPath("$.topics[*].skillCode", hasItem(EQUIV)));
        find("MATHS", "rain").andExpect(jsonPath("$.topics[*].skillCode", not(hasItem(WATER))));
        find("SCIENCE", "rain").andExpect(jsonPath("$.topics[*].skillCode", contains(WATER)));
    }

    @Test
    void showsWhatIsNotReadyButNeverRetiredOrHigherGrades() throws Exception {
        find("MATHS", "puzzles").andExpect(jsonPath("$.topics[*].skillCode", hasItem(SECRET)))
            .andExpect(jsonPath("$.topics[?(@.skillCode == '" + SECRET + "')].ready", contains(false)))
            .andExpect(jsonPath("$.topics[*].skillCode", not(hasItem(GRADE6))))
            .andExpect(jsonPath("$.topics[*].skillCode", not(hasItem(OLD))));
    }

    @Test
    void withNothingTypedStartsWithBegunTopicsAndOnlyReadyOnes() throws Exception {
        practised(PERIM, 800, 0, 1.2, Duration.ofHours(1));
        for (String q : new String[] {null, "  "}) {
            find("MATHS", q).andExpect(status().isOk())
                .andExpect(jsonPath("$.topics[0].skillCode").value(PERIM))
                .andExpect(jsonPath("$.topics[*].ready", everyItem(is(true))));
        }
        find("SCIENCE", null).andExpect(jsonPath("$.topics", empty()));
    }

    @Test
    void refusesWrongCallersAndRequests() throws Exception {
        find("HISTORY", "x").andExpect(status().isBadRequest());
        find("MATHS", "x".repeat(61)).andExpect(status().isBadRequest());
        find("MATHS", "x".repeat(60)).andExpect(status().isOk());
        for (String url : List.of("/api/v1/me/subjects/MATHS/topics", "/api/v1/me/topics/" + COMPARE)) {
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
            mvc.perform(get(url).with(as("parent-1", "PARENT"))).andExpect(status().isForbidden());
            mvc.perform(get(url).with(as("topic-no-profile", "STUDENT"))).andExpect(status().isNotFound());
        }
        for (String code : List.of(GRADE6, OLD, "M.NO.SUCH")) {
            topic(code).andExpect(status().isNotFound());
        }
    }

    @Test
    void aTopicHasItsLessonsThenThoseOfChaptersAsOnePath() throws Exception {
        chapterMission(1, PERIM);
        chapterMission(2, COMPARE);
        topicLesson(COMPARE, 1, 5);
        topicLesson(COMPARE, 2, 5);
        topicLesson(COMPARE, 3, 3); // too easy for a Grade 5 child (LESSON_GRADES_BELOW)
        topic(COMPARE).andExpect(status().isOk())
            .andExpect(jsonPath("$.subject").value("MATHS"))
            .andExpect(jsonPath("$.canPractise").value(true))
            .andExpect(jsonPath("$.lessons[*].code", contains(COMPARE + ".L1", COMPARE + ".L2", "NCERT.TT5.C01.M2")))
            .andExpect(jsonPath("$.lessons[*].number", contains(1, 2, 3)))
            .andExpect(jsonPath("$.lessons[0].points").value(15))
            .andExpect(jsonPath("$.next").value("LESSON"))
            .andExpect(jsonPath("$.nextReviewAt").doesNotExist());
    }

    @Test
    void easierTopicsAreStrongOnesThatCanBePractisedAndAreNotMastered() throws Exception {
        topic(COMPARE).andExpect(jsonPath("$.tryFirst[*].skillCode", contains(EQUIV)));
        practised(EQUIV, 2500, 2, 30, Duration.ofDays(1));
        topic(COMPARE).andExpect(jsonPath("$.tryFirst", empty()));
    }

    @Test
    void nextGoesFromLessonToPractiseToComeBackToDone() throws Exception {
        topic(COMPARE).andExpect(jsonPath("$.next").value("PRACTISE")); // no lesson
        topicLesson(COMPARE, 1, 5);
        practised(COMPARE, 800, 0, 1.2, Duration.ofHours(1));
        topic(COMPARE).andExpect(jsonPath("$.next").value("LESSON")).andExpect(jsonPath("$.state").value("LEARNING"));
        jdbc.sql("""
                WITH s AS (INSERT INTO learner.practice_session (id, child_sub, skill_code)
                  VALUES (gen_random_uuid(), ?, ?) RETURNING id, child_sub)
                INSERT INTO learner.mission_done (child_sub, mission_code, session_id, done_at) SELECT child_sub, ?, id, now() FROM s
                """).params(KID, COMPARE, COMPARE + ".L1").update();
        topic(COMPARE).andExpect(jsonPath("$.next").value("PRACTISE"));
        restart(2500, 1, 1.2, Duration.ofHours(1));
        topic(COMPARE).andExpect(jsonPath("$.next").value("COME_BACK")).andExpect(jsonPath("$.nextReviewAt").exists());
        restart(2500, 1, 1.2, Duration.ofDays(3)); // the review is due
        topic(COMPARE).andExpect(jsonPath("$.next").value("PRACTISE"));
        restart(2500, 2, 30, Duration.ofDays(1));
        topic(COMPARE).andExpect(jsonPath("$.next").value("DONE")).andExpect(jsonPath("$.state").value("MASTERED"));
        restart(2500, 2, 1.2, Duration.ofDays(3));
        topic(COMPARE).andExpect(jsonPath("$.next").value("PRACTISE")).andExpect(jsonPath("$.state").value("DUE"));
    }

    void restart(double rating, int passes, double halfLifeDays, Duration ago) {
        jdbc.sql("DELETE FROM learner.skill_mastery WHERE child_sub = ?").param(KID).update();
        practised(COMPARE, rating, passes, halfLifeDays, ago);
    }

    @Test
    void aTopicWithNothingInTheAppSaysSoAndOneWithOnlyLessonsEndsWithThem() throws Exception {
        topic(WATER).andExpect(status().isOk()).andExpect(jsonPath("$.ready").value(false))
            .andExpect(jsonPath("$.canPractise").value(false)).andExpect(jsonPath("$.next").doesNotExist())
            .andExpect(jsonPath("$.lessons", hasSize(0)));
        topicLesson(WATER, 1, 5);
        topic(WATER).andExpect(jsonPath("$.ready").value(true)).andExpect(jsonPath("$.canPractise").value(false))
            .andExpect(jsonPath("$.next").value("LESSON"));
        find("SCIENCE", null).andExpect(jsonPath("$.topics[*].skillCode", contains(WATER)));
        assertThat(jdbc.sql("SELECT count(*) FROM learner.practice_session WHERE child_sub = ?").param(KID)
            .query(Long.class).single()).isZero();
    }
}
