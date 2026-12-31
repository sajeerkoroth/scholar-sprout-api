package org.scholarstride.scholarsprout.content.pack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Missions in a content pack (docs#106). All packs are synthetic. The import tests share one pack folder, so each class
 * needs its own tags: here v6, ChapterImportTest v8, ContentPackImportTest v9.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class MissionImportTest {

    static final String RECAP = "{\"kind\":\"recap\",\"say\":\"Well done!\"}";
    /** A picture on the step itself and one inside a choice. */
    static final String IMAGES = """
        ,{"kind":"choose","say":"Which one?","pics":[{"type":"image","id":"photo","sha256":"%s","caption":"A test photo."}],
          "options":[{"text":"This","right":true,"reply":"Yes!","pics":[{"type":"image","id":"drawing","sha256":"%s"}]},
                     {"text":"That","right":false,"reply":"Not yet.","pics":[{"type":"icons","icon":"X","count":2}]}]}""";
    static final String QUESTION = "00000000-0000-4000-8000-0000000006d0";
    static final byte[] PHOTO = "<svg viewBox='0 0 1 1'/>".getBytes(StandardCharsets.UTF_8);
    static final byte[] DRAWING = "<svg viewBox='0 0 2 2'/>".getBytes(StandardCharsets.UTF_8);

    static {
        try {
            pack("content-v6.0.0", "6.0.0", mission("Same share", "M.TEST.ONE", "scale-up", ""));
            pack("content-v6.1.0", "6.1.0", mission("New title", "M.TEST.ONE", "carry-2d+2d", ",\"retired\":true"));
            pack("content-v6.2.0", "6.2.0", mission("Not taught", "M.TEST.TWO", "scale-up", ""));
            pack("content-v6.3.0", "6.3.0", mission("Bad atom", "M.TEST.ONE", "a,b", ""));
            pack("content-v6.4.0", "6.4.0", mission("No steps", "M.TEST.ONE", "scale-up", "").replace(
                "{\"kind\":\"recap\",\"say\":\"Well done!\"}", ""));
            pack("content-v6.5.0", "6.5.0", topic("\"skill\":\"M.TEST.TWO\",\"grade\":5", "M.TEST.ONE"));
            pack("content-v6.6.0", "6.6.0", topic("\"skill\":\"M.TEST.TWO\",\"grade\":4", "M.TEST.TWO")); // not taught in 4
            pack("content-v6.7.0", "6.7.0", topic("\"skill\":\"M.TEST.TWO\"", "M.TEST.TWO"));
            pack("content-v6.8.0", "6.8.0", topic("\"skill\":\"M.TEST.ONE\",\"grade\":2", "M.TEST.TWO")); // not its prerequisite
            pack("content-v6.9.0", "6.9.0",
                topic("\"skill\":\"M.TEST.TWO\",\"grade\":5,\"chapter\":\"NCERT.TB5.C09\"", "M.TEST.ONE"));
            String pin = mediaPack();
            pack("content-v6.10.0", "6.10.0", mission("Pictures", "M.TEST.ONE", "scale-up", "").replace(RECAP, RECAP + IMAGES
                .formatted(sha(PHOTO), sha(DRAWING))), pin);
            pack("content-v6.11.0", "6.11.0", mission("Old picture", "M.TEST.ONE", "scale-up", "").replace(RECAP, RECAP + IMAGES
                .formatted("1".repeat(64), sha(DRAWING))), pin);
            pack("content-v6.12.0", "6.12.0", mission("No media", "M.TEST.ONE", "scale-up", "").replace(RECAP, RECAP + IMAGES
                .formatted(sha(PHOTO), sha(DRAWING))));
            // Written questions (docs#184): 13 is good, 14 names one of another skill, 15 one that is not there.
            pack("content-v6.13.0", "6.13.0", asking("Asks", "M.TEST.ONE", QUESTION), pin, question(sha(DRAWING)));
            pack("content-v6.14.0", "6.14.0", asking("Wrong skill", "M.TEST.ONE", QUESTION), pin,
                question(sha(DRAWING)).replace("M.TEST.ONE", "M.TEST.TWO"));
            pack("content-v6.15.0", "6.15.0", asking("Missing", "M.TEST.ONE", QUESTION), pin, "");
            pack("content-v6.16.0", "6.16.0", asking("Old picture", "M.TEST.ONE", QUESTION), pin, question("1".repeat(64)));
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @DynamicPropertySource
    static void packFolder(DynamicPropertyRegistry registry) {
        registry.add("scholarsprout.content.source", () -> "local");
        registry.add("scholarsprout.content.local-dir", ContentPackImportTest.PACKS::toString);
        registry.add("scholarsprout.content.media-local-dir", ContentPackImportTest.MEDIA::toString);
    }

    @Autowired
    ContentPackImporter importer;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    JsonMapper json;

    @Autowired
    WebApplicationContext context;

    @Test
    void missionsAreStoredUpdatedAndNeverHalfImported() {
        assertThat(importer.importPack("content-v6.0.0").counts().missions()).isEqualTo(1);
        assertThat(titles()).containsExactly("Same share");
        assertThat(importer.importPack("content-v6.0.0").alreadyImported()).isTrue();

        // As if an API from before missions had imported the pack.
        jdbc.sql("DELETE FROM content.mission").update();
        assertThat(importer.importPack("content-v6.0.0").alreadyImported()).isFalse();
        assertThat(titles()).containsExactly("Same share");

        for (String tag : List.of("content-v6.2.0", "content-v6.3.0", "content-v6.4.0")) {
            assertThatThrownBy(() -> importer.importPack(tag)).isInstanceOf(ContentPackException.class);
        }
        assertThat(titles()).containsExactly("Same share");

        importer.importPack("content-v6.1.0");
        assertThat(titles()).isEmpty();
        assertThat(jdbc.sql("SELECT title FROM content.mission WHERE retired").query(String.class).list())
            .containsExactly("New title");
    }

    @Test
    void aTopicLessonHasASkillAndAGradeInsteadOfAChapter() {
        importer.importPack("content-v6.5.0");
        assertThat(jdbc.sql("SELECT skill_code || ' ' || grade FROM content.mission WHERE chapter_code IS NULL")
            .query(String.class).list()).containsExactly("M.TEST.TWO 5");
        for (int minor = 6; minor <= 9; minor++) {
            String tag = "content-v6." + minor + ".0";
            assertThatThrownBy(() -> importer.importPack(tag)).as(tag).isInstanceOf(ContentPackException.class);
        }
        jdbc.sql("DELETE FROM content.mission WHERE chapter_code IS NULL").update();
    }

    @Test
    void picturesAreServedByAddressAndKeepTheirCredit() throws Exception {
        try {
            for (String tag : List.of("content-v6.11.0", "content-v6.12.0")) {
                assertThatThrownBy(() -> importer.importPack(tag)).as(tag).isInstanceOf(ContentPackException.class);
            }
            importer.importPack("content-v6.10.0");
            JsonNode step = json.readTree(jdbc.sql("SELECT steps::text FROM content.mission WHERE title = 'Pictures'")
                .query(String.class).single()).get(1);
            assertThat(step.path("pics").get(0)).isEqualTo(json.readTree("""
                {"type":"image","caption":"A test photo.","url":"/api/v1/media/%s","alt":"A photo."}""".formatted(sha(PHOTO))));
            assertThat(step.path("options").get(0).path("pics").get(0)).isEqualTo(json.readTree("""
                {"type":"image","url":"/api/v1/media/%s","alt":"A drawing."}""".formatted(sha(DRAWING))));
            assertThat(step.path("options").get(1).path("pics").get(0).path("icon").asString("")).isEqualTo("X");

            // Without signing in, and only the picture that needs a credit.
            String credits = mvc().perform(get("/api/v1/media/credits")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
            assertThat(json.readTree(credits)).isEqualTo(json.readTree("""
                [{"url":"/api/v1/media/%s","alt":"A photo.","credit":"Photo: A. Test, CC BY 4.0","licence":"CC BY 4.0",
                  "sourceUrl":"https://example.org/p","changes":"cropped"}]""".formatted(sha(PHOTO))));
        } finally { // other test classes on this database count the pictures
            jdbc.sql("DELETE FROM content.media WHERE media_tag = 'media-v6.0.0'").update();
            jdbc.sql("DELETE FROM content.mission WHERE title = 'Pictures'").update();
        }
    }

    @Test
    void aCheckMayNameAWrittenQuestionOfThePack() throws Exception {
        try {
            for (String tag : List.of("content-v6.14.0", "content-v6.15.0", "content-v6.16.0")) {
                assertThatThrownBy(() -> importer.importPack(tag)).as(tag).isInstanceOf(ContentPackException.class);
            }
            importer.importPack("content-v6.13.0");
            assertThat(json.readTree(jdbc.sql("SELECT checks::text FROM content.mission WHERE title = 'Asks'")
                .query(String.class).single())).isEqualTo(json.readTree("""
                    [{"skill":"M.TEST.ONE","item":"%s"}]""".formatted(QUESTION)));
            mvc().perform(get("/api/v1/admin/items/" + QUESTION).with(jwt().authorities(
                    new SimpleGrantedAuthority("ROLE_ADMIN")))).andExpect(status().isOk())
                .andExpect(jsonPath("$.body.options[0].media.url").value("/api/v1/media/" + sha(DRAWING)))
                .andExpect(jsonPath("$.body.options[0].media.alt").value("A drawing."));
        } finally {
            jdbc.sql("DELETE FROM content.pack_item WHERE item_id = ?::uuid").param(QUESTION).update();
            jdbc.sql("DELETE FROM content.item WHERE id = ?::uuid").param(QUESTION).update();
            jdbc.sql("DELETE FROM content.media WHERE media_tag = 'media-v6.0.0'").update();
            jdbc.sql("DELETE FROM content.mission WHERE title = 'Asks'").update();
        }
    }

    private static String asking(String title, String skill, String item) {
        return mission(title, skill, "x", "").replace("\"atom\":\"x\"", "\"item\":\"" + item + "\"");
    }

    private static String question(String sha) {
        return """
            {"id":"%s","version":1,"kind":"ITEM","type":"MCQ","skill":"M.TEST.ONE","difficulty":1,"stem":{"text":"Which?"},
             "body":{"shuffle":true,"options":[{"media":{"id":"drawing","sha256":"%s"},"correct":true},
               {"text":"B","correct":false,"errorTag":"UNCLASSIFIED"}]},"hint":"Look.","explanation":"This one."}
            """.formatted(QUESTION, sha);
    }

    private MockMvc mvc() {
        return MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static String sha(byte[] bytes) {
        return ContentPackImporter.sha256(bytes);
    }

    /** A media release with a photo that needs a credit and a drawing of our own; returns the pin. */
    private static String mediaPack() throws IOException {
        Path dir = Files.createDirectories(ContentPackImportTest.MEDIA.resolve("media-v6.0.0"));
        byte[] data = """
            {"format":1,"tag":"media-v6.0.0","files":{"%s":"%s","%s":"%s"}}
            """.formatted(sha(PHOTO), Base64.getEncoder().encodeToString(PHOTO), sha(DRAWING),
                Base64.getEncoder().encodeToString(DRAWING)).getBytes(StandardCharsets.UTF_8);
        byte[] manifest = """
            {"format":1,"tag":"media-v6.0.0","dataSha256":"%s","media":[
              {"id":"photo","sha256":"%s","mime":"image/svg+xml","bytes":%d,"alt":"A photo.","source":"Test archive",
               "licence":"CC BY 4.0","author":"A. Test","credit":"Photo: A. Test, CC BY 4.0","url":"https://example.org/p","changes":"cropped"},
              {"id":"drawing","sha256":"%s","mime":"image/svg+xml","bytes":%d,"alt":"A drawing.","source":"original",
               "licence":"All rights reserved, ScholarSprout"}]}
            """.formatted(sha(data), sha(PHOTO), PHOTO.length, sha(DRAWING), DRAWING.length).getBytes(StandardCharsets.UTF_8);
        Files.write(dir.resolve("media.json"), data);
        Files.write(dir.resolve("manifest.json"), manifest);
        return "{\"tag\":\"media-v6.0.0\",\"manifestSha256\":\"%s\"}".formatted(sha(manifest));
    }

    private List<String> titles() {
        return jdbc.sql("SELECT title FROM content.mission WHERE NOT retired").query(String.class).list();
    }

    private static String mission(String title, String skill, String atom, String extra) {
        return """
            {"code":"NCERT.TB5.C09.M1","chapter":"NCERT.TB5.C09","number":1,"title":"%s","minutes":4,"outcomes":["O1"],
             "check":[{"skill":"%s","atom":"%s"}],"steps":[{"kind":"recap","say":"Well done!"}],
             "review":{"by":"test","human":{"by":"test","date":"2026-01-01"}}%s}
            """.formatted(title, skill, atom, extra);
    }

    private static String topic(String belongs, String checked) {
        return """
            {"code":"M.TEST.TWO.L1",%s,"number":1,"title":"A topic lesson","minutes":4,
             "check":[{"skill":"%s","atom":"scale-up"}],"steps":[{"kind":"recap","say":"Well done!"}],
             "review":{"by":"test","human":{"by":"test","date":"2026-01-01"}}}
            """.formatted(belongs, checked);
    }

    private static void pack(String tag, String version, String mission) throws IOException {
        pack(tag, version, mission, null);
    }

    private static void pack(String tag, String version, String mission, String mediaPin) throws IOException {
        pack(tag, version, mission, mediaPin, "");
    }

    private static void pack(String tag, String version, String mission, String mediaPin, String items) throws IOException {
        ContentPackImportTest.writePack(tag, version, """
            {"format":1,"version":"%s",
             "skills":[{"code":"M.TEST.ONE","title":"One","grade":2,"prerequisites":[]},
                       {"code":"M.TEST.TWO","title":"Two","grade":5,"prerequisites":[{"code":"M.TEST.ONE","strength":"S"}]}],
             "errorTags":[],"items":[%s],"wordlists":{},
             "chapters":[{"code":"NCERT.TB5.C09","book":"test-book","grade":5,"chapter":9,"title":"Test",
               "edition":"Test edition","source":"https://ncert.nic.in/textbook/pdf/test9.pdf",
               "outcomes":[{"id":"O1","text":"Counts a pile of beans."}],
               "skills":[{"code":"M.TEST.ONE","outcomes":["O1"]}],"offline_activities":[]}],
             "missions":[%s]}
            """.formatted(version, items, mission), mediaPin);
    }
}
