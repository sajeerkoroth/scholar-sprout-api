package org.scholarstride.scholarsprout.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.as;
import static org.scholarstride.scholarsprout.practice.PracticeSessionTest.child;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.content.pack.ContentPackImporter;
import org.scholarstride.scholarsprout.practice.PointsTest.MovableClock;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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

/**
 * A child's textbook and current chapter (docs#118) through the real endpoints. Synthetic family: parent-1 has child-g5
 * and child-g2, parent-2 has child-other. Two Grade 5 books and one Grade 2 book.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, PointsTest.TestClock.class})
class ChildBookTest {

    static final String KID = "child-g5";
    static final String BOOK = book("NCERT", "Test Book");
    static final String OTHER_BOOK = book("Test Press", "Other Book");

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
    String books;
    String myBooks = "/api/v1/me/books";

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        importer.importPack("content-v0.2.0");
        clock.now = PointsTest.WEDNESDAY;
        clean();
        books = "/api/v1/children/" + profile(KID, "parent-1", 5) + "/books";
        profile("child-g2", "parent-1", 2);
        profile("child-other", "parent-2", 5);
        jdbc.sql("DELETE FROM content.chapter").update();
        chapter("NCERT.TB5.C01", "NCERT", "test-book", 5, 1, false);
        chapter("NCERT.TB5.C02", "NCERT", "test-book", 5, 2, false);
        chapter("NCERT.TB5.C03", "NCERT", "test-book", 5, 3, true);
        chapter("TP.OB5.C01", "Test Press", "other-book", 5, 1, false);
        chapter("NCERT.JB2.C01", "NCERT", "junior-book", 2, 1, false);
    }

    /** Also afterwards: other test classes on this database do not know the new table. */
    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM learner.child_book").update();
        ExamQuestTest.TABLES.forEach(t -> jdbc.sql("DELETE FROM learner." + t).update());
    }

    static String book(String publisher, String name) {
        return "{\"publisher\":\"" + publisher + "\",\"book\":\"" + name + "\"}";
    }

    static String at(String chapter) {
        return "{\"chapterCode\":\"" + chapter + "\"}";
    }

    String profile(String sub, String parent, int grade) {
        return jdbc.sql("""
                INSERT INTO learner.child_profile (id, child_sub, parent_sub, grade)
                VALUES (gen_random_uuid(), ?, ?, ?) RETURNING id::text
                """).params(sub, parent, grade).query(String.class).single();
    }

    void chapter(String code, String publisher, String book, int grade, int number, boolean retired) {
        jdbc.sql("""
                INSERT INTO content.chapter (code, publisher, book, grade, subject, number, title, edition, outcomes,
                  offline_activities, retired)
                VALUES (?, ?, ?, ?, 'MATHS', ?, ?, 'Test', '[{"id":"O1","text":"First"}]', '[]', ?)
                """).params(code, publisher, book, grade, number, "Chapter " + number, retired).update();
    }

    ResultActions send(String path, JwtRequestPostProcessor who, String body) throws Exception {
        return mvc.perform(put(path).with(who).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions parent(String tail, String body) throws Exception {
        return send(books + tail, as("parent-1", "PARENT"), body);
    }

    ResultActions parentSees() throws Exception {
        return mvc.perform(get(books).with(as("parent-1", "PARENT"))).andExpect(status().isOk());
    }

    ResultActions childSees() throws Exception {
        return mvc.perform(get(myBooks).with(child(KID))).andExpect(status().isOk());
    }

    @Test
    void theParentSetsTheBookAndBothMayMoveTheCurrentChapter() throws Exception {
        parentSees().andExpect(jsonPath("$.length()").value(0));
        parent("/MATHS", BOOK).andExpect(status().isOk()).andExpect(jsonPath("$.subject").value("MATHS"))
            .andExpect(jsonPath("$.publisher").value("NCERT")).andExpect(jsonPath("$.book").value("Test Book"))
            .andExpect(jsonPath("$.currentChapter").doesNotExist());

        parent("/MATHS/current-chapter", at("NCERT.TB5.C01")).andExpect(status().isOk());
        childSees().andExpect(jsonPath("$[0].currentChapter.code").value("NCERT.TB5.C01"))
            .andExpect(jsonPath("$[0].currentChapter.number").value(1))
            .andExpect(jsonPath("$[0].currentChapter.title").value("Chapter 1"));
        send(myBooks + "/MATHS/current-chapter", child(KID), at("NCERT.TB5.C02")).andExpect(status().isOk());
        parentSees().andExpect(jsonPath("$[0].currentChapter.code").value("NCERT.TB5.C02"));

        parent("/MATHS/current-chapter", "{}").andExpect(status().isOk())
            .andExpect(jsonPath("$.currentChapter").doesNotExist());
    }

    @Test
    void anotherBookClearsTheChapterAndTheSameBookKeepsIt() throws Exception {
        parent("/MATHS", BOOK);
        parent("/MATHS/current-chapter", at("NCERT.TB5.C02"));
        parent("/MATHS", BOOK).andExpect(jsonPath("$.currentChapter.code").value("NCERT.TB5.C02"));
        parent("/MATHS", OTHER_BOOK).andExpect(jsonPath("$.book").value("Other Book"))
            .andExpect(jsonPath("$.currentChapter").doesNotExist());
        childSees().andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void masteryAndPointsDoNotChangeWithTheBook() throws Exception {
        jdbc.sql("""
                INSERT INTO learner.skill_mastery (child_sub, skill_code, rating, attempts, last_practised_at,
                  half_life_days, review_passes, ever_mastered)
                VALUES (?, 'M.FRAC.COMPARE', 1500, 30, ?, 30, 3, TRUE)
                """).params(KID, Timestamp.from(clock.now)).update();
        List<Map<String, Object>> before = jdbc.sql("SELECT * FROM learner.skill_mastery").query().listOfRows();
        parent("/MATHS", BOOK).andExpect(status().isOk());
        parent("/MATHS", OTHER_BOOK).andExpect(status().isOk());
        mvc.perform(delete(books + "/MATHS").with(as("parent-1", "PARENT"))).andExpect(status().isNoContent());
        assertThat(jdbc.sql("SELECT * FROM learner.skill_mastery").query().listOfRows()).isEqualTo(before);
    }

    @Test
    void clearingIsSafeToRepeat() throws Exception {
        parent("/MATHS", BOOK);
        for (int i = 0; i < 2; i++) {
            mvc.perform(delete(books + "/MATHS").with(as("parent-1", "PARENT"))).andExpect(status().isNoContent());
            childSees().andExpect(jsonPath("$.length()").value(0));
        }
    }

    @Test
    void aBookOrChapterThatDoesNotFitIsRefused() throws Exception {
        parent("/MATHS/current-chapter", at("NCERT.TB5.C01")).andExpect(status().isNotFound()); // no book yet
        parent("/MATHS", book("NCERT", "Junior Book")).andExpect(status().isBadRequest());       // Grade 2 book
        parent("/MATHS", book("Test Press", "Test Book")).andExpect(status().isBadRequest());    // wrong publisher
        parent("/ENGLISH", BOOK).andExpect(status().isBadRequest());
        parent("/MUSIC", BOOK).andExpect(status().isBadRequest());
        parent("/MATHS", "{\"publisher\":\"NCERT\"}").andExpect(status().isBadRequest());

        parent("/MATHS", BOOK).andExpect(status().isOk());
        for (String code : List.of("TP.OB5.C01", "NCERT.JB2.C01", "NCERT.TB5.C03", "NCERT.TB5.C09")) {
            parent("/MATHS/current-chapter", at(code)).andExpect(status().isBadRequest());
            send(myBooks + "/MATHS/current-chapter", child(KID), at(code)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void aNewGradeMeansPickingAgain() throws Exception {
        parent("/MATHS", BOOK);
        parent("/MATHS/current-chapter", at("NCERT.TB5.C01"));
        jdbc.sql("UPDATE learner.child_profile SET grade = 2 WHERE child_sub = ?").param(KID).update();
        childSees().andExpect(jsonPath("$.length()").value(0));
        parent("/MATHS/current-chapter", at("NCERT.TB5.C01")).andExpect(status().isNotFound());
        parent("/MATHS", book("NCERT", "Junior Book")).andExpect(status().isOk())
            .andExpect(jsonPath("$.currentChapter").doesNotExist());
    }

    @Test
    void aBookMissingFromTheContentIsNotSetUntilItIsBack() throws Exception {
        parent("/MATHS", BOOK);
        parent("/MATHS/current-chapter", at("NCERT.TB5.C02"));
        jdbc.sql("UPDATE content.chapter SET retired = TRUE WHERE code = 'NCERT.TB5.C02'").update();
        childSees().andExpect(jsonPath("$[0].book").value("Test Book"))
            .andExpect(jsonPath("$[0].currentChapter").doesNotExist());
        jdbc.sql("UPDATE content.chapter SET retired = TRUE WHERE book = 'test-book'").update();
        childSees().andExpect(jsonPath("$.length()").value(0));
        jdbc.sql("UPDATE content.chapter SET retired = FALSE WHERE book = 'test-book'").update();
        childSees().andExpect(jsonPath("$[0].currentChapter.code").value("NCERT.TB5.C02"));
    }

    /** A later content pack may correct the names shown; only codes are permanent. */
    @Test
    void theBookSurvivesACorrectedName() throws Exception {
        parent("/MATHS", OTHER_BOOK);
        parent("/MATHS/current-chapter", at("TP.OB5.C01"));
        jdbc.sql("UPDATE content.chapter SET publisher = 'Test Press Ltd', book = 'another-book' WHERE code = 'TP.OB5.C01'")
            .update();
        childSees().andExpect(jsonPath("$[0].publisher").value("Test Press Ltd"))
            .andExpect(jsonPath("$[0].book").value("Another Book"))
            .andExpect(jsonPath("$[0].currentChapter.code").value("TP.OB5.C01"));
    }

    @Test
    void onlyTheChildAndTheirOwnParentGetIn() throws Exception {
        parent("/MATHS", BOOK);
        mvc.perform(get(books)).andExpect(status().isUnauthorized());
        mvc.perform(get(myBooks)).andExpect(status().isUnauthorized());
        mvc.perform(get(books).with(child(KID))).andExpect(status().isForbidden());
        mvc.perform(get(myBooks).with(as("parent-1", "PARENT"))).andExpect(status().isForbidden());
        send(myBooks + "/MATHS/current-chapter", as("parent-1", "PARENT"), at("NCERT.TB5.C01"))
            .andExpect(status().isForbidden());
        mvc.perform(get(myBooks).with(child("no-profile"))).andExpect(status().isNotFound());

        JwtRequestPostProcessor stranger = as("parent-2", "PARENT");
        mvc.perform(get(books).with(stranger)).andExpect(status().isNotFound());
        send(books + "/MATHS", stranger, OTHER_BOOK).andExpect(status().isNotFound());
        send(books + "/MATHS/current-chapter", stranger, at("NCERT.TB5.C01")).andExpect(status().isNotFound());
        mvc.perform(delete(books + "/MATHS").with(stranger)).andExpect(status().isNotFound());
        mvc.perform(get(myBooks).with(child("child-other"))).andExpect(jsonPath("$.length()").value(0));
        childSees().andExpect(jsonPath("$[0].book").value("Test Book"))
            .andExpect(jsonPath("$[0].currentChapter").doesNotExist());
    }
}
