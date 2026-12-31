-- Where a picture came from and how it may be used (docs#182), from the media release. Empty for pictures imported before
-- this; credit is set only when the licence asks for one. Content schema only.
ALTER TABLE content.media
    ADD COLUMN licence    TEXT,
    ADD COLUMN credit     TEXT, -- the credit line as the source asks for it
    ADD COLUMN source_url TEXT, -- the page it came from
    ADD COLUMN changes    TEXT; -- what we changed, e.g. cropped
