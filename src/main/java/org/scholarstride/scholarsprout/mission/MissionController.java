package org.scholarstride.scholarsprout.mission;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** STUDENT only (SecurityConfig). Contract: getMyMissions, getMyMission. */
@RestController
@RequestMapping("/api/v1/me/missions")
class MissionController {

    private final Missions missions;

    MissionController(Missions missions) {
        this.missions = missions;
    }

    @GetMapping
    Missions.MissionOverview list(@AuthenticationPrincipal Jwt jwt) {
        return missions.overview(jwt.getSubject());
    }

    @GetMapping("/{missionCode}")
    Missions.Mission mission(@AuthenticationPrincipal Jwt jwt, @PathVariable String missionCode) {
        return missions.mission(jwt.getSubject(), missionCode);
    }
}
