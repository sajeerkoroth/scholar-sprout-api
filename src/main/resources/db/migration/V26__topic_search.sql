-- docs#190: what children and parents call a skill, from the content pack. Used to find it, never shown.
-- V25 belongs to docs#182.
ALTER TABLE content.skill ADD COLUMN search_words text[] NOT NULL DEFAULT '{}';
