package org.scholarstride.scholarsprout.content.diagram;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.config.KeycloakRealmRoleConverter;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Contract: listDiagramSamples (docs#61). ADMIN only. */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class DiagramControllerTest {

    @Autowired
    WebApplicationContext context;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    static JwtRequestPostProcessor as(String role) {
        return jwt().jwt(t -> t.subject("test-" + role.toLowerCase()).claim("realm_access", Map.of("roles", List.of(role))))
            .authorities(new KeycloakRealmRoleConverter());
    }

    @Test
    void adminsGetASampleOfEveryKind() throws Exception {
        mvc.perform(get("/api/v1/admin/diagrams").with(as("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(DiagramController.SAMPLES.size()))
            .andExpect(jsonPath("$[*].kind", Matchers.hasItems("FRACTION_STRIP", "SHADED_SHAPE", "NUMBER_LINE",
                "BLOCK_STACK", "BALANCE", "CLOCK", "FLAT_SHAPE", "SHAPE_ROW", "LINES", "PICTOGRAPH", "PLAN", "RULER", "SQUARE_GRID", "FRACTION_WALL",
                "BAR_GRAPH", "TURN", "CLOCK_TURN", "ANGLE", "GLYPHS", "DESIGN", "STREET_MAP", "KEY_MAP", "METRO_MAP",
                "NUMBERED_GRID", "POLYGON", "TILING", "SHAPE_PIECES", "CIRCLE", "WEAVE", "CUBE_NET", "CUBES")))
            .andExpect(jsonPath("$[0].diagram.svg", Matchers.startsWith("<svg ")))
            .andExpect(jsonPath("$[0].diagram.alt").value("A strip cut into 4 equal parts, with 1 part shaded."));
    }

    @Test
    void othersMayNot() throws Exception {
        mvc.perform(get("/api/v1/admin/diagrams")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/diagrams").with(as("STUDENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/diagrams").with(as("PARENT"))).andExpect(status().isForbidden());
    }
}
