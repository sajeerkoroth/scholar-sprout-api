package org.scholarstride.scholarsprout.content.pack;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where content packs come from.
 *
 * @param source      {@code local} (a folder, development and tests) or {@code github} (release assets, production)
 * @param localDir    folder holding {@code <tag>/manifest.json} and {@code <tag>/content.json}; a plain string,
 *                    because Spring's String-to-Path conversion rejects relative paths such as {@code ../x}
 * @param githubRepo  owner/name of the content repository
 * @param githubToken read-only token for the private content repo; from the environment, never in Git
 * @param githubApi   GitHub API base URL (overridden in tests)
 * @param mediaLocalDir    like localDir, for media packs ({@code <tag>/manifest.json} and {@code media.json})
 * @param mediaGithubRepo  owner/name of the media repository; the same token must be able to read it
 */
@ConfigurationProperties(prefix = "scholarsprout.content")
public record ContentProperties(String source, String localDir, String githubRepo, String githubToken, String githubApi,
                                String mediaLocalDir, String mediaGithubRepo) {

    public ContentProperties {
        source = source == null || source.isBlank() ? "local" : source;
        localDir = localDir == null || localDir.isBlank() ? "../scholar-sprout-content/dist/packs" : localDir;
        githubRepo = githubRepo == null || githubRepo.isBlank() ? "sajeerkoroth/scholar-sprout-content" : githubRepo;
        mediaLocalDir = mediaLocalDir == null || mediaLocalDir.isBlank() ? "../scholar-sprout-media/dist/packs" : mediaLocalDir;
        mediaGithubRepo = mediaGithubRepo == null || mediaGithubRepo.isBlank() ? "sajeerkoroth/scholar-sprout-media" : mediaGithubRepo;
        githubApi = githubApi == null || githubApi.isBlank() ? "https://api.github.com" : githubApi;
    }
}
