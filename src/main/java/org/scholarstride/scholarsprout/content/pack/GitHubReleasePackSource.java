package org.scholarstride.scholarsprout.content.pack;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * Downloads a pack from the content repo's GitHub release for the tag (production).
 * Asset downloads redirect to storage that rejects our token, so the redirect is followed by hand, without it.
 */
public final class GitHubReleasePackSource implements PackSource {

    private final RestClient github;
    private final RestClient storage;
    private final String owner;
    private final String name;
    private final String dataFile;

    /**
     * @param github  client for the GitHub API, already carrying the token; must not follow redirects
     * @param storage client without credentials, for the redirected asset download
     */
    public GitHubReleasePackSource(RestClient github, RestClient storage, String repo) {
        this(github, storage, repo, "content.json");
    }

    /** @param dataFile the release asset next to manifest.json: content.json or media.json */
    public GitHubReleasePackSource(RestClient github, RestClient storage, String repo, String dataFile) {
        this.dataFile = dataFile;
        this.github = github;
        this.storage = storage;
        String[] parts = repo.split("/", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("github repo must be owner/name, was " + repo);
        }
        this.owner = parts[0];
        this.name = parts[1];
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Release(List<Asset> assets) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Asset(String name, String url) {
    }

    @Override
    public Optional<PackFiles> fetch(String tag) {
        Release release;
        try {
            release = github.get().uri("/repos/{owner}/{name}/releases/tags/{tag}", owner, name, tag)
                .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .retrieve().body(Release.class);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
        if (release == null || release.assets() == null) {
            return Optional.empty();
        }
        Optional<Asset> manifest = release.assets().stream().filter(a -> "manifest.json".equals(a.name())).findFirst();
        Optional<Asset> content = release.assets().stream().filter(a -> dataFile.equals(a.name())).findFirst();
        if (manifest.isEmpty() || content.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new PackFiles(download(manifest.get().url()), download(content.get().url())));
    }

    private byte[] download(String assetUrl) {
        ResponseEntity<byte[]> response = github.get().uri(URI.create(assetUrl))
            .header(HttpHeaders.ACCEPT, "application/octet-stream")
            .retrieve().toEntity(byte[].class);
        HttpStatusCode status = response.getStatusCode();
        if (status.is3xxRedirection() && response.getHeaders().getLocation() != null) {
            return storage.get().uri(response.getHeaders().getLocation()).retrieve().body(byte[].class);
        }
        return response.getBody();
    }
}
