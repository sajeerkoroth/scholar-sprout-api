package org.scholarstride.scholarsprout.content.pack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.scholarstride.scholarsprout.content.pack.ContentPackImportTest.done;
import static org.scholarstride.scholarsprout.content.pack.ContentPackImportTest.failedWith;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Chapters in a content pack and GET /chapters (docs#62). All packs are synthetic; methods share one database. */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ChapterImportTest {

    static final String C01 = chapter("NCERT.TB5.C01", 5, 1, "Big Numbers", "M.TEST.ONE", "");
    static final String C02 = chapter("NCERT.TB5.C02", 5, 2, "Sharing", "M.TEST.TWO", "");
    static final String C10 = chapter("NCERT.TB5.C10", 5, 10, "Shapes", "M.TEST.ONE", "");
    static final String GRADE2 = chapter("NCERT.TB2.C01", 2, 1, "Counting", "M.TEST.ONE", "");
    static final String ENGLISH = chapter("NCERT.TE5.C01", 5, 1, "A Story", "E.TEST.ONE", "");

    static {
        try {
            pack("content-v8.0.0", "8.0.0", C10, C02, C01, GRADE2, ENGLISH);
            // Chapter 1 is retitled and mapped to another skill, chapter 2 is retired, the others are left out.
            pack("content-v8.1.0", "8.1.0", chapter("NCERT.TB5.C01", 5, 1, "Bigger Numbers", "M.TEST.TWO", ""),
                chapter("NCERT.TB5.C02", 5, 2, "Sharing", "M.TEST.TWO",
                    ",\"retired\":true,\"replacedBy\":\"NCERT.TB5.C10\""));
            pack("content-v8.2.0", "8.2.0", chapter("NCERT.TB5.C03", 5, 3, "Unknown skill", "M.TEST.NONE", ""));
            pack("content-v8.3.0", "8.3.0", chapter("NCERT.TB5.C03", 5, 3, "Two subjects",
                "M.TEST.ONE\",\"outcomes\":[\"O1\"]},{\"code\":\"E.TEST.ONE", ""));
            pack("content-v8.5.0", "8.5.0", C01.replace("\"title\":\"Big Numbers\",", ""));
            pack("content-v8.6.0", "8.6.0", C01.replace(",\"outcomes\":[\"O1\",\"O2\"]", ""));
            // Another publisher's book beside NCERT's: no PDF, and its questions follow an NCERT chapter's limits.
            String other = chapter("ACME.AM5.C01", 5, 1, "Sharing", "M.TEST.TWO", ",\"publisher\":\"Acme Books\"")
                .replace("\"book\":\"test-book\"", "\"book\":\"a-maths-book\"").replaceAll("\"source\":\"[^\"]*\",", "")
                .replace("\"note\":\"test\"", "\"limits_from\":[\"NCERT.TB5.C02\"]");
            pack("content-v8.7.0", "8.7.0", other, C01, C02);
            pack("content-v8.8.0", "8.8.0", C01.replaceAll("\"source\":\"[^\"]*\",", ""));
            // A pack from before chapters existed.
            ContentPackImportTest.writePack("content-v8.4.0", "8.4.0",
                ContentPackImportTest.tinyContent("8.4.0", "Times tables"));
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
    WebApplicationContext context;

    @Autowired
    JdbcClient jdbc;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    @Order(1)
    void anySignedInUserGetsAnEmptyListBeforeChaptersAreImported() throws Exception {
        mvc.perform(get("/api/v1/chapters?grade=5&subject=MATHS")).andExpect(status().isUnauthorized());
        for (String role : List.of("STUDENT", "PARENT", "ADMIN")) {
            mvc.perform(get("/api/v1/chapters?grade=5&subject=MATHS").with(ContentPackImportTest.as(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        }
    }

    @Test
    @Order(2)
    void gradeAndSubjectAreRequiredAndChecked() throws Exception {
        for (String query : List.of("", "?grade=5", "?subject=MATHS", "?grade=13&subject=MATHS",
            "?grade=-1&subject=MATHS", "?grade=five&subject=MATHS", "?grade=5&subject=ART")) {
            mvc.perform(get("/api/v1/chapters" + query).with(ContentPackImportTest.as("PARENT")))
                .andExpect(status().isBadRequest());
        }
    }

    @Test
    @Order(3)
    void importsChaptersAndListsThemByNumber() throws Exception {
        importPack("content-v8.0.0").andExpect(done())
            .andExpect(jsonPath("$.result.alreadyImported").value(false))
            .andExpect(jsonPath("$.result.counts.chapters").value(5));

        chapters(5, "MATHS")
            .andExpect(jsonPath("$[*].code", org.hamcrest.Matchers.contains("NCERT.TB5.C01", "NCERT.TB5.C02",
                "NCERT.TB5.C10")))
            .andExpect(jsonPath("$[0].book").value("Test Book"))
            .andExpect(jsonPath("$[0].number").value(1))
            .andExpect(jsonPath("$[0].title").value("Big Numbers"))
            .andExpect(jsonPath("$[0].sourceUrl").value("https://ncert.nic.in/textbook/pdf/test1.pdf"))
            .andExpect(jsonPath("$[0].outcomes.length()").value(2))
            .andExpect(jsonPath("$[0].outcomes[0].id").value("O1"))
            .andExpect(jsonPath("$[0].outcomes[0].text").value("Counts a pile of beans."))
            .andExpect(jsonPath("$[0].offlineActivities[0]").value("Count beans at home."));
        // Exactly this grade, and the subject comes from the mapped skills.
        chapters(2, "MATHS").andExpect(jsonPath("$[*].code", org.hamcrest.Matchers.contains("NCERT.TB2.C01")));
        chapters(5, "ENGLISH").andExpect(jsonPath("$[*].code", org.hamcrest.Matchers.contains("NCERT.TE5.C01")));
        assertThat(skillsOf("NCERT.TB5.C01")).containsExactly("M.TEST.ONE [\"O1\", \"O2\"]");
    }

    @Test
    @Order(4)
    void importingTheSamePackAgainIsANoOp() throws Exception {
        List<String> before = rowVersions();
        importPack("content-v8.0.0").andExpect(done())
            .andExpect(jsonPath("$.result.alreadyImported").value(true))
            .andExpect(jsonPath("$.result.counts.chapters").value(5));
        assertThat(rowVersions()).hasSize(10).isEqualTo(before);
    }

    @Test
    @Order(5)
    void packsWithBrokenChaptersAreRejectedAndChangeNothing() throws Exception {
        List<String> before = rowVersions();
        // Unknown skill, two subjects, no title, a skill without outcomes, an NCERT chapter without its PDF.
        for (String tag : List.of("content-v8.2.0", "content-v8.3.0", "content-v8.5.0", "content-v8.6.0",
            "content-v8.8.0")) {
            importPack(tag).andExpect(failedWith("PACK_CORRUPT"));
        }
        assertThat(rowVersions()).isEqualTo(before);
    }

    @Test
    @Order(6)
    void aNewPackUpdatesAndRetiresChaptersButNeverDeletesThem() throws Exception {
        importPack("content-v8.1.0").andExpect(done());
        chapters(5, "MATHS")
            .andExpect(jsonPath("$[*].title", org.hamcrest.Matchers.contains("Bigger Numbers", "Shapes")));
        assertThat(skillsOf("NCERT.TB5.C01")).containsExactly("M.TEST.TWO [\"O1\", \"O2\"]");
        assertThat(jdbc.sql("SELECT replaced_by FROM content.chapter WHERE retired").query(String.class).list())
            .containsExactly("NCERT.TB5.C10");
        assertThat(jdbc.sql("SELECT count(*) FROM content.chapter").query(Long.class).single()).isEqualTo(5);
    }

    @Test
    @Order(7)
    void aPackFromBeforeChaptersStillImports() throws Exception {
        importPack("content-v8.4.0").andExpect(done()).andExpect(jsonPath("$.result.counts.chapters").value(0));
        assertThat(jdbc.sql("SELECT count(*) FROM content.chapter").query(Long.class).single()).isEqualTo(5);
    }

    @Test
    @Order(8)
    void anActivePackWhoseChaptersWereNeverStoredIsImportedAgain() throws Exception {
        importPack("content-v8.0.0").andExpect(done());
        // As if an API from before chapters had imported the pack.
        jdbc.sql("DELETE FROM content.chapter").update();
        importPack("content-v8.0.0").andExpect(done()).andExpect(jsonPath("$.result.alreadyImported").value(false));
        chapters(5, "MATHS").andExpect(jsonPath("$.length()").value(3));
        importPack("content-v8.0.0").andExpect(jsonPath("$.result.alreadyImported").value(true));
    }

    @Test
    @Order(9)
    void aBookOfAnotherPublisherIsListedAfterNcertWithoutAPdf() throws Exception {
        jdbc.sql("DELETE FROM content.chapter").update();
        importPack("content-v8.7.0").andExpect(done());
        chapters(5, "MATHS")
            .andExpect(jsonPath("$[*].code", org.hamcrest.Matchers.contains("NCERT.TB5.C01", "NCERT.TB5.C02",
                "ACME.AM5.C01")))
            .andExpect(jsonPath("$[*].publisher", org.hamcrest.Matchers.contains("NCERT", "NCERT", "Acme Books")))
            .andExpect(jsonPath("$[2].book").value("A Maths Book"))
            .andExpect(jsonPath("$[2].sourceUrl").doesNotExist());
        assertThat(jdbc.sql("SELECT chapter_code || limits_from FROM content.chapter_skill ORDER BY 1")
            .query(String.class).list())
            .containsExactlyInAnyOrder("ACME.AM5.C01[\"NCERT.TB5.C02\"]", "NCERT.TB5.C01[]", "NCERT.TB5.C02[]");
    }

    private ResultActions importPack(String tag) throws Exception {
        return ContentPackImportTest.importPack(mvc, tag);
    }

    private ResultActions chapters(int grade, String subject) throws Exception {
        return mvc.perform(get("/api/v1/chapters?grade=" + grade + "&subject=" + subject)
            .with(ContentPackImportTest.as("PARENT"))).andExpect(status().isOk());
    }

    private List<String> skillsOf(String chapter) {
        return jdbc.sql("SELECT skill_code || ' ' || outcomes FROM content.chapter_skill WHERE chapter_code = ? ORDER BY 1")
            .param(chapter).query(String.class).list();
    }

    /** Changes when any chapter row is rewritten, even with the same values. */
    private List<String> rowVersions() {
        return jdbc.sql("""
                SELECT code || ' ' || xmin || ' ' || ctid FROM content.chapter
                UNION ALL
                SELECT chapter_code || skill_code || ' ' || xmin || ' ' || ctid FROM content.chapter_skill
                ORDER BY 1
                """).query(String.class).list();
    }

    private static void pack(String tag, String version, String... chapters) throws IOException {
        ContentPackImportTest.writePack(tag, version, """
            {"format":1,"version":"%s",
             "skills":[{"code":"M.TEST.ONE","title":"One","grade":2,"prerequisites":[]},
                       {"code":"M.TEST.TWO","title":"Two","grade":5,"prerequisites":[]},
                       {"code":"E.TEST.ONE","title":"One","grade":5,"prerequisites":[]}],
             "errorTags":[],"items":[],"wordlists":{},"chapters":[%s]}
            """.formatted(version, String.join(",", chapters)));
    }

    private static String chapter(String code, int grade, int number, String title, String skill, String extra) {
        return """
            {"code":"%s","book":"test-book","grade":%d,"chapter":%d,"title":"%s","edition":"Test edition",
             "source":"https://ncert.nic.in/textbook/pdf/test%d.pdf",
             "outcomes":[{"id":"O1","text":"Counts a pile of beans."},{"id":"O2","text":"Shares beans equally."}],
             "scope":{"numbers":"to 20"},"skills":[{"code":"%s","outcomes":["O1","O2"],"note":"test"}],
             "offline_activities":["Count beans at home."],
             "review":{"by":"test","human":{"by":"test","date":"2026-01-01"}}%s}
            """.formatted(code, grade, number, title, number, skill, extra);
    }
}
