-- Advanced chapter practice (docs#131): marked on the session and on each answer. Learner data: added columns only.
ALTER TABLE learner.practice_session
    ADD COLUMN advanced BOOLEAN NOT NULL DEFAULT FALSE;           -- BOOK only: the chapter's advanced questions, not its ordinary ones
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_advanced_shape
    CHECK (NOT advanced OR kind = 'BOOK');
ALTER TABLE learner.attempt
    ADD COLUMN advanced BOOLEAN NOT NULL DEFAULT FALSE;           -- left out of answer-time medians and Power-up triggers
