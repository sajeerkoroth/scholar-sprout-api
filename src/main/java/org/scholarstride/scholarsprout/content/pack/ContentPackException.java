package org.scholarstride.scholarsprout.content.pack;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Import failures, mapped to the status codes in the OpenAPI contract. */
public class ContentPackException extends ResponseStatusException {

    private ContentPackException(HttpStatus status, String reason) {
        super(status, reason);
    }

    static ContentPackException notFound(String tag) {
        return new ContentPackException(HttpStatus.NOT_FOUND, "No content pack for " + tag);
    }

    static ContentPackException conflict(String tag) {
        return new ContentPackException(HttpStatus.CONFLICT, tag + " was imported before with different content");
    }

    static ContentPackException corrupt(String tag, String why) {
        return new ContentPackException(HttpStatus.UNPROCESSABLE_CONTENT, "Content pack " + tag + " is corrupt: " + why);
    }
}
