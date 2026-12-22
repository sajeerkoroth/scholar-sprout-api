-- Exam quests (docs#64): one EXAM practice session a day while exam mode is on, the "Chapter ready" badge and the
-- on-schedule bonus. Learner data: added columns and tables, widened checks only.

ALTER TABLE learner.practice_session
    ADD COLUMN quest_day          DATE,                           -- EXAM: the Asia/Qatar day (server clock) the quest is for
    ADD COLUMN quest_phase        TEXT
               CHECK (quest_phase IN ('LEARNING', 'REVISION', 'EXAM_EVE', 'WARM_UP')), -- EXAM: phase of the nearest exam when planned
    ADD COLUMN quest_completed_at TIMESTAMPTZ;                    -- EXAM: server clock time of the answer that completed it; NULL before

ALTER TABLE learner.practice_session DROP CONSTRAINT practice_session_kind_check;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_check
    CHECK (kind IN ('SKILL', 'DAILY_MIX', 'PLACEMENT', 'EXAM'));  -- EXAM: the day's exam quest, a fixed number of items
ALTER TABLE learner.practice_session DROP CONSTRAINT practice_session_kind_shape;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_shape CHECK (
    (kind = 'SKILL' AND skill_code IS NOT NULL AND mix_skills IS NULL AND item_count IS NULL)
    OR (kind = 'DAILY_MIX' AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL)
    OR (kind = 'PLACEMENT' AND skill_code IS NULL AND mix_skills IS NULL AND item_count IS NULL)
    OR (kind = 'EXAM' AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL));
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_quest_shape CHECK (
    (kind = 'EXAM') = (quest_day IS NOT NULL) AND (kind = 'EXAM') = (quest_phase IS NOT NULL)
    AND (kind = 'EXAM' OR quest_completed_at IS NULL));
-- One quest per child and day; starting again resumes it.
CREATE UNIQUE INDEX practice_session_quest ON learner.practice_session (child_sub, quest_day) WHERE kind = 'EXAM';

ALTER TABLE learner.points_ledger DROP CONSTRAINT points_ledger_reason_check;
ALTER TABLE learner.points_ledger ADD CONSTRAINT points_ledger_reason_check
    CHECK (reason IN ('ITEM_FIRST_TRY', 'ITEM_AFTER_HINT', 'ITEM_REVIEW', 'DAILY_MIX_COMPLETE', 'EXAM_ON_SCHEDULE'));
    -- EXAM_ON_SCHEDULE: enough of one exam's planned quests completed before its day (at most 50 points)

-- When preparing for this exam began: phases and the bonus count days from here. Kept when the season is edited.
ALTER TABLE learner.exam_subject ADD COLUMN plan_from DATE;       -- Asia/Qatar day the subject was put in the season
UPDATE learner.exam_subject x SET plan_from = (s.created_at AT TIME ZONE 'Asia/Qatar')::date
    FROM learner.exam_season s WHERE s.id = x.season_id;
ALTER TABLE learner.exam_subject ALTER COLUMN plan_from SET NOT NULL;

-- The on-schedule bonuses paid, so each exam pays once. Not a column of exam_subject: an edited season rewrites those rows.
CREATE TABLE learner.exam_bonus (
    season_id  UUID        NOT NULL REFERENCES learner.exam_season (id),
    subject    TEXT        NOT NULL,                              -- the exam's subject, as in learner.exam_subject
    child_sub  TEXT        NOT NULL,                              -- Keycloak sub of the child; with subject and date, a season made again does not pay again
    exam_date  DATE        NOT NULL,                              -- the exam's day when it was paid
    session_id UUID        NOT NULL
               REFERENCES learner.practice_session (id),          -- the quest whose completion earned it
    earned_at  TIMESTAMPTZ NOT NULL,                              -- server clock time it was paid
    PRIMARY KEY (season_id, subject)
);

-- "Chapter ready" badges: every skill of the chapter the app has questions for was mastered at once. Never taken back.
CREATE TABLE learner.chapter_badge (
    child_sub    TEXT        NOT NULL,                            -- Keycloak sub of the child (learner.child_profile.child_sub)
    chapter_code TEXT        NOT NULL,                            -- permanent content.chapter code
    earned_at    TIMESTAMPTZ NOT NULL,                            -- server clock time it was seen ready
    PRIMARY KEY (child_sub, chapter_code)
);
