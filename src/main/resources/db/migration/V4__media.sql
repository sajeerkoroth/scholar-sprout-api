-- Images used by items (docs#7). Content schema: rebuildable by re-importing a content pack and its pinned media release.
-- Addressed by the sha256 of the bytes, so a row never changes meaning; a changed picture is a new row.
CREATE TABLE content.media (
    sha256      TEXT        PRIMARY KEY CHECK (sha256 ~ '^[0-9a-f]{64}$'),  -- checksum of data, also the public URL
    media_id    TEXT        NOT NULL,                                      -- id in scholar-sprout-media (file name)
    mime        TEXT        NOT NULL CHECK (mime IN ('image/svg+xml', 'image/webp', 'image/png')),
    alt_text    TEXT        NOT NULL,                                      -- for screen readers; never the answer
    bytes       INT         NOT NULL CHECK (bytes > 0),
    data        BYTEA       NOT NULL,
    media_tag   TEXT        NOT NULL,                                      -- media release that last provided it
    imported_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
