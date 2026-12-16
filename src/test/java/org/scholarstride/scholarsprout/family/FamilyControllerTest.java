package org.scholarstride.scholarsprout.family;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.config.KeycloakRealmRoleConverter;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Synthetic family: parent-1 has a Grade 2 child and a Grade 5 child; parent-2 has one child. No real names. */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class FamilyControllerTest {

    @Autowired
    WebApplicationContext context;

    @Autowired
    JdbcClient jdbc;

    MockMvc mvc;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        jdbc.sql("DELETE FROM learner.child_profile").update();
        jdbc.sql("DELETE FROM content.skill_prerequisite").update();
        jdbc.sql("DELETE FROM content.wordlist").update();
        jdbc.sql("DELETE FROM content.pack_item").update();
        jdbc.sql("DELETE FROM content.item").update();
        jdbc.sql("DELETE FROM content.skill").update();
        jdbc.sql("""
            INSERT INTO content.skill (code, title, grade, grade_to, retired, replaced_by) VALUES
              ('E.SPELL.AI_AY', 'ai in the middle, ay at the end', 2, NULL, FALSE, NULL),
              ('M.MUL.FACTS.6-9', 'Times tables 6-9', 3, 4, FALSE, NULL),
              ('M.FRAC.EQUIV', 'Equivalent fractions', 5, NULL, FALSE, NULL),
              ('E.GRAM.CLAUSES', 'A grade 6 skill', 6, NULL, FALSE, NULL),
              ('M.ADD.REPEATED', 'Retired seed skill', 1, NULL, TRUE, 'M.MUL.FACTS.6-9')
            """).update();
        link("child-g2", "parent-1", 2);
        link("child-g5", "parent-1", 5);
        link("child-other", "parent-2", 3);
    }

    static JwtRequestPostProcessor as(String sub, String role) {
        return jwt().jwt(t -> t.subject(sub).claim("realm_access", Map.of("roles", List.of(role))))
            .authorities(new KeycloakRealmRoleConverter());
    }

    String link(String childSub, String parentSub, int grade) throws Exception {
        String body = mvc.perform(put("/api/v1/admin/children/" + childSub).with(as("admin-1", "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"parentSub\":\"" + parentSub + "\",\"grade\":" + grade + "}"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    @Test
    void grade2ChildSeesGrade2AndBelowOnly() throws Exception {
        mvc.perform(get("/api/v1/me/skills").with(as("child-g2", "STUDENT")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.grade").value(2))
            .andExpect(jsonPath("$.skills[*].code").value(hasItem("E.SPELL.AI_AY")))
            .andExpect(jsonPath("$.skills[*].code").value(not(hasItem("M.MUL.FACTS.6-9"))))
            .andExpect(jsonPath("$.skills[*].code").value(not(hasItem("M.ADD.REPEATED"))))
            .andExpect(jsonPath("$.skills[0].subject").exists());
    }

    @Test
    void grade5ChildAlsoSeesLowerGradeSkills() throws Exception {
        mvc.perform(get("/api/v1/me/skills").with(as("child-g5", "STUDENT")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.grade").value(5))
            .andExpect(jsonPath("$.skills.length()").value(3))
            .andExpect(jsonPath("$.skills[*].code").value(hasItem("M.MUL.FACTS.6-9")))
            .andExpect(jsonPath("$.skills[*].code").value(hasItem("M.FRAC.EQUIV")))
            .andExpect(jsonPath("$.skills[*].code").value(not(hasItem("E.GRAM.CLAUSES"))));
    }

    @Test
    void studentWithoutProfileGets404() throws Exception {
        mvc.perform(get("/api/v1/me/skills").with(as("child-unlinked", "STUDENT"))).andExpect(status().isNotFound());
    }

    @Test
    void rolesAreEnforced() throws Exception {
        mvc.perform(get("/api/v1/me/skills")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me/skills").with(as("parent-1", "PARENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/children").with(as("child-g2", "STUDENT"))).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/admin/children/child-x").with(as("parent-1", "PARENT"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"parentSub\":\"parent-1\",\"grade\":2}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void parentSeesOnlyOwnChildrenWithoutNamesOrSubs() throws Exception {
        mvc.perform(get("/api/v1/children").with(as("parent-1", "PARENT")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].grade").value(2))
            .andExpect(jsonPath("$[1].grade").value(5))
            .andExpect(jsonPath("$[0].childSub").doesNotExist())
            .andExpect(jsonPath("$[0].parentSub").doesNotExist());
    }

    @Test
    void parentReadsOwnChildCatalogButNotAnotherParentsChild() throws Exception {
        String g5 = jdbc.sql("SELECT id::text FROM learner.child_profile WHERE child_sub = 'child-g5'").query(String.class).single();
        String other = jdbc.sql("SELECT id::text FROM learner.child_profile WHERE child_sub = 'child-other'").query(String.class).single();
        mvc.perform(get("/api/v1/children/" + g5 + "/skills").with(as("parent-1", "PARENT")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.grade").value(5));
        mvc.perform(get("/api/v1/children/" + other + "/skills").with(as("parent-1", "PARENT")))
            .andExpect(status().isNotFound());
    }

    @Test
    void relinkUpdatesGradeAndKeepsTheId() throws Exception {
        String before = jdbc.sql("SELECT id::text FROM learner.child_profile WHERE child_sub = 'child-g2'").query(String.class).single();
        String after = link("child-g2", "parent-1", 3);
        org.assertj.core.api.Assertions.assertThat(after).isEqualTo(before);
    }

    @Test
    void invalidGradeIs400() throws Exception {
        mvc.perform(put("/api/v1/admin/children/child-x").with(as("admin-1", "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"parentSub\":\"parent-1\",\"grade\":13}"))
            .andExpect(status().isBadRequest());
    }
}
