package org.scholarstride.scholarsprout.content.pack;

import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

/** Picks the content and media pack sources from {@code scholarsprout.content.source}. */
@Configuration
class ContentPackConfig {

    @Bean
    PackSource packSource(ContentProperties props) {
        return source(props, props.localDir(), props.githubRepo(), "content.json");
    }

    @Bean
    MediaPackSource mediaPackSource(ContentProperties props) {
        return source(props, props.mediaLocalDir(), props.mediaGithubRepo(), "media.json")::fetch;
    }

    private static PackSource source(ContentProperties props, String localDir, String repo, String dataFile) {
        if ("github".equals(props.source())) {
            if (props.githubToken() == null || props.githubToken().isBlank()) {
                // Start anyway: only imports need the token, and they say clearly what is missing.
                return tag -> {
                    throw ContentPackException.source(
                        "SCHOLARSPROUT_CONTENT_GITHUB_TOKEN is not set, so packs cannot be downloaded");
                };
            }
            RestClient github = RestClient.builder()
                .requestFactory(http(HttpClient.Redirect.NEVER))
                .baseUrl(props.githubApi())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + props.githubToken())
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
            RestClient storage = RestClient.builder()
                .requestFactory(http(HttpClient.Redirect.NORMAL))
                .build();
            return new GitHubReleasePackSource(github, storage, repo, dataFile);
        }
        if ("local".equals(props.source())) {
            return new LocalDirectoryPackSource(Path.of(localDir).toAbsolutePath(), dataFile);
        }
        throw new IllegalStateException("scholarsprout.content.source must be local or github, was " + props.source());
    }

    /** Bounded, because a download that never ends would block every later import. */
    private static JdkClientHttpRequestFactory http(HttpClient.Redirect redirect) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().followRedirects(redirect).connectTimeout(Duration.ofSeconds(20)).build());
        factory.setReadTimeout(Duration.ofMinutes(5)); // one whole download, not one read
        return factory;
    }

    /**
     * The single thread imports run on. At shutdown Spring refuses new work, gives a running import the lifecycle
     * phase timeout to finish, then interrupts it; its transaction rolls back before the DataSource closes.
     * Not a default candidate, so Spring Boot still creates its own applicationTaskExecutor.
     */
    @Bean(defaultCandidate = false)
    ThreadPoolTaskExecutor contentPackImportExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        // ContentPackImports starts one at a time; the slot is for a thread still returning from the last import.
        executor.setQueueCapacity(1);
        executor.setAwaitTerminationSeconds(10);
        return executor;
    }
}
