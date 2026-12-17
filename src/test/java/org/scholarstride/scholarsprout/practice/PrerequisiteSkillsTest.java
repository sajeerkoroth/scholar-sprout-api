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
import java.util.List;
import java.util.Map;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.json.JsonMapper;

/**
 * docs#32 on the content-v0.3.0 pack: the pilot chains' prerequisites are playable for the right grades, and every
 * graded attempt records its atom (the fact as shown, or the word). Synthetic children only: child-g2 (Grade 2) and
 * child-g5 (Grade 5).
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class PrerequisiteSkillsTest {

    static final Path PACKS;
    static final Path MEDIA;

    static {
        try {
            PACKS = Files.createTempDirectory("prereq-packs");
            MEDIA = Files.createTempDirectory("prereq-media");
            copy("/packs/content-v0.3.0/", PACKS.resolve("content-v0.3.0"), "manifest.json", "content.json");
            copy("/media-packs/media-v0.1.0/", MEDIA.resolve("media-v0.1.0"), "manifest.json", "media.json");
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static void copy(String resource, Path dir, String... files) throws IOException {
        Files.createDirectories(dir);
        for (String f : files) {
            try (InputStream in = PrerequisiteSkillsTest.class.getResourceAsStream(resource + f)) {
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
    ApplicationEventPublisher events;

    @Autowired
    JsonMapper json;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        importer.importPack("content-v0.3.0"); // a no-op after the first time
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

    static JwtRequestPostProcessor child(String sub) {
        return jwt().jwt(t -> t.subject(sub).claim("realm_access", Map.of("roles", List.of("STUDENT"))))
            .authorities(new KeycloakRealmRoleConverter());
    }

    int start(String sub, String skill) throws Exception {
        return mvc.perform(post("/api/v1/sessions").with(child(sub)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"skillCode\":\"" + skill + "\"}")).andReturn().getResponse().getStatus();
    }

    String startOk(String sub, String skill) throws Exception {
        String body = mvc.perform(post("/api/v1/sessions").with(child(sub)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"skillCode\":\"" + skill + "\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    /** Serves and answers {@code count} items, alternating right and wrong so the level moves both ways. */
    void play(String sub, String sessionId, int count) throws Exception {
        for (int slot = 0; slot < count; slot++) {
            String served = mvc.perform(get("/api/v1/sessions/" + sessionId + "/next").with(child(sub)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertThat(served).as("the atom never reaches the device").doesNotContain("\"atom\"");
            Map<String, Object> row = jdbc.sql("""
                    SELECT current_item::text AS item, skill_code FROM learner.practice_session WHERE id = ?::uuid
                    """).param(sessionId).query().singleRow();
            PracticeItem item = items.build(json.readValue((String) row.get("item"), ItemRef.class),
                (String) row.get("skill_code"));
            boolean right = slot % 3 != 2;
            String response = right ? PracticeSessionTest.rightResponse(item)
                : PracticeSessionTest.knownWrong(item).getKey();
            mvc.perform(post("/api/v1/sessions/" + sessionId + "/attempts").with(child(sub))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.<String, Object>of("attemptId", UUID.randomUUID().toString(),
                        "slot", JsonPath.<Integer>read(served, "$.slot"), "response", response))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(right));
        }
    }

    List<Map<String, Object>> attempts(String skill) {
        return jdbc.sql("SELECT atom, item_kind, generator_id FROM learner.attempt WHERE skill_code = ?")
            .param(skill).query().listOfRows();
    }

    @Test
    void timesTablePrerequisitesArePlayableForGradeFiveNotGradeTwo() throws Exception {
        for (String skill : List.of("M.MUL.FACTS.3-4", "M.MUL.FACTS.2-5-10")) {
            play("child-g5", startOk("child-g5", skill), 12);
            List<Map<String, Object>> rows = attempts(skill);
            assertThat(rows).hasSize(12);
            for (Map<String, Object> r : rows) {
                assertThat((String) r.get("atom")).as(skill).matches("\\d{1,2}x\\d{1,2}");
            }
            // Grade 3 skills: above a Grade 2 child's grade.
            assertThat(start("child-g2", skill)).as(skill).isEqualTo(404);
        }
        assertThat(attempts("M.MUL.FACTS.3-4")).allSatisfy(r -> {
            String[] f = ((String) r.get("atom")).split("x");
            assertThat(List.of(f[0], f[1])).as("a 3 or 4 table fact").containsAnyOf("3", "4");
        });
    }

    @Test
    void vowelTeamsArePlayableForGradeTwoWithWordAtoms() throws Exception {
        play("child-g2", startOk("child-g2", "E.PHON.VOWELTEAMS"), 12);
        List<Map<String, Object>> rows = attempts("E.PHON.VOWELTEAMS");
        assertThat(rows).hasSize(12).allSatisfy(r -> {
            assertThat(r.get("generator_id")).isEqualTo("vowel-team-words");
            assertThat((String) r.get("atom")).matches("[a-z]+");
        });
    }

    @Test
    void pilotSkillAttemptsCarryAtomsIncludingTheStaticItem() throws Exception {
        play("child-g5", startOk("child-g5", "M.MUL.FACTS.6-9"), 12);
        play("child-g2", startOk("child-g2", "E.SPELL.AI_AY"), 6);
        List<Map<String, Object>> rows = jdbc.sql("SELECT atom, item_kind FROM learner.attempt").query().listOfRows();
        assertThat(rows).hasSize(18).allSatisfy(r -> assertThat(r.get("atom")).isNotNull());
        // Level 1 serves the released image item (6 rows of 7 dots) first.
        assertThat(rows).anySatisfy(r -> {
            assertThat(r.get("item_kind")).isEqualTo("STATIC");
            assertThat(r.get("atom")).isEqualTo("6x7");
        });
    }

    @Test
    void aBadWordListMakesOnlyItsOwnSkillUnplayable() throws Exception {
        String before = jdbc.sql("SELECT words::text FROM content.wordlist WHERE name = 'vowel_teams'")
            .query(String.class).single();
        try {
            // "tree" has only two misspellings, so the generator rejects the list.
            jdbc.sql("UPDATE content.wordlist SET words = '[\"seed\", \"tree\"]'::jsonb WHERE name = 'vowel_teams'")
                .update();
            events.publishEvent(new ContentPackImported("test"));
            assertThat(start("child-g2", "E.PHON.VOWELTEAMS")).isEqualTo(404);
            assertThat(start("child-g2", "E.SPELL.AI_AY")).isEqualTo(201);
        } finally {
            jdbc.sql("UPDATE content.wordlist SET words = ?::jsonb WHERE name = 'vowel_teams'").param(before).update();
            events.publishEvent(new ContentPackImported("test"));
        }
    }
}
