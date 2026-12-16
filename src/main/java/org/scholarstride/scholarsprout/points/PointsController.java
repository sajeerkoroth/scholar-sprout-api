package org.scholarstride.scholarsprout.points;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** STUDENT only (SecurityConfig). Contract: getMyPoints. */
@RestController
@RequestMapping("/api/v1")
class PointsController {

    /** Matches {@code Points} in the OpenAPI contract. */
    record PointsResponse(int today, int thisWeek, int dailyCap, int weeklyCap) {
    }

    private final Points points;

    PointsController(Points points) {
        this.points = points;
    }

    @GetMapping("/me/points")
    PointsResponse myPoints(@AuthenticationPrincipal Jwt jwt) {
        Points.Totals t = points.totals(jwt.getSubject());
        return new PointsResponse(t.today(), t.thisWeek(), Points.DAILY_CAP, Points.WEEKLY_CAP);
    }
}
