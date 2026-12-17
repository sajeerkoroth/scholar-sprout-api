-- M4 forgetting model (docs#34): half-life and review state per child and skill, and per child, skill and atom.
-- Learner data: added columns only, existing rows keep their ratings. The rules live in mastery.Forgetting; the
-- next review date is last_practised_at + half_life_days (the moment recall falls to 50%), on the server clock.

ALTER TABLE learner.skill_mastery
    ADD COLUMN half_life_days  DOUBLE PRECISION NOT NULL DEFAULT 1.2
               CHECK (half_life_days > 0),          -- days for recall to halve; grows on passed reviews, shrinks on failed ones
    ADD COLUMN review_passes   INT     NOT NULL DEFAULT 0
               CHECK (review_passes >= 0),          -- reviews passed in a row at mastery 80+; 2 = mastered
    ADD COLUMN ever_mastered   BOOLEAN NOT NULL DEFAULT FALSE, -- reached MASTERED once; then a passed review date means DUE
    ADD COLUMN rusty           BOOLEAN NOT NULL DEFAULT FALSE, -- failed a review; the next answers are a refresher review
    ADD COLUMN relearning      BOOLEAN NOT NULL DEFAULT FALSE, -- failed again while rusty (never both rusty and relearning)
    ADD COLUMN review_answers  INT     NOT NULL DEFAULT 0
               CHECK (review_answers >= 0),         -- answers so far in an open review (0 = none open; a skill review is 3)
    ADD COLUMN review_correct  INT     NOT NULL DEFAULT 0
               CHECK (review_correct >= 0),         -- right answers so far in the open review
    ADD COLUMN review_slow     INT     NOT NULL DEFAULT 0
               CHECK (review_slow >= 0),            -- right but slower than the skill's target, in the open review
    ADD CONSTRAINT skill_mastery_one_flag CHECK (NOT (rusty AND relearning));

ALTER TABLE learner.atom_mastery
    ADD COLUMN half_life_days  DOUBLE PRECISION NOT NULL DEFAULT 1.2
               CHECK (half_life_days > 0),          -- days for recall of this fact or word to halve
    ADD COLUMN review_passes   INT     NOT NULL DEFAULT 0
               CHECK (review_passes >= 0),          -- reviews passed in a row at mastery 80+
    ADD COLUMN ever_mastered   BOOLEAN NOT NULL DEFAULT FALSE, -- reached MASTERED once
    ADD COLUMN rusty           BOOLEAN NOT NULL DEFAULT FALSE, -- its last review was answered wrong
    ADD COLUMN relearning      BOOLEAN NOT NULL DEFAULT FALSE, -- wrong again while rusty
    ADD COLUMN review_answers  INT     NOT NULL DEFAULT 0
               CHECK (review_answers >= 0),         -- an atom review is one answer, so this stays 0
    ADD COLUMN review_correct  INT     NOT NULL DEFAULT 0
               CHECK (review_correct >= 0),         -- kept for the same row shape as skills; stays 0
    ADD COLUMN review_slow     INT     NOT NULL DEFAULT 0
               CHECK (review_slow >= 0),            -- kept for the same row shape as skills; stays 0
    ADD CONSTRAINT atom_mastery_one_flag CHECK (NOT (rusty AND relearning));
