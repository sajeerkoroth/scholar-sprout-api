-- M5 rewards (docs#158) and Proof Rounds (docs#160). Learner data: added tables, an added column and widened checks only.
-- A week is Sunday to Saturday on Asia/Qatar time and is named by its Sunday. The app records rewards; it never moves money.

-- What a week can earn a child, from one week on until the next row. A parent's change starts the week after.
CREATE TABLE learner.reward_setting (
    id             UUID          PRIMARY KEY,                    -- server-made id
    child_sub      TEXT          NOT NULL,                       -- Keycloak sub of the child (learner.child_profile.child_sub)
    from_week      DATE          NOT NULL
                   CHECK (extract(dow FROM from_week) = 0),      -- the first week it holds for, a Sunday
    kind           TEXT          NOT NULL
                   CHECK (kind IN ('NONE', 'MONEY', 'GIFT')),    -- NONE: the parent stopped rewards
    currency       TEXT,                                         -- MONEY: ISO 4217 code
    weekly_budget  NUMERIC(10,2) CHECK (weekly_budget > 0),      -- MONEY: what a full week pays
    gift_name      TEXT,                                         -- GIFT: what the parent called it
    gift_points    INT           CHECK (gift_points BETWEEN 1 AND 1000), -- GIFT: payable points in one week that earn it
    set_by         TEXT          NOT NULL,                       -- Keycloak sub of the parent who set it
    set_at         TIMESTAMPTZ   NOT NULL,                       -- server clock time
    UNIQUE (child_sub, from_week),
    CHECK ((kind = 'MONEY') = (currency IS NOT NULL) AND (kind = 'MONEY') = (weekly_budget IS NOT NULL)),
    CHECK ((kind = 'GIFT') = (gift_name IS NOT NULL) AND (kind = 'GIFT') = (gift_points IS NOT NULL))
);

-- A finished week the parent has decided on. Until then the week is worked out from the ledger, the setting and the
-- Proof Round, none of which can change after it; the decision keeps the numbers it was made on.
CREATE TABLE learner.reward_week (
    child_sub       TEXT          NOT NULL,                      -- Keycloak sub of the child
    week_start      DATE          NOT NULL
                    CHECK (extract(dow FROM week_start) = 0),    -- its Sunday
    setting_id      UUID          NOT NULL
                    REFERENCES learner.reward_setting (id),      -- the setting it was worked out with
    status          TEXT          NOT NULL
                    CHECK (status IN ('HELD', 'APPROVED', 'GIVEN')), -- GIVEN is final
    points          INT           NOT NULL CHECK (points >= 0),  -- points earned in the week, before the weekly cap
    factor          NUMERIC(3,2)  NOT NULL
                    CHECK (factor BETWEEN 0.5 AND 1),            -- share of the points the Proof Round confirmed
    payable_points  INT           NOT NULL
                    CHECK (payable_points BETWEEN 0 AND 1000),   -- capped points x factor, rounded down
    worked_out      NUMERIC(10,2) CHECK (worked_out >= 0),       -- MONEY: the amount the rules give
    amount          NUMERIC(10,2) CHECK (amount >= 0),           -- MONEY: the amount the parent approved
    gift_earned     BOOLEAN,                                     -- GIFT: the rules say it was earned
    gift_approved   BOOLEAN,                                     -- GIFT: the parent's decision
    decided_by      TEXT          NOT NULL,                      -- Keycloak sub of the parent
    decided_at      TIMESTAMPTZ   NOT NULL,                      -- server clock time of the last change
    given_at        TIMESTAMPTZ,                                 -- when the parent marked it as given
    PRIMARY KEY (child_sub, week_start),
    CHECK ((status = 'GIVEN') = (given_at IS NOT NULL)),
    CHECK ((worked_out IS NULL) <> (gift_earned IS NULL)),
    CHECK (status = 'HELD' OR (amount IS NULL) <> (gift_approved IS NULL))
);

ALTER TABLE learner.practice_session
    ADD COLUMN proof_week DATE;                                   -- PROOF: the week it checks, a Sunday
ALTER TABLE learner.practice_session DROP CONSTRAINT practice_session_kind_check;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_check
    CHECK (kind IN ('SKILL', 'DAILY_MIX', 'PLACEMENT', 'EXAM', 'MISSION', 'BOOK', 'PASSAGE', 'PROOF')); -- PROOF: the week's Proof Round
ALTER TABLE learner.practice_session DROP CONSTRAINT practice_session_kind_shape;
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_kind_shape CHECK (
    (kind = 'SKILL' AND skill_code IS NOT NULL AND mix_skills IS NULL AND item_count IS NULL)
    OR (kind = 'PLACEMENT' AND skill_code IS NULL AND mix_skills IS NULL AND item_count IS NULL)
    OR (kind IN ('DAILY_MIX', 'EXAM', 'MISSION', 'BOOK', 'PASSAGE', 'PROOF')
        AND skill_code IS NULL AND cardinality(mix_skills) > 0 AND item_count IS NOT NULL));
ALTER TABLE learner.practice_session ADD CONSTRAINT practice_session_proof_shape
    CHECK ((kind = 'PROOF') = (proof_week IS NOT NULL));
-- One Proof Round for each week, so starting again goes on with the same questions.
CREATE UNIQUE INDEX practice_session_proof ON learner.practice_session (child_sub, proof_week) WHERE kind = 'PROOF';
