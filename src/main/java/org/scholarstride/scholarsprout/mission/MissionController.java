package org.scholarstride.scholarsprout.mission;

import jakarta.validation.Valid;

import org.scholarstride.scholarsprout.content.catalog.ChapterCatalog.Subject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** STUDENT only (SecurityConfig). Contract: getMyMissions, getMyLessons, getMyMission, saveMyMissionProgress. */
@RestController
@RequestMapping("/api/v1/me")
class MissionController {

    private final Missions missions;

    MissionController(Missions missions) {
        this.missions = missions;
    }

    @GetMapping("/missions")
    Missions.MissionOverview list(@AuthenticationPrincipal Jwt jwt) {
        return missions.overview(jwt.getSubject());
    }

    @GetMapping("/lessons/{subject}")
    Missions.LessonOverview lessons(@AuthenticationPrincipal Jwt jwt, @PathVariable Subject subject) {
        return missions.lessons(jwt.getSubject(), subject.name());
    }

    @GetMapping("/missions/{missionCode}")
    Missions.Mission mission(@AuthenticationPrincipal Jwt jwt, @PathVariable String missionCode) {
        return missions.mission(jwt.getSubject(), missionCode);
    }

    @PutMapping("/missions/{missionCode}/progress")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void progress(@AuthenticationPrincipal Jwt jwt, @PathVariable String missionCode,
                  @Valid @RequestBody Missions.MissionProgress body) {
        missions.progress(jwt.getSubject(), missionCode, body.playedSteps());
    }
}
