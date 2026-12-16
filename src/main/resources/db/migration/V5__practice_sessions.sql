-- M3 practice loop (docs#13): practice sessions and graded attempts. Learner data: never rebuilt, never edited.
-- Curriculum is referred to by stable codes only (skill code, static item id + version, generator id + version
-- + seed + params), never by foreign key into the rebuildable content schema.

-- One practice session of one child on one skill. Holds the item currently served, so an answer is graded
-- against what the server served, never against an item the client names.
CREATE TABLE learner.practice_session (
    id                UUID        PRIMARY KEY,
    child_sub         TEXT        NOT NULL,                       -- Keycloak sub of the child (learner.child_profile.child_sub)
    skill_code        TEXT        NOT NULL,                       -- skill practised, a permanent content.skill code
    status            TEXT        NOT NULL DEFAULT 'ACTIVE'
                      CHECK (status IN ('ACTIVE', 'FINISHED')),   -- FINISHED sessions take no more answers
    started_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at       TIMESTAMPTZ,                                -- set once, when the session is finished
    next_slot         INT         NOT NULL DEFAULT 0,             -- slot number the next new item gets
    -- The item being answered now (null when none is served or it was answered).
    current_slot      INT,                                        -- slot of the current item
    current_item      JSONB,                                      -- its reference: {kind, id, version, seed, params, difficulty}
    current_served_at TIMESTAMPTZ,                                -- server time it was first served (for time on item)
    current_hint_used BOOLEAN     NOT NULL DEFAULT FALSE          -- the child asked for the hint on the current item
);
CREATE INDEX practice_session_child ON learner.practice_session (child_sub, started_at DESC);

-- One graded answer. The id is the client's attempt UUID, so a retried request never doubles an attempt.
CREATE TABLE learner.attempt (
    id                UUID        PRIMARY KEY,                    -- client attempt UUID (idempotency key)
    session_id        UUID        NOT NULL REFERENCES learner.practice_session (id),
    child_sub         TEXT        NOT NULL,                       -- Keycloak sub of the child
    slot              INT         NOT NULL,                       -- position of the item in the session
    skill_code        TEXT        NOT NULL,                       -- skill the item practises
    item_kind         TEXT        NOT NULL CHECK (item_kind IN ('STATIC', 'GENERATED')),
    item_id           UUID,                                       -- STATIC: content item id
    item_version      INT,                                        -- STATIC: content item version
    generator_id      TEXT,                                       -- GENERATED: generator id, e.g. mul-facts-6-9
    generator_version INT,                                        -- GENERATED: generator version
    generator_seed    BIGINT,                                     -- GENERATED: seed the item was built from
    generator_params  JSONB,                                      -- GENERATED: params the item was built with
    item_type         TEXT        NOT NULL,                       -- MCQ, NUMBER, DICTATION ...
    difficulty        INT         NOT NULL CHECK (difficulty BETWEEN 1 AND 5),
    response          TEXT        NOT NULL,                       -- the response as given (option id for MCQ)
    correct           BOOLEAN     NOT NULL,
    error_tag         TEXT,                                       -- server-assigned on a wrong answer; null when correct
    hint_used         BOOLEAN     NOT NULL,
    served_at         TIMESTAMPTZ NOT NULL,                       -- server time the item was served
    answered_at       TIMESTAMPTZ NOT NULL DEFAULT now(),         -- server time the answer arrived
    duration_ms       BIGINT      NOT NULL,                       -- answered_at - served_at, from server clocks only
    points_awarded    INT         NOT NULL DEFAULT 0,             -- computed on the server; 0 until docs#15
    UNIQUE (session_id, slot),
    CHECK ((item_kind = 'STATIC' AND item_id IS NOT NULL AND item_version IS NOT NULL)
        OR (item_kind = 'GENERATED' AND generator_id IS NOT NULL AND generator_version IS NOT NULL
            AND generator_seed IS NOT NULL))
);
CREATE INDEX attempt_child ON learner.attempt (child_sub, answered_at DESC);
