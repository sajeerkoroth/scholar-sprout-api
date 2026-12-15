# scholar-sprout-api

Spring Boot API for ScholarSprout. Shared rules and non-negotiables: `../scholar-sprout-docs/CLAUDE.md`.
Versions: read `pom.xml` (Spring Boot 4.1.x, Java 25); never assume them.

## Commands
- `./mvnw verify` — all tests (Testcontainers: needs Docker running). This is the check before any PR.
- `./mvnw -Dtest=ClassName verify` — one test class while fixing.
- `./mvnw spring-boot:run` — dev profile; starts Postgres (localhost:5433) and Mailpit from `compose.dev.yml`.
- Reset local DB: `docker compose -f compose.dev.yml down -v`.

## Layout
- `openapi/scholarsprout-api.yaml` — the contract, source of truth for every client
- `src/main/java/org/scholarstride/scholarsprout/<module>/` — one package per area (`identity`, `config`, …)
- `src/main/resources/db/migration/` — Flyway; schemas `content` (rebuildable) and `learner` (never rebuilt)
- `src/test/...` — `@SpringBootTest` + `PostgresTestcontainer` + mock JWTs (see `identity/MeControllerTest`)

## Rules
- Spec first: change the OpenAPI file, then code, then regenerate UI types (`/add-endpoint`).
- Paths are under `/api/v1`; additive changes only. Breaking changes need a DECISIONS.md entry.
- Users are identified by the token `sub`; roles come from Keycloak realm roles mapped to `ROLE_*`.
- Tests and CI never call Keycloak: use `jwt()` from spring-security-test.
- Business rules (scoring, mastery, points, rewards) live here, never in clients.
- Copy patterns from existing code; if no example exists, check the Spring docs instead of guessing.
