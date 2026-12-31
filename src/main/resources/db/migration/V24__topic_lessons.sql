-- Lessons that belong to a skill instead of a textbook chapter (docs#181), for children with no book in the subject.
-- Content schema only: learner tables keep the lesson's code and need no change.
ALTER TABLE content.mission
    ALTER COLUMN chapter_code DROP NOT NULL,
    ADD COLUMN skill_code TEXT REFERENCES content.skill (code) ON DELETE CASCADE, -- a topic lesson's skill
    ADD COLUMN grade      INT,                                                    -- a topic lesson's grade; a chapter's lesson has the chapter's
    ADD CONSTRAINT mission_belongs CHECK (
        (chapter_code IS NOT NULL AND skill_code IS NULL AND grade IS NULL)
        OR (chapter_code IS NULL AND skill_code IS NOT NULL AND grade IS NOT NULL));
CREATE INDEX mission_skill ON content.mission (skill_code, number);
