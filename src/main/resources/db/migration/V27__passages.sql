-- Reading stories (docs#179): a picture story in parts, each part with its own written questions.

-- From the content pack. Content schema: rebuildable by re-importing. Codes are permanent; never deleted by an import.
CREATE TABLE content.passage (
    code      TEXT    PRIMARY KEY,                                -- e.g. E.PASSAGE.RAINCOAT
    title     TEXT    NOT NULL,
    level     TEXT    NOT NULL CHECK (level IN ('R1', 'R2', 'R3', 'R4')), -- how hard it is to read
    grade     INT     NOT NULL,
    cover     JSONB   NOT NULL,                                   -- a picture, served as it is
    parts     JSONB   NOT NULL,                                   -- [[{picture, text: [[sentence]]}]], served as they are
    questions JSONB   NOT NULL,                                   -- [[{skill, item}]] by part; never served with the story
    words     JSONB   NOT NULL,                                   -- [{word, meaning}]
    credit    JSONB   NOT NULL,                                   -- {text, licence, sourceUrl, changes}
    retired   BOOLEAN NOT NULL DEFAULT FALSE                      -- no longer offered
);

-- Learner data: added columns, an added table and widened checks only.
ALTER TABLE learner.practice_session
    ADD COLUMN passage_code TEXT,                                 -- PASSAGE: the story asked about, a permanent content.passage code
    ADD COLUMN passage_part INT;                                  -- PASSAGE: its part, from 1
ALTER TABLE learner.practice_session DROP CONSTRAINT practice_session_kind_check;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_check
    CHECK (kind IN ('SKILL', 'DAILY_MIX', 'PLACEMENT', 'EXAM', 'MISSION', 'BOOK', 'PASSAGE')); -- PASSAGE: one part's questions
ALTER TABLE learner.practice_session DROP CONSTRAINT practice_session_kind_shape;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_shape CHECK (
    (kind = 'SKILL' AND skill_code IS NOT NULL AND mix_skills IS NULL AND item_count IS NULL)
    OR (kind = 'PLACEMENT' AND skill_code IS NULL AND mix_skills IS NULL AND item_count IS NULL)
    OR (kind IN ('DAILY_MIX', 'EXAM', 'MISSION', 'BOOK', 'PASSAGE')
      AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL));
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_passage_shape
    CHECK ((kind = 'PASSAGE') = (passage_code IS NOT NULL) AND (kind = 'PASSAGE') = (passage_part IS NOT NULL));

-- When a child first opened each part, so its questions wait until it can have been read, and first did its questions.
CREATE TABLE learner.passage_progress (
    child_sub    TEXT        NOT NULL,                            -- Keycloak sub of the child (learner.child_profile.child_sub)
    passage_code TEXT        NOT NULL,                            -- permanent content.passage code
    part         INT         NOT NULL CHECK (part > 0),
    opened_at    TIMESTAMPTZ NOT NULL,                            -- server clock time of the first opening
    done_at      TIMESTAMPTZ,                                     -- server clock time of the answer that first completed its questions
    PRIMARY KEY (child_sub, passage_code, part)
);
