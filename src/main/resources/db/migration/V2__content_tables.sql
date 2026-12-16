-- M2 content tables (docs#5). Everything here comes from a content pack released by scholarsprout-content
-- and can be dropped and re-imported. Learner tables refer to these only by stable codes, never by FK.

-- One row per imported pack (a release tag). Exactly one pack is active at a time.
CREATE TABLE content.content_pack (
    id          BIGSERIAL PRIMARY KEY,
    tag         TEXT        NOT NULL UNIQUE,           -- e.g. content-v0.1.0
    version     TEXT        NOT NULL,                  -- e.g. 0.1.0
    sha256      TEXT        NOT NULL,                  -- of content.json, from the manifest
    git_commit  TEXT,                                  -- content repo commit the pack was built from
    imported_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    active      BOOLEAN     NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX content_pack_one_active ON content.content_pack (active) WHERE active;

-- Skill map. Codes are permanent; retired skills stay with replaced_by set.
CREATE TABLE content.skill (
    code        TEXT    PRIMARY KEY,
    title       TEXT    NOT NULL,
    grade       INT     NOT NULL CHECK (grade BETWEEN 0 AND 12),   -- first grade taught (0 = KG)
    grade_to    INT     CHECK (grade_to BETWEEN 0 AND 12),         -- last grade, when it spans several
    retired     BOOLEAN NOT NULL DEFAULT FALSE,
    replaced_by TEXT
);
CREATE INDEX skill_grade ON content.skill (grade) WHERE NOT retired;

CREATE TABLE content.skill_prerequisite (
    skill_code        TEXT    NOT NULL REFERENCES content.skill (code) ON DELETE CASCADE,
    prerequisite_code TEXT    NOT NULL REFERENCES content.skill (code) ON DELETE CASCADE,
    strength          CHAR(1) NOT NULL CHECK (strength IN ('S', 'W')),
    PRIMARY KEY (skill_code, prerequisite_code)
);

-- Error tags that distractors and known wrong answers use.
CREATE TABLE content.error_tag (
    tag     TEXT PRIMARY KEY,
    meaning TEXT NOT NULL
);

-- Static items. Every version is kept, because attempts record the version the child saw.
CREATE TABLE content.item (
    id         UUID  NOT NULL,
    version    INT   NOT NULL,
    skill_code TEXT  NOT NULL REFERENCES content.skill (code),
    type       TEXT  NOT NULL,
    difficulty INT   NOT NULL CHECK (difficulty BETWEEN 1 AND 5),
    body       JSONB NOT NULL,                         -- the whole item envelope as released
    PRIMARY KEY (id, version)
);
CREATE INDEX item_skill ON content.item (skill_code, type, difficulty);

-- Which item versions a pack contains.
CREATE TABLE content.pack_item (
    pack_id      BIGINT NOT NULL REFERENCES content.content_pack (id) ON DELETE CASCADE,
    item_id      UUID   NOT NULL,
    item_version INT    NOT NULL,
    PRIMARY KEY (pack_id, item_id, item_version),
    FOREIGN KEY (item_id, item_version) REFERENCES content.item (id, version)
);

-- Word lists for the spelling generators, by rule name (e.g. ai_ay). Replaced on every import.
CREATE TABLE content.wordlist (
    name       TEXT  PRIMARY KEY,
    skill_code TEXT  NOT NULL REFERENCES content.skill (code),
    words      JSONB NOT NULL
);
