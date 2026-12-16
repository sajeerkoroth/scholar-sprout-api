-- M3 points (docs#15): an append-only ledger of every point a child earns. Learner data: never rebuilt, never edited.
-- Totals (today, this week) are always summed from these rows; no total is stored anywhere else.
-- Rows are written only by the server, from server-graded attempts; a client never sends points.

CREATE TABLE learner.points_ledger (
    id          UUID        PRIMARY KEY,                          -- server-made row id
    child_sub   TEXT        NOT NULL,                             -- Keycloak sub of the child (learner.child_profile.child_sub)
    attempt_id  UUID        REFERENCES learner.attempt (id),      -- the answer that earned it; set for ITEM_* reasons only
    session_id  UUID        NOT NULL
                REFERENCES learner.practice_session (id),         -- the session it was earned in
    reason      TEXT        NOT NULL
                CHECK (reason IN ('ITEM_FIRST_TRY', 'ITEM_AFTER_HINT',
                                  'DAILY_MIX_COMPLETE')),         -- rule from the design doc table; DAILY_MIX_COMPLETE is written by docs#16
    points      INT         NOT NULL CHECK (points > 0),          -- points after guardrails and the daily cap; zero awards get no row
    awarded_at  TIMESTAMPTZ NOT NULL,                             -- server clock time of the award; days and weeks are Asia/Qatar
    CHECK ((reason LIKE 'ITEM_%') = (attempt_id IS NOT NULL))
);
-- One award per answer, so a retried attempt can never earn twice.
CREATE UNIQUE INDEX points_ledger_attempt ON learner.points_ledger (attempt_id) WHERE attempt_id IS NOT NULL;
-- One Daily Mix bonus per session (docs#16).
CREATE UNIQUE INDEX points_ledger_mix ON learner.points_ledger (session_id) WHERE reason = 'DAILY_MIX_COMPLETE';
CREATE INDEX points_ledger_child ON learner.points_ledger (child_sub, awarded_at);

-- The 3-wrong-in-a-row guardrail, per child and skill (across sessions, so a new session does not reset it).
-- One row per child and skill, made on the first graded answer. A missing row means no wrong run and no lock.
CREATE TABLE learner.points_guard (
    child_sub   TEXT        NOT NULL,                             -- Keycloak sub of the child (learner.child_profile.child_sub)
    skill_code  TEXT        NOT NULL,                             -- skill the run is counted on, a permanent content.skill code
    wrong_run   INT         NOT NULL DEFAULT 0 CHECK (wrong_run >= 0), -- wrong answers in a row (hinted ones count too)
    locked      BOOLEAN     NOT NULL DEFAULT FALSE,               -- 3 wrong in a row: answers earn 0 until the hint is used on one
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),               -- server time of the last answer that changed this row
    PRIMARY KEY (child_sub, skill_code)
);
