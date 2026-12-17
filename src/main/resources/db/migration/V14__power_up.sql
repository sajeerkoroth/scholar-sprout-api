-- M4 root-cause search and Power-ups (docs#37): one Power-up plan per struggle, per child. Learner data: never
-- rebuilt; closed plans stay as history. Skills are referred to by permanent codes only.

CREATE TABLE learner.power_up (
    id            UUID        PRIMARY KEY,                       -- server-made id
    child_sub     TEXT        NOT NULL,                          -- Keycloak sub of the child (learner.child_profile.child_sub)
    skill_code    TEXT        NOT NULL,                          -- the skill the child struggled with (the one to return to)
    trigger       TEXT        NOT NULL
                  CHECK (trigger IN ('LOW_ACCURACY', 'RELEARNING')), -- under 60% over the last 8+ answers, or Rusty failed again
    status        TEXT        NOT NULL
                  CHECK (status IN ('PROBING', 'ACTIVE', 'CONFIRMED')), -- PROBING: testing prerequisites; ACTIVE: practising the chain; CONFIRMED: closed
    probe_skill   TEXT,                                          -- PROBING: prerequisite being tested now
    probe_answers INT         NOT NULL DEFAULT 0 CHECK (probe_answers >= 0), -- answers on the probe skill so far
    probe_correct INT         NOT NULL DEFAULT 0 CHECK (probe_correct >= 0), -- right without the hint, on the probe skill
    probe_queue   TEXT[]      NOT NULL DEFAULT '{}',             -- PROBING: prerequisites still to test, next first
    failed_path   TEXT[]      NOT NULL DEFAULT '{}',             -- prerequisites that failed their probe, top down; the last is the lowest failing
    root_skill    TEXT,                                          -- ACTIVE+: the root cause being fixed (may be skill_code itself)
    focus_atoms   TEXT[]      NOT NULL DEFAULT '{}',             -- atoms of the root to drill first (weak facts or words); may be empty
    chain         TEXT[]      NOT NULL DEFAULT '{}',             -- ACTIVE+: root first, climbing back up, skill_code last
    step          INT         NOT NULL DEFAULT 0 CHECK (step >= 0), -- index into chain being practised now
    step_answers  INT         NOT NULL DEFAULT 0 CHECK (step_answers >= 0), -- Power-up answers on the current step
    step_correct  INT         NOT NULL DEFAULT 0 CHECK (step_correct >= 0), -- right without the hint, on the current step
    tried         TEXT[]      NOT NULL DEFAULT '{}',             -- roots already practised without confirming, never tried again
    child_text    TEXT        NOT NULL,                          -- plain wording for the child; never names a grade
    parent_text   TEXT        NOT NULL,                          -- one-line sentence for the parent dashboard (M6)
    created_at    TIMESTAMPTZ NOT NULL,                          -- server clock time it was opened
    closed_at     TIMESTAMPTZ                                    -- server clock time it was CONFIRMED
);
-- At most one open Power-up per child.
CREATE UNIQUE INDEX power_up_open ON learner.power_up (child_sub) WHERE status IN ('PROBING', 'ACTIVE');
CREATE INDEX power_up_child ON learner.power_up (child_sub, created_at DESC);
