# ScholarSprout API

Spring Boot 4.1 service on Java 25 for ScholarSprout, the gamified learning PWA. It owns the API contract, all business rules (scoring, mastery, points, rewards), the database migrations and the content importer. Every client (the web PWA now, native apps later) talks to it through `/api/v1`.

## Run it on your Mac

Requirements: JDK 25, Docker Desktop, Maven 3.9+ (only once, to create the wrapper).

```bash
# once, after the first clone: add the Maven wrapper and commit it
mvn -N wrapper:wrapper
git add mvnw mvnw.cmd .mvn && git commit -m "Add Maven wrapper"

# every day
./mvnw spring-boot:run      # dev profile: starts PostgreSQL + Mailpit from compose.dev.yml
./mvnw verify               # all tests (needs Docker for Testcontainers)
```

- API: http://localhost:8080 · health: http://localhost:8080/actuator/health
- Mailpit inbox: http://localhost:8025
- PostgreSQL: `localhost:5433`, database/user `scholarsprout`, password `scholarsprout-dev`
- Reset the local database: `docker compose -f compose.dev.yml down -v`

## Login in development

Tokens come from the **`scholarsprout-dev`** realm on auth.scholarstride.org. That realm holds all development and test users; the production realm `scholarsprout` is never used from a Mac. Tests and CI never call Keycloak: they use Spring Security's mock JWTs.

Every token must carry the audience `scholarsprout-api`; the API maps Keycloak realm roles (`STUDENT`, `PARENT`, `ADMIN`, …) to `ROLE_*` authorities and identifies users by `sub`.

## Contract

`openapi/scholarsprout-api.yaml` is the source of truth. Change the spec first, then the code; clients regenerate from it.

## Database

Flyway owns the schema (`src/main/resources/db/migration`). Two schemas:

- `content`: curriculum imported from `scholarsprout-content`; can be rebuilt from Git at any time.
- `learner`: everything about the children; never rebuilt, refers to content only by stable codes.

## Delivery

On a pull request, CI builds and tests. On merge to `main`, CI also pushes `ghcr.io/<owner>/scholarsprout-api:<sha>`. The infra repo decides which tag runs on the VPS.
