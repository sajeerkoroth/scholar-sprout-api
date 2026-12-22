package org.scholarstride.scholarsprout.content.pack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.scholarstride.scholarsprout.content.pack.ContentPackImportTest.as;
import static org.scholarstride.scholarsprout.content.pack.ContentPackImportTest.done;
import static org.scholarstride.scholarsprout.content.pack.ContentPackImportTest.ended;
import static org.scholarstride.scholarsprout.content.pack.ContentPackImportTest.failedWith;
import static org.scholarstride.scholarsprout.content.pack.ContentPackImportTest.importPack;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.scholarstride.scholarsprout.support.PostgresTestcontainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Imports run in the background, one at a time (docs#48). The pack source is a stub the tests can hold up or break. */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class BackgroundImportTest {

    static final String TAG = "content-v9.0.0";
    static final String IMPORTS = "/api/v1/admin/content-packs/imports/";

    @MockitoBean
    PackSource source;

    @Autowired
    WebApplicationContext context;

    @Autowired
    JdbcClient jdbc;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void aSecondImportIsRefusedWhileOneRuns() throws Exception {
        CountDownLatch fetching = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(source.fetch(anyString())).thenAnswer(_ -> {
            fetching.countDown();
            assertThat(release.await(60, TimeUnit.SECONDS)).isTrue();
            return Optional.of(pack());
        });
        String id;
        try {
            // Answers while the import is still held up: the request does not wait for it.
            id = JsonPath.read(mvc.perform(post("/api/v1/admin/content-packs/" + TAG + "/import").with(as("ADMIN")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.tag").value(TAG))
                .andExpect(jsonPath("$.startedAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString(), "$.id");
            assertThat(fetching.await(60, TimeUnit.SECONDS)).isTrue();

            mvc.perform(get(IMPORTS + id).with(as("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("RUNNING"))
                .andExpect(jsonPath("$.finishedAt").doesNotExist())
                .andExpect(jsonPath("$.result").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist());
            for (String tag : List.of(TAG, "content-v9.0.1")) {
                mvc.perform(post("/api/v1/admin/content-packs/" + tag + "/import").with(as("ADMIN")))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.id").value(id))
                    .andExpect(jsonPath("$.tag").value(TAG))
                    .andExpect(jsonPath("$.status").value("RUNNING"));
            }
        } finally {
            release.countDown();
        }
        ended(mvc, id).andExpect(done())
            .andExpect(jsonPath("$.result.tag").value(TAG))
            .andExpect(jsonPath("$.result.active").value(true));

        // The way is free again, and the same tag changes nothing.
        importPack(mvc, TAG).andExpect(done()).andExpect(jsonPath("$.result.alreadyImported").value(true));
        assertThat(jdbc.sql("SELECT tag FROM content.content_pack").query(String.class).list()).containsExactly(TAG);
    }

    @Test
    void unexpectedExceptionsAndErrorsEndTheImportWithoutLeakingDetails() throws Exception {
        for (Throwable t : List.of(new IllegalStateException("secret-detail"), new StackOverflowError("secret-detail"))) {
            when(source.fetch("content-v9.0.2")).thenThrow(t);
            String body = importPack(mvc, "content-v9.0.2").andExpect(failedWith("INTERNAL_ERROR"))
                .andReturn().getResponse().getContentAsString();
            assertThat(body).doesNotContain("secret-detail", "Exception", "StackOverflow");
            reset(source);
        }
    }

    @Test
    void onlyAdminsSeeAnImportAndUnknownOnesAre404() throws Exception {
        String unknown = IMPORTS + UUID.randomUUID();
        mvc.perform(get(unknown)).andExpect(status().isUnauthorized());
        for (String role : List.of("PARENT", "STUDENT")) {
            mvc.perform(get(unknown).with(as(role))).andExpect(status().isForbidden());
        }
        mvc.perform(get(unknown).with(as("ADMIN"))).andExpect(status().isNotFound());
        mvc.perform(get(IMPORTS + "not-an-id").with(as("ADMIN"))).andExpect(status().isNotFound());
    }

    @Test
    void springBootsOwnTaskExecutorIsStillThere() {
        assertThat(context.containsBean("applicationTaskExecutor")).isTrue();
    }

    private static PackFiles pack() {
        byte[] content = ContentPackImportTest.tinyContent("9.0.0", "Times tables").getBytes(StandardCharsets.UTF_8);
        return new PackFiles("""
            {"format":1,"version":"9.0.0","tag":"%s","commit":"test","contentFile":"content.json",
             "contentSha256":"%s","contentBytes":%d}
            """.formatted(TAG, ContentPackImporter.sha256(content), content.length).getBytes(StandardCharsets.UTF_8),
            content);
    }
}
