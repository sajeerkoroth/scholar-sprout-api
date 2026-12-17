-- M4 atoms (docs#32): every graded attempt records the atom its item tested, for mastery per atom (docs#33).
-- Additive only: attempts made before this migration keep a NULL atom; nothing is rebuilt or backfilled.
ALTER TABLE learner.attempt
    ADD COLUMN atom TEXT;  -- the fact as shown (7x8; 8x7 is its own atom) or the word (rain); NULL on pre-M4 rows
