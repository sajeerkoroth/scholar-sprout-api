package org.scholarstride.scholarsprout.content.pack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.URI;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** The GitHub flow without the network: release lookup, asset redirect, and a missing tag. */
class GitHubReleasePackSourceTest {

    RestClient.Builder githubBuilder = RestClient.builder().baseUrl("https://api.github.test")
        .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer test-token");
    MockRestServiceServer github = MockRestServiceServer.bindTo(githubBuilder).build();
    RestClient.Builder storageBuilder = RestClient.builder();
    MockRestServiceServer storage = MockRestServiceServer.bindTo(storageBuilder).build();
    GitHubReleasePackSource source = new GitHubReleasePackSource(githubBuilder.build(), storageBuilder.build(), "owner/content");

    @Test
    void downloadsBothAssetsFollowingTheRedirectWithoutTheToken() {
        github.expect(requestTo("https://api.github.test/repos/owner/content/releases/tags/content-v0.1.0"))
            .andRespond(withSuccess("""
                {"assets":[{"name":"manifest.json","url":"https://api.github.test/assets/1"},
                           {"name":"content.json","url":"https://api.github.test/assets/2"}]}
                """, MediaType.APPLICATION_JSON));
        github.expect(requestTo("https://api.github.test/assets/1"))
            .andExpect(header(HttpHeaders.ACCEPT, "application/octet-stream"))
            .andRespond(withStatus(HttpStatus.FOUND).location(URI.create("https://storage.test/1")));
        github.expect(requestTo("https://api.github.test/assets/2"))
            .andRespond(withSuccess("{\"c\":1}", MediaType.APPLICATION_OCTET_STREAM));
        storage.expect(requestTo("https://storage.test/1"))
            .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
            .andRespond(withSuccess("{\"m\":1}", MediaType.APPLICATION_OCTET_STREAM));

        PackFiles files = source.fetch("content-v0.1.0").orElseThrow();

        assertThat(new String(files.manifest(), StandardCharsets.UTF_8)).isEqualTo("{\"m\":1}");
        assertThat(new String(files.content(), StandardCharsets.UTF_8)).isEqualTo("{\"c\":1}");
        github.verify();
        storage.verify();
    }

    @Test
    void missingReleaseIsEmpty() {
        github.expect(requestTo("https://api.github.test/repos/owner/content/releases/tags/content-v9.9.9"))
            .andRespond(withResourceNotFound());
        assertThat(source.fetch("content-v9.9.9")).isEmpty();
    }

    @Test
    void releaseWithoutPackAssetsIsEmpty() {
        github.expect(requestTo("https://api.github.test/repos/owner/content/releases/tags/content-v1.0.0"))
            .andRespond(withSuccess("{\"assets\":[{\"name\":\"notes.txt\",\"url\":\"x\"}]}", MediaType.APPLICATION_JSON));
        assertThat(source.fetch("content-v1.0.0")).isEmpty();
    }

    @Test
    void mediaReleasesUseMediaJson() {
        GitHubReleasePackSource media = new GitHubReleasePackSource(githubBuilder.build(), storageBuilder.build(),
            "owner/media", "media.json");
        github.expect(requestTo("https://api.github.test/repos/owner/media/releases/tags/media-v0.1.0"))
            .andRespond(withSuccess("""
                {"assets":[{"name":"manifest.json","url":"https://api.github.test/assets/3"},
                           {"name":"media.json","url":"https://api.github.test/assets/4"}]}
                """, MediaType.APPLICATION_JSON));
        github.expect(requestTo("https://api.github.test/assets/3"))
            .andRespond(withSuccess("{\"m\":2}", MediaType.APPLICATION_OCTET_STREAM));
        github.expect(requestTo("https://api.github.test/assets/4"))
            .andRespond(withSuccess("{\"files\":{}}", MediaType.APPLICATION_OCTET_STREAM));

        PackFiles files = media.fetch("media-v0.1.0").orElseThrow();

        assertThat(new String(files.content(), StandardCharsets.UTF_8)).isEqualTo("{\"files\":{}}");
        github.verify();
    }
}
