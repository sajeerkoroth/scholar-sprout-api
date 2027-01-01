package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.config.KeycloakRealmRoleConverter;
import org.scholarstride.scholarsprout.content.pack.ContentPackImported;
import org.scholarstride.scholarsprout.content.pack.ContentPackImporter;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Practice sessions on the real content-v0.2.0 pack (with media-v0.1.0). Synthetic children only:
 * child-g2 (Grade 2), child-g5 (Grade 5), both of parent-1. The test knows the answers by rebuilding the served
 * item on the server side ({@link PracticeItems}), never from the served JSON.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class PracticeSessionTest {

    static final String MUL = "M.MUL.FACTS.6-9";
    static final String AI_AY = "E.SPELL.AI_AY";
    static final Path PACKS;
    static final Path MEDIA;

    static {
        try {
            PACKS = Files.createTempDirectory("practice-packs");
            MEDIA = Files.createTempDirectory("practice-media");
            copy("/packs/content-v0.2.0/", PACKS.resolve("content-v0.2.0"), "manifest.json", "content.json");
            copy("/media-packs/media-v0.1.0/", MEDIA.resolve("media-v0.1.0"), "manifest.json", "media.json");
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static void copy(String resource, Path dir, String... files) throws IOException {
        Files.createDirectories(dir);
        for (String f : files) {
            try (InputStream in = PracticeSessionTest.class.getResourceAsStream(resource + f)) {
                Files.copy(in, dir.resolve(f));
            }
        }
    }

    @DynamicPropertySource
    static void packFolder(DynamicPropertyRegistry registry) {
        registry.add("scholarsprout.content.source", () -> "local");
        registry.add("scholarsprout.content.local-dir", PACKS::toString);
        registry.add("scholarsprout.content.media-local-dir", MEDIA::toString);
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
    ApplicationEventPublisher events;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        importer.importPack("content-v0.2.0"); // a no-op after the first time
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

    static JwtRequestPostProcessor as(String sub, String role) {
        return jwt().jwt(t -> t.subject(sub).claim("realm_access", Map.of("roles", List.of(role))))
            .authorities(new KeycloakRealmRoleConverter());
    }

    static JwtRequestPostProcessor child(String sub) {
        return as(sub, "STUDENT");
    }

    // ---- helpers ------------------------------------------------------------------------------------------

    ResultActions startAs(String sub, String skill) throws Exception {
        return mvc.perform(post("/api/v1/sessions").with(child(sub)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"skillCode\":\"" + skill + "\"}"));
    }

    String start(String sub, String skill) throws Exception {
        String body = startAs(sub, skill).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertNoAnswers(body);
        return JsonPath.read(body, "$.id");
    }

    String next(String sub, String sessionId) throws Exception {
        String body = mvc.perform(get("/api/v1/sessions/" + sessionId + "/next").with(child(sub)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertNoAnswers(body);
        return body;
    }

    ResultActions answer(String sub, String sessionId, UUID attemptId, int slot, String response) throws Exception {
        return mvc.perform(post("/api/v1/sessions/" + sessionId + "/attempts").with(child(sub))
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("attemptId", attemptId.toString(), "slot", slot,
                "response", response))));
    }

    /** The item the server holds for this session's current slot, answers included. */
    PracticeItem current(String sessionId) {
        Map<String, Object> row = jdbc.sql("""
                SELECT current_item::text AS item, skill_code FROM learner.practice_session WHERE id = ?::uuid
                """).param(sessionId).query().singleRow();
        return items.build(json.readValue((String) row.get("item"), ItemRef.class), (String) row.get("skill_code"));
    }

    static String rightResponse(PracticeItem item) {
        return switch (item.type()) {
            case "MCQ" -> item.choices().stream().filter(PracticeItem.Choice::correct).findFirst().orElseThrow().id();
            case "NUMBER" -> " " + item.numberAnswer() + " "; // spaces are trimmed
            case "DICTATION", "FILL_BLANK" -> item.word().toUpperCase(); // spelling is case-insensitive
            default -> throw new IllegalStateException(item.type());
        };
    }

    /** A wrong response the item knows, with its error tag. */
    static Map.Entry<String, String> knownWrong(PracticeItem item) {
        if ("MCQ".equals(item.type())) {
            PracticeItem.Choice c = item.choices().stream().filter(o -> !o.correct()).findFirst().orElseThrow();
            return Map.entry(c.id(), c.errorTag());
        }
        return item.errorTags().entrySet().iterator().next();
    }

    static void assertNoAnswers(String servedJson) {
        // Field names, with their colon: "answer" is also a word children spell (docs#173).
        assertThat(servedJson).doesNotContain("\"correct\":", "\"errorTag\":", "\"errorTags\":", "\"answer\":",
            "\"word\":", "\"explanation\":", "\"hint\":", "\"generator\":", "\"seed\":");
    }

    /** Answers every item right until {@code count} items were served; returns the item types seen. */
    Set<String> playRight(String sub, String sessionId, int count) throws Exception {
        Set<String> types = new HashSet<>();
        for (int slot = 0; slot < count; slot++) {
            String served = next(sub, sessionId);
            assertThat((Integer) JsonPath.read(served, "$.slot")).isEqualTo(slot);
            PracticeItem item = current(sessionId);
            types.add(item.type());
            answer(sub, sessionId, UUID.randomUUID(), slot, rightResponse(item))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correct").value(true))
                .andExpect(jsonPath("$.errorTag").doesNotExist())
                .andExpect(jsonPath("$.pointsAwarded").isNumber())
                .andExpect(jsonPath("$.feedback.explanation").isNotEmpty())
                .andExpect(jsonPath("$.feedback.correctAnswer").isNotEmpty());
        }
        return types;
    }

    Map<String, Object> levelRow(String sub, String skill) {
        return jdbc.sql("SELECT level, correct_streak, wrong_streak, hint_next FROM learner.skill_level "
            + "WHERE child_sub = ? AND skill_code = ?").params(sub, skill).query().singleRow();
    }

    /** Answers the current item (serving one if needed) right or wrong; returns the served JSON. */
    String play(String sub, String sessionId, boolean right) throws Exception {
        String served = mvc.perform(get("/api/v1/sessions/" + sessionId + "/next").with(child(sub)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        PracticeItem item = current(sessionId);
        answer(sub, sessionId, UUID.randomUUID(), JsonPath.read(served, "$.slot"),
            right ? rightResponse(item) : knownWrong(item).getKey())
            .andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(right));
        return served;
    }

    static int difficulty(String served) {
        return JsonPath.read(served, "$.difficulty");
    }

    // ---- tests --------------------------------------------------------------------------------------------

    @Test
    void fullTimesTablesSessionForGrade5Child() throws Exception {
        String id = start("child-g5", MUL);
        String first = next("child-g5", id);
        assertThat((String) JsonPath.read(first, "$.stem.media.url")).startsWith("/api/v1/media/"); // the static item
        assertThat((List<?>) JsonPath.read(first, "$.options")).hasSize(4);

        Set<String> types = playRight("child-g5", id, 16);
        assertThat(types).containsExactlyInAnyOrder("MCQ", "NUMBER");

        mvc.perform(post("/api/v1/sessions/" + id + "/finish").with(child("child-g5")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("FINISHED"))
            .andExpect(jsonPath("$.attempts").value(16))
            .andExpect(jsonPath("$.correct").value(16))
            .andExpect(jsonPath("$.pointsAwarded").isNumber());
        mvc.perform(get("/api/v1/sessions/" + id + "/next").with(child("child-g5"))).andExpect(status().isConflict());
        assertThat(jdbc.sql("SELECT count(*) FROM learner.attempt WHERE item_kind = 'STATIC'").query(Long.class).single())
            .isEqualTo(1);
    }

    @Test
    void fullSpellingSessionForGrade2Child() throws Exception {
        String id = start("child-g2", AI_AY);
        Set<String> types = playRight("child-g2", id, 15);
        assertThat(types).containsExactlyInAnyOrder("MCQ", "DICTATION");
        String served = next("child-g2", id);
        assertThat((String) JsonPath.read(served, "$.speak")).isNotBlank(); // read aloud by the browser
        mvc.perform(post("/api/v1/sessions/" + id + "/finish").with(child("child-g2")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.attempts").value(15))
            .andExpect(jsonPath("$.correct").value(15));
    }

    @Test
    void wrongAnswersAreStoredWithTheServerErrorTag() throws Exception {
        String id = start("child-g5", MUL);
        // Slot 0: the static MCQ item. Pick a wrong option.
        next("child-g5", id);
        PracticeItem item = current(id);
        var wrong = knownWrong(item);
        UUID a0 = UUID.randomUUID();
        answer("child-g5", id, a0, 0, wrong.getKey())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.correct").value(false))
            .andExpect(jsonPath("$.errorTag").value(wrong.getValue()));
        Map<String, Object> row = jdbc.sql("SELECT * FROM learner.attempt WHERE id = ?").param(a0).query().singleRow();
        assertThat(row).containsEntry("correct", false).containsEntry("error_tag", wrong.getValue())
            .containsEntry("response", wrong.getKey()).containsEntry("item_kind", "STATIC")
            .containsEntry("skill_code", MUL).containsEntry("child_sub", "child-g5").containsEntry("points_awarded", 0);
        assertThat(row.get("item_id")).isEqualTo(item.ref().id());
        assertThat((Long) row.get("duration_ms")).isGreaterThanOrEqualTo(0L);

        // Play on to a typed (NUMBER) generated item and give a known wrong answer, then an unknown one elsewhere.
        int slot = 1;
        while (true) {
            next("child-g5", id);
            item = current(id);
            if ("NUMBER".equals(item.type())) {
                break;
            }
            answer("child-g5", id, UUID.randomUUID(), slot++, rightResponse(item)).andExpect(status().isOk());
        }
        wrong = knownWrong(item);
        UUID a1 = UUID.randomUUID();
        answer("child-g5", id, a1, slot, wrong.getKey()).andExpect(jsonPath("$.errorTag").value(wrong.getValue()));
        row = jdbc.sql("SELECT * FROM learner.attempt WHERE id = ?").param(a1).query().singleRow();
        assertThat(row).containsEntry("item_kind", "GENERATED").containsEntry("generator_id", "mul-facts-6-9")
            .containsEntry("generator_version", 1).containsEntry("item_type", "NUMBER");
        assertThat(row.get("generator_seed")).isEqualTo(item.ref().seed());

        next("child-g5", id);
        answer("child-g5", id, UUID.randomUUID(), slot + 1, "banana")
            .andExpect(jsonPath("$.correct").value(false))
            .andExpect(jsonPath("$.errorTag").value("UNCLASSIFIED"));
    }

    @Test
    void anotherChildsSessionIs404() throws Exception {
        String id = start("child-g2", AI_AY);
        next("child-g2", id);
        mvc.perform(get("/api/v1/sessions/" + id + "/next").with(child("child-g5"))).andExpect(status().isNotFound());
        answer("child-g5", id, UUID.randomUUID(), 0, "0").andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/sessions/" + id + "/hint").with(child("child-g5"))).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/sessions/" + id + "/finish").with(child("child-g5"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/sessions/" + UUID.randomUUID() + "/next").with(child("child-g2")))
            .andExpect(status().isNotFound());
        assertThat(jdbc.sql("SELECT count(*) FROM learner.attempt").query(Long.class).single()).isZero();
    }

    @Test
    void aRepeatedAttemptIdChangesNothing() throws Exception {
        String id = start("child-g2", AI_AY);
        next("child-g2", id);
        PracticeItem item = current(id);
        UUID attempt = UUID.randomUUID();
        String first = answer("child-g2", id, attempt, 0, rightResponse(item))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String nextSlot = jdbc.sql("SELECT next_slot::text FROM learner.practice_session WHERE id = ?::uuid").param(id)
            .query(String.class).single();

        // The same request again, and even a different response under the same id: the stored result comes back.
        String again = answer("child-g2", id, attempt, 0, rightResponse(item))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String changed = answer("child-g2", id, attempt, 0, knownWrong(item).getKey())
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(again).isEqualTo(first);
        assertThat(changed).isEqualTo(first);
        assertThat(jdbc.sql("SELECT count(*) FROM learner.attempt").query(Long.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT next_slot::text FROM learner.practice_session WHERE id = ?::uuid").param(id)
            .query(String.class).single()).isEqualTo(nextSlot);
        assertThat(levelRow("child-g2", AI_AY)).containsEntry("level", 1).containsEntry("correct_streak", 1);

        // The same id for another slot is a conflict; a second answer to slot 0 under a new id too.
        next("child-g2", id);
        answer("child-g2", id, attempt, 1, "0").andExpect(status().isConflict());
        answer("child-g2", id, UUID.randomUUID(), 0, "0").andExpect(status().isConflict());
    }

    @Test
    void theHintIsRecordedOnTheAttempt() throws Exception {
        String id = start("child-g5", MUL);
        next("child-g5", id);
        mvc.perform(post("/api/v1/sessions/" + id + "/hint").with(child("child-g5")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.slot").value(0))
            .andExpect(jsonPath("$.hint").isNotEmpty());
        answer("child-g5", id, UUID.randomUUID(), 0, rightResponse(current(id)))
            .andExpect(jsonPath("$.hintUsed").value(true));
        mvc.perform(post("/api/v1/sessions/" + id + "/hint").with(child("child-g5"))).andExpect(status().isConflict());
    }

    @Test
    void askingAgainServesTheSameItemAndKeepsItsTimer() throws Exception {
        String id = start("child-g5", MUL);
        String a = next("child-g5", id);
        String servedAt = jdbc.sql("SELECT current_served_at::text FROM learner.practice_session WHERE id = ?::uuid")
            .param(id).query(String.class).single();
        String b = next("child-g5", id);
        assertThat(b).isEqualTo(a);
        assertThat(jdbc.sql("SELECT current_served_at::text FROM learner.practice_session WHERE id = ?::uuid")
            .param(id).query(String.class).single()).isEqualTo(servedAt);
    }

    @Test
    void onlyVisiblePlayableSkillsStart() throws Exception {
        startAs("child-g2", MUL).andExpect(status().isNotFound()); // Grade 3 skill, Grade 2 child
        startAs("child-g5", "M.NOT.A.SKILL").andExpect(status().isNotFound());
        startAs("child-g5", "M.ADD.REPEATED").andExpect(status().isNotFound()); // retired
        startAs("child-unlinked", MUL).andExpect(status().isNotFound());
        String noItems = jdbc.sql("""
                SELECT code FROM content.skill s WHERE NOT retired AND grade <= 5 AND code NOT IN (?, ?)
                  AND NOT EXISTS (SELECT 1 FROM content.item i WHERE i.skill_code = s.code) LIMIT 1
                """).params(MUL, AI_AY).query(String.class).single();
        startAs("child-g5", noItems).andExpect(status().isNotFound());
    }

    @Test
    void parentsAndAdminsCannotPractise() throws Exception {
        for (String role : List.of("PARENT", "ADMIN")) {
            mvc.perform(post("/api/v1/sessions").with(as("user-" + role, role)).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"skillCode\":\"" + MUL + "\"}"))
                .andExpect(status().isForbidden());
            mvc.perform(get("/api/v1/sessions/" + UUID.randomUUID() + "/next").with(as("user-" + role, role)))
                .andExpect(status().isForbidden());
        }
        mvc.perform(post("/api/v1/sessions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"skillCode\":\"" + MUL + "\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void sameSessionAndSlotAlwaysRebuildTheSameItem() {
        UUID session = UUID.randomUUID();
        List<String> stems = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            ItemRef ref = items.refFor("child-g5", session, MUL, 5, 3, Set.of()).orElseThrow();
            stems.add(items.build(ref, MUL).stemText());
        }
        assertThat(stems.get(0)).isEqualTo(stems.get(1));
        assertThat(PracticeItems.seed("child-g5", session, 5)).isNotEqualTo(PracticeItems.seed("child-g2", session, 5));
    }

    @Test
    void aSkillWithLimitsPerGradeStoresTheChildsGradeWithTheItem() throws Exception {
        String missing = "M.ADDSUB.MISSING";
        UUID session = UUID.randomUUID();
        ItemRef g5 = items.refFor("child-g5", session, missing, 0, 3, Set.of()).orElseThrow();
        assertThat(g5.params()).containsEntry("grade", "5");
        assertThat(items.refFor("child-g2", session, missing, 0, 3, Set.of()).orElseThrow().params())
            .as("Grade 2 limits are the default, so Grade 2 items look as they did before docs#60").isEmpty();
        assertThat(items.refFor("child-g5", session, "M.NUM.PV10K", 0, 3, Set.of()).orElseThrow().params())
            .as("a skill with one set of limits stores no grade").isEmpty();
        assertThat(items.refForAtom("child-g5", session, missing, 0, 3, "complement").orElseThrow().params())
            .containsEntry("atom", "complement").containsEntry("grade", "5");
        assertThat(items.refForAtom("child-g2", session, missing, 0, 3, "complement"))
            .as("a Grade 5 atom is not served with Grade 2 limits").isEmpty();

        // A Grade 5 session serves 3- to 5-digit numbers and grades them against the item it served.
        String id = start("child-g5", missing);
        playRight("child-g5", id, 4);
        assertThat(jdbc.sql("SELECT count(*) FROM learner.attempt WHERE session_id = ?::uuid AND correct")
            .param(id).query(Integer.class).single()).isEqualTo(4);
    }

    @Test
    void spellingItemsPinTheirWordSoAWordListChangeCannotSwapIt() throws Exception {
        String id = start("child-g2", AI_AY);
        next("child-g2", id);
        PracticeItem item = current(id);
        String word = item.ref().params().get("word");
        assertThat(word).isNotBlank();
        assertThat(item.choices().stream().filter(PracticeItem.Choice::correct).findFirst().orElseThrow().text())
            .isEqualTo(word);
    }

    @Test
    void anItemThatCanNoLongerBeBuiltIsSkippedNotStuck() throws Exception {
        String id = start("child-g2", AI_AY);
        next("child-g2", id);
        // As if the generator had moved to a new version since the item was served.
        jdbc.sql("""
            UPDATE learner.practice_session SET current_item = jsonb_set(current_item, '{generatorVersion}', '99')
            WHERE id = ?::uuid
            """).param(id).update();
        answer("child-g2", id, UUID.randomUUID(), 0, "0").andExpect(status().isConflict());
        mvc.perform(post("/api/v1/sessions/" + id + "/hint").with(child("child-g2"))).andExpect(status().isConflict());
        String served = next("child-g2", id);
        assertThat((Integer) JsonPath.read(served, "$.slot")).isEqualTo(1);
        answer("child-g2", id, UUID.randomUUID(), 1, rightResponse(current(id))).andExpect(status().isOk());
    }

    @Test
    void difficultyFollowsTheLevelAndTheLevelCarriesOverToTheNextSession() throws Exception {
        String first = start("child-g5", MUL);
        List<Integer> path = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            path.add(difficulty(play("child-g5", first, true)));
        }
        assertThat(path).containsExactly(1, 1, 2, 2, 3);
        assertThat(levelRow("child-g5", MUL)).containsEntry("level", 3).containsEntry("correct_streak", 1);
        mvc.perform(post("/api/v1/sessions/" + first + "/finish").with(child("child-g5"))).andExpect(status().isOk());

        // A new session opens at the level reached, with the streak too.
        String body = startAs("child-g5", MUL).andExpect(status().isCreated()).andReturn().getResponse()
            .getContentAsString();
        assertThat((Integer) JsonPath.read(body, "$.item.difficulty")).isEqualTo(3);
        String second = JsonPath.read(body, "$.id");
        play("child-g5", second, true);
        assertThat(difficulty(play("child-g5", second, true))).isEqualTo(4);

        // Another skill and another child keep their own level 1.
        String other = start("child-g5", AI_AY);
        assertThat(difficulty(next("child-g5", other))).isEqualTo(1);
        assertThat(jdbc.sql("SELECT count(*) FROM learner.skill_level WHERE child_sub = 'child-g2'").query(Long.class)
            .single()).isZero();
    }

    @Test
    void twoWrongInARowMoveDownAndTheNextItemOpensWithItsHint() throws Exception {
        String id = start("child-g2", AI_AY);
        play("child-g2", id, true);
        play("child-g2", id, true); // level 2
        String held = play("child-g2", id, false);
        assertThat(difficulty(held)).isEqualTo(2);
        String wrong2 = play("child-g2", id, false);
        assertThat(difficulty(wrong2)).isEqualTo(2); // one wrong holds
        assertThat(wrong2).doesNotContain("\"hint\"");
        assertThat(levelRow("child-g2", AI_AY)).containsEntry("level", 1).containsEntry("hint_next", true);

        String hinted = mvc.perform(get("/api/v1/sessions/" + id + "/next").with(child("child-g2")))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        PracticeItem item = current(id);
        assertThat(difficulty(hinted)).isEqualTo(1);
        assertThat((String) JsonPath.read(hinted, "$.hint")).isEqualTo(item.hint()).isNotBlank();
        assertThat(levelRow("child-g2", AI_AY)).containsEntry("hint_next", false);
        // Asking again still shows it.
        assertThat(mvc.perform(get("/api/v1/sessions/" + id + "/next").with(child("child-g2")))
            .andReturn().getResponse().getContentAsString()).isEqualTo(hinted);
        int slot = JsonPath.read(hinted, "$.slot");
        answer("child-g2", id, UUID.randomUUID(), slot, rightResponse(item))
            .andExpect(jsonPath("$.correct").value(true))
            .andExpect(jsonPath("$.hintUsed").value(true));
        assertThat(jdbc.sql("SELECT hint_used FROM learner.attempt WHERE session_id = ?::uuid AND slot = ?")
            .params(id, slot).query(Boolean.class).single()).isTrue();

        // The item after that opens without its hint.
        assertThat(next("child-g2", id)).doesNotContain("\"hint\"");
    }

    @Test
    void twoWrongAtLevelOneStayAtOneAndStillShowTheHint() throws Exception {
        String id = start("child-g5", MUL);
        play("child-g5", id, false);
        play("child-g5", id, false);
        String hinted = mvc.perform(get("/api/v1/sessions/" + id + "/next").with(child("child-g5")))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(difficulty(hinted)).isEqualTo(1);
        assertThat((String) JsonPath.read(hinted, "$.hint")).isNotBlank();
    }

    /** The eight spelling skills of docs#173 with their real word lists: a whole session of each, right and wrong. */
    @Test
    void spellingSkillsPlayAWholeSession() throws Exception {
        Map<String, String> skills = Map.of("ck_k", "E.SPELL.CK_K", "y_end", "E.SPELL.Y_END", "soft_c", "E.SPELL.SOFT_C",
            "double", "E.SPELL.DOUBLE", "suffix", "E.SPELL.SUFFIX", "homophones", "E.SPELL.HOMOPHONES",
            "silent", "E.SPELL.SILENT", "prefix", "E.SPELL.PREFIX");
        JsonNode lists;
        try (InputStream in = getClass().getResourceAsStream("/spelling/wordlists.json")) {
            lists = json.readTree(in.readAllBytes());
        }
        try {
            skills.forEach((list, skill) -> jdbc.sql("INSERT INTO content.wordlist (name, skill_code, words) "
                + "VALUES (?, ?, CAST(? AS jsonb))").params(list, skill, lists.path(list).toString()).update());
            events.publishEvent(new ContentPackImported("spelling lists"));
            for (String skill : skills.values()) {
                String id = start("child-g5", skill);
                for (int slot = 0; slot < 16; slot++) {
                    String served = play("child-g5", id, slot % 5 != 4);
                    assertNoAnswers(served);
                    String speak = json.readTree(served).path("speak").asString("");
                    if (skill.equals("E.SPELL.HOMOPHONES")) {
                        assertThat(served).doesNotContain("DICTATION");
                        assertThat(speak.isEmpty() || speak.contains("blank")).as(served).isTrue();
                    } else if (served.contains("\"DICTATION\"")) {
                        assertThat(speak).as(served).isNotEmpty();
                    }
                }
            }
            assertThat(jdbc.sql("SELECT count(DISTINCT skill_code) FROM learner.attempt").query(Long.class).single())
                .isEqualTo(8);
        } finally {
            skills.keySet().forEach(list -> jdbc.sql("DELETE FROM content.wordlist WHERE name = ?").param(list).update());
            events.publishEvent(new ContentPackImported("content-v0.2.0"));
        }
    }

    /** The five grammar skills of docs#174 with their real lists: a whole session of each, right and wrong. */
    @Test
    void grammarSkillsPlayAWholeSession() throws Exception {
        Map<String, String> skills = Map.of("articles", "E.GRAM.ARTICLES", "plurals", "E.GRAM.PLURALS",
            "pronouns", "E.GRAM.PRONOUNS", "tenses", "E.GRAM.TENSES", "agreement", "E.GRAM.AGREEMENT");
        JsonNode lists;
        try (InputStream in = getClass().getResourceAsStream("/grammar/wordlists.json")) {
            lists = json.readTree(in.readAllBytes());
        }
        try {
            skills.forEach((list, skill) -> jdbc.sql("INSERT INTO content.wordlist (name, skill_code, words) "
                + "VALUES (?, ?, CAST(? AS jsonb))").params(list, skill, lists.path(list).toString()).update());
            events.publishEvent(new ContentPackImported("grammar lists"));
            Set<String> typed = new HashSet<>();
            for (String skill : skills.values()) {
                String id = start("child-g5", skill);
                for (int slot = 0; slot < 16; slot++) {
                    String served = next("child-g5", id);
                    PracticeItem item = current(id);
                    assertNoAnswers(served);
                    JsonNode q = json.readTree(served);
                    assertThat(q.path("speak").asString("")).as(served).contains("blank");
                    if (item.type().equals("FILL_BLANK")) {
                        typed.add(skill);
                        assertThat(q.has("options")).as(served).isFalse();
                    }
                    answer("child-g5", id, UUID.randomUUID(), slot, slot % 7 == 6 ? knownWrong(item).getKey()
                        : rightResponse(item)).andExpect(status().isOk());
                }
            }
            assertThat(typed).containsExactlyInAnyOrder("E.GRAM.PLURALS", "E.GRAM.TENSES");
            assertThat(jdbc.sql("SELECT count(DISTINCT skill_code) FROM learner.attempt").query(Long.class).single())
                .isEqualTo(5);
        } finally {
            skills.keySet().forEach(list -> jdbc.sql("DELETE FROM content.wordlist WHERE name = ?").param(list).update());
            events.publishEvent(new ContentPackImported("content-v0.2.0"));
        }
    }

    static final Set<String> SERVED_KEYS = Set.of("slot", "type", "skillCode", "difficulty", "stem", "text", "media",
        "url", "alt", "mime", "speak", "options", "readOptions", "id", "unit", "hint", "role");

    /**
     * Every item type, both pilot skills: served JSON has only the contract's answer-free fields. The single exception
     * (DECISIONS, M3 practice) is {@code speak} on spoken-word items, which carries the word and nothing else does.
     */
    @Test
    void onlySpokenWordItemsCarryTheWordAndNothingElseCarriesAnAnswer() throws Exception {
        Set<String> seen = new HashSet<>();
        for (var run : List.of(Map.entry("child-g5", MUL), Map.entry("child-g2", AI_AY))) {
            String sub = run.getKey();
            String id = start(sub, run.getValue());
            for (int slot = 0; slot < 16; slot++) {
                JsonNode served = json.readTree(next(sub, id));
                PracticeItem item = current(id);
                seen.add(run.getValue() + " " + item.type() + (item.ref().isStatic() ? " static" : ""));
                List<String> keys = new ArrayList<>();
                collectKeys(served, keys);
                assertThat(keys).allMatch(SERVED_KEYS::contains);
                if (AI_AY.equals(run.getValue())) {
                    assertThat(served.path("speak").asString()).isEqualTo(item.ref().params().get("word"));
                } else {
                    assertThat(served.has("speak")).as("speak on a " + item.type() + " item").isFalse();
                }
                ((tools.jackson.databind.node.ObjectNode) served).remove("speak");
                String rest = served.toString();
                if ("DICTATION".equals(item.type())) {
                    assertThat(rest).doesNotContain("\"" + item.word() + "\"");
                }
                if ("NUMBER".equals(item.type())) {
                    List<String> strings = new ArrayList<>();
                    collectStrings(served, strings);
                    assertThat(strings).doesNotContain(item.numberAnswer());
                }
                answer(sub, id, UUID.randomUUID(), slot, rightResponse(item)).andExpect(status().isOk());
            }
        }
        assertThat(seen).contains(MUL + " MCQ static", MUL + " MCQ", MUL + " NUMBER", AI_AY + " MCQ",
            AI_AY + " DICTATION");
    }

    static void collectKeys(JsonNode node, List<String> keys) {
        if (node.isObject()) {
            for (String name : node.propertyNames()) {
                keys.add(name);
                collectKeys(node.get(name), keys);
            }
        } else if (node.isArray()) {
            node.forEach(n -> collectKeys(n, keys));
        }
    }

    static void collectStrings(JsonNode node, List<String> out) {
        if (node.isString()) {
            out.add(node.asString());
        } else {
            node.forEach(n -> collectStrings(n, out));
        }
    }
}
