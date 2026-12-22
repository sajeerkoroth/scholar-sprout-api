package org.scholarstride.scholarsprout.exam;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog.Subject;
import org.scholarstride.scholarsprout.exam.ExamSeasons.CarryOver;
import org.scholarstride.scholarsprout.exam.ExamSeasons.ExamOverview;
import org.scholarstride.scholarsprout.exam.ExamSeasons.ExamSeason;
import org.scholarstride.scholarsprout.exam.ExamSeasons.SubjectPlan;
import org.scholarstride.scholarsprout.family.ChildProfiles;
import org.scholarstride.scholarsprout.family.ChildProfiles.ChildProfile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exam seasons (docs#63). Roles are enforced in SecurityConfig: PARENT for /children, STUDENT for /me. As in the
 * family endpoints, a child of another parent is a 404, so ids cannot be probed.
 */
@RestController
@RequestMapping("/api/v1")
class ExamSeasonController {

    /** Matches {@code ExamSeasonInput}. */
    record ExamSeasonInput(@NotBlank @Size(max = 60) String name,
                           @NotEmpty List<@NotNull @Valid ExamSubjectInput> subjects) {
        List<SubjectPlan> plans() {
            return subjects.stream().map(s -> new SubjectPlan(s.subject(), s.examDate(), s.chapterCodes())).toList();
        }
    }

    /** Matches {@code ExamSubjectInput}. */
    record ExamSubjectInput(@NotNull Subject subject, @NotNull LocalDate examDate,
                            @NotEmpty List<@NotBlank String> chapterCodes) {
    }

    /** Matches {@code ExamMode}. */
    record ExamMode(@NotNull Boolean enabled) {
    }

    private final ExamSeasons seasons;
    private final ChildProfiles profiles;

    ExamSeasonController(ExamSeasons seasons, ChildProfiles profiles) {
        this.seasons = seasons;
        this.profiles = profiles;
    }

    @GetMapping("/me/exam-seasons")
    ExamOverview mine(@AuthenticationPrincipal Jwt jwt) {
        return seasons.overview(me(jwt).childSub(), false);
    }

    @GetMapping("/me/carry-over")
    CarryOver myCarryOver(@AuthenticationPrincipal Jwt jwt) {
        return seasons.carryOver(me(jwt).childSub());
    }

    @GetMapping("/children/{childId}/exam-seasons")
    ExamOverview ofChild(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId) {
        return seasons.overview(own(jwt, childId).childSub(), true);
    }

    @PostMapping("/children/{childId}/exam-seasons")
    @ResponseStatus(HttpStatus.CREATED)
    ExamSeason create(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId,
                      @Valid @RequestBody ExamSeasonInput input) {
        return seasons.create(own(jwt, childId), jwt.getSubject(), input.name(), input.plans());
    }

    @PutMapping("/children/{childId}/exam-seasons/{seasonId}")
    ExamSeason update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId, @PathVariable UUID seasonId,
                      @Valid @RequestBody ExamSeasonInput input) {
        return seasons.update(own(jwt, childId), seasonId, input.name(), input.plans());
    }

    @PostMapping("/children/{childId}/exam-seasons/{seasonId}/archive")
    ExamSeason archive(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId, @PathVariable UUID seasonId) {
        return seasons.archive(own(jwt, childId), seasonId);
    }

    @PutMapping("/children/{childId}/exam-mode")
    ExamMode examMode(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId,
                      @Valid @RequestBody ExamMode mode) {
        return new ExamMode(seasons.setExamMode(own(jwt, childId).childSub(), mode.enabled()));
    }

    @GetMapping("/children/{childId}/carry-over")
    CarryOver carryOverOfChild(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId) {
        return seasons.carryOver(own(jwt, childId).childSub());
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
