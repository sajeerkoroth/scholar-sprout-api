-- M4 mastery (docs#33): an Elo rating per child and skill, and per child, skill and atom, updated by the server
-- after every graded answer in the same transaction as the attempt. Learner data: never rebuilt, never edited.
-- Curriculum is referred to by permanent skill codes and atoms only, never by foreign key into content.
-- learner.skill_level (docs#14) stays: it keeps setting item difficulty (DECISIONS, M4 mastery, answer E).
-- A missing row means the child has no counted answer on it yet (rating 1000, state NEW).

CREATE TABLE learner.skill_mastery (
    child_sub         TEXT             NOT NULL,                  -- Keycloak sub of the child (learner.child_profile.child_sub)
    skill_code        TEXT             NOT NULL,                  -- skill rated, a permanent content.skill code
    rating            DOUBLE PRECISION NOT NULL DEFAULT 1000,     -- Elo rating against item difficulty; shown on 0-100 by the API
    attempts          INT              NOT NULL DEFAULT 0
                      CHECK (attempts >= 0),                      -- counted answers (under-2-second answers are not counted)
    last_practised_at TIMESTAMPTZ      NOT NULL,                  -- server time of the last counted answer
    median_answer_ms  BIGINT,                                     -- median time of the last 10 counted correct answers; NULL before one
    PRIMARY KEY (child_sub, skill_code)
);

CREATE TABLE learner.atom_mastery (
    child_sub         TEXT             NOT NULL,                  -- Keycloak sub of the child
    skill_code        TEXT             NOT NULL,                  -- skill the atom was practised on, a permanent content.skill code
    atom              TEXT             NOT NULL,                  -- the fact as shown (7x8; 8x7 is its own atom) or the word
    rating            DOUBLE PRECISION NOT NULL DEFAULT 1000,     -- Elo rating against item difficulty
    attempts          INT              NOT NULL DEFAULT 0
                      CHECK (attempts >= 0),                      -- counted answers on this atom
    last_practised_at TIMESTAMPTZ      NOT NULL,                  -- server time of the last counted answer
    median_answer_ms  BIGINT,                                     -- median time of the last 10 counted correct answers; NULL before one
    PRIMARY KEY (child_sub, skill_code, atom)
);
