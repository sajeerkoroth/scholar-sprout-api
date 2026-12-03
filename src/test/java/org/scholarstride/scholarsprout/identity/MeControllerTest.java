package org.scholarstride.scholarsprout.identity;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.config.KeycloakRealmRoleConverter;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Runs the whole app against a real PostgreSQL (Testcontainers) with mock JWTs:
 * tests and CI never call Keycloak.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class MeControllerTest {

    @Autowired
    WebApplicationContext context;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void returnsTheCallerFromTheToken() throws Exception {
        mvc.perform(get("/api/v1/me").with(jwt()
                .jwt(token -> token
                    .subject("8d0c1c1e-test-parent")
                    .claim("name", "Test Parent")
                    .claim("preferred_username", "parent.test")
                    .claim("realm_access", Map.of("roles", List.of("PARENT", "offline_access"))))
                .authorities(new KeycloakRealmRoleConverter())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sub").value("8d0c1c1e-test-parent"))
            .andExpect(jsonPath("$.name").value("Test Parent"))
            .andExpect(jsonPath("$.username").value("parent.test"))
            .andExpect(jsonPath("$.roles.length()").value(1))
            .andExpect(jsonPath("$.roles[0]").value("PARENT"));
    }

    @Test
    void rejectsCallsWithoutAToken() throws Exception {
        mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
