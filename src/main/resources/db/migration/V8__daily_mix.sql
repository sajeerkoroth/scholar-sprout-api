-- M3 Daily Mix (docs#16): a session over several skills with a fixed number of items, and ADMIN focus skills.
-- Learner data: never rebuilt, never edited. Skills are referred to by their permanent codes only.

-- A session is now one of two kinds. SKILL sessions (docs#13) keep their one skill_code; a DAILY_MIX session has
-- no single skill: it holds the skills it mixes and how many items complete it.
ALTER TABLE learner.practice_session
    ADD COLUMN kind               TEXT   NOT NULL DEFAULT 'SKILL'
               CHECK (kind IN ('SKILL', 'DAILY_MIX')),          -- SKILL: one skill, open-ended; DAILY_MIX: mixed skills, fixed length
    ADD COLUMN mix_skills         TEXT[],                         -- DAILY_MIX: the skill codes it mixes, fixed at start, in serving order
    ADD COLUMN item_count         INT    CHECK (item_count > 0),  -- DAILY_MIX: answered items that complete it (and earn the bonus)
    ADD COLUMN current_skill_code TEXT;                           -- skill of the current item (null when none is served)
ALTER TABLE learner.practice_session ALTER COLUMN skill_code DROP NOT NULL;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_shape CHECK (
    (kind = 'SKILL' AND skill_code IS NOT NULL AND mix_skills IS NULL AND item_count IS NULL)
    OR (kind = 'DAILY_MIX' AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL));
-- Sessions served before this migration: the current item's skill is the session's skill.
UPDATE learner.practice_session SET current_skill_code = skill_code WHERE current_item IS NOT NULL;

-- Focus skills an ADMIN set for a child (docs#16). When a child has any, the Daily Mix uses only these.
-- No rows means the default: every playable skill up to the child's grade. Cleared by deleting the rows.
CREATE TABLE learner.focus_skill (
    child_sub  TEXT        NOT NULL,                               -- Keycloak sub of the child (learner.child_profile.child_sub)
    skill_code TEXT        NOT NULL,                               -- a permanent content.skill code, checked playable and in grade when set
    set_by     TEXT        NOT NULL,                               -- Keycloak sub of the ADMIN who set the list
    set_at     TIMESTAMPTZ NOT NULL DEFAULT now(),                 -- server time the list was set
    PRIMARY KEY (child_sub, skill_code)
);
