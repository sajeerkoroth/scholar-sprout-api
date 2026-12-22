-- Textbook chapters (docs#62), from the human-reviewed chapter cards in a content pack. Content schema: rebuildable by
-- re-importing. Codes are permanent, like skill codes: an import updates a chapter but never deletes one.
CREATE TABLE content.chapter (
    code               TEXT    PRIMARY KEY,                             -- e.g. NCERT.MM5.C02
    book               TEXT    NOT NULL,                                -- book slug, e.g. maths-mela
    grade              INT     NOT NULL CHECK (grade BETWEEN 0 AND 12), -- 0 = KG
    subject            TEXT    NOT NULL CHECK (subject IN ('MATHS', 'ENGLISH', 'SCIENCE')), -- from its skills' codes
    number             INT     NOT NULL CHECK (number > 0),             -- chapter number in the book
    title              TEXT    NOT NULL,
    edition            TEXT    NOT NULL,                                -- the reviewed edition, e.g. Reprint 2026-27
    source_url         TEXT    NOT NULL,                                -- official chapter PDF on ncert.nic.in
    outcomes           JSONB   NOT NULL,                                -- [{id, text}] in card order, our own words
    offline_activities JSONB   NOT NULL,                                -- [text], work to do at home
    retired            BOOLEAN NOT NULL DEFAULT FALSE,                  -- kept for old exam seasons, no longer offered
    replaced_by        TEXT                                             -- chapter code that replaces a retired one
);
CREATE INDEX chapter_grade_subject ON content.chapter (grade, subject) WHERE NOT retired;

-- Which skills teach a chapter, and which of its outcomes each one covers.
CREATE TABLE content.chapter_skill (
    chapter_code TEXT  NOT NULL REFERENCES content.chapter (code) ON DELETE CASCADE,
    skill_code   TEXT  NOT NULL REFERENCES content.skill (code) ON DELETE CASCADE,
    outcomes     JSONB NOT NULL,                                        -- [outcome id], e.g. ["O1", "O3"]
    PRIMARY KEY (chapter_code, skill_code)
);
