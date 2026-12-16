package org.scholarstride.scholarsprout.family;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.scholarstride.scholarsprout.content.catalog.SkillCatalog;
import org.scholarstride.scholarsprout.content.catalog.SkillCatalog.Catalog;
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

/**
 * Minimal family endpoints (docs#6). Roles are enforced in SecurityConfig. A student sees only their own catalog; a parent sees only their own children;
 * a child of another parent is a 404, so ids cannot be probed.
 */
@RestController
@RequestMapping("/api/v1")
class FamilyController {

    private final ChildProfiles profiles;
    private final SkillCatalog catalog;

    FamilyController(ChildProfiles profiles, SkillCatalog catalog) {
        this.profiles = profiles;
        this.catalog = catalog;
    }

    /** Matches {@code ChildSummary} in the OpenAPI contract: no sub, no names. */
    record ChildSummary(UUID id, int grade) {
    }

    /** Matches {@code ChildLink} in the OpenAPI contract. */
    record ChildLink(@NotBlank String parentSub, @NotNull @Min(0) @Max(12) Integer grade) {
    }

    @GetMapping("/me/skills")
    Catalog mySkills(@AuthenticationPrincipal Jwt jwt) {
        var child = profiles.byChildSub(jwt.getSubject())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No child profile yet"));
        return catalog.forGrade(child.grade());
    }

    @GetMapping("/children")
    List<ChildSummary> myChildren(@AuthenticationPrincipal Jwt jwt) {
        return profiles.forParent(jwt.getSubject()).stream().map(c -> new ChildSummary(c.id(), c.grade())).toList();
    }

    @GetMapping("/children/{childId}/skills")
    Catalog childSkills(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID childId) {
        var child = profiles.byIdForParent(childId, jwt.getSubject())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such child"));
        return catalog.forGrade(child.grade());
    }

    /** ADMIN only via SecurityConfig (/api/v1/admin/**). */
    @PutMapping("/admin/children/{childSub}")
    ChildSummary linkChild(@PathVariable String childSub, @Valid @RequestBody ChildLink link) {
        var child = profiles.upsert(childSub, link.parentSub(), link.grade());
        return new ChildSummary(child.id(), child.grade());
    }
}
