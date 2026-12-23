-- Textbooks of other publishers than NCERT (docs: specs/113-textbook-choice.md). Content schema only.
ALTER TABLE content.chapter ADD COLUMN publisher TEXT NOT NULL DEFAULT 'NCERT'; -- name to show with the book
ALTER TABLE content.chapter ALTER COLUMN source_url DROP NOT NULL;              -- NULL: no free official PDF

-- The chapters whose question limits this one follows for the skill; empty means its own. Generators know limits by
-- NCERT chapter only (docs#102).
ALTER TABLE content.chapter_skill ADD COLUMN limits_from JSONB NOT NULL DEFAULT '[]'; -- [chapter code]
