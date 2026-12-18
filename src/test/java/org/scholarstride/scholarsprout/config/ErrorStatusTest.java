package org.scholarstride.scholarsprout.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;

/**
 * Error statuses must reach clients unchanged (docs#47). MockMvc never does the servlet container's
 * ERROR dispatch to /error, so this runs against a real server port with a stub decoder:
 * the bearer token is "sub.ROLE" (synthetic users only; no Keycloak).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, ErrorStatusTest.StubJwt.class})
class ErrorStatusTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class StubJwt {
        @Bean
        @Primary
        JwtDecoder stubJwtDecoder() {
            return token -> {
                String[] parts = token.split("\\.");
                Instant now = Instant.now();
                return Jwt.withTokenValue(token)
                    .header("alg", "none")
                    .subject(parts[0])
                    .claim("realm_access", Map.of("roles", List.of(parts[1])))
                    .issuedAt(now)
                    .expiresAt(now.plusSeconds(60))
                    .build();
            };
        }
    }

    @Value("${local.server.port}")
    int port;

    final HttpClient http = HttpClient.newHttpClient();

    int status(String path, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    @Test
    void aStudentWithNoProfileGets404Not403() throws Exception {
        assertThat(status("/api/v1/me/skills", "child-unlinked.STUDENT")).isEqualTo(404);
    }

    @Test
    void missingTokenAndWrongRoleKeepTheirStatus() throws Exception {
        assertThat(status("/api/v1/me/skills", null)).isEqualTo(401);
        assertThat(status("/api/v1/me/skills", "parent-1.PARENT")).isEqualTo(403);
    }

    @Test
    void theErrorPageIsNotOpenToDirectRequests() throws Exception {
        assertThat(status("/error", null)).isEqualTo(401);
    }
}
