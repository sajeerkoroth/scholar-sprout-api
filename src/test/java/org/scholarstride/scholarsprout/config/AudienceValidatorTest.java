package org.scholarstride.scholarsprout.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class AudienceValidatorTest {

    private static Jwt tokenFor(List<String> audience) {
        return Jwt.withTokenValue("t")
            .header("alg", "RS256")
            .subject("someone")
            .audience(audience)
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(300))
            .build();
    }

    @Test
    void acceptsTokensForThisApi() {
        var result = SecurityConfig.audienceValidator("scholarsprout-api")
            .validate(tokenFor(List.of("account", "scholarsprout-api")));
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    void rejectsTokensForOtherClients() {
        var result = SecurityConfig.audienceValidator("scholarsprout-api")
            .validate(tokenFor(List.of("account")));
        assertThat(result.hasErrors()).isTrue();
    }
}
