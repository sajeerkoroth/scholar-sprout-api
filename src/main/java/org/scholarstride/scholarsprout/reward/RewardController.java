package org.scholarstride.scholarsprout.reward;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.Valid;

import org.scholarstride.scholarsprout.family.ChildProfiles;
import org.scholarstride.scholarsprout.family.ChildProfiles.ChildProfile;
import org.scholarstride.scholarsprout.reward.RewardApi.ChildRewards;
import org.scholarstride.scholarsprout.reward.RewardApi.MyReward;
import org.scholarstride.scholarsprout.reward.RewardApi.RewardDecision;
import org.scholarstride.scholarsprout.reward.RewardApi.RewardSettingInput;
import org.scholarstride.scholarsprout.reward.RewardApi.RewardWeek;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Rewards (docs#158). Roles are enforced in SecurityConfig; a parent reaches only their own children. */
@RestController
@RequestMapping("/api/v1")
class RewardController {

    private final Rewards rewards;
    private final ChildProfiles profiles;

    RewardController(Rewards rewards, ChildProfiles profiles) {
        this.rewards = rewards;
        this.profiles = profiles;
    }

    @GetMapping("/me/reward")
    MyReward mine(@AuthenticationPrincipal Jwt jwt) {
        ChildProfile me = profiles.byChildSub(jwt.getSubject())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile yet"));
        return rewards.mine(me);
    }

    @GetMapping("/children/{childId}/rewards")
    ChildRewards ofChild(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId) {
        return rewards.ofChild(own(jwt, childId).childSub(), !FreshSignIn.isFresh(jwt));
    }

    @PutMapping("/children/{childId}/rewards/setting")
    ChildRewards set(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId,
                     @Valid @RequestBody RewardSettingInput input) {
        ChildProfile child = own(jwt, childId);
        FreshSignIn.require(jwt);
        rewards.set(child.childSub(), jwt.getSubject(), input);
        return rewards.ofChild(child.childSub(), false);
    }

    @PutMapping("/children/{childId}/rewards/weeks/{weekStart}")
    RewardWeek decide(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId, @PathVariable LocalDate weekStart,
                      @Valid @RequestBody RewardDecision decision) {
        ChildProfile child = own(jwt, childId);
        FreshSignIn.require(jwt);
        return rewards.decide(child.childSub(), jwt.getSubject(), weekStart, decision);
    }

    private ChildProfile own(Jwt jwt, UUID childId) {
        return profiles.byIdForParent(childId, jwt.getSubject())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such child"));
    }
}
