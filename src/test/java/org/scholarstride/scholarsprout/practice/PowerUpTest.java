package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.as;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.child;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.knownWrong;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.rightResponse;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.json.JsonMapper;

/**
 * Root-cause search and Power-ups (docs#37) through the real endpoints on content-v0.3.0. Synthetic child-g5
 * (Grade 5): the pilot weakness is forced by showing 7×8 and 8×7 (the test swaps the served item for that fact, as
 * if the generator had drawn it) and answering wrong.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class PowerUpTest {

    static final String KID = "child-g5";
    static final String MUL = "M.MUL.FACTS.6-9";
    static final String FACTS34 = "M.MUL.FACTS.3-4";
    static final String FACTS2510 = "M.MUL.FACTS.2-5-10";

    @DynamicPropertySource
    static void packFolder(DynamicPropertyRegistry registry) {
        registry.add("scholarsprout.content.source", () -> "local");
        registry.add("scholarsprout.content.local-dir", PrerequisiteSkillsTest.PACKS::toString);
        registry.add("scholarsprout.content.media-local-dir", PrerequisiteSkillsTest.MEDIA::toString);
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

    MockMvc mvc;

    /** One answered item: what the server served and what the child saw. */
    record Played(String skill, String role, String atom, boolean hintShown) {
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        importer.importPack("content-v0.3.0");
        for (String table : List.of("power_up", "placement", "skill_mastery", "atom_mastery", "points_ledger",
            "points_guard", "attempt", "practice_session", "skill_level", "focus_skill", "child_profile")) {
            jdbc.sql("DELETE FROM learner." + table).update();
        }
        jdbc.sql("INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade) VALUES (gen_random_uuid(), ?, 'parent-1', 5)")
            .param(KID).update();
    }

    String start(String body) throws Exception {
        String res = mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
            .content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(res, "$.id");
    }

    /**
     * Serves the next item; when {@code forceAtom} is set, swaps it for that fact of the current skill. Answers it
     * after 4 seconds, right when {@code right} accepts what was played.
     */
    Played answer(String session, String forceAtom, Predicate<Played> right) throws Exception {
        String body = mvc.perform(get("/api/v1/sessions/" + session + "/next").with(child(KID)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int slot = JsonPath.read(body, "$.slot");
        String role = JsonPath.read(body, "$.role");
        boolean hint = body.contains("\"hint\"");
        Map<String, Object> row = jdbc.sql("""
                SELECT current_item::text AS item, current_skill_code FROM learner.practice_session WHERE id = ?::uuid
                """).param(session).query().singleRow();
        String skill = (String) row.get("current_skill_code");
        ItemRef ref = json.readValue((String) row.get("item"), ItemRef.class);
        if (forceAtom != null) {
            ref = items.refForAtom(KID, UUID.fromString(session), skill, slot, 3, forceAtom).orElseThrow();
            jdbc.sql("UPDATE learner.practice_session SET current_item = ?::jsonb WHERE id = ?::uuid")
                .params(json.writeValueAsString(ref), session).update();
        }
        jdbc.sql("UPDATE learner.practice_session SET current_served_at = now() - interval '4 seconds' WHERE id = ?::uuid")
            .param(session).update();
        PracticeItem item = items.build(ref, skill);
        Played played = new Played(skill, role, item.atom(), hint);
        mvc.perform(post("/api/v1/sessions/" + session + "/attempts").with(child(KID))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("attemptId", UUID.randomUUID().toString(), "slot", slot,
                    "response", right.test(played) ? rightResponse(item) : knownWrong(item).getKey()))))
            .andExpect(status().isOk());
        return played;
    }

    /** Plays a whole Daily Mix; Power-up items are answered by {@code powerUpRight}, the rest right. */
    List<Played> playMix(Predicate<Played> powerUpRight) throws Exception {
        String res = mvc.perform(post("/api/v1/sessions").with(child(KID)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"kind\":\"DAILY_MIX\"}")).andExpect(status().isCreated()).andReturn().getResponse()
            .getContentAsString();
        String mix = JsonPath.read(res, "$.id");
        int count = JsonPath.read(res, "$.itemCount");
        List<Played> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(answer(mix, null, p -> !"POWER_UP".equals(p.role()) || powerUpRight.test(p)));
        }
        long powerUps = out.stream().filter(p -> "POWER_UP".equals(p.role())).count();
        assertThat(powerUps * 100).as("Power-up share of the Mix").isLessThanOrEqualTo(30L * count);
        return out;
    }

    Map<String, Object> powerUp() {
        return jdbc.sql("""
                SELECT status, trigger, root_skill, array_to_string(focus_atoms, ',') AS focus,
                  array_to_string(chain, ',') AS chain, probe_skill, parent_text
                FROM learner.power_up WHERE child_sub = ? ORDER BY created_at DESC LIMIT 1
                """).param(KID).query().singleRow();
    }

    String mine() throws Exception {
        return mvc.perform(get("/api/v1/me/powerups").with(child(KID))).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
    }

    /** The Grade 5 child gets 7×8 and 8×7 wrong, 8 answers in a row, in 6-9 practice. */
    void forceTheWeakness() throws Exception {
        String session = start("{\"skillCode\":\"" + MUL + "\"}");
        for (int i = 0; i < PowerUps.TRIGGER_WINDOW; i++) {
            assertThat(jdbc.sql("SELECT count(*) FROM learner.power_up").query(Long.class).single())
                .as("no Power-up before the 8th answer").isZero();
            answer(session, i % 2 == 0 ? "7x8" : "8x7", p -> false);
        }
    }

    @Test
    void aForcedWeaknessOn7x8GetsAPowerUpOnThoseAtomsThenOn3x4ThenItCloses() throws Exception {
        assertThat((List<Object>) JsonPath.read(mine(), "$.powerUps")).isEmpty();
        forceTheWeakness();
        assertThat(powerUp()).containsEntry("status", "ACTIVE").containsEntry("trigger", "LOW_ACCURACY")
            .containsEntry("root_skill", MUL).containsEntry("chain", MUL);
        assertThat(((String) powerUp().get("focus")).split(",")).containsExactlyInAnyOrder("7x8", "8x7");
        String body = mine();
        assertThat((List<String>) JsonPath.read(body, "$.powerUps[*].status")).containsExactly("ACTIVE");
        String message = JsonPath.read(body, "$.powerUps[0].message");
        assertThat(message).contains("7×8").contains("8×7").doesNotContain("M.MUL").doesNotContainIgnoringCase("grade");

        // Mix 1: 9 of 30 items are Power-up items on those atoms, the first with its hint; answered wrong.
        List<Played> mix1 = playMix(p -> false);
        List<Played> pu1 = mix1.stream().filter(p -> "POWER_UP".equals(p.role())).toList();
        assertThat(pu1).hasSize(9).allSatisfy(p -> {
            assertThat(p.skill()).isEqualTo(MUL);
            assertThat(p.atom()).isIn("7x8", "8x7");
        });
        assertThat(pu1.getFirst().hintShown()).isTrue();
        assertThat(powerUp()).containsEntry("root_skill", MUL);

        // Mix 2: the atoms did not confirm within 10 Power-up answers, so the next prerequisite, 3-4, is tried.
        List<Played> mix2 = playMix(p -> false);
        assertThat(powerUp()).containsEntry("status", "ACTIVE").containsEntry("root_skill", FACTS34)
            .containsEntry("chain", FACTS34 + "," + MUL);
        assertThat(mix2.stream().filter(p -> "POWER_UP".equals(p.role())).map(Played::skill).toList())
            .contains(MUL, FACTS34);
        assertThat((String) powerUp().get("parent_text")).contains("Tables of 3 and 4");

        // The original skill reaches mastery 80: the next answer confirms and closes the Power-up.
        jdbc.sql("UPDATE learner.skill_mastery SET rating = 1500 WHERE child_sub = ? AND skill_code = ?")
            .params(KID, MUL).update();
        answer(start("{\"skillCode\":\"" + MUL + "\"}"), null, p -> true);
        assertThat(powerUp()).containsEntry("status", "CONFIRMED");
        mvc.perform(get("/api/v1/me/powerups").with(child(KID)))
            .andExpect(jsonPath("$.powerUps[0].status").value("DONE"))
            .andExpect(jsonPath("$.powerUps[0].progress").value(100));
        assertThat(playMix(p -> true)).noneMatch(p -> "POWER_UP".equals(p.role()));
    }

    @Test
    void withoutWeakAtomsTheSearchProbesPrerequisitesAndStopsAtTheFirstPass() throws Exception {
        String session = start("{\"skillCode\":\"" + MUL + "\"}");
        for (int b = 1; b <= PowerUps.TRIGGER_WINDOW; b++) {
            answer(session, "6x" + b, p -> false);
        }
        assertThat(powerUp()).containsEntry("status", "PROBING").containsEntry("probe_skill", FACTS34);
        assertThat((List<String>) JsonPath.read(mine(), "$.powerUps[*].status")).containsExactly("CHECKING");

        // 3-4 fails its probe, 2-5-10 passes: the root cause is 3-4, practised before 6-9.
        List<Played> mix = playMix(p -> !p.skill().equals(FACTS34));
        List<String> probed = mix.stream().filter(p -> "POWER_UP".equals(p.role())).map(Played::skill).toList();
        assertThat(probed.subList(0, 6)).containsExactly(FACTS34, FACTS34, FACTS34, FACTS2510, FACTS2510, FACTS2510);
        assertThat(powerUp()).containsEntry("status", "ACTIVE").containsEntry("root_skill", FACTS34)
            .containsEntry("chain", FACTS34 + "," + MUL);
        assertThat((String) powerUp().get("parent_text")).startsWith("A gap in Tables of 3 and 4");
    }

    @Test
    void aRustySkillFailingAgainStartsTheSearch() throws Exception {
        jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, rating, attempts, last_practised_at,
                  half_life_days, ever_mastered, rusty)
                VALUES (?, ?, 1100, 20, now(), 1.0, TRUE, TRUE)
                """).params(KID, MUL).update();
        String session = start("{\"skillCode\":\"" + MUL + "\"}");
        // A distinct fact per miss: a repeated one would be a weak atom (WEAK_ATOM_ATTEMPTS), skipping the probe.
        for (int b = 1; b <= 3; b++) {
            answer(session, "6x" + b, p -> false);
        }
        assertThat(powerUp()).containsEntry("trigger", "RELEARNING").containsEntry("status", "PROBING");
    }

    @Test
    void powerUpsAreForStudents() throws Exception {
        mvc.perform(get("/api/v1/me/powerups")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me/powerups").with(as("parent-1", "PARENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/me/powerups").with(child("child-without-profile"))).andExpect(status().isNotFound());
    }
}
