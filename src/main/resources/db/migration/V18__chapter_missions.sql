-- Chapter missions (docs#106): short interactive lessons on a chapter, each ending with a server-graded quick check.

-- From the content pack. Content schema: rebuildable by re-importing. Codes are permanent; never deleted by an import.
CREATE TABLE content.mission (
    code         TEXT    PRIMARY KEY,                             -- e.g. NCERT.MM5.C02.M1
    chapter_code TEXT    NOT NULL REFERENCES content.chapter (code) ON DELETE CASCADE,
    number       INT     NOT NULL CHECK (number > 0),             -- place on the chapter's path
    title        TEXT    NOT NULL,
    minutes      INT     NOT NULL CHECK (minutes > 0),            -- about how long it takes
    checks       JSONB   NOT NULL,                                -- [{skill, atom}], one question each
    steps        JSONB   NOT NULL,                                -- the learning steps, served as they are
    retired      BOOLEAN NOT NULL DEFAULT FALSE                   -- no longer offered
);
CREATE INDEX mission_chapter ON content.mission (chapter_code, number);

-- Learner data: an added column, an added table and widened checks only.
ALTER TABLE learner.practice_session
    ADD COLUMN mission_known BOOLEAN NOT NULL DEFAULT FALSE,      -- MISSION: its skills were all mastered at the start, so it pays no points
    ADD COLUMN mission_code TEXT;                                 -- MISSION: the mission it checks, a permanent content.mission code
ALTER TABLE learner.practice_session DROP CONSTRAINT practice_session_kind_check;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_check
    CHECK (kind IN ('SKILL', 'DAILY_MIX', 'PLACEMENT', 'EXAM', 'MISSION')); -- MISSION: a chapter mission's quick check, a fixed number of items
ALTER TABLE learner.practice_session DROP CONSTRAINT practice_session_kind_shape;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_shape CHECK (
    (kind = 'SKILL' AND skill_code IS NOT NULL AND mix_skills IS NULL AND item_count IS NULL)
    OR (kind = 'DAILY_MIX' AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL)
    OR (kind = 'PLACEMENT' AND skill_code IS NULL AND mix_skills IS NULL AND item_count IS NULL)
    OR (kind = 'EXAM' AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL)
    OR (kind = 'MISSION' AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL));
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_mission_shape
    CHECK ((kind = 'MISSION') = (mission_code IS NOT NULL));

-- Missions a child has completed; the first completion only, so each pays its points once.
CREATE TABLE learner.mission_done (
    child_sub    TEXT        NOT NULL,                            -- Keycloak sub of the child (learner.child_profile.child_sub)
    mission_code TEXT        NOT NULL,                            -- permanent content.mission code
    session_id   UUID        NOT NULL
                 REFERENCES learner.practice_session (id),        -- the quick check that completed it
    done_at      TIMESTAMPTZ NOT NULL,                            -- server clock time of the completing answer
    PRIMARY KEY (child_sub, mission_code)
);

ALTER TABLE learner.points_ledger DROP CONSTRAINT points_ledger_reason_check;
ALTER TABLE learner.points_ledger ADD CONSTRAINT points_ledger_reason_check
    CHECK (reason IN ('ITEM_FIRST_TRY', 'ITEM_AFTER_HINT', 'ITEM_REVIEW', 'DAILY_MIX_COMPLETE', 'EXAM_ON_SCHEDULE',
                      'MISSION_COMPLETE'));
    -- MISSION_COMPLETE: a chapter mission completed for the first time (at most 15 points)
