package org.scholarstride.scholarsprout.content.pack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.scholarstride.scholarsprout.config.KeycloakRealmRoleConverter;
import org.scholarstride.scholarsprout.content.generator.AiAyWordGenerator;
import org.scholarstride.scholarsprout.content.generator.GenRequest;
import org.scholarstride.scholarsprout.content.generator.GeneratorRegistry;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Imports packs from a local folder into a real PostgreSQL. content-v0.1.0 is the real first release of
 * scholar-sprout-content, content-v0.2.0 the first with an image (pinning media-v0.1.0 of scholar-sprout-media);
 * the v9 packs are synthetic. Methods run in order because they share one database.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ContentPackImportTest {

    static final Path PACKS;
    static final Path MEDIA;
    static final String DOTS_SHA = "fd90a44a4ee0f863776ce2cf356e387973976ecdd7965f2aed61729f723c54db";

    static {
        try {
            PACKS = Files.createTempDirectory("packs");
            MEDIA = Files.createTempDirectory("media-packs");
            copy("/packs/content-v0.1.0/", PACKS.resolve("content-v0.1.0"), "manifest.json", "content.json");
            copy("/packs/content-v0.2.0/", PACKS.resolve("content-v0.2.0"), "manifest.json", "content.json");
            copy("/media-packs/media-v0.1.0/", MEDIA.resolve("media-v0.1.0"), "manifest.json", "media.json");
            writePack("content-v9.0.0", "9.0.0", tinyContent("9.0.0", "Times tables 6, 7, 8 and 9"));
            writeCorruptPack("content-v9.9.9");
            // Shows an image but pins no media release.
            writePack("content-v9.1.0", "9.1.0", imageContent("9.1.0", DOTS_SHA), null);
            // Pins media-v0.1.0 but with another manifest checksum (as if the release had been changed).
            writePack("content-v9.2.0", "9.2.0", imageContent("9.2.0", DOTS_SHA),
                "{\"tag\":\"media-v0.1.0\",\"manifestSha256\":\"%s\"}".formatted("0".repeat(64)));
            // Pins the real media release, but the item's checksum is not the picture's.
            writePack("content-v9.3.0", "9.3.0", imageContent("9.3.0", "1".repeat(64)), realMediaPin());
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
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
    GeneratorRegistry generators;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    static JwtRequestPostProcessor as(String role) {
        return jwt().jwt(t -> t.subject("test-" + role.toLowerCase()).claim("realm_access", Map.of("roles", List.of(role))))
            .authorities(new KeycloakRealmRoleConverter());
    }

    /** Starts an import as an ADMIN, waits for it to end, and returns its final status. */
    static ResultActions importPack(MockMvc mvc, String tag) throws Exception {
        String started = mvc.perform(post("/api/v1/admin/content-packs/" + tag + "/import").with(as("ADMIN")))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.status").value("RUNNING"))
            .andReturn().getResponse().getContentAsString();
        return ended(mvc, JsonPath.read(started, "$.id"));
    }

    static ResultActions ended(MockMvc mvc, String id) {
        return await().atMost(Duration.ofSeconds(60)).until(
            () -> mvc.perform(get("/api/v1/admin/content-packs/imports/" + id).with(as("ADMIN")))
                .andExpect(status().isOk()),
            r -> !"RUNNING".equals(JsonPath.read(body(r), "$.status")));
    }

    private static String body(ResultActions r) {
        return new String(r.andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    static ResultMatcher failedWith(String code) {
        return result -> {
            jsonPath("$.status").value("FAILED").match(result);
            jsonPath("$.error.code").value(code).match(result);
            jsonPath("$.error.reason").isNotEmpty().match(result);
            jsonPath("$.finishedAt").isNotEmpty().match(result);
            jsonPath("$.result").doesNotExist().match(result);
        };
    }

    static ResultMatcher done() {
        return result -> {
            jsonPath("$.status").value("DONE").match(result);
            jsonPath("$.finishedAt").isNotEmpty().match(result);
            jsonPath("$.error").doesNotExist().match(result);
        };
    }

    @Test
    @Order(1)
    void onlyAdminsMayImport() throws Exception {
        mvc.perform(post("/api/v1/admin/content-packs/content-v0.1.0/import")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/admin/content-packs/content-v0.1.0/import").with(as("PARENT")))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/admin/content-packs/content-v0.1.0/import").with(as("STUDENT")))
            .andExpect(status().isForbidden());
        assertThat(packCount()).isZero();
    }

    @Test
    @Order(2)
    void anUnknownTagFailsAndAMalformedOneIsRefusedAtOnce() throws Exception {
        importPack(mvc, "content-v7.7.7").andExpect(failedWith("PACK_NOT_FOUND"));
        mvc.perform(post("/api/v1/admin/content-packs/content-v1/import").with(as("ADMIN")))
            .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/admin/content-packs/..%2Fsecrets/import").with(as("ADMIN")))
            .andExpect(status().is4xxClientError());
    }

    @Test
    @Order(3)
    void corruptPackIsRejectedAndChangesNothing() throws Exception {
        importPack(mvc, "content-v9.9.9").andExpect(failedWith("PACK_CORRUPT"));
        assertThat(packCount()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM content.skill").query(Long.class).single()).isZero();
    }

    @Test
    @Order(4)
    void importsTheFirstRealRelease() throws Exception {
        importPack(mvc, "content-v0.1.0").andExpect(done())
            .andExpect(jsonPath("$.result.tag").value("content-v0.1.0"))
            .andExpect(jsonPath("$.result.version").value("0.1.0"))
            .andExpect(jsonPath("$.result.active").value(true))
            .andExpect(jsonPath("$.result.alreadyImported").value(false))
            .andExpect(jsonPath("$.result.counts.skills").value(157))
            .andExpect(jsonPath("$.result.counts.wordlists").value(1));

        assertThat(jdbc.sql("SELECT grade FROM content.skill WHERE code = 'E.SPELL.AI_AY'").query(Integer.class).single())
            .isEqualTo(2);
        assertThat(jdbc.sql("SELECT retired FROM content.skill WHERE code = 'M.MUL.FACTS.2-5'").query(Boolean.class).single())
            .isTrue();
        assertThat(jdbc.sql("""
                SELECT prerequisite_code FROM content.skill_prerequisite WHERE skill_code = 'M.MUL.FACTS.6-9'
                """).query(String.class).list()).containsExactly("M.MUL.FACTS.3-4");
    }

    @Test
    @Order(5)
    void importingTheSameTagAgainIsANoOp() throws Exception {
        Object before = jdbc.sql("SELECT imported_at FROM content.content_pack WHERE tag = 'content-v0.1.0'")
            .query().singleValue();
        importPack(mvc, "content-v0.1.0").andExpect(done())
            .andExpect(jsonPath("$.result.alreadyImported").value(true));
        assertThat(packCount()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT imported_at FROM content.content_pack WHERE tag = 'content-v0.1.0'")
            .query().singleValue()).isEqualTo(before);
    }

    @Test
    @Order(6)
    void spellingGeneratorUsesTheImportedWordList() {
        var gen = generators.forSkill(AiAyWordGenerator.SKILL).orElseThrow();
        var item = gen.generate(new GenRequest(42, AiAyWordGenerator.SKILL, 4));
        assertThat(item.type()).isEqualTo("DICTATION");
        assertThat(generators.forSkill("M.MUL.FACTS.6-9")).isPresent();
        assertThat(generators.forSkill("E.GRAM.NOUNS")).isEmpty();
    }

    @Test
    @Order(7)
    void aNewPackWithAnItemBecomesTheOnlyActivePack() throws Exception {
        importPack(mvc, "content-v9.0.0").andExpect(done())
            .andExpect(jsonPath("$.result.counts.items").value(1));
        assertThat(jdbc.sql("SELECT tag FROM content.content_pack WHERE active").query(String.class).list())
            .containsExactly("content-v9.0.0");
        assertThat(jdbc.sql("SELECT body->>'hint' FROM content.item").query(String.class).single())
            .isEqualTo("Think of 7 × 7 first.");
        assertThat(jdbc.sql("SELECT count(*) FROM content.pack_item").query(Long.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT array_to_string(search_words, ',') FROM content.skill WHERE code = 'M.MUL.FACTS.6-9'")
            .query(String.class).single()).isEqualTo("times tables,multiply"); // docs#190
        // Skill codes are permanent: the small pack does not delete the 157 skills of the first one.
        assertThat(jdbc.sql("SELECT count(*) FROM content.skill").query(Long.class).single()).isEqualTo(157);
        assertThat(jdbc.sql("SELECT title FROM content.skill WHERE code = 'M.MUL.FACTS.6-9'").query(String.class).single())
            .isEqualTo("Times tables 6, 7, 8 and 9");
    }

    @Test
    @Order(8)
    void sameTagWithDifferentContentIsAConflict() throws Exception {
        writePack("content-v9.0.0", "9.0.0", tinyContent("9.0.0", "Changed title"));
        importPack(mvc, "content-v9.0.0").andExpect(failedWith("TAG_CONFLICT"));
        assertThat(jdbc.sql("SELECT title FROM content.skill WHERE code = 'M.MUL.FACTS.6-9'").query(String.class).single())
            .isEqualTo("Times tables 6, 7, 8 and 9");
    }

    @Test
    @Order(9)
    void packsWithBrokenImagesAreRejected() throws Exception {
        for (String tag : List.of("content-v9.1.0", "content-v9.2.0", "content-v9.3.0")) {
            importPack(mvc, tag).andExpect(failedWith("PACK_CORRUPT"));
        }
        assertThat(jdbc.sql("SELECT count(*) FROM content.media").query(Long.class).single()).isZero();
        assertThat(jdbc.sql("SELECT tag FROM content.content_pack WHERE active").query(String.class).list())
            .containsExactly("content-v9.0.0");
    }

    @Test
    @Order(10)
    void importsTheFirstReleaseWithAnImage() throws Exception {
        importPack(mvc, "content-v0.2.0").andExpect(done())
            .andExpect(jsonPath("$.result.counts.items").value(1))
            .andExpect(jsonPath("$.result.counts.media").value(1));
        assertThat(jdbc.sql("SELECT media_id FROM content.media WHERE sha256 = ?").param(DOTS_SHA)
            .query(String.class).single()).isEqualTo("mul-array-6x7");
    }

    @Test
    @Order(11)
    void imagesArePublicImmutableAndSandboxed() throws Exception {
        byte[] svg = mvc.perform(get("/api/v1/media/" + DOTS_SHA))
            .andExpect(status().isOk())
            .andExpect(content().contentType("image/svg+xml"))
            .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("immutable")))
            .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("max-age=31536000")))
            .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("sandbox")))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andReturn().getResponse().getContentAsByteArray();
        assertThat(ContentPackImporter.sha256(svg)).isEqualTo(DOTS_SHA);
        mvc.perform(get("/api/v1/media/" + "a".repeat(64))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/media/not-a-checksum")).andExpect(status().isNotFound());
    }

    @Test
    @Order(12)
    void adminsPreviewItemsWithTheirImage() throws Exception {
        mvc.perform(get("/api/v1/admin/items").with(as("STUDENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/items").with(as("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].skillCode").value("M.MUL.FACTS.6-9"))
            .andExpect(jsonPath("$[0].hasMedia").value(true));
        String id = jdbc.sql("SELECT item_id::text FROM content.pack_item p JOIN content.content_pack c ON c.id = p.pack_id AND c.active")
            .query(String.class).single();
        mvc.perform(get("/api/v1/admin/items/" + id).with(as("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.type").value("MCQ"))
            .andExpect(jsonPath("$.stem.text").value("How many dots are there?"))
            .andExpect(jsonPath("$.stem.media.url").value("/api/v1/media/" + DOTS_SHA))
            .andExpect(jsonPath("$.stem.media.alt").value(org.hamcrest.Matchers.containsString("6 rows")))
            .andExpect(jsonPath("$.body.options.length()").value(4));
        mvc.perform(get("/api/v1/admin/items/00000000-0000-0000-0000-000000000000").with(as("ADMIN")))
            .andExpect(status().isNotFound());
    }

    private long packCount() {
        return jdbc.sql("SELECT count(*) FROM content.content_pack").query(Long.class).single();
    }

    static String tinyContent(String version, String mulTitle) {
        return """
            {"format":1,"version":"%s",
             "skills":[
               {"code":"M.MUL.FACTS.3-4","title":"Times tables 3 and 4","grade":3,"prerequisites":[]},
               {"code":"M.MUL.FACTS.6-9","title":"%s","grade":3,"gradeTo":4,"words":["times tables","multiply"],
                "prerequisites":[{"code":"M.MUL.FACTS.3-4","strength":"S"}]},
               {"code":"E.SPELL.AI_AY","title":"ai in the middle, ay at the end","grade":2,"prerequisites":[]}],
             "errorTags":[{"tag":"NEIGHBOUR_FACT","meaning":"Neighbouring fact"}],
             "items":[{"id":"0b8f6f1e-6c1e-4a52-9d55-3f1f3b0c9a01","version":1,"kind":"ITEM","type":"NUMBER",
                       "skill":"M.MUL.FACTS.6-9","difficulty":2,"stem":{"text":"7 × 8 = ?"},
                       "body":{"answer":56,"errorTags":{"49":"NEIGHBOUR_FACT"}},
                       "hint":"Think of 7 × 7 first.","explanation":"7 × 8 is 56.",
                       "source":"original","licence":"CC-BY-4.0",
                       "review":{"by":"content-owner","at":"2026-12-16","checklist":true}}],
             "wordlists":{"ai_ay":{"skill":"E.SPELL.AI_AY","rule":"ai/ay","words":["rain","play","day","wait","say"]}}}
            """.formatted(version, mulTitle);
    }

    static void writePack(String tag, String version, String content) throws IOException {
        writePack(tag, version, content, null);
    }

    static void writePack(String tag, String version, String content, String mediaPin) throws IOException {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        Path dir = Files.createDirectories(PACKS.resolve(tag));
        Files.write(dir.resolve("content.json"), bytes);
        Files.writeString(dir.resolve("manifest.json"), """
            {"format":1,"version":"%s","tag":"%s","commit":"test","contentFile":"content.json",
             "contentSha256":"%s","contentBytes":%d%s}
            """.formatted(version, tag, ContentPackImporter.sha256(bytes), bytes.length,
                mediaPin == null ? "" : ",\"media\":" + mediaPin));
    }

    static void copy(String resource, Path dir, String... files) throws IOException {
        Files.createDirectories(dir);
        for (String f : files) {
            try (InputStream in = ContentPackImportTest.class.getResourceAsStream(resource + f)) {
                Files.copy(in, dir.resolve(f));
            }
        }
    }

    static String realMediaPin() throws IOException {
        byte[] manifest = Files.readAllBytes(MEDIA.resolve("media-v0.1.0").resolve("manifest.json"));
        return "{\"tag\":\"media-v0.1.0\",\"manifestSha256\":\"%s\"}".formatted(ContentPackImporter.sha256(manifest));
    }

    static String imageContent(String version, String sha) {
        return """
            {"format":1,"version":"%s",
             "skills":[{"code":"M.MUL.FACTS.6-9","title":"Times tables 6, 7, 8 and 9","grade":3,"prerequisites":[]}],
             "errorTags":[],
             "items":[{"id":"0b8f6f1e-6c1e-4a52-9d55-3f1f3b0c9a02","version":1,"kind":"ITEM","type":"NUMBER",
                       "skill":"M.MUL.FACTS.6-9","difficulty":1,
                       "stem":{"text":"How many dots?","media":{"id":"mul-array-6x7","sha256":"%s"}},
                       "body":{"answer":42},"hint":"Count one row.","explanation":"6 × 7 = 42.",
                       "source":"original","licence":"CC-BY-4.0",
                       "review":{"by":"content-owner","at":"2026-12-16","checklist":true}}],
             "wordlists":{}}
            """.formatted(version, sha);
    }

    static void writeCorruptPack(String tag) throws IOException {
        writePack(tag, "9.9.9", tinyContent("9.9.9", "x"));
        Files.writeString(PACKS.resolve(tag).resolve("content.json"), tinyContent("9.9.9", "tampered"));
    }
}
