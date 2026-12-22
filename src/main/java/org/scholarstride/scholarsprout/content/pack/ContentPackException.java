package org.scholarstride.scholarsprout.content.pack;

/** An import failure an ADMIN can act on. The message is shown to them, so it never holds URLs or secrets. */
public class ContentPackException extends RuntimeException {

    /** Matches {@code ContentPackImportError.code} in the OpenAPI contract. */
    public enum Code { PACK_NOT_FOUND, TAG_CONFLICT, PACK_CORRUPT, SOURCE_ERROR, INTERNAL_ERROR }

    private final Code code;

    private ContentPackException(Code code, String reason) {
        super(reason);
        this.code = code;
    }

    public Code code() {
        return code;
    }

    /** GitHub also answers "not found" for a private repo the token cannot see, so the reason names both causes. */
    static ContentPackException notFound(String tag) {
        return new ContentPackException(Code.PACK_NOT_FOUND, "No content pack for " + tag
            + ". Check that the tag is released with its files, and that the server's GitHub token can read the content repo");
    }

    static ContentPackException conflict(String tag) {
        return new ContentPackException(Code.TAG_CONFLICT, tag + " was imported before with different content");
    }

    static ContentPackException corrupt(String tag, String why) {
        return new ContentPackException(Code.PACK_CORRUPT, "Content pack " + tag + " is corrupt: " + why);
    }

    static ContentPackException source(String why) {
        return new ContentPackException(Code.SOURCE_ERROR, why);
    }
}
