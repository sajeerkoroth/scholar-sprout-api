-- How far a child has played a mission's learning steps (docs#138), so leaving it does not start it over. Learner data:
-- an added table only. Reported by the device and worth nothing: it opens steps, never points or completion.
CREATE TABLE learner.mission_progress (
    child_sub    TEXT        NOT NULL,                            -- Keycloak sub of the child (learner.child_profile.child_sub)
    mission_code TEXT        NOT NULL,                            -- permanent content.mission code
    played_steps INT         NOT NULL CHECK (played_steps > 0),   -- steps played from the first one on; never goes down
    updated_at   TIMESTAMPTZ NOT NULL,                            -- server clock time of the last change
    PRIMARY KEY (child_sub, mission_code)
);
