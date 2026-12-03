-- M0 baseline. Flyway creates the two schemas (spring.flyway.schemas):
--   content  - curriculum loaded from the scholarsprout-content Git repo; can be dropped and rebuilt at any time
--   learner  - everything about the children (attempts, mastery, points, rewards); never rebuilt
-- Real tables arrive with their milestones (family in M1, content in M2, ...).

COMMENT ON SCHEMA content IS 'Curriculum imported from scholarsprout-content. Rebuildable from Git.';
COMMENT ON SCHEMA learner IS 'Learner data. Never rebuilt; refers to content only by stable codes.';
