package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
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
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.pack.ContentPackImporter;
import org.scholarstride.scholarsprout.exam.ExamPace;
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
 * Exam quests (docs#64) through the real endpoints on the movable test clock (Wednesday 16 December 2026). Synthetic
 * child-g5 of parent-1. Maths chapter one has the two table skills, chapter two four more maths skills.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class ExamQuestTest {

    static final String KID = "child-g5";
    static final String FACTS34 = ExamSeasonsTest.FACTS34;
    static final String FACTS69 = ExamSeasonsTest.FACTS69;
    static final String ONE = "NCERT.TB5.C01";
    static final String TWO = "NCERT.TB5.C02";
    static final String ENGLISH = "NCERT.TE5.C01";
    static final List<String> MORE = List.of("M.DIV.LONG", "M.FRAC.COMPARE", "M.MEAS.PERIM", "M.MUL.2D1D");
    static final List<String> TABLES = List.of("exam_bonus", "chapter_badge", "carry_over", "exam_chapter",
        "exam_subject", "exam_season", "power_up", "skill_mastery", "atom_mastery", "points_ledger", "points_guard",
        "attempt", "practice_session", "skill_level", "focus_skill", "child_profile");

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
    /** Runs between an item being served and its answer. */
    Runnable beforeAnswer = () -> { };

    record Served(String skill, String atom, String role) {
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
        jdbc.sql("DELETE FROM content.chapter").update();
        chapter(ONE, "MATHS", 1, List.of(FACTS34, FACTS69));
        chapter(TWO, "MATHS", 2, MORE);
        chapter(ENGLISH, "ENGLISH", 1, List.of("E.SPELL.AI_AY"));
    }

    /** Also afterwards: other test classes on this database do not know the new tables. */
    @AfterEach
    void clean() {
        TABLES.forEach(t -> jdbc.sql("DELETE FROM learner." + t).update());
    }

    // ---- helpers ------------------------------------------------------------------------------------------

    void chapter(String code, String subject, int number, List<String> skills) {
        jdbc.sql("""
                INSERT INTO content.chapter (code, book, grade, subject, number, title, edition, source_url, outcomes,
                  offline_activities, retired)
                VALUES (?, 'test-book', 5, ?, ?, 'A chapter', 'Test', 'https://ncert.nic.in/test.pdf',
                  '[{"id":"O1","text":"First"}]', '[]', FALSE)
                """).params(code, subject, number).update();
        skills.forEach(s -> jdbc.sql("""
                INSERT INTO content.chapter_skill (chapter_code, skill_code, outcomes) VALUES (?, ?, '["O1"]')
                """).params(code, s).update());
    }

    String created(String... subjects) throws Exception {
        return JsonPath.read(mvc.perform(post("/api/v1/children/" + kidId + "/exam-seasons")
                .with(as("parent-1", "PARENT")).contentType(MediaType.APPLICATION_JSON).content(season(subjects)))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    void examMode(boolean on) throws Exception {
        mvc.perform(put("/api/v1/children/" + kidId + "/exam-mode").with(as("parent-1", "PARENT"))
            .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":" + on + "}")).andExpect(status().isOk());
    }

    ResultActions start(String kind) throws Exception {
        return mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"kind\":\"" + kind + "\"}"));
    }

    String startedBody(String kind) throws Exception {
        return start(kind).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    }

    ResultActions next(String session) throws Exception {
        return mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID)));
    }

    ResultActions finish(String session) throws Exception {
        return mvc.perform(post("/api/v1/sessions/" + session + "/finish").with(child(KID))).andExpect(status().isOk());
    }

    /** Answers up to {@code n} items right in 18 s each. */
    List<Served> play(String session, int n) throws Exception {
        List<Served> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int slot = JsonPath.read(next(session).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(), "$.slot");
            jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - interval '18 seconds' WHERE id = ?::uuid")
                .param(session).update();
            Map<String, Object> row = jdbc.sql("""
                    SELECT current_item::text AS item, current_skill_code AS skill, current_slot_role AS role
                    FROM learner.practice_session WHERE id = ?::uuid
                    """).param(session).query().singleRow();
            String skill = (String) row.get("skill");
            PracticeItem item = items.build(json.readValue((String) row.get("item"), ItemRef.class), skill);
            beforeAnswer.run();
            mvc.perform(post("/api/v1/sessions/" + session + "/attempts").with(child(KID))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("attemptId", UUID.randomUUID().toString(), "slot", slot,
                        "response", rightResponse(item)))))
                .andExpect(status().isOk());
            out.add(new Served(skill, item.atom(), (String) row.get("role")));
        }
        return out;
    }

    /** Today's quest cut to one item and answered; returns its on-schedule bonus. */
    int oneItemQuest() throws Exception {
        String id = JsonPath.read(startedBody("EXAM"), "$.id");
        jdbc.sql("UPDATE learner.practice_session SET item_count = 1 WHERE id = ?::uuid").param(id).update();
        play(id, 1);
        return JsonPath.read(finish(id).andExpect(jsonPath("$.complete").value(true)).andReturn().getResponse()
            .getContentAsString(), "$.bonusPoints");
    }

    void nextDay() {
        clock.now = clock.now.plus(Duration.ofDays(1));
    }

    void seedSkill(String skill, double rating, double halfLife, int passes, int reviewAnswers) {
        jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, rating, attempts, last_practised_at,
                  half_life_days, review_passes, ever_mastered, review_answers, review_correct)
                VALUES (?, ?, ?, 30, ?, ?, ?, ?, ?, ?)
                """).params(KID, skill, rating, Timestamp.from(clock.now), halfLife, passes, passes >= 2, reviewAnswers,
                reviewAnswers).update();
    }

    void seedAtom(String skill, String atom, double rating) {
        jdbc.sql("""
                INSERT INTO learner.atom_mastery (child_sub, skill_code, atom, rating, attempts, last_practised_at)
                VALUES (?, ?, ?, ?, 5, ?)
                """).params(KID, skill, atom, rating, Timestamp.from(clock.now)).update();
    }

    // ---- the whole season ---------------------------------------------------------------------------------

    @Test
    void aSeasonLearnsThenRevisesThenHasTheEveRoundAndAWarmUp() throws Exception {
        created(subject("MATHS", "2026-12-26", ONE, TWO)); // 10 days: revision is the last 3, the eve among them
        Set<String> chosen = new HashSet<>(MORE);
        chosen.addAll(List.of(FACTS34, FACTS69));
        Set<String> learned = new HashSet<>();
        List<String> phases = new ArrayList<>();
        for (int day = 0; day <= 10; day++) {
            start("DAILY_MIX").andExpect(status().isConflict());
            String quest = startedBody("EXAM");
            String phase = JsonPath.read(quest, "$.questPhase");
            int count = JsonPath.read(quest, "$.itemCount");
            phases.add(phase);
            List<Served> served = play(JsonPath.read(quest, "$.id"), count);
            assertThat(served).extracting(Served::skill).isSubsetOf(chosen);
            next(JsonPath.read(quest, "$.id")).andExpect(status().isNoContent());
            if (phase.equals("LEARNING")) {
                served.forEach(s -> learned.add(s.skill()));
            }
            assertThat(count).isEqualTo(phase.equals("WARM_UP") ? 5 : day == 0 ? 51 : 60);
            nextDay();
        }
        assertThat(phases).containsExactly("LEARNING", "LEARNING", "LEARNING", "LEARNING", "LEARNING", "LEARNING",
            "LEARNING", "REVISION", "REVISION", "EXAM_EVE", "WARM_UP");
        assertThat(learned).isEqualTo(chosen);
        start("EXAM").andExpect(status().isConflict());
        start("DAILY_MIX").andExpect(status().isCreated());
    }

    @Test
    void revisionTakesTheSkillsMostForgottenByTheExamFirst() throws Exception {
        created(subject("MATHS", "2026-12-26", ONE, TWO));
        clock.now = clock.now.plus(Duration.ofDays(7));
        seedSkill(FACTS34, 1300, 9, 1, 0);
        seedSkill(FACTS69, 1300, 2, 1, 0);
        seedSkill("M.DIV.LONG", 1300, 5, 1, 0);
        start("EXAM").andExpect(status().isCreated()).andExpect(jsonPath("$.questPhase").value("REVISION"))
            .andExpect(jsonPath("$.skills[0]").value(FACTS69)).andExpect(jsonPath("$.skills[1]").value("M.DIV.LONG"))
            .andExpect(jsonPath("$.skills[2]").value(FACTS34)); // the three never started come after
    }

    @Test
    void theEveRoundServesTheWeakestFacts() throws Exception {
        created(subject("MATHS", "2026-12-17", ONE), subject("ENGLISH", "2026-12-20", ENGLISH));
        seedSkill(FACTS34, 1300, 9, 1, 0);
        seedSkill(FACTS69, 1300, 9, 1, 0);
        seedAtom(FACTS69, "7x8", 700);
        seedAtom(FACTS34, "3x7", 750);
        for (int a = 6; a <= 9; a++) {
            for (int b = 2; b <= 9; b++) {
                if (a != 7 || b != 8) {
                    seedAtom(FACTS69, a + "x" + b, 1400);
                }
            }
        }
        String quest = startedBody("EXAM");
        assertThat(JsonPath.<String>read(quest, "$.questPhase")).isEqualTo("EXAM_EVE");
        List<Served> served = play(JsonPath.read(quest, "$.id"), 2);
        assertThat(served).extracting(Served::atom).containsExactly("7x8", "3x7");
        assertThat(JsonPath.<List<String>>read(quest, "$.skills")).containsExactlyInAnyOrder(FACTS34, FACTS69);
    }

    @Test
    void twoSubjectsShareTheQuestAndTheNearerDateGetsMore() throws Exception {
        created(subject("MATHS", "2026-12-19", ONE), subject("ENGLISH", "2026-12-30", ENGLISH));
        String quest = startedBody("EXAM");
        assertThat(JsonPath.<List<String>>read(quest, "$.skills")).contains("E.SPELL.AI_AY", FACTS34);
        List<String> plan = jdbc.sql("SELECT unnest(slot_plan) FROM learner.practice_session WHERE kind = 'EXAM'")
            .query(String.class).list();
        long english = plan.stream().filter(e -> e.contains("E.SPELL")).count();
        assertThat(plan).hasSize(51);
        assertThat(english).isBetween(1L, 10L);
    }

    // ---- one a day, and the Daily Mix ---------------------------------------------------------------------

    @Test
    void oneQuestADayThatResumesUntilItIsDone() throws Exception {
        start("EXAM").andExpect(status().isConflict()); // no exam mode
        created(subject("MATHS", "2026-12-26", ONE));
        mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"kind\":\"EXAM\",\"skillCode\":\"" + FACTS34 + "\"}")).andExpect(status().isBadRequest());

        String first = startedBody("EXAM");
        assertThat(JsonPath.<Integer>read(first, "$.answered")).isZero();
        String id = JsonPath.read(first, "$.id");
        play(id, 2);
        finish(id).andExpect(jsonPath("$.complete").value(false)).andExpect(jsonPath("$.bonusPoints").value(0));
        start("EXAM").andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.status").value("ACTIVE")).andExpect(jsonPath("$.item.slot").value(2))
            .andExpect(jsonPath("$.answered").value(2));
        // docs#66: stopping on an open item skips its slot, so the slot runs ahead of the answers.
        finish(id);
        start("EXAM").andExpect(status().isCreated()).andExpect(jsonPath("$.item.slot").value(3))
            .andExpect(jsonPath("$.answered").value(2));

        jdbc.sql("UPDATE learner.practice_session SET item_count = 3").update();
        play(id, 1);
        start("EXAM").andExpect(status().isConflict());
        finish(id).andExpect(jsonPath("$.complete").value(true));
        start("EXAM").andExpect(status().isConflict());

        nextDay();
        String second = JsonPath.read(startedBody("EXAM"), "$.id");
        assertThat(second).isNotEqualTo(id);
        examMode(false);
        next(second).andExpect(status().isConflict());
        examMode(true);
        next(second).andExpect(status().isOk());
        nextDay();
        next(second).andExpect(status().isConflict()); // yesterday's
    }

    /** docs#103: what the child's Home shows. */
    @Test
    void theAnsweredQuestionsCanBeLookedBackAtAfterAResume() throws Exception {
        created(subject("MATHS", "2026-12-26", ONE));
        String id = JsonPath.read(startedBody("EXAM"), "$.id");
        String path = "/api/v1/sessions/" + id + "/attempts";
        mvc.perform(get(path).with(child(KID))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        List<String> asked = new ArrayList<>();
        beforeAnswer = () -> asked.add(jdbc.sql("""
                SELECT current_item::text FROM learner.practice_session WHERE id = ?::uuid
                """).param(id).query(String.class).single());
        play(id, 3);
        finish(id);
        startedBody("EXAM"); // resumed, with a fourth question open
        long ledger = jdbc.sql("SELECT count(*) FROM learner.points_ledger").query(Long.class).single();

        ResultActions back = mvc.perform(get(path).with(child(KID))).andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3));
        List<Map<String, Object>> stored = jdbc.sql("""
                SELECT slot, skill_code, response FROM learner.attempt ORDER BY slot
                """).query().listOfRows();
        for (int i = 0; i < 3; i++) {
            String skill = (String) stored.get(i).get("skill_code");
            PracticeItem item = items.build(json.readValue(asked.get(i), ItemRef.class), skill);
            back.andExpect(jsonPath("$[" + i + "].number").value(i + 1))
                .andExpect(jsonPath("$[" + i + "].item.slot").value(stored.get(i).get("slot")))
                .andExpect(jsonPath("$[" + i + "].item.stem.text").value(item.stemText()))
                .andExpect(jsonPath("$[" + i + "].response").value(stored.get(i).get("response")))
                .andExpect(jsonPath("$[" + i + "].result.correct").value(true))
                .andExpect(jsonPath("$[" + i + "].result.feedback.correctAnswer").value(item.correctAnswer()));
        }
        assertThat(jdbc.sql("SELECT count(*) FROM learner.points_ledger").query(Long.class).single()).isEqualTo(ledger);

        // One that can no longer be built leaves a gap; the others keep their numbers.
        jdbc.sql("""
                UPDATE learner.attempt SET generator_version = generator_version + 999, item_version = item_version + 999
                WHERE slot = ?
                """).param(stored.get(1).get("slot")).update();
        mvc.perform(get(path).with(child(KID))).andExpect(jsonPath("$[*].number", org.hamcrest.Matchers.contains(1, 3)));

        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).with(as("parent-1", "PARENT"))).andExpect(status().isForbidden());
        mvc.perform(get(path).with(child("someone-else"))).andExpect(status().isNotFound());
    }

    @Test
    void theChildsSeasonsSayHowTodaysQuestStands() throws Exception {
        questToday().andExpect(jsonPath("$.questToday").doesNotExist()); // no season
        created(subject("MATHS", "2026-12-18", ONE));
        questToday().andExpect(jsonPath("$.questToday").value("NOT_STARTED"));

        String id = JsonPath.read(startedBody("EXAM"), "$.id");
        questToday().andExpect(jsonPath("$.questToday").value("IN_PROGRESS"));
        play(id, 2);
        finish(id).andExpect(jsonPath("$.complete").value(false));
        questToday().andExpect(jsonPath("$.questToday").value("IN_PROGRESS")); // stopped early

        start("EXAM").andExpect(status().isCreated());
        jdbc.sql("UPDATE learner.practice_session SET item_count = 3").update();
        play(id, 1);
        questToday().andExpect(jsonPath("$.questToday").value("DONE")); // before its summary is opened
        finish(id).andExpect(jsonPath("$.complete").value(true));
        questToday().andExpect(jsonPath("$.questToday").value("DONE"));
        start("EXAM").andExpect(status().isConflict());

        mvc.perform(get("/api/v1/children/" + kidId + "/exam-seasons").with(as("parent-1", "PARENT")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.examMode").value(true))
            .andExpect(jsonPath("$.questToday").doesNotExist());
        examMode(false);
        questToday().andExpect(jsonPath("$.examMode").value(false)).andExpect(jsonPath("$.questToday").doesNotExist());
        examMode(true);

        clock.now = Instant.parse("2026-12-16T20:59:00Z"); // 23:59 in Qatar
        questToday().andExpect(jsonPath("$.questToday").value("DONE"));
        clock.now = Instant.parse("2026-12-16T21:00:00Z"); // midnight in Qatar
        questToday().andExpect(jsonPath("$.questToday").value("NOT_STARTED"));
        start("EXAM").andExpect(status().isCreated());

        clock.now = clock.now.plus(Duration.ofDays(2)); // the season is over
        questToday().andExpect(jsonPath("$.examMode").value(false)).andExpect(jsonPath("$.questToday").doesNotExist());
    }

    ResultActions questToday() throws Exception {
        return mvc.perform(get("/api/v1/me/exam-seasons").with(child(KID))).andExpect(status().isOk());
    }

    @Test
    void anOpenDailyMixPausesAndGoesOn() throws Exception {
        String mix = JsonPath.read(startedBody("DAILY_MIX"), "$.id");
        play(mix, 1);
        created(subject("MATHS", "2026-12-26", ONE));
        next(mix).andExpect(status().isConflict());
        examMode(false);
        next(mix).andExpect(status().isOk());
        start("DAILY_MIX").andExpect(status().isCreated());
    }

    @Test
    void chaptersChangedDuringTheDayLeaveTheOpenQuest() throws Exception {
        String season = created(subject("MATHS", "2026-12-26", ONE, TWO));
        String id = JsonPath.read(startedBody("EXAM"), "$.id"); // its first item is from chapter one
        mvc.perform(put("/api/v1/children/" + kidId + "/exam-seasons/" + season).with(as("parent-1", "PARENT"))
                .contentType(MediaType.APPLICATION_JSON).content(season(subject("MATHS", "2026-12-26", TWO))))
            .andExpect(status().isOk());
        assertThat(play(id, 8)).extracting(Served::skill).isSubsetOf(MORE);
        start("EXAM").andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.skills", containsInAnyOrder(MORE.toArray())));
    }

    @Test
    void carryOverSkillsLeadTheFirstDailyMixAfterTheExam() throws Exception {
        created(subject("MATHS", "2026-12-17", ONE, TWO));
        seedSkill("M.MEAS.PERIM", 1500, 100, 2, 0); // mastered: not carried over
        clock.now = clock.now.plus(Duration.ofDays(2));
        List<Served> served = play(JsonPath.read(startedBody("DAILY_MIX"), "$.id"), 30);
        Set<String> carried = Set.of(FACTS34, FACTS69, "M.DIV.LONG", "M.FRAC.COMPARE", "M.MUL.2D1D");
        assertThat(served.subList(0, 5)).extracting(Served::skill).containsExactlyInAnyOrderElementsOf(carried);
        assertThat(served.subList(0, 15)).extracting(Served::skill).allMatch(carried::contains);
        assertThat(served.subList(15, 30)).extracting(Served::skill).anyMatch(s -> !carried.contains(s));
    }

    @Test
    void aSubjectAddedLaterStartsWithLearningAndAnEditKeepsThePlanStart() throws Exception {
        String season = created(subject("ENGLISH", "2027-02-20", ENGLISH));
        clock.now = clock.now.plus(Duration.ofDays(60)); // 14 February
        String both = season(subject("ENGLISH", "2027-02-26", ENGLISH), subject("MATHS", "2027-02-24", TWO));
        mvc.perform(put("/api/v1/children/" + kidId + "/exam-seasons/" + season).with(as("parent-1", "PARENT"))
            .contentType(MediaType.APPLICATION_JSON).content(both)).andExpect(status().isOk());
        start("EXAM").andExpect(jsonPath("$.questPhase").value("LEARNING"));
        assertThat(jdbc.sql("SELECT plan_from::text FROM learner.exam_subject ORDER BY subject").query(String.class)
            .list()).containsExactly("2026-12-16", "2027-02-14");
    }

    @Test
    void aQuestOfAFewStaticItemsIsNoLongerThanThey() throws Exception {
        jdbc.sql("INSERT INTO content.skill (code, title, grade) VALUES ('M.TEST.STATIC', 'Static only', 5)").update();
        UUID item = UUID.randomUUID();
        try {
            jdbc.sql("""
                    INSERT INTO content.item (id, version, skill_code, type, difficulty, body)
                    SELECT ?, 1, 'M.TEST.STATIC', type, 1, body FROM content.item
                    WHERE type = 'MCQ' AND body -> 'pools' @> '["PRACTICE"]'::jsonb LIMIT 1
                    """).param(item).update();
            jdbc.sql("""
                    INSERT INTO content.pack_item (pack_id, item_id, item_version)
                    SELECT id, ?, 1 FROM content.content_pack WHERE active
                    """).param(item).update();
            chapter("NCERT.TB5.C04", "MATHS", 4, List.of("M.TEST.STATIC", FACTS34));
            seedSkill(FACTS34, 1500, 100, 2, 0); // mastered, so only the static skill is left to learn
            created(subject("MATHS", "2026-12-26", "NCERT.TB5.C04"));
            String quest = startedBody("EXAM");
            assertThat(JsonPath.<Integer>read(quest, "$.itemCount")).isEqualTo(1);
            play(JsonPath.read(quest, "$.id"), 1);
            start("EXAM").andExpect(status().isConflict()); // done, not stuck
        } finally {
            jdbc.sql("DELETE FROM content.pack_item WHERE item_id = ?").param(item).update();
            jdbc.sql("DELETE FROM content.item WHERE id = ?").param(item).update();
            jdbc.sql("DELETE FROM content.chapter").update();
            jdbc.sql("DELETE FROM content.skill WHERE code = 'M.TEST.STATIC'").update();
        }
    }

    // ---- rewards ------------------------------------------------------------------------------------------

    @Test
    void theOnScheduleBonusIsPaidOnceWhenFourFifthsOfTheDaysAreDone() throws Exception {
        created(subject("MATHS", "2026-12-21", ONE)); // 5 days, so 4 quests
        List<Integer> bonuses = new ArrayList<>();
        for (int day = 0; day < 6; day++) {
            bonuses.add(oneItemQuest());
            nextDay();
        }
        assertThat(bonuses).containsExactly(0, 0, 0, 50, 0, 0);
        assertThat(jdbc.sql("SELECT points FROM learner.points_ledger WHERE reason = 'EXAM_ON_SCHEDULE'")
            .query(Integer.class).list()).containsExactly(50);
    }

    @Test
    void theEveQuestsLastAnswerJustAfterMidnightStillCounts() throws Exception {
        created(subject("MATHS", "2026-12-17", ONE));
        clock.now = Instant.parse("2026-12-16T20:59:00Z"); // 23:59 in Qatar
        beforeAnswer = () -> clock.now = Instant.parse("2026-12-16T21:01:00Z");
        assertThat(oneItemQuest()).isEqualTo(50);
    }

    @Test
    void theSameExamInANewSeasonPaysNoSecondBonus() throws Exception {
        String season = created(subject("MATHS", "2026-12-18", ONE)); // 2 days, so both quests
        assertThat(oneItemQuest()).isZero();
        nextDay();
        assertThat(oneItemQuest()).isEqualTo(50);
        mvc.perform(post("/api/v1/children/" + kidId + "/exam-seasons/" + season + "/archive")
            .with(as("parent-1", "PARENT"))).andExpect(status().isOk());
        clock.now = PointsTest.WEDNESDAY.minus(Duration.ofDays(1)); // a day without a quest, in a season made again
        created(subject("MATHS", "2026-12-18", ONE));
        assertThat(oneItemQuest()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM learner.exam_bonus").query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void theBonusNeedsEnoughDaysAndStaysInsideTheDailyCap() throws Exception {
        created(subject("MATHS", "2026-12-21", ONE));
        clock.now = clock.now.plus(Duration.ofDays(2)); // two days missed: 3 of 5 at most
        for (int day = 2; day < 6; day++) {
            assertThat(oneItemQuest()).isZero();
            nextDay();
        }
        created(subject("MATHS", "2026-12-23", ONE)); // the next day, a one-day plan
        String id = JsonPath.read(startedBody("EXAM"), "$.id");
        jdbc.sql("UPDATE learner.practice_session SET item_count = 1 WHERE id = ?::uuid").param(id).update();
        jdbc.sql("""
                INSERT INTO learner.points_ledger (id, child_sub, session_id, reason, points, awarded_at)
                VALUES (gen_random_uuid(), ?, ?::uuid, 'DAILY_MIX_COMPLETE', 180, ?)
                """).params(KID, id, Timestamp.from(clock.now)).update();
        play(id, 1);
        assertThat(jdbc.sql("SELECT points FROM learner.points_ledger WHERE reason = 'EXAM_ON_SCHEDULE'")
            .query(Integer.class).single()).isEqualTo(17); // 200 - 180 - the answer's 3
    }

    @Test
    void aChapterIsReadyOnceEverySkillIsMasteredAndStaysReady() throws Exception {
        created(subject("MATHS", "2026-12-26", ONE, TWO));
        String readyAt = "$.seasons[0].subjects[0].chapters[0].readyAt";
        seedSkill(FACTS34, 1500, 100, 2, 0);
        seedSkill(FACTS69, 1500, 100, 1, 2); // one right answer from passing its second review
        mvc.perform(get("/api/v1/me/exam-seasons").with(child(KID))).andExpect(jsonPath(readyAt).doesNotExist());

        String session = JsonPath.read(mvc.perform(post("/api/v1/sessions").with(child(KID))
                .contentType(MediaType.APPLICATION_JSON).content("{\"skillCode\":\"" + FACTS69 + "\"}"))
            .andReturn().getResponse().getContentAsString(), "$.id");
        play(session, 1);
        assertThat(jdbc.sql("SELECT chapter_code FROM learner.chapter_badge").query(String.class).list())
            .containsExactly(ONE);

        jdbc.sql("UPDATE learner.skill_mastery SET rusty = TRUE").update();
        mvc.perform(get("/api/v1/me/exam-seasons").with(child(KID)))
            .andExpect(jsonPath(readyAt).value("2026-12-16T07:00:00Z"))
            .andExpect(jsonPath("$.seasons[0].subjects[0].chapters[1].readyAt").doesNotExist());
    }

    // ---- arithmetic ---------------------------------------------------------------------------------------

    @Test
    void theLengthFollowsTheChildsPace() {
        assertThat(ExamQuest.itemCount(2, OptionalLong.empty())).isEqualTo(30);     // 20 min at 40 s
        assertThat(ExamQuest.itemCount(5, OptionalLong.empty())).isEqualTo(51);     // 30 min at 35 s
        assertThat(ExamQuest.itemCount(2, OptionalLong.of(50_000))).isEqualTo(20);
        assertThat(ExamQuest.itemCount(5, OptionalLong.of(50_000))).isEqualTo(30);
        assertThat(ExamQuest.itemCount(5, OptionalLong.of(2_000))).isEqualTo(60);
        assertThat(ExamQuest.itemCount(2, OptionalLong.of(600_000))).isEqualTo(10);
    }

    @Test
    void revisionIsTheLastDaysAndSharesAddUp() {
        assertThat(ExamPace.revisionDays(1)).isEqualTo(1);
        assertThat(ExamPace.revisionDays(10)).isEqualTo(3);
        assertThat(ExamPace.revisionDays(30)).isEqualTo(9);
        assertThat(ExamQuest.shares(10, new double[] {3, 1})).containsExactly(7, 3);
        assertThat(ExamQuest.shares(2, new double[] {5, 1, 1})).containsExactly(1, 1, 0);
        assertThat(ExamQuest.shares(51, new double[] {1, 1})).containsExactly(26, 25);
    }
}
