package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.AI_AY;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.as;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.child;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.pack.ContentPackImporter;
import org.scholarstride.scholarsprout.practice.BookMix.Scope;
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

/**
 * The Daily Mix of a child who follows a textbook (docs#122). Synthetic child-g5 on a synthetic book: C01 big addition and
 * subtraction, C02 one fraction skill, C03 angles (a Grade 4 skill), circles and that fraction skill again.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class BookMixTest {

    static final String KID = "child-g5";
    static final String COMPARE = "M.FRAC.COMPARE";
    static final List<String> FIRST = List.of("M.ADD.BIG", "M.SUB.BIG");
    static final List<String> LATER_ONLY = List.of("M.GEO.ANGLES", "M.GEO.CIRCLE");
    /** A Grade 5 skill no chapter of the book teaches. */
    static final String NOT_IN_BOOK = "M.MEAS.VOLUME";
    static final String C1 = "NCERT.TB5.C01";
    static final String C2 = "NCERT.TB5.C02";
    static final String C3 = "NCERT.TB5.C03";
    static final LocalDate DAY = LocalDate.of(2026, 12, 16);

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
    MovableClock clock;

    MockMvc mvc;
    String kidId;

    /** A started Mix: its turn-taking skills and what each slot plans. */
    record Mix(String id, List<String> skills, List<SlotPlan.Planned> slots) {
        List<String> practice() {
            return slots.stream().filter(s -> s != null && s.role() == SlotPlan.Role.PRACTICE)
                .map(SlotPlan.Planned::skillCode).toList();
        }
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
        chapter(C1, 1, FIRST);
        chapter(C2, 2, List.of(COMPARE));
        chapter(C3, 3, List.of("M.GEO.ANGLES", "M.GEO.CIRCLE", COMPARE));
    }

    /** Also afterwards: other test classes on this database do not know the new table and chapters. */
    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM learner.child_book").update();
        ExamQuestTest.TABLES.forEach(t -> jdbc.sql("DELETE FROM learner." + t).update());
        jdbc.sql("DELETE FROM content.chapter").update();
    }

    void chapter(String code, int number, List<String> skills) {
        jdbc.sql("""
                INSERT INTO content.chapter (code, book, grade, subject, number, title, edition, outcomes, offline_activities)
                VALUES (?, 'test-book', 5, 'MATHS', ?, 'A chapter', 'Test', '[{"id":"O1","text":"First"}]', '[]')
                """).params(code, number).update();
        skills.forEach(s -> jdbc.sql("""
                INSERT INTO content.chapter_skill (chapter_code, skill_code, outcomes) VALUES (?, ?, '["O1"]')
                """).params(code, s).update());
    }

    void follow(String current) throws Exception {
        String url = "/api/v1/children/" + kidId + "/books/MATHS";
        mvc.perform(put(url).with(as("parent-1", "PARENT")).contentType(MediaType.APPLICATION_JSON)
            .content("{\"publisher\":\"NCERT\",\"book\":\"Test Book\"}")).andExpect(status().isOk());
        if (current != null) {
            mvc.perform(put(url + "/current-chapter").with(as("parent-1", "PARENT"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"chapterCode\":\"" + current + "\"}"))
                .andExpect(status().isOk());
        }
    }

    /** Mastered now with a ten-day half-life, or Due when practised eleven days ago. */
    void mastered(String skill, int daysAgo) {
        jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, rating, attempts, last_practised_at,
                  half_life_days, review_passes, ever_mastered)
                VALUES (?, ?, 1500, 30, ?, 10, 3, TRUE)
                """).params(KID, skill, Timestamp.from(clock.now.minus(Duration.ofDays(daysAgo)))).update();
    }

    Mix mix() throws Exception {
        String body = mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\":\"DAILY_MIX\"}")).andExpect(status().isCreated())
            .andExpect(jsonPath("$.itemCount").value(30)).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");
        String plan = jdbc.sql("SELECT array_to_string(slot_plan, ',') AS p FROM learner.practice_session WHERE id = ?::uuid")
            .param(id).query((rs, i) -> String.valueOf(rs.getString("p"))).single();
        return new Mix(id, JsonPath.read(body, "$.skills"), "null".equals(plan) ? List.of()
            : Arrays.stream(plan.split(",", -1)).map(e -> SlotPlan.Planned.decode(e).orElse(null)).toList());
    }

    static long maths(List<String> skills) {
        return skills.stream().filter(s -> s.startsWith("M.")).count();
    }

    @Test
    void nothingThatOnlyLaterChaptersTeachOnAnyDay() throws Exception {
        follow(C2);
        assertThat(jdbc.sql("SELECT grade FROM content.skill WHERE code = ?").param(NOT_IN_BOOK).query(Integer.class)
            .single()).isEqualTo(5);
        for (int day = 0; day < 7; day++) {
            Mix mix = mix();
            assertThat(mix.practice()).hasSize(30).doesNotContainAnyElementsOf(LATER_ONLY).doesNotContain(NOT_IN_BOOK);
            assertThat(mix.skills()).doesNotContainAnyElementsOf(LATER_ONLY).doesNotContain(NOT_IN_BOOK);
            assertThat(mix.practice()).contains(COMPARE).containsAll(FIRST);
            clock.now = clock.now.plus(Duration.ofDays(1));
        }
    }

    @Test
    void aChapterWithOneSkillDoesNotFillTheMix() throws Exception {
        follow(C2);
        List<String> practice = mix().practice();
        assertThat(Collections.frequency(practice, COMPARE)).isEqualTo(ExamQuest.ITEMS_PER_SKILL);
        // The rest is earlier chapters, then lower grades: more than one skill each of those.
        assertThat(practice.stream().filter(s -> s.startsWith("M.")).distinct().count()).isGreaterThan(10);
    }

    @Test
    void theItemsServedAreThePlannedOnes() throws Exception {
        follow(C2);
        Mix mix = mix();
        mvc.perform(get("/api/v1/sessions/" + mix.id() + "/next").with(child(KID))).andExpect(status().isOk())
            .andExpect(jsonPath("$.skillCode").value(mix.practice().getFirst()))
            .andExpect(jsonPath("$.role").value("PRACTICE"));
    }

    @Test
    void masteredChaptersGiveWayToWhatIsLeft() throws Exception {
        follow(C2);
        FIRST.forEach(s -> mastered(s, 0));
        mastered(COMPARE, 0);
        assertThat(mix().practice()).hasSize(30).doesNotContain(COMPARE).doesNotContainAnyElementsOf(FIRST)
            .doesNotContainAnyElementsOf(LATER_ONLY);
    }

    @Test
    void withNoCurrentChapterAnySkillOfTheBook() throws Exception {
        follow(null);
        assertThat(mix().practice()).filteredOn(s -> s.startsWith("M.")).containsOnly("M.ADD.BIG", "M.SUB.BIG", COMPARE,
            "M.GEO.ANGLES", "M.GEO.CIRCLE");
    }

    @Test
    void anotherSubjectKeepsItsSkillsAndPlaces() throws Exception {
        follow(C2);
        List<String> practice = mix().practice();
        assertThat(practice).contains(AI_AY);
        assertThat(maths(practice)).isEqualTo(27); // English has 1 open skill here, so 3 places and no more (docs#172)
    }

    @Test
    void reviewsStillComeEvenFromALaterChapter() throws Exception {
        follow(C2);
        mastered("M.GEO.CIRCLE", 11);
        Mix mix = mix();
        assertThat(mix.slots()).filteredOn(s -> s.role() == SlotPlan.Role.REVIEW).hasSize(9)
            .allSatisfy(s -> assertThat(s.skillCode()).isEqualTo("M.GEO.CIRCLE"));
        assertThat(mix.practice()).hasSize(21).doesNotContainAnyElementsOf(LATER_ONLY);
    }

    @Test
    void aSubjectWithNothingNewLeftKeepsItsPlacesWithLearnedSkills() throws Exception {
        follow(C2);
        // Everything learned but later chapters' skills, a Grade 5 skill outside the book, and English.
        jdbc.sql("SELECT code FROM content.skill WHERE NOT retired AND grade <= 5 AND code LIKE 'M.%'")
            .query(String.class).list().stream().filter(s -> !LATER_ONLY.contains(s) && !s.equals(NOT_IN_BOOK))
            .forEach(s -> mastered(s, 0));
        List<String> practice = mix().practice();
        assertThat(practice).contains(AI_AY).doesNotContainAnyElementsOf(LATER_ONLY).doesNotContain(NOT_IN_BOOK);
        assertThat(maths(practice)).isGreaterThan(15);
    }

    @Test
    void placesLeftByAFinishedPowerUpTakeTurns() {
        List<String> plan = List.of("PRACTICE:M.A", "POWER_UP:*", "REVIEW:M.B", "POWER_UP:*", "PRACTICE:M.C", "POWER_UP:*");
        assertThat(List.of(SlotPlan.turn(plan, 1), SlotPlan.turn(plan, 3), SlotPlan.turn(plan, 5))).containsExactly(0, 1, 2);
        // With turn-taking slots, as before.
        assertThat(SlotPlan.turn(List.of("", "POWER_UP:*", "", "POWER_UP:*"), 3)).isEqualTo(2);
    }

    @Test
    void focusSkillsGoBeforeTheBook() throws Exception {
        follow(C2);
        mvc.perform(put("/api/v1/admin/children/" + KID + "/focus-skills").with(as("admin-1", "ADMIN"))
            .contentType(MediaType.APPLICATION_JSON).content("{\"skillCodes\":[\"M.GEO.CIRCLE\"]}"))
            .andExpect(status().isOk());
        assertThat(mix().skills()).containsExactly("M.GEO.CIRCLE");
    }

    @Test
    void withNoBookEverySkillMayCome() throws Exception {
        Mix mix = mix();
        assertThat(mix.practice()).hasSize(30);
        assertThat(maths(mix.practice())).isEqualTo(27);
        assertThat(mix.skills()).containsExactlyInAnyOrderElementsOf(DailyMixTest.G5_SKILLS);
    }

    // ---- the rule on its own ------------------------------------------------------------------------------

    @Test
    void theCurrentChapterTakesAtMostHalf() {
        List<String> current = List.of("M.C1", "M.C2", "M.C3", "M.C4", "M.C5");
        Scope scope = new Scope(Set.copyOf(current), Set.of("M.E1"), Set.of("M.L1"));
        List<String> skills = List.of("M.C1", "M.C2", "M.C3", "M.C4", "M.C5", "M.E1", "M.L1");
        for (int places = 1; places <= 30; places++) {
            List<String> picked = BookMix.pick(places, skills, scope, DAY, s -> 99);
            assertThat(picked).hasSize(places);
            assertThat(picked.stream().filter(current::contains).count()).isEqualTo(places == 1 ? 1 : places / 2);
        }
    }

    @Test
    void earlierChaptersComeBeforeLowerGrades() {
        Scope scope = new Scope(Set.of("M.C1"), Set.of("M.E1", "M.E2", "M.E3"), Set.of("M.L1", "M.L2"));
        List<String> skills = List.of("M.C1", "M.E1", "M.E2", "M.E3", "M.L1", "M.L2");
        assertThat(BookMix.pick(6, skills, scope, DAY, s -> 99)).containsOnlyOnce("M.E1", "M.E2", "M.E3")
            .doesNotContain("M.L1", "M.L2");
        assertThat(BookMix.pick(8, skills, scope, DAY, s -> 99)).containsOnlyOnce("M.E1", "M.E2", "M.E3", "M.L1", "M.L2");
    }

    @Test
    void theCurrentChapterFillsTheSubjectOnlyWhenNothingElseIsOpen() {
        Scope scope = new Scope(Set.of("M.C1"), Set.of("M.E1"), Set.of());
        assertThat(BookMix.pick(4, List.of("M.C1"), scope, DAY, s -> 99)).containsOnly("M.C1").hasSize(4);
        assertThat(BookMix.pick(4, List.of("M.E1"), scope, DAY, s -> 99)).containsOnly("M.E1").hasSize(4);
    }

    @Test
    void aSubjectWithNothingAllowedGivesItsPlacesToTheOthers() {
        Map<String, Scope> scopes = Map.of("MATHS", new Scope(Set.of(), Set.of(), Set.of()));
        assertThat(BookMix.fill(5, List.of("E.A"), scopes, MixSharesTest.DEFAULT, DAY, s -> 99)).hasSize(5).containsOnly("E.A");
        assertThat(BookMix.fill(0, List.of("E.A"), scopes, MixSharesTest.DEFAULT, DAY, s -> 99)).isEmpty();
    }
}
