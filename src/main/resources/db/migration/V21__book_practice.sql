-- Chapter practice (docs#120): a practice session on one chapter of the child's textbook. Learner data: an added column
-- and widened checks only.
ALTER TABLE learner.practice_session
    ADD COLUMN chapter_code TEXT;                                 -- BOOK: the chapter practised, a permanent content.chapter code
ALTER TABLE learner.practice_session DROP CONSTRAINT practice_session_kind_check;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_check
    CHECK (kind IN ('SKILL', 'DAILY_MIX', 'PLACEMENT', 'EXAM', 'MISSION', 'BOOK')); -- BOOK: one chapter's skills, a fixed number of items
ALTER TABLE learner.practice_session DROP CONSTRAINT practice_session_kind_shape;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_shape CHECK (
    (kind = 'SKILL' AND skill_code IS NOT NULL AND mix_skills IS NULL AND item_count IS NULL)
    OR (kind = 'DAILY_MIX' AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL)
    OR (kind = 'PLACEMENT' AND skill_code IS NULL AND mix_skills IS NULL AND item_count IS NULL)
    OR (kind = 'EXAM' AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL)
    OR (kind = 'MISSION' AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL)
    OR (kind = 'BOOK' AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL));
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_book_shape
    CHECK ((kind = 'BOOK') = (chapter_code IS NOT NULL));
