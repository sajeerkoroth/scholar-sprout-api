package org.scholarstride.scholarsprout.content.pack;

import java.time.OffsetDateTime;

/** Response body; matches {@code ContentPack} in the OpenAPI contract. */
public record ImportResult(String tag, String version, String sha256, OffsetDateTime importedAt, boolean active,
                           boolean alreadyImported, Counts counts) {

    public record Counts(int skills, int items, int wordlists, int media, int chapters, int missions, int passages) {
    }
}
