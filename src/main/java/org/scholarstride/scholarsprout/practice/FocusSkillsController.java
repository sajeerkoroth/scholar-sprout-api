package org.scholarstride.scholarsprout.practice;

import jakarta.validation.Valid;

import org.scholarstride.scholarsprout.practice.PracticeApi.FocusSkills;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ADMIN only via SecurityConfig (/api/v1/admin/**). Contract: getFocusSkills, setFocusSkills (docs#16). */
@RestController
@RequestMapping("/api/v1/admin/children/{childSub}/focus-skills")
class FocusSkillsController {

    private final DailyMix mix;

    FocusSkillsController(DailyMix mix) {
        this.mix = mix;
    }

    @GetMapping
    FocusSkills get(@PathVariable String childSub) {
        return new FocusSkills(mix.focusSkillsForAdmin(childSub));
    }

    @PutMapping
    FocusSkills set(@AuthenticationPrincipal Jwt jwt, @PathVariable String childSub,
                    @Valid @RequestBody FocusSkills body) {
        return new FocusSkills(mix.setFocusSkills(childSub, body.skillCodes(), jwt.getSubject()));
    }
}
