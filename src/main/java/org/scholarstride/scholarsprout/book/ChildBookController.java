package org.scholarstride.scholarsprout.book;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.scholarstride.scholarsprout.book.ChildBooks.ChildBook;
import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog.Subject;
import org.scholarstride.scholarsprout.family.ChildProfiles;
import org.scholarstride.scholarsprout.family.ChildProfiles.ChildProfile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * A child's school textbooks (docs#118). Roles are enforced in SecurityConfig: PARENT for /children, STUDENT for /me. As
 * in the family endpoints, a child of another parent is a 404, so ids cannot be probed.
 */
@RestController
@RequestMapping("/api/v1")
class ChildBookController {

    /** Matches {@code ChildBookInput}. */
    record ChildBookInput(@NotBlank String publisher, @NotBlank String book) {
    }

    /** Matches {@code CurrentChapterInput}; no code clears the current chapter. */
    record CurrentChapterInput(String chapterCode) {
    }

    private final ChildBooks books;
    private final ChildProfiles profiles;

    ChildBookController(ChildBooks books, ChildProfiles profiles) {
        this.books = books;
        this.profiles = profiles;
    }

    @GetMapping("/me/books")
    List<ChildBook> mine(@AuthenticationPrincipal Jwt jwt) {
        return books.of(me(jwt));
    }

    @GetMapping("/me/books/{subject}")
    ChildBooks.BookProgress myProgress(@AuthenticationPrincipal Jwt jwt, @PathVariable Subject subject) {
        return books.progress(me(jwt), subject);
    }

    @PutMapping("/me/books/{subject}/current-chapter")
    ChildBook setMyCurrentChapter(@AuthenticationPrincipal Jwt jwt, @PathVariable Subject subject,
                                  @RequestBody CurrentChapterInput input) {
        return books.setCurrentChapter(me(jwt), subject, input.chapterCode());
    }

    @GetMapping("/children/{childId}/books")
    List<ChildBook> ofChild(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId) {
        return books.of(own(jwt, childId));
    }

    @PutMapping("/children/{childId}/books/{subject}")
    ChildBook set(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId, @PathVariable Subject subject,
                  @Valid @RequestBody ChildBookInput input) {
        return books.set(own(jwt, childId), subject, input.publisher(), input.book());
    }

    @DeleteMapping("/children/{childId}/books/{subject}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clear(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId, @PathVariable Subject subject) {
        books.clear(own(jwt, childId), subject);
    }

    @PutMapping("/children/{childId}/books/{subject}/current-chapter")
    ChildBook setCurrentChapter(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId,
                                @PathVariable Subject subject, @RequestBody CurrentChapterInput input) {
        return books.setCurrentChapter(own(jwt, childId), subject, input.chapterCode());
    }

    private ChildProfile me(Jwt jwt) {
        return profiles.byChildSub(jwt.getSubject())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile yet"));
    }

    private ChildProfile own(Jwt jwt, UUID childId) {
        return profiles.byIdForParent(childId, jwt.getSubject())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such child"));
    }
}
