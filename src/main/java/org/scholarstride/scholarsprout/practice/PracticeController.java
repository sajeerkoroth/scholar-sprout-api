package org.scholarstride.scholarsprout.practice;

import java.util.UUID;

import jakarta.validation.Valid;

import org.scholarstride.scholarsprout.practice.PracticeApi.AttemptRequest;
import org.scholarstride.scholarsprout.practice.PracticeApi.AttemptResult;
import org.scholarstride.scholarsprout.practice.PracticeApi.Hint;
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

/** STUDENT only (SecurityConfig). Contract: startSession, getNextItem, submitAttempt, getHint, finishSession. */
@RestController
@RequestMapping("/api/v1/sessions")
class PracticeController {

    private final PracticeService practice;

    PracticeController(PracticeService practice) {
        this.practice = practice;
    }

    @PostMapping
    ResponseEntity<PracticeSession> start(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SessionStart body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(practice.start(jwt.getSubject(), body.skillCode()));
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

    @PostMapping("/{sessionId}/hint")
    Hint hint(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sessionId) {
        return practice.hint(jwt.getSubject(), sessionId);
    }

    @PostMapping("/{sessionId}/finish")
    SessionSummary finish(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sessionId) {
        return practice.finish(jwt.getSubject(), sessionId);
    }
}
