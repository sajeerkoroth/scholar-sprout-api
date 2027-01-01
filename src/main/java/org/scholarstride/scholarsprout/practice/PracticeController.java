package org.scholarstride.scholarsprout.practice;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.scholarstride.scholarsprout.practice.PracticeApi.AnsweredItem;
import org.scholarstride.scholarsprout.practice.PracticeApi.AttemptRequest;
import org.scholarstride.scholarsprout.practice.PracticeApi.AttemptResult;
import org.scholarstride.scholarsprout.practice.PracticeApi.Hint;
import org.scholarstride.scholarsprout.practice.PracticeApi.Kind;
import org.scholarstride.scholarsprout.practice.PracticeApi.PracticeSession;
import org.scholarstride.scholarsprout.practice.PracticeApi.ServedItem;
import org.scholarstride.scholarsprout.practice.PracticeApi.SessionStart;
import org.scholarstride.scholarsprout.practice.PracticeApi.SessionSummary;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** STUDENT only (SecurityConfig). Contract: startSession, getNextItem, submitAttempt, getSessionAnswers, getHint, finishSession. */
@RestController
@RequestMapping("/api/v1/sessions")
class PracticeController {

    private final PracticeService practice;

    PracticeController(PracticeService practice) {
        this.practice = practice;
    }

    @PostMapping
    ResponseEntity<PracticeSession> start(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SessionStart body) {
        boolean hasSkill = body.skillCode() != null && !body.skillCode().isBlank();
        PracticeSession started;
        if (body.kind() == Kind.PLACEMENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start a placement with POST /placement");
        }
        if (body.missionCode() != null && body.kind() != Kind.MISSION) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only a mission session takes a missionCode");
        }
        if (body.chapterCode() != null && body.kind() != Kind.BOOK) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only a book session takes a chapterCode");
        }
        if (body.wantsAdvanced() && body.kind() != Kind.BOOK) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only a book session can be advanced");
        }
        if ((body.passageCode() != null || body.part() != null) && body.kind() != Kind.PASSAGE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only a passage session takes a passageCode and part");
        }
        if (body.kind() == Kind.PASSAGE) {
            if (body.passageCode() == null || body.passageCode().isBlank() || body.part() == null || body.part() < 1
                    || body.skillCode() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A passage session takes a passageCode and part only");
            }
            started = practice.startPassage(jwt.getSubject(), body.passageCode(), body.part());
        } else if (body.kind() == Kind.BOOK) {
            if (body.chapterCode() == null || body.chapterCode().isBlank() || body.skillCode() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A book session takes a chapterCode only");
            }
            started = body.wantsAdvanced() ? practice.startAdvanced(jwt.getSubject(), body.chapterCode())
                : practice.startBook(jwt.getSubject(), body.chapterCode());
        } else if (body.kind() == Kind.MISSION) {
            if (body.missionCode() == null || body.missionCode().isBlank() || body.skillCode() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A mission session takes a missionCode only");
            }
            started = practice.startMission(jwt.getSubject(), body.missionCode());
        } else if (body.kind() == Kind.DAILY_MIX || body.kind() == Kind.EXAM || body.kind() == Kind.PROOF) {
            if (body.skillCode() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only a skill session takes a skillCode");
            }
            started = switch (body.kind()) {
                case EXAM -> practice.startQuest(jwt.getSubject());
                case PROOF -> practice.startProof(jwt.getSubject());
                default -> practice.startMix(jwt.getSubject());
            };
        } else {
            if (!hasSkill) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "skillCode is required");
            }
            started = practice.start(jwt.getSubject(), body.skillCode());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(started);
    }

    @GetMapping("/{sessionId}/next")
    ResponseEntity<ServedItem> next(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sessionId) {
        return practice.next(jwt.getSubject(), sessionId).map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/{sessionId}/attempts")
    AttemptResult attempt(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sessionId,
                          @Valid @RequestBody AttemptRequest body) {
        return practice.attempt(jwt.getSubject(), sessionId, body);
    }

    @GetMapping("/{sessionId}/attempts")
    List<AnsweredItem> answers(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sessionId) {
        return practice.answers(jwt.getSubject(), sessionId);
    }

    @PostMapping("/{sessionId}/hint")
    Hint hint(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sessionId) {
        return practice.hint(jwt.getSubject(), sessionId);
    }

    @PostMapping("/{sessionId}/finish")
    SessionSummary finish(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sessionId) {
        return practice.finish(jwt.getSubject(), sessionId);
    }
}
