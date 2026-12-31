package org.scholarstride.scholarsprout.content.media;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Contract: getMedia, getPictureCredits. Public, because an {@code <img>} cannot send a token; images are curriculum, not learner data.
 * The address is the sha256 of the bytes, so responses are immutable and cached for a year.
 * The sandboxing CSP stops an SVG from running anything even when opened directly.
 */
@RestController
class MediaController {

    private static final Pattern SHA256 = Pattern.compile("^[0-9a-f]{64}$");
    static final String CSP = "default-src 'none'; style-src 'unsafe-inline'; sandbox";

    private final JdbcClient jdbc;

    MediaController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Contract: PictureCredit. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record PictureCredit(String url, String alt, String credit, String licence, String sourceUrl, String changes) {
    }

    /** Pictures of earlier releases stay on the server, so they stay listed too. */
    @GetMapping("/api/v1/media/credits")
    List<PictureCredit> credits() {
        return jdbc.sql("""
                SELECT '/api/v1/media/' || sha256 AS url, alt_text AS alt, credit, licence, source_url, changes
                FROM content.media WHERE credit IS NOT NULL AND licence IS NOT NULL ORDER BY credit, media_id
                """).query(PictureCredit.class).list();
    }

    @GetMapping("/api/v1/media/{sha256}")
    ResponseEntity<byte[]> media(@PathVariable String sha256) {
        if (!SHA256.matcher(sha256).matches()) {
            return ResponseEntity.notFound().build();
        }
        return jdbc.sql("SELECT mime, data FROM content.media WHERE sha256 = ?").param(sha256)
            .query().listOfRows().stream().findFirst()
            .map((Map<String, Object> row) -> ResponseEntity.ok()
                .contentType(MediaType.parseMediaType((String) row.get("mime")))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .eTag("\"" + sha256 + "\"")
                .header("Content-Security-Policy", CSP)
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body((byte[]) row.get("data")))
            .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
