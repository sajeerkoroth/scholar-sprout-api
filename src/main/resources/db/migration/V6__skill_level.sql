-- M3 adaptive difficulty (docs#14): a child's working level per skill. Learner data: never rebuilt, never edited.
-- A plain level for now; M4 replaces it with Elo mastery. The skill is referred to by its permanent code only.

-- One row per child and skill, made when the first item of the skill is served. A missing row means level 1 (placement comes in M4).
CREATE TABLE learner.skill_level (
    child_sub      TEXT        NOT NULL,                          -- Keycloak sub of the child (learner.child_profile.child_sub)
    skill_code     TEXT        NOT NULL,                          -- skill the level is for, a permanent content.skill code
    level          INT         NOT NULL DEFAULT 1
                   CHECK (level BETWEEN 1 AND 5),                 -- difficulty the next item of this skill is served at
    correct_streak INT         NOT NULL DEFAULT 0
                   CHECK (correct_streak BETWEEN 0 AND 1),        -- correct answers in a row since the last change (2 moves up)
    wrong_streak   INT         NOT NULL DEFAULT 0
                   CHECK (wrong_streak BETWEEN 0 AND 1),          -- wrong answers in a row since the last change (2 moves down)
    hint_next      BOOLEAN     NOT NULL DEFAULT FALSE,            -- the next item of this skill opens with its hint shown
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),            -- server time of the last answer that changed this row
    PRIMARY KEY (child_sub, skill_code)
);
