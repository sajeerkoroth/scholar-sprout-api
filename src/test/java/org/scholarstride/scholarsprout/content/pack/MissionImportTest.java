package org.scholarstride.scholarsprout.content.pack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Missions in a content pack (docs#106). All packs are synthetic. The import tests share one pack folder, so each class
 * needs its own tags: here v6, ChapterImportTest v8, ContentPackImportTest v9.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class MissionImportTest {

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
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @DynamicPropertySource
    static void packFolder(DynamicPropertyRegistry registry) {
        registry.add("scholarsprout.content.source", () -> "local");
        registry.add("scholarsprout.content.local-dir", ContentPackImportTest.PACKS::toString);
    }

    @Autowired
    ContentPackImporter importer;

    @Autowired
    JdbcClient jdbc;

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
        ContentPackImportTest.writePack(tag, version, """
            {"format":1,"version":"%s",
             "skills":[{"code":"M.TEST.ONE","title":"One","grade":2,"prerequisites":[]},
                       {"code":"M.TEST.TWO","title":"Two","grade":5,"prerequisites":[{"code":"M.TEST.ONE","strength":"S"}]}],
             "errorTags":[],"items":[],"wordlists":{},
             "chapters":[{"code":"NCERT.TB5.C09","book":"test-book","grade":5,"chapter":9,"title":"Test",
               "edition":"Test edition","source":"https://ncert.nic.in/textbook/pdf/test9.pdf",
               "outcomes":[{"id":"O1","text":"Counts a pile of beans."}],
               "skills":[{"code":"M.TEST.ONE","outcomes":["O1"]}],"offline_activities":[]}],
             "missions":[%s]}
            """.formatted(version, mission));
    }
}
