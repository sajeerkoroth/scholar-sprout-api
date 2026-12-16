package org.scholarstride.scholarsprout.content.pack;

import java.net.http.HttpClient;
import java.nio.file.Path;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Picks the pack source from {@code scholarsprout.content.source}. */
@Configuration
class ContentPackConfig {

    @Bean
    PackSource packSource(ContentProperties props) {
        if ("github".equals(props.source())) {
            if (props.githubToken() == null || props.githubToken().isBlank()) {
                // Start anyway: only imports need the token, and they say clearly what is missing.
                return tag -> {
                    throw new IllegalStateException(
                        "SCHOLARSPROUT_CONTENT_GITHUB_TOKEN is not set, so packs cannot be downloaded");
                };
            }
            RestClient github = RestClient.builder()
                .requestFactory(new JdkClientHttpRequestFactory(
                    HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build()))
                .baseUrl(props.githubApi())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + props.githubToken())
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
            RestClient storage = RestClient.builder()
                .requestFactory(new JdkClientHttpRequestFactory(
                    HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()))
                .build();
            return new GitHubReleasePackSource(github, storage, props.githubRepo());
        }
        if ("local".equals(props.source())) {
            return new LocalDirectoryPackSource(Path.of(props.localDir()).toAbsolutePath());
        }
        throw new IllegalStateException("scholarsprout.content.source must be local or github, was " + props.source());
    }
}
