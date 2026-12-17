-- M4 placement test (docs#36): one placement per child and subject, played as a PLACEMENT practice session.
-- Learner data: never rebuilt. A reset keeps the row (reset_at set) so history stays; one live row per subject.

ALTER TABLE learner.practice_session DROP CONSTRAINT practice_session_kind_check;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_check
    CHECK (kind IN ('SKILL', 'DAILY_MIX', 'PLACEMENT'));     -- PLACEMENT: items chosen by learner.placement
ALTER TABLE learner.practice_session DROP CONSTRAINT practice_session_kind_shape;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_shape CHECK (
    (kind = 'SKILL' AND skill_code IS NOT NULL AND mix_skills IS NULL AND item_count IS NULL)
    OR (kind = 'DAILY_MIX' AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL)
    OR (kind = 'PLACEMENT' AND skill_code IS NULL AND mix_skills IS NULL AND item_count IS NULL));

CREATE TABLE learner.placement (
    id            UUID        PRIMARY KEY,                     -- server-made id
    child_sub     TEXT        NOT NULL,                        -- Keycloak sub of the child (learner.child_profile.child_sub)
    subject       TEXT        NOT NULL
                  CHECK (subject IN ('MATHS', 'ENGLISH')),     -- subject placed
    session_id    UUID        NOT NULL
                  REFERENCES learner.practice_session (id),    -- the PLACEMENT session its items are played in
    status        TEXT        NOT NULL DEFAULT 'IN_PROGRESS'
                  CHECK (status IN ('IN_PROGRESS', 'DONE')),   -- DONE once a skill is passed at the top or failed at the bottom
    ladder        TEXT[]      NOT NULL
                  CHECK (cardinality(ladder) > 0),             -- skill codes tested, lowest first, fixed at start
    rung          INT         NOT NULL CHECK (rung >= 0),      -- index into ladder of the skill being tested now
    rung_answers  INT         NOT NULL DEFAULT 0
                  CHECK (rung_answers >= 0),                   -- answers given on the current rung
    rung_correct  INT         NOT NULL DEFAULT 0
                  CHECK (rung_correct >= 0),                   -- right without the hint, on the current rung
    failed_rung   INT,                                         -- lowest rung failed so far (null = none); it is never re-tested
    placed_skill  TEXT,                                        -- DONE: highest skill passed; null when even the lowest failed
    started_at    TIMESTAMPTZ NOT NULL,                        -- server clock time it started
    finished_at   TIMESTAMPTZ,                                 -- server clock time it was DONE
    reset_at      TIMESTAMPTZ,                                 -- set by an ADMIN reset; a reset row no longer counts
    reset_by      TEXT                                         -- Keycloak sub of the ADMIN who reset it
);
CREATE UNIQUE INDEX placement_live ON learner.placement (child_sub, subject) WHERE reset_at IS NULL;
CREATE UNIQUE INDEX placement_session ON learner.placement (session_id);
