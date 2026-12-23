package org.scholarstride.scholarsprout.content.pack;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

/** One import and how it is going; matches {@code ContentPackImport} in the OpenAPI contract. */
@JsonInclude(JsonInclude.Include.NON_NULL)
record ContentPackImport(UUID id, String tag, Status status, Instant startedAt, Instant finishedAt,
                         ImportResult result, Failure error) {

    enum Status { RUNNING, DONE, FAILED }

    record Failure(ContentPackException.Code code, String reason) {
    }

    static ContentPackImport started(String tag, Instant at) {
        return new ContentPackImport(UUID.randomUUID(), tag, Status.RUNNING, at, null, null, null);
    }

    ContentPackImport done(ImportResult result, Instant at) {
        return new ContentPackImport(id, tag, Status.DONE, startedAt, at, result, null);
    }

    ContentPackImport failed(Failure error, Instant at) {
        return new ContentPackImport(id, tag, Status.FAILED, startedAt, at, null, error);
    }
}
