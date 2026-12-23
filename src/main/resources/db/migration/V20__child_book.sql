-- The school textbook a child follows (docs#118), one per subject. Learner data: never rebuilt. The book and chapter are
-- named by permanent content values only, never by foreign key into content.
CREATE TABLE learner.child_book (
    child_sub       TEXT        NOT NULL,                         -- Keycloak sub of the child (learner.child_profile.child_sub)
    subject         TEXT        NOT NULL
                    CHECK (subject IN ('MATHS', 'ENGLISH', 'SCIENCE')), -- one book per subject
    publisher       TEXT        NOT NULL,                         -- content.chapter.publisher, e.g. NCERT
    book            TEXT        NOT NULL,                         -- content.chapter.book slug, e.g. maths-mela
    grade           INT         NOT NULL CHECK (grade BETWEEN 0 AND 12), -- the child's grade when picked; another grade now means no book
    current_chapter TEXT,                                         -- permanent content.chapter code of this book; NULL: not set
    updated_at      TIMESTAMPTZ NOT NULL,                         -- server clock time of the last change
    PRIMARY KEY (child_sub, subject)
);
