package org.scholarstride.scholarsprout.content.pack;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where content packs come from.
 *
 * @param source      {@code local} (a folder, development and tests) or {@code github} (release assets, production)
 * @param localDir    folder holding {@code <tag>/manifest.json} and {@code <tag>/content.json}
 * @param githubRepo  owner/name of the content repository
 * @param githubToken read-only token for the private content repo; from the environment, never in Git
 * @param githubApi   GitHub API base URL (overridden in tests)
 */
@ConfigurationProperties(prefix = "scholarsprout.content")
public record ContentProperties(String source, Path localDir, String githubRepo, String githubToken, String githubApi) {

    public ContentProperties {
        source = source == null || source.isBlank() ? "local" : source;
        localDir = localDir == null ? Path.of("../scholar-sprout-content/dist/packs") : localDir;
        githubRepo = githubRepo == null || githubRepo.isBlank() ? "sajeerkoroth/scholar-sprout-content" : githubRepo;
        githubApi = githubApi == null || githubApi.isBlank() ? "https://api.github.com" : githubApi;
    }
}
