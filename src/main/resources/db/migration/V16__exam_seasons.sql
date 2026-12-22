-- Exam seasons (docs#63): a parent picks textbook chapters and a date per subject for one child. Learner data: never
-- rebuilt. Chapters and skills are referred to by permanent codes only, never by foreign key into content.

CREATE TABLE learner.exam_season (
    id          UUID        PRIMARY KEY,                          -- server-made id
    child_sub   TEXT        NOT NULL,                             -- Keycloak sub of the child (learner.child_profile.child_sub)
    created_by  TEXT        NOT NULL,                             -- Keycloak sub of the parent who created it
    name        TEXT        NOT NULL
                CHECK (char_length(name) BETWEEN 1 AND 60),       -- the parent's name for it, e.g. Half-yearly
    status      TEXT        NOT NULL DEFAULT 'ACTIVE'
                CHECK (status IN ('ACTIVE', 'ARCHIVED')),         -- "finished" is worked out from the exam dates, not stored
    exam_mode   BOOLEAN     NOT NULL DEFAULT TRUE,                -- the parent's switch; counts only until the last exam date
    created_at  TIMESTAMPTZ NOT NULL,                             -- server clock time it was created
    updated_at  TIMESTAMPTZ NOT NULL,                             -- server clock time of the parent's last change
    archived_at TIMESTAMPTZ                                       -- server clock time it was ARCHIVED
);
-- At most one season per child that is not archived.
CREATE UNIQUE INDEX exam_season_active ON learner.exam_season (child_sub) WHERE status = 'ACTIVE';
CREATE INDEX exam_season_child ON learner.exam_season (child_sub, created_at DESC);

CREATE TABLE learner.exam_subject (
    season_id       UUID        NOT NULL REFERENCES learner.exam_season (id),
    subject         TEXT        NOT NULL
                    CHECK (subject IN ('MATHS', 'ENGLISH', 'SCIENCE')), -- one exam per subject and season
    exam_date       DATE        NOT NULL,                         -- Asia/Qatar calendar day of the exam
    carried_over_at TIMESTAMPTZ,                                  -- when its unmastered skills went on learner.carry_over; NULL before
    PRIMARY KEY (season_id, subject)
);

CREATE TABLE learner.exam_chapter (
    season_id    UUID NOT NULL,
    subject      TEXT NOT NULL,
    chapter_code TEXT NOT NULL,                                   -- permanent content.chapter code; kept when that chapter retires
    PRIMARY KEY (season_id, subject, chapter_code),
    FOREIGN KEY (season_id, subject) REFERENCES learner.exam_subject (season_id, subject) ON DELETE CASCADE
);

CREATE TABLE learner.carry_over (
    id          UUID        PRIMARY KEY,                          -- server-made id
    child_sub   TEXT        NOT NULL,                             -- Keycloak sub of the child
    skill_code  TEXT        NOT NULL,                             -- permanent content.skill code, not mastered after the exam
    season_id   UUID        NOT NULL REFERENCES learner.exam_season (id), -- the season it first came from
    created_at  TIMESTAMPTZ NOT NULL,                             -- server clock time it went on the list
    mastered_at TIMESTAMPTZ                                       -- server clock time it was seen mastered and left the list
);
-- A skill is on a child's list once; it may come back after a later exam.
CREATE UNIQUE INDEX carry_over_open ON learner.carry_over (child_sub, skill_code) WHERE mastered_at IS NULL;
