package org.scholarstride.scholarsprout.identity;

import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * M0 walking-skeleton endpoint: proves login, token validation and role mapping end to end.
 */
@RestController
@RequestMapping("/api/v1")
class MeController {

    @GetMapping("/me")
    MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        List<String> roles = SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .filter(a -> a.startsWith("ROLE_"))
            .map(a -> a.substring("ROLE_".length()))
            .sorted()
            .toList();
        return new MeResponse(jwt.getSubject(), displayName(jwt), jwt.getClaimAsString("preferred_username"), roles);
    }

    private static String displayName(Jwt jwt) {
        String name = jwt.getClaimAsString("name");
        if (name != null && !name.isBlank()) {
            return name;
        }
        String given = jwt.getClaimAsString("given_name");
        return given != null ? given : jwt.getClaimAsString("preferred_username");
    }

    record MeResponse(String sub, String name, String username, List<String> roles) {
    }
}
