package org.scholarstride.scholarsprout.practice;

import org.scholarstride.scholarsprout.practice.PracticeApi.PlacementOverview;
import org.scholarstride.scholarsprout.practice.PracticeApi.PlacementStart;
import org.scholarstride.scholarsprout.practice.PracticeApi.PracticeSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;

/**
 * Contract: startPlacement, getMyPlacement (STUDENT) and resetPlacement (ADMIN); roles in SecurityConfig (docs#36).
 * Items are then played with the session endpoints of {@link PracticeController}.
 */
@RestController
@RequestMapping("/api/v1")
class PlacementController {

    private final PracticeService practice;
    private final Placement placement;
    private final JdbcClient jdbc;

    PlacementController(PracticeService practice, Placement placement, JdbcClient jdbc) {
        this.practice = practice;
        this.placement = placement;
        this.jdbc = jdbc;
    }

    @PostMapping("/placement")
    ResponseEntity<PracticeSession> start(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PlacementStart body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(practice.startPlacement(jwt.getSubject(), body.subject()));
    }

    @GetMapping("/me/placement")
    PlacementOverview mine(@AuthenticationPrincipal Jwt jwt) {
        int grade = jdbc.sql("SELECT grade FROM learner.child_profile WHERE child_sub = ?").param(jwt.getSubject())
            .query(Integer.class).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile yet"));
        return new PlacementOverview(placement.overview(jwt.getSubject(), grade));
    }

    @DeleteMapping("/admin/children/{childSub}/placement/{subject}")
    ResponseEntity<Void> reset(@AuthenticationPrincipal Jwt jwt, @PathVariable String childSub,
                               @PathVariable Placement.Subject subject) {
        placement.reset(childSub, subject, jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}
