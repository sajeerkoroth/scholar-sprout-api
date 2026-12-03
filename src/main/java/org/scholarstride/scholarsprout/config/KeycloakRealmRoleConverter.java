package org.scholarstride.scholarsprout.config;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Maps Keycloak realm roles (claim {@code realm_access.roles}) to Spring authorities.
 * Only the app's own roles are kept, so Keycloak defaults such as
 * {@code offline_access} never become authorities. STUDENT becomes ROLE_STUDENT, and so on.
 */
public class KeycloakRealmRoleConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    static final List<String> APP_ROLES = List.of("STUDENT", "PARENT", "ADMIN", "TEACHER", "SCHOOL_ADMIN");

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
            .map(Object::toString)
            .filter(APP_ROLES::contains)
            .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
            .toList();
    }
}
