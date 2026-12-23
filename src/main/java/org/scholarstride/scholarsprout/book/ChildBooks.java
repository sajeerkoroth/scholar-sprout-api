package org.scholarstride.scholarsprout.book;

import java.sql.Timestamp;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog;
import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog.Chapter;
import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog.Subject;
import org.scholarstride.scholarsprout.exam.ExamSeasons;
import org.scholarstride.scholarsprout.exam.ExamSeasons.ChapterProgress;
import org.scholarstride.scholarsprout.family.ChildProfiles;
import org.scholarstride.scholarsprout.family.ChildProfiles.ChildProfile;
import org.scholarstride.scholarsprout.mastery.Mastery;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * The school textbook a child follows in each subject, and the chapter their class is on (docs#118). It is only a place
 * in a book: mastery and points stay on skills. Callers pass a child they may act for. A book picked for another grade
 * than the child's, or no longer in the imported content, counts as not set; its row is kept.
 */
@Service
@Transactional
public class ChildBooks {

    /** Matches {@code ChildBook} in the OpenAPI contract. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ChildBook(Subject subject, String publisher, String book, CurrentChapter currentChapter) {
    }

    /** Matches {@code CurrentChapter} in the OpenAPI contract. */
    record CurrentChapter(String code, int number, String title) {
    }

    /** A child's book with its chapters in book order; {@code current} is null when no chapter is set. */
    public record Following(Subject subject, List<Chapter> chapters, Chapter current) {
    }

    /** Matches {@code BookProgress} in the OpenAPI contract. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record BookProgress(Subject subject, String publisher, String book, CurrentChapter currentChapter,
                        List<ChapterProgress> chapters) {
    }

    private record Row(String bookCode, String currentChapter) {
    }

    private final JdbcClient jdbc;
    private final ChapterCatalog catalog;
    private final Mastery mastery;
    private final ChildProfiles profiles;
    private final ExamSeasons exams;

    ChildBooks(JdbcClient jdbc, ChapterCatalog catalog, Mastery mastery, ChildProfiles profiles, ExamSeasons exams) {
        this.profiles = profiles;
        this.exams = exams;
        this.jdbc = jdbc;
        this.catalog = catalog;
        this.mastery = mastery;
    }

    /** The books this child follows now, by subject. */
    List<ChildBook> of(ChildProfile child) {
        return Arrays.stream(Subject.values()).flatMap(s -> following(child, s).stream()).map(ChildBooks::view)
            .toList();
    }

    /** The child's book in a subject, or empty when none is set for their grade. */
    public Optional<Following> following(ChildProfile child, Subject subject) {
        return jdbc.sql("""
                SELECT book_code, current_chapter FROM learner.child_book
                WHERE child_sub = ? AND subject = ? AND grade = ?
                """).params(child.childSub(), subject.name(), child.grade()).query(Row.class).optional()
            .flatMap(row -> {
                List<Chapter> chapters = catalog.ofBook(child.grade(), subject, row.bookCode());
                return chapters.isEmpty() ? Optional.empty() : Optional.of(new Following(subject, chapters,
                    chapters.stream().filter(c -> c.code().equals(row.currentChapter())).findFirst().orElse(null)));
            });
    }

    /** Every book the child follows, by subject; empty without a profile. */
    public List<Following> all(String childSub) {
        return profiles.byChildSub(childSub).stream()
            .flatMap(c -> Arrays.stream(Subject.values()).flatMap(s -> following(c, s).stream())).toList();
    }

    /** Whether this is a chapter of a book the child follows. */
    public boolean follows(String childSub, String chapterCode) {
        return all(childSub).stream().flatMap(f -> f.chapters().stream()).anyMatch(c -> c.code().equals(chapterCode));
    }

    /** Every chapter of the child's book with their progress, worked out as for an exam (docs#120). */
    BookProgress progress(ChildProfile child, Subject subject) {
        Following f = required(child, subject);
        ChildBook book = view(f);
        return new BookProgress(subject, book.publisher(), book.book(), book.currentChapter(),
            exams.progress(child.childSub(), f.chapters().stream().map(Chapter::code).toList()));
    }

    /** Sets the book, named as {@code GET /chapters} shows it. Another book than before clears the current chapter. */
    ChildBook set(ChildProfile child, Subject subject, String publisher, String book) {
        String code = catalog.bookCode(child.grade(), subject, publisher, book)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "No such book for this subject and the child's grade"));
        jdbc.sql("""
                INSERT INTO learner.child_book AS b (child_sub, subject, book_code, grade, updated_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (child_sub, subject) DO UPDATE SET
                  current_chapter = CASE WHEN b.book_code = EXCLUDED.book_code
                    AND b.grade = EXCLUDED.grade THEN b.current_chapter END,
                  book_code = EXCLUDED.book_code, grade = EXCLUDED.grade,
                  updated_at = EXCLUDED.updated_at
                """).params(child.childSub(), subject.name(), code, child.grade(), now()).update();
        return view(required(child, subject));
    }

    /** Clearing a book that is not set changes nothing. */
    void clear(ChildProfile child, Subject subject) {
        jdbc.sql("DELETE FROM learner.child_book WHERE child_sub = ? AND subject = ?")
            .params(child.childSub(), subject.name()).update();
    }

    /** Sets the chapter the class is on, or clears it with null; 404 with no book, 400 for a chapter of another one. */
    ChildBook setCurrentChapter(ChildProfile child, Subject subject, String chapterCode) {
        // Locked, so a book changed at the same time cannot end up with a chapter of the old one.
        jdbc.sql("SELECT 1 FROM learner.child_book WHERE child_sub = ? AND subject = ? FOR UPDATE")
            .params(child.childSub(), subject.name()).query(Integer.class).optional();
        Following book = required(child, subject);
        if (chapterCode != null && book.chapters().stream().noneMatch(c -> Objects.equals(c.code(), chapterCode))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a chapter of this child's book");
        }
        jdbc.sql("UPDATE learner.child_book SET current_chapter = ?, updated_at = ? WHERE child_sub = ? AND subject = ?")
            .params(chapterCode, now(), child.childSub(), subject.name()).update();
        return view(required(child, subject));
    }

    private Following required(ChildProfile child, Subject subject) {
        return following(child, subject)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No book set for this subject"));
    }

    private static ChildBook view(Following f) {
        Chapter any = f.chapters().getFirst();
        return new ChildBook(f.subject(), any.publisher(), any.book(), f.current() == null ? null
            : new CurrentChapter(f.current().code(), f.current().number(), f.current().title()));
    }

    private Timestamp now() {
        return Timestamp.from(mastery.now());
    }
}
