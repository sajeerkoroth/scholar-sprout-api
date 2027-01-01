package org.scholarstride.scholarsprout.content.pack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import tools.jackson.databind.json.JsonMapper;

/** Reading stories in a content pack (docs#179). All packs are synthetic; this class uses the tags v5 (see MissionImportTest). */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class PassageImportTest {

    static final String QUESTION = "00000000-0000-4000-8000-0000000005d0";
    static final byte[] DRAWING = "<svg viewBox='0 0 3 3'/>".getBytes(StandardCharsets.UTF_8);
    static final String SHA = ContentPackImporter.sha256(DRAWING);
    static final String STORY = """
        {"code":"E.PASSAGE.TEST","title":"A story","level":"R1","grade":2,
         "cover":{"type":"image","id":"drawing","sha256":"%1$s"},
         "parts":[{"pages":[{"picture":{"type":"image","id":"drawing","sha256":"%1$s"},"text":[["One.","Two."],["Three."]]}],
                   "questions":[{"skill":"E.TEST.ONE","item":"%2$s"}]}],
         "words":[{"word":"two","meaning":"one and one"}],
         "credit":{"text":"By A. Test","licence":"CC BY 4.0","sourceUrl":"https://example.org/s","changes":"cut"}}"""
        .formatted(SHA, QUESTION);
    static final String ITEM = """
        {"id":"%s","version":1,"kind":"ITEM","type":"MCQ","skill":"E.TEST.ONE","difficulty":1,"stem":{"text":"Which?"},
         "body":{"options":[{"text":"A","correct":true},{"text":"B","correct":false,"errorTag":"UNCLASSIFIED"}]},
         "hint":"Look.","explanation":"This one.","evidence":{"page":1,"sentences":[3]}}""".formatted(QUESTION);

    static {
        try {
            String pin = mediaPack();
            pack(0, STORY, ITEM, pin);
            pack(1, STORY.replace("\"grade\":2", "\"grade\":2,\"retired\":true"), ITEM, pin);
            pack(2, STORY, ITEM.replace("[3]", "[4]"), pin); // no such sentence
            pack(3, STORY, ITEM.replace("\"page\":1", "\"page\":2"), pin);
            pack(4, STORY, ITEM.replace(",\"evidence\":{\"page\":1,\"sentences\":[3]}", ""), pin);
            pack(5, STORY, ITEM.replace("\"hint\"", "\"pools\":[\"PRACTICE\"],\"hint\""), pin);
            pack(6, STORY, "", pin);
            pack(7, STORY.replace("\"R1\"", "\"R9\""), ITEM, pin);
            pack(8, STORY.replace("[[\"One.\",\"Two.\"],[\"Three.\"]]", "[]"), ITEM, pin);
            pack(9, STORY.replace("\"licence\":\"CC BY 4.0\",", ""), ITEM, pin);
            pack(10, STORY.replaceFirst(SHA, "1".repeat(64)), ITEM, pin);
            pack(11, STORY, ITEM, null);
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

    @Test
    void storiesAreStoredWithServedPicturesAndBrokenOnesRefused() {
        try {
            for (int i = 2; i <= 11; i++) {
                String tag = "content-v5." + i + ".0";
                assertThatThrownBy(() -> importer.importPack(tag)).as(tag).isInstanceOf(ContentPackException.class);
            }
            assertThat(jdbc.sql("SELECT count(*) FROM content.passage").query(Long.class).single()).isZero();

            assertThat(importer.importPack("content-v5.0.0").counts().passages()).isEqualTo(1);
            assertThat(json.readTree(jdbc.sql("SELECT parts::text FROM content.passage").query(String.class).single()))
                .isEqualTo(json.readTree("""
                    [[{"picture":{"type":"image","url":"/api/v1/media/%s","alt":"A drawing."},
                       "text":[["One.","Two."],["Three."]]}]]""".formatted(SHA)));
            assertThat(json.readTree(jdbc.sql("SELECT questions::text FROM content.passage").query(String.class).single()))
                .isEqualTo(json.readTree("[[{\"skill\":\"E.TEST.ONE\",\"item\":\"" + QUESTION + "\"}]]"));
            assertThat(importer.importPack("content-v5.0.0").alreadyImported()).isTrue();

            // As if an API from before stories had imported the pack.
            jdbc.sql("DELETE FROM content.passage").update();
            assertThat(importer.importPack("content-v5.0.0").alreadyImported()).isFalse();
            importer.importPack("content-v5.1.0");
            assertThat(jdbc.sql("SELECT retired FROM content.passage").query(Boolean.class).single()).isTrue();
        } finally { // other test classes on this database count the pictures
            jdbc.sql("DELETE FROM content.passage").update();
            jdbc.sql("DELETE FROM content.pack_item WHERE item_id = ?::uuid").param(QUESTION).update();
            jdbc.sql("DELETE FROM content.item WHERE id = ?::uuid").param(QUESTION).update();
            jdbc.sql("DELETE FROM content.media WHERE media_tag = 'media-v5.0.0'").update();
        }
    }

    private static String mediaPack() throws IOException {
        Path dir = Files.createDirectories(ContentPackImportTest.MEDIA.resolve("media-v5.0.0"));
        byte[] data = "{\"format\":1,\"tag\":\"media-v5.0.0\",\"files\":{\"%s\":\"%s\"}}"
            .formatted(SHA, Base64.getEncoder().encodeToString(DRAWING)).getBytes(StandardCharsets.UTF_8);
        byte[] manifest = """
            {"format":1,"tag":"media-v5.0.0","dataSha256":"%s","media":[
              {"id":"drawing","sha256":"%s","mime":"image/svg+xml","bytes":%d,"alt":"A drawing.","source":"original",
               "licence":"All rights reserved, ScholarSprout"}]}
            """.formatted(ContentPackImporter.sha256(data), SHA, DRAWING.length).getBytes(StandardCharsets.UTF_8);
        Files.write(dir.resolve("media.json"), data);
        Files.write(dir.resolve("manifest.json"), manifest);
        return "{\"tag\":\"media-v5.0.0\",\"manifestSha256\":\"%s\"}".formatted(ContentPackImporter.sha256(manifest));
    }

    private static void pack(int minor, String story, String item, String mediaPin) throws IOException {
        String version = "5." + minor + ".0";
        ContentPackImportTest.writePack("content-v" + version, version, """
            {"format":1,"version":"%s","skills":[{"code":"E.TEST.ONE","title":"One","grade":2,"prerequisites":[]}],
             "errorTags":[],"items":[%s],"wordlists":{},"chapters":[],"missions":[],"passages":[%s]}
            """.formatted(version, item, story), mediaPin);
    }
}
