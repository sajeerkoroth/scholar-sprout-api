# ScholarSprout API

Spring Boot 4.1 service on Java 25 for ScholarSprout, the gamified learning PWA. It owns the API contract, all business rules (scoring, mastery, points, rewards), the database migrations and the content importer. Every client (the web PWA now, native apps later) talks to it through `/api/v1`.

## Run it on your Mac

Requirements: JDK 25 and Docker (Docker Desktop or OrbStack). The Maven wrapper is committed, so no Maven install is needed.

```bash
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

## Content packs

The curriculum comes from release tags of `scholar-sprout-content` (`content-vX.Y.Z`), imported by an ADMIN:

1. Start it: `POST /api/v1/admin/content-packs/{tag}/import` answers `202` at once with an import `id`; the import runs
   in the background. While one runs, another POST starts nothing and answers `409` with the running import.
2. Check it: `GET /api/v1/admin/content-packs/imports/{id}` until `status` is `DONE` (with the `result`) or `FAILED`
   (with `error.code` and `error.reason`).

The API keeps only the last few imports, in memory. If it restarts, the id answers `404`: import the tag again.
Importing the same tag twice changes nothing.

- **Development** (`scholarsprout.content.source: local`): build a pack in the content repo with
  `node tools/build-pack.mjs content-v0.1.0 dist/packs/content-v0.1.0`; the API reads `../scholar-sprout-content/dist/packs/<tag>/`.
- **Production** (`source: github`): downloads the release assets. Needs `SCHOLARSPROUT_CONTENT_GITHUB_TOKEN`
  (read-only access to the content **and media** repos) in the VPS `.env`. Without it the API starts, but imports fail with `SOURCE_ERROR` and a clear reason.
  One download may take at most 5 minutes.
- **Images**: a pack pins a `scholar-sprout-media` release (`manifest.media`). The import downloads it, checks every
  checksum and that each item's image is in it, and stores the images in `content.media`. In development build it with
  `node tools/build-pack.mjs media-v0.1.0 dist/packs/media-v0.1.0` in the media repo (read from `../scholar-sprout-media/dist/packs/<tag>/`).
  Images are served publicly at `GET /api/v1/media/{sha256}` (immutable, one-year cache, sandboxing CSP).
- **Preview**: `GET /api/v1/admin/items` and `/api/v1/admin/items/{id}` (ADMIN) show the active pack's static items.
