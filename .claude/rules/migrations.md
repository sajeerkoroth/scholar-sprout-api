---
paths:
  - "src/main/resources/db/migration/**"
---
# Flyway migrations
- Never edit a migration that is on `main`. Add a new file: next number after the highest `V<n>__*.sql`.
- Name: `V<n>__short_snake_description.sql`.
- Put every table in a schema explicitly: `content.` or `learner.`.
- `learner` tables refer to curriculum only by stable codes (e.g. skill code), never by `content` ids or FKs.
- `content` tables must be droppable and re-importable from the content repo.
- Prove it with `./mvnw verify` (Testcontainers runs all migrations on a fresh Postgres).
