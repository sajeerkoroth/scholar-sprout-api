package org.scholarstride.scholarsprout.content.pack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Imports packs from a local folder into a real PostgreSQL. content-v0.1.0 is the real first release of
 * scholar-sprout-content; the v9 packs are synthetic. Methods run in order because they share one database.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ContentPackImportTest {

    static final Path PACKS;

    static {
        try {
            PACKS = Files.createTempDirectory("packs");
            Path real = Files.createDirectories(PACKS.resolve("content-v0.1.0"));
            for (String f : List.of("manifest.json", "content.json")) {
                try (InputStream in = ContentPackImportTest.class.getResourceAsStream("/packs/content-v0.1.0/" + f)) {
                    Files.copy(in, real.resolve(f));
                }
            }
            writePack("content-v9.0.0", "9.0.0", tinyContent("9.0.0", "Times tables 6, 7, 8 and 9"));
            writeCorruptPack("content-v9.9.9");
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @DynamicPropertySource
    static void packFolder(DynamicPropertyRegistry registry) {
        registry.add("scholarsprout.content.source", () -> "local");
        registry.add("scholarsprout.content.local-dir", PACKS::toString);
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
    void unknownOrMalformedTagIs404() throws Exception {
        mvc.perform(post("/api/v1/admin/content-packs/content-v7.7.7/import").with(as("ADMIN")))
            .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/admin/content-packs/..%2Fsecrets/import").with(as("ADMIN")))
            .andExpect(status().is4xxClientError());
    }

    @Test
    @Order(3)
    void corruptPackIsRejectedAndChangesNothing() throws Exception {
        mvc.perform(post("/api/v1/admin/content-packs/content-v9.9.9/import").with(as("ADMIN")))
            .andExpect(status().isUnprocessableContent());
        assertThat(packCount()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM content.skill").query(Long.class).single()).isZero();
    }

    @Test
    @Order(4)
    void importsTheFirstRealRelease() throws Exception {
        mvc.perform(post("/api/v1/admin/content-packs/content-v0.1.0/import").with(as("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tag").value("content-v0.1.0"))
            .andExpect(jsonPath("$.version").value("0.1.0"))
            .andExpect(jsonPath("$.active").value(true))
            .andExpect(jsonPath("$.alreadyImported").value(false))
            .andExpect(jsonPath("$.counts.skills").value(157))
            .andExpect(jsonPath("$.counts.wordlists").value(1));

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
        mvc.perform(post("/api/v1/admin/content-packs/content-v0.1.0/import").with(as("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.alreadyImported").value(true));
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
        mvc.perform(post("/api/v1/admin/content-packs/content-v9.0.0/import").with(as("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.counts.items").value(1));
        assertThat(jdbc.sql("SELECT tag FROM content.content_pack WHERE active").query(String.class).list())
            .containsExactly("content-v9.0.0");
        assertThat(jdbc.sql("SELECT body->>'hint' FROM content.item").query(String.class).single())
            .isEqualTo("Think of 7 × 7 first.");
        assertThat(jdbc.sql("SELECT count(*) FROM content.pack_item").query(Long.class).single()).isEqualTo(1);
        // Skill codes are permanent: the small pack does not delete the 157 skills of the first one.
        assertThat(jdbc.sql("SELECT count(*) FROM content.skill").query(Long.class).single()).isEqualTo(157);
        assertThat(jdbc.sql("SELECT title FROM content.skill WHERE code = 'M.MUL.FACTS.6-9'").query(String.class).single())
            .isEqualTo("Times tables 6, 7, 8 and 9");
    }

    @Test
    @Order(8)
    void sameTagWithDifferentContentIsAConflict() throws Exception {
        writePack("content-v9.0.0", "9.0.0", tinyContent("9.0.0", "Changed title"));
        mvc.perform(post("/api/v1/admin/content-packs/content-v9.0.0/import").with(as("ADMIN")))
            .andExpect(status().isConflict());
        assertThat(jdbc.sql("SELECT title FROM content.skill WHERE code = 'M.MUL.FACTS.6-9'").query(String.class).single())
            .isEqualTo("Times tables 6, 7, 8 and 9");
    }

    private long packCount() {
        return jdbc.sql("SELECT count(*) FROM content.content_pack").query(Long.class).single();
    }

    static String tinyContent(String version, String mulTitle) {
        return """
            {"format":1,"version":"%s",
             "skills":[
               {"code":"M.MUL.FACTS.3-4","title":"Times tables 3 and 4","grade":3,"prerequisites":[]},
               {"code":"M.MUL.FACTS.6-9","title":"%s","grade":3,"gradeTo":4,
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
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        Path dir = Files.createDirectories(PACKS.resolve(tag));
        Files.write(dir.resolve("content.json"), bytes);
        Files.writeString(dir.resolve("manifest.json"), """
            {"format":1,"version":"%s","tag":"%s","commit":"test","contentFile":"content.json",
             "contentSha256":"%s","contentBytes":%d}
            """.formatted(version, tag, ContentPackImporter.sha256(bytes), bytes.length));
    }

    static void writeCorruptPack(String tag) throws IOException {
        writePack(tag, "9.9.9", tinyContent("9.9.9", "x"));
        Files.writeString(PACKS.resolve(tag).resolve("content.json"), tinyContent("9.9.9", "tampered"));
    }
}
