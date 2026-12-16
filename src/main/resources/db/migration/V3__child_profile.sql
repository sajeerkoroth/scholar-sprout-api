-- Minimal M1 family piece (docs#6). A child profile links a STUDENT login to its PARENT and holds the grade.
-- Children's data stays minimal: no names, emails or birthdays here (names live in Keycloak only).

CREATE TABLE learner.child_profile (
    id          UUID        PRIMARY KEY,
    child_sub   TEXT        NOT NULL UNIQUE,                       -- Keycloak sub of the child's own login
    parent_sub  TEXT        NOT NULL,                              -- Keycloak sub of the parent who owns the profile
    grade       INT         NOT NULL CHECK (grade BETWEEN 0 AND 12), -- school grade, 0 = KG
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX child_profile_parent ON learner.child_profile (parent_sub);
