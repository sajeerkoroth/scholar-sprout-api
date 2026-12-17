package org.scholarstride.scholarsprout.practice;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** STUDENT only (SecurityConfig). Contract: getMyPowerUps (docs#37). Plain wording only: no skill codes, no grades. */
@RestController
@RequestMapping("/api/v1")
class PowerUpController {

    /** Matches {@code PowerUpOverview}. */
    record PowerUpOverview(List<PowerUps.View> powerUps) {
    }

    private final PowerUps powerUps;
    private final JdbcClient jdbc;

    PowerUpController(PowerUps powerUps, JdbcClient jdbc) {
        this.powerUps = powerUps;
        this.jdbc = jdbc;
    }

    @GetMapping("/me/powerups")
    PowerUpOverview mine(@AuthenticationPrincipal Jwt jwt) {
        if (jdbc.sql("SELECT count(*) FROM learner.child_profile WHERE child_sub = ?").param(jwt.getSubject())
            .query(Long.class).single() == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile yet");
        }
        return new PowerUpOverview(powerUps.views(jwt.getSubject()));
    }
}
