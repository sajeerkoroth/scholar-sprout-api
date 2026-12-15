---
name: add-endpoint
description: Add or change an API endpoint contract-first (OpenAPI spec, controller, tests, regenerated UI types)
---

1. **Spec.** Edit `openapi/scholarsprout-api.yaml`: path, `operationId`, tag, request/response schemas,
   error responses (401, 403, 404, 400 as relevant). Show the spec diff before writing code if the shape is new.
2. **Code.** In the matching package under `src/main/java/org/scholarstride/scholarsprout/`, follow
   `identity/MeController` for style: package-private controller, records for request/response,
   `@AuthenticationPrincipal Jwt` for the caller. Enforce role and ownership checks on the server
   (a parent sees only their own children; a student only themself).
3. **Migration** if data changes: follow the migrations rule (new `V<n>__*.sql`).
4. **Tests.** A `@SpringBootTest` with `PostgresTestcontainer` and `jwt()` mock tokens, like `MeControllerTest`:
   happy path, 401 without token, 403 for the wrong role, and an ownership case if relevant.
   Run `./mvnw -Dtest=<NewTest> verify`, then `./mvnw verify`. Quote the summary line.
5. **UI types.** In `../scholar-sprout-ui`: `npm run api:types`; commit `src/app/core/api/schema.ts`
   on the same branch name as the API change.
