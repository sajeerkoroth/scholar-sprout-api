-- M4 Daily Mix v2 (docs#35): each slot of a session may be planned for a role (a due review, a Rusty refresher,
-- a hidden check), every attempt records the role it was served for, and review items earn their own points.
-- Learner data: added columns and widened checks only. POWER_UP (docs#37) and PLACEMENT (docs#36) are allowed
-- here so the roles live in one list.

ALTER TABLE learner.practice_session
    ADD COLUMN slot_plan    TEXT[],                         -- per slot from 0: 'ROLE:skill_code', or '' for the session's own turn-taking; null = no plan
    ADD COLUMN current_slot_role TEXT;                           -- role of the current item (null when none is served)

ALTER TABLE learner.attempt
    ADD COLUMN role TEXT NOT NULL DEFAULT 'PRACTICE'
        CHECK (role IN ('PRACTICE', 'REVIEW', 'REFRESHER', 'HIDDEN_CHECK', 'POWER_UP', 'PLACEMENT'));
        -- why the item was served: PRACTICE (new or in progress), REVIEW (due), REFRESHER (Rusty), HIDDEN_CHECK
        -- (a review slipped into a skill session), POWER_UP (docs#37), PLACEMENT (docs#36)

ALTER TABLE learner.points_ledger DROP CONSTRAINT points_ledger_reason_check;
ALTER TABLE learner.points_ledger ADD CONSTRAINT points_ledger_reason_check
    CHECK (reason IN ('ITEM_FIRST_TRY', 'ITEM_AFTER_HINT', 'ITEM_REVIEW', 'DAILY_MIX_COMPLETE'));
    -- ITEM_REVIEW: a review, refresher or hidden-check item right first try (4 points, DECISIONS, M4 mastery)
