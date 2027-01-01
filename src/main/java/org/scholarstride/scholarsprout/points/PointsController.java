package org.scholarstride.scholarsprout.points;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.scholarstride.scholarsprout.reward.RewardApi.RewardValue;
import org.scholarstride.scholarsprout.reward.Rewards;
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
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record PointsResponse(int today, int thisWeek, int dailyCap, int weeklyCap, RewardValue reward) {
    }

    private final Points points;
    private final Rewards rewards;

    PointsController(Points points, Rewards rewards) {
        this.points = points;
        this.rewards = rewards;
    }

    @GetMapping("/me/points")
    PointsResponse myPoints(@AuthenticationPrincipal Jwt jwt) {
        Points.Totals t = points.totals(jwt.getSubject());
        return new PointsResponse(t.today(), t.thisWeek(), Points.DAILY_CAP, Points.WEEKLY_CAP,
            rewards.soFar(jwt.getSubject(), t.thisWeek()).orElse(null));
    }
}
