package org.scholarstride.scholarsprout.passage;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** STUDENT only (SecurityConfig). Contract: getMyPassages, getMyPassage, openMyPassagePart. */
@RestController
@RequestMapping("/api/v1/me/passages")
class PassageController {

    private final Passages passages;

    PassageController(Passages passages) {
        this.passages = passages;
    }

    @GetMapping
    Passages.PassageOverview list(@AuthenticationPrincipal Jwt jwt) {
        return passages.overview(jwt.getSubject());
    }

    @GetMapping("/{passageCode}")
    Passages.Passage passage(@AuthenticationPrincipal Jwt jwt, @PathVariable String passageCode) {
        return passages.passage(jwt.getSubject(), passageCode);
    }

    @PostMapping("/{passageCode}/parts/{part}/open")
    Passages.PassageOpened open(@AuthenticationPrincipal Jwt jwt, @PathVariable String passageCode,
                                @PathVariable int part) {
        return passages.open(jwt.getSubject(), passageCode, part);
    }
}
