package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.AI_AY;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.MUL;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.as;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.assertNoAnswers;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.child;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.knownWrong;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.rightResponse;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.pack.ContentPackImporter;
import org.scholarstride.scholarsprout.points.Points;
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
 * Daily Mix v1 (docs#16) through the real endpoints. Synthetic children: child-g2 (Grade 2) and child-g5 (Grade 5).
 * In the test pack, ai/ay (Grade 2) and times tables 6–9 (Grade 3) are the only playable skills.
 * Calendar rules run on the settable clock of {@link PointsTest}; Asia/Qatar is UTC+3 all year.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class DailyMixTest {

    static final String G2 = "child-g2";
    static final String G5 = "child-g5";
    static final String G3 = "child-g3";
    /**
     * Every playable skill up to Grade 2 on content-v0.2.0, in Daily Mix order (by code): ai/ay spelling and the
     * Grade 2 chapter skills generated since docs#59 (M.NUM.ORDINAL, M.TIME.DURATION, M.MEAS.NONSTD,
     * M.MEAS.CAPNONSTD and M.GEO.DIRECTIONS are not in that pack), and M.MEAS.LEN, M.GEO.COMPOSE and M.ALG.MISSING since
     * docs#60.
     * More than a Junior Mix has items.
     */
    static final List<String> G2_SKILLS = List.of(PracticeSessionTest.AI_AY, "M.ADD.2D", "M.ADD.2D.CARRY",
        "M.ADD.MENTAL", "M.ADDSUB.MISSING", "M.ADDSUB.WORD1", "M.ALG.GROW", "M.ALG.MISSING", "M.ALG.REPEAT", "M.DATA.PICTO",
        "M.DATA.SORT", "M.DIV.CONCEPT", "M.GEO.COMPOSE", "M.GEO.LINES", "M.GEO.SHAPES2D", "M.GEO.SHAPES3D", "M.MEAS.COMPARE",
        "M.MEAS.LEN", "M.MONEY.BILLS", "M.MONEY.COUNT", "M.MUL.CONCEPT", "M.NUM.COMPARE100", "M.NUM.EVENODD", "M.NUM.PV100",
        "M.NUM.SKIP", "M.SUB.2D", "M.SUB.2D.BORROW", "M.TIME.CALENDAR", "M.TIME.HOUR");
    /**
     * Every playable skill up to Grade 5 on content-v0.2.0, in Daily Mix order (by code), with the measurement, time,
     * multiplication, division, factors, primes, fractions, data, shape and number-sentence skills generated since docs#60
     * and the decimal, decimal money, lakhs, degrees and volume skills (M.FRAC.IMPROPER, M.NUM.PERCENT and M.MEAS.TEMP are
     * newer than this pack).
     */
    static final List<String> G5_SKILLS = List.of(PracticeSessionTest.AI_AY, "M.ADD.2D", "M.ADD.2D.CARRY",
        "M.ADD.BIG", "M.ADD.MENTAL", "M.ADDSUB.MISSING", "M.ADDSUB.WORD1", "M.ADDSUB.WORD2", "M.ALG.GROW",
        "M.ALG.MISSING", "M.ALG.REPEAT", "M.DATA.BAR", "M.DATA.INTERPRET", "M.DATA.PICTO", "M.DATA.SORT", "M.DEC.ADDSUB",
        "M.DEC.COMPARE", "M.DEC.TENTHS", "M.DIV.2D", "M.DIV.CONCEPT", "M.DIV.FACTS", "M.DIV.LONG",
        "M.DIV.REMAINDER", "M.ENR.PRIMES", "M.FRAC.ADDLIKE", "M.FRAC.COMPARE", "M.FRAC.EQUIV", "M.GEO.ANGLEMEASURE",
        "M.GEO.ANGLES", "M.GEO.CIRCLE",
        "M.GEO.COMPOSE", "M.GEO.LINES", "M.GEO.MAPS", "M.GEO.NETS", "M.GEO.SHAPES2D", "M.GEO.SHAPES3D", "M.GEO.SYMMETRY", "M.MEAS.AREA",
        "M.MEAS.CAPACITY", "M.MEAS.COMPARE", "M.MEAS.CONVERT", "M.MEAS.LEN", "M.MEAS.PERIM", "M.MEAS.VOLUME", "M.MEAS.WEIGHT",
        "M.MONEY.BILLS", "M.MONEY.COUNT", "M.MONEY.DEC", "M.MUL.2D1D", "M.MUL.2D2D", "M.MUL.BY10-100", "M.MUL.CONCEPT",
        "M.MUL.FACTS.2-5-10", "M.MUL.FACTS.3-4", PracticeSessionTest.MUL, "M.MULDIV.WORD", "M.NUM.COMPARE100",
        "M.NUM.DIVRULES", "M.NUM.ESTIMATE", "M.NUM.EVENODD", "M.NUM.FACTORS", "M.NUM.LARGE", "M.NUM.PV100", "M.NUM.PV10K",
        "M.NUM.ROUND", "M.NUM.SKIP", "M.SUB.2D", "M.SUB.2D.BORROW", "M.SUB.BIG", "M.TIME.CALENDAR", "M.TIME.ELAPSED",
        "M.TIME.HOUR");
    /** Wednesday 2026-12-16, 23:50 in Doha. */
    static final Instant LATE_WEDNESDAY = Instant.parse("2026-12-16T20:50:00Z");
    /** Thursday 2026-12-17, 00:05 in Doha: the next Asia/Qatar day, though still Wednesday in UTC. */
    static final Instant EARLY_THURSDAY = Instant.parse("2026-12-16T21:05:00Z");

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
        jdbc.sql("DELETE FROM learner.focus_skill").update();
        jdbc.sql("DELETE FROM learner.points_ledger").update();
        jdbc.sql("DELETE FROM learner.points_guard").update();
        jdbc.sql("DELETE FROM learner.attempt").update();
        jdbc.sql("DELETE FROM learner.practice_session").update();
        jdbc.sql("DELETE FROM learner.skill_level").update();
        jdbc.sql("DELETE FROM learner.child_profile").update();
        jdbc.sql("""
            INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade) VALUES
              (gen_random_uuid(), 'child-g2', 'parent-1', 2),
              (gen_random_uuid(), 'child-g5', 'parent-1', 5)
            """).update();
    }

    // ---- helpers ------------------------------------------------------------------------------------------

    /**
     * What a first Mix serves on a day (docs#172): the one English skill 3 times, spread over today's first Maths skills.
     */
    List<String> served(List<String> skills, int items) {
        List<String> maths = today(skills.stream().filter(s -> !s.equals(AI_AY)).toList()).subList(0, items - 3);
        return BookMix.spread(List.of(List.of(AI_AY, AI_AY, AI_AY), maths));
    }

    /** The turn-taking order on the test clock's Asia/Qatar day (docs#76). */
    List<String> today(List<String> skills) {
        return DailyMix.rotatedForDay(skills, LocalDate.ofInstant(clock.now, Points.ZONE));
    }

    ResultActions startMixAs(String sub, String body) throws Exception {
        return mvc.perform(post("/api/v1/sessions").with(child(sub)).contentType(MediaType.APPLICATION_JSON)
            .content(body));
    }

    /** Starts a Mix and returns the response body. */
    String startMix(String sub) throws Exception {
        String body = startMixAs(sub, "{\"kind\":\"DAILY_MIX\"}").andExpect(status().isCreated())
            .andExpect(jsonPath("$.kind").value("DAILY_MIX"))
            .andExpect(jsonPath("$.skillCode").doesNotExist())
            .andReturn().getResponse().getContentAsString();
        // A skill answered wrong twice in a row before opens with its hint shown (docs#14); that is no answer.
        assertNoAnswers(body.replaceAll("\"hint\":\"[^\"]*\"", ""));
        return body;
    }

    PracticeItem current(String sessionId) {
        Map<String, Object> row = jdbc.sql("""
                SELECT current_item::text AS item, current_skill_code FROM learner.practice_session WHERE id = ?::uuid
                """).param(sessionId).query().singleRow();
        return items.build(json.readValue((String) row.get("item"), ItemRef.class),
            (String) row.get("current_skill_code"));
    }

    /** Serves and answers {@code count} items (5 s each, alternately right and wrong); returns their skills. */
    List<String> play(String sub, String sessionId, int count) throws Exception {
        return play(sub, sessionId, count, null);
    }

    /** As {@link #play(String, String, int)}; {@code allRight} true or false answers every item that way. */
    List<String> play(String sub, String sessionId, int count, Boolean allRight) throws Exception {
        List<String> skills = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String served = mvc.perform(get("/api/v1/sessions/" + sessionId + "/next").with(child(sub)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            // Two wrong in a row on a skill opens its next item with the hint shown (docs#14); that is no answer.
            assertNoAnswers(served.replaceAll("\"hint\":\"[^\"]*\"", ""));
            skills.add(JsonPath.read(served, "$.skillCode"));
            jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - interval '5 seconds' WHERE id = ?::uuid")
                .param(sessionId).update();
            PracticeItem item = current(sessionId);
            assertThat(item.skillCode()).isEqualTo(skills.getLast());
            mvc.perform(post("/api/v1/sessions/" + sessionId + "/attempts").with(child(sub))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("attemptId", UUID.randomUUID().toString(),
                        "slot", (Integer) JsonPath.read(served, "$.slot"),
                        "response", (allRight == null ? i % 2 == 0 : allRight) ? rightResponse(item)
                            : knownWrong(item).getKey()))))
                .andExpect(status().isOk());
        }
        return skills;
    }

    /** Starts a Mix, answers all its items and finishes it; returns the summary. */
    String completeMix(String sub) throws Exception {
        return completeMix(sub, null);
    }

    String completeMix(String sub, Boolean allRight) throws Exception {
        String started = startMix(sub);
        String id = JsonPath.read(started, "$.id");
        int count = JsonPath.read(started, "$.itemCount");
        play(sub, id, count, allRight);
        mvc.perform(get("/api/v1/sessions/" + id + "/next").with(child(sub))).andExpect(status().isNoContent());
        return finish(sub, id);
    }

    String finish(String sub, String id) throws Exception {
        return mvc.perform(post("/api/v1/sessions/" + id + "/finish").with(child(sub)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    ResultActions setFocus(String sub, String body) throws Exception {
        return mvc.perform(put("/api/v1/admin/children/" + sub + "/focus-skills").with(as("admin-1", "ADMIN"))
            .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    long bonusRows() {
        return jdbc.sql("SELECT count(*) FROM learner.points_ledger WHERE reason = 'DAILY_MIX_COMPLETE'")
            .query(Long.class).single();
    }

    // ---- composition --------------------------------------------------------------------------------------

    @Test
    void grade2ChildGetsPlayableGrade2SkillsTakingTurnsInFifteenItems() throws Exception {
        String started = startMix(G2);
        List<String> order = today(G2_SKILLS);
        assertThat((List<String>) JsonPath.read(started, "$.skills")).containsExactlyElementsOf(order);
        assertThat((Integer) JsonPath.read(started, "$.itemCount")).isEqualTo(DailyMix.JUNIOR_ITEMS);
        List<String> skills = play(G2, JsonPath.read(started, "$.id"), DailyMix.JUNIOR_ITEMS);
        assertThat(skills).containsExactlyElementsOf(served(G2_SKILLS, DailyMix.JUNIOR_ITEMS));
    }

    @Test
    void grade5ChildGetsTodaysFirstMathsSkillsOnceEachAndEnglish() throws Exception {
        // The times-table prerequisites (docs#32) are generated, so they are playable on any pack (Grade 3 skills).
        String started = startMix(G5);
        List<String> order = today(G5_SKILLS);
        assertThat((List<String>) JsonPath.read(started, "$.skills")).containsExactlyElementsOf(order);
        assertThat((Integer) JsonPath.read(started, "$.itemCount")).isEqualTo(DailyMix.EXPLORER_ITEMS);
        // More skills than items since docs#60: today's first 27 Maths skills once each, in order; the rotation (docs#76)
        // starts the next day one skill further, so every skill gets turns.
        assertThat(G5_SKILLS.size()).isGreaterThan(DailyMix.EXPLORER_ITEMS);
        List<String> skills = play(G5, JsonPath.read(started, "$.id"), DailyMix.EXPLORER_ITEMS);
        List<String> served = served(G5_SKILLS, DailyMix.EXPLORER_ITEMS);
        assertThat(skills).containsExactlyElementsOf(served);
        // Each item's skill keeps its own working level and guardrail rows.
        List<String> sorted = served.stream().distinct().sorted().toList();
        assertThat(jdbc.sql("SELECT skill_code FROM learner.skill_level WHERE child_sub = ? ORDER BY skill_code")
            .param(G5).query(String.class).list()).containsExactlyElementsOf(sorted);
        assertThat(jdbc.sql("SELECT DISTINCT skill_code FROM learner.attempt ORDER BY skill_code")
            .query(String.class).list()).containsExactlyElementsOf(sorted);
    }

    @Test
    void theTurnsStartOneSkillFurtherEachAsiaQatarDay() {
        List<String> abc = List.of("A", "B", "C");
        LocalDate day = LocalDate.of(2026, 12, 18); // epoch day 20805, 20805 mod 3 = 0
        assertThat(DailyMix.rotatedForDay(abc, day)).containsExactly("A", "B", "C");
        assertThat(DailyMix.rotatedForDay(abc, day.plusDays(1))).containsExactly("B", "C", "A");
        assertThat(DailyMix.rotatedForDay(abc, day.plusDays(2))).containsExactly("C", "A", "B");
        assertThat(DailyMix.rotatedForDay(abc, day.plusDays(3))).containsExactly("A", "B", "C");
        assertThat(DailyMix.rotatedForDay(List.of("A"), day.plusDays(1))).containsExactly("A");
        assertThat(DailyMix.rotatedForDay(List.of(), day)).isEmpty();
    }

    @Test
    void sameDaySameOrderAndTheNextAsiaQatarDayMovesOn() throws Exception {
        clock.now = LATE_WEDNESDAY;
        List<String> wednesday = JsonPath.read(startMix(G2), "$.skills");
        clock.now = LATE_WEDNESDAY.plusSeconds(9 * 60); // 23:59 Doha
        assertThat((List<String>) JsonPath.read(startMix(G2), "$.skills")).containsExactlyElementsOf(wednesday);
        clock.now = EARLY_THURSDAY;
        List<String> thursday = JsonPath.read(startMix(G2), "$.skills");
        assertThat(thursday.getFirst()).isEqualTo(wednesday.get(1));
        assertThat(thursday).containsExactlyInAnyOrderElementsOf(wednesday);
    }

    @Test
    void everySkillOfAListLongerThanTheMixIsServedOverConsecutiveDays() throws Exception {
        // docs#76: a Grade 3 child (Junior, 15 items) has more open skills than turns. Sorted from the first skill
        // every day, the last ones by code would never get a turn while all of them stay open.
        jdbc.sql("INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade) VALUES "
            + "(gen_random_uuid(), ?, 'parent-1', 3)").param(G3).update();
        List<String> open = null;
        Set<String> served = new java.util.HashSet<>();
        int maths = DailyMix.JUNIOR_ITEMS - 3; // English has one skill here, 3 of the places (docs#172)
        for (int d = 0; open == null || d <= open.size() - 1 - maths; d++) {
            clock.now = PointsTest.WEDNESDAY.plus(java.time.Duration.ofDays(d));
            // Only the rotation is under test: over this many days, skills played early would come due for
            // review and leave the turn-taking list, so each day starts with no mastery yet; and every answer is
            // right, so no Power-up takes a turn.
            jdbc.sql("DELETE FROM learner.skill_mastery WHERE child_sub = ?").param(G3).update();
            String started = startMix(G3);
            List<String> skills = JsonPath.read(started, "$.skills");
            if (open == null) {
                open = skills;
                assertThat(open).hasSizeGreaterThan(DailyMix.JUNIOR_ITEMS);
            }
            assertThat(skills).containsExactlyInAnyOrderElementsOf(open);
            String id = JsonPath.read(started, "$.id");
            assertThat((Integer) JsonPath.read(started, "$.itemCount")).isEqualTo(DailyMix.JUNIOR_ITEMS);
            List<String> played = play(G3, id, DailyMix.JUNIOR_ITEMS, true);
            finish(G3, id);
            if (d == 0) {
                assertThat(Set.copyOf(played)).hasSize(maths + 1); // someone missed out on day one
            }
            served.addAll(played);
        }
        assertThat(served).containsExactlyInAnyOrderElementsOf(open);
    }

    @Test
    void skillSessionsStillWorkAndSayTheirKind() throws Exception {
        startMixAs(G5, "{\"skillCode\":\"" + MUL + "\"}").andExpect(status().isCreated())
            .andExpect(jsonPath("$.kind").value("SKILL")).andExpect(jsonPath("$.skillCode").value(MUL))
            .andExpect(jsonPath("$.itemCount").doesNotExist());
        String id = JsonPath.read(startMixAs(G5, "{\"kind\":\"SKILL\",\"skillCode\":\"" + MUL + "\"}")
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        play(G5, id, 2);
        mvc.perform(post("/api/v1/sessions/" + id + "/finish").with(child(G5)))
            .andExpect(jsonPath("$.kind").value("SKILL")).andExpect(jsonPath("$.skillCode").value(MUL))
            .andExpect(jsonPath("$.complete").doesNotExist()).andExpect(jsonPath("$.bonusPoints").value(0));
    }

    @Test
    void badStartRequestsAreRefused() throws Exception {
        startMixAs(G5, "{\"kind\":\"DAILY_MIX\",\"skillCode\":\"" + MUL + "\"}").andExpect(status().isBadRequest());
        startMixAs(G5, "{\"kind\":\"SKILL\"}").andExpect(status().isBadRequest());
        startMixAs(G5, "{}").andExpect(status().isBadRequest());
        startMixAs(G5, "{\"kind\":\"WEEKLY\"}").andExpect(status().isBadRequest());
        startMixAs("child-nobody", "{\"kind\":\"DAILY_MIX\"}").andExpect(status().isNotFound());
    }

    // ---- focus skills -------------------------------------------------------------------------------------

    @Test
    void focusSkillsAreUsedThenCleared() throws Exception {
        mvc.perform(get("/api/v1/admin/children/" + G5 + "/focus-skills").with(as("admin-1", "ADMIN")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.skillCodes").isEmpty());
        setFocus(G5, "{\"skillCodes\":[\"" + MUL + "\",\"" + MUL + "\"]}").andExpect(status().isOk())
            .andExpect(jsonPath("$.skillCodes").value(org.hamcrest.Matchers.contains(MUL)));
        mvc.perform(get("/api/v1/admin/children/" + G5 + "/focus-skills").with(as("admin-1", "ADMIN")))
            .andExpect(jsonPath("$.skillCodes").value(org.hamcrest.Matchers.contains(MUL)));
        assertThat(jdbc.sql("SELECT set_by FROM learner.focus_skill").query(String.class).single()).isEqualTo("admin-1");

        String started = startMix(G5);
        assertThat((List<String>) JsonPath.read(started, "$.skills")).containsExactly(MUL);
        assertThat(Set.copyOf(play(G5, JsonPath.read(started, "$.id"), 6))).containsExactly(MUL);

        setFocus(G5, "{\"skillCodes\":[]}").andExpect(status().isOk()).andExpect(jsonPath("$.skillCodes").isEmpty());
        assertThat((List<String>) JsonPath.read(startMix(G5), "$.skills")).containsExactlyElementsOf(today(G5_SKILLS));
    }

    @Test
    void focusSkillsMustExistBeActiveInGradeAndPlayable() throws Exception {
        setFocus(G2, "{\"skillCodes\":[\"" + AI_AY + "\"]}").andExpect(status().isOk());
        for (String code : List.of("X.NO.SUCH", "M.MUL.FACTS.2-5" /* retired */, MUL /* Grade 3 > 2 */,
            "E.SPELL.CK_K" /* no generator, no items */)) {
            setFocus(G2, "{\"skillCodes\":[\"" + AI_AY + "\",\"" + code + "\"]}").andExpect(status().isBadRequest());
        }
        // A refused list changes nothing.
        assertThat(jdbc.sql("SELECT skill_code FROM learner.focus_skill WHERE child_sub = ?").param(G2)
            .query(String.class).list()).containsExactly(AI_AY);
        setFocus(G2, "{}").andExpect(status().isBadRequest());
        setFocus(G2, "{\"skillCodes\":[\"\"]}").andExpect(status().isBadRequest());
        setFocus("child-nobody", "{\"skillCodes\":[]}").andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/admin/children/child-nobody/focus-skills").with(as("admin-1", "ADMIN")))
            .andExpect(status().isNotFound());
    }

    @Test
    void onlyAnAdminSeesOrSetsFocusSkills() throws Exception {
        for (String role : List.of("PARENT", "STUDENT")) {
            mvc.perform(put("/api/v1/admin/children/" + G5 + "/focus-skills").with(as("someone", role))
                    .contentType(MediaType.APPLICATION_JSON).content("{\"skillCodes\":[\"" + MUL + "\"]}"))
                .andExpect(status().isForbidden());
            mvc.perform(get("/api/v1/admin/children/" + G5 + "/focus-skills").with(as("someone", role)))
                .andExpect(status().isForbidden());
        }
        assertThat(jdbc.sql("SELECT count(*) FROM learner.focus_skill").query(Long.class).single()).isZero();
    }

    // ---- completion and the bonus -------------------------------------------------------------------------

    @Test
    void completingTheMixEarnsThirtyOnceADay() throws Exception {
        String first = completeMix(G2);
        assertThat((Boolean) JsonPath.read(first, "$.complete")).isTrue();
        assertThat((Integer) JsonPath.read(first, "$.attempts")).isEqualTo(DailyMix.JUNIOR_ITEMS);
        assertThat((Integer) JsonPath.read(first, "$.bonusPoints")).isEqualTo(30);
        String id = JsonPath.read(first, "$.id");
        assertThat(jdbc.sql("""
                SELECT reason || ':' || points FROM learner.points_ledger WHERE session_id = ?::uuid
                  AND attempt_id IS NULL
                """).param(id).query(String.class).single()).isEqualTo("DAILY_MIX_COMPLETE:30");
        // Finishing again changes nothing.
        assertThat((Integer) JsonPath.read(finish(G2, id), "$.bonusPoints")).isEqualTo(30);

        String second = completeMix(G2);
        assertThat((Boolean) JsonPath.read(second, "$.complete")).isTrue();
        assertThat((Integer) JsonPath.read(second, "$.bonusPoints")).isZero();
        assertThat(bonusRows()).isEqualTo(1);
    }

    @Test
    void finishingEarlyEarnsNoBonusAndTheDayStaysOpen() throws Exception {
        String started = startMix(G2);
        String id = JsonPath.read(started, "$.id");
        play(G2, id, DailyMix.JUNIOR_ITEMS - 1);
        String summary = finish(G2, id);
        assertThat((Boolean) JsonPath.read(summary, "$.complete")).isFalse();
        assertThat((Integer) JsonPath.read(summary, "$.bonusPoints")).isZero();
        assertThat(bonusRows()).isZero();
        assertThat((Integer) JsonPath.read(completeMix(G2), "$.bonusPoints")).isEqualTo(30);
    }

    @Test
    void theBonusComesBackOnTheNextAsiaQatarDay() throws Exception {
        clock.now = LATE_WEDNESDAY;
        assertThat((Integer) JsonPath.read(completeMix(G5), "$.bonusPoints")).isEqualTo(30);
        clock.now = LATE_WEDNESDAY.plusSeconds(9 * 60); // 23:59 Doha
        assertThat((Integer) JsonPath.read(completeMix(G5), "$.bonusPoints")).isZero();
        clock.now = EARLY_THURSDAY;
        assertThat((Integer) JsonPath.read(completeMix(G5), "$.bonusPoints")).isEqualTo(30);
        assertThat(bonusRows()).isEqualTo(2);
    }

    @Test
    void theBonusIsCutByTheDailyCap() throws Exception {
        // 190 points earned earlier today: one real answer in a SKILL session, its ledger row raised to 190.
        String other = JsonPath.read(startMixAs(G2, "{\"skillCode\":\"" + AI_AY + "\"}")
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        play(G2, other, 1, true);
        jdbc.sql("UPDATE learner.points_ledger SET points = 190").update();

        String summary = completeMix(G2, false); // every Mix answer wrong: only the bonus earns
        assertThat((Integer) JsonPath.read(summary, "$.pointsAwarded")).isZero();
        assertThat((Integer) JsonPath.read(summary, "$.bonusPoints")).isEqualTo(10);
        assertThat(jdbc.sql("SELECT sum(points) FROM learner.points_ledger").query(Integer.class).single())
            .isEqualTo(200);
    }
}
