# Sa-Token Security Hardening Verification — 2026-08-06

Scope: backend security hardening per
`docs/audits/2026-08-06-release-readiness-audit.md` §1.1 — Sa-Token replaces
`SessionToken` + Spring Security; login lockout; default-password removal;
CORS/cookie-Secure externalization; HTTP 500 sanitization; dev-profile
`flyway.clean-disabled` removal.

## Automated Checks

- `mvn clean test -Dapi.version=1.44`: **175 tests, 0 failures, 0 errors, 0
  skipped**. This is the first recorded run where all Testcontainers
  integration tests actually execute (previously 7–10 skipped).
- `CI=true pnpm verify`: lint (tsc), Next.js production build, `mvn test`,
  executable JAR packaging, acceptance-smoke syntax check — see this file's
  result note below. Frontend sources untouched by this change.
- New/changed coverage:
  - `AuthControllerTest` (Testcontainers): login sets HttpOnly
    `familyos_token` cookie; wrong password 401; 5 failures lock the account
    (correct password then rejected with lock message); logout revokes the
    session server-side (same cookie 401 afterwards); missing cookie returns
    the exact `UNAUTHORIZED` ApiError JSON the frontend expects.
  - `AuthControllerUnitTest`: wrong-password failure counting; locked account
    rejects without counting.
  - `OwnerPasswordValidatorTest`: blank/weak passwords fail startup; strong
    password passes.
  - `GlobalExceptionHandlerTest`: unknown exceptions return the sanitized
    fixed message without internal details; Sa-Token exceptions map to the 401
    ApiError shape.

## Latent Defects Fixed En Route

- Testcontainers 1.20.0 -> 1.21.3; OrbStack needs `-Dapi.version=1.44` for
  Maven test runs (environment-specific, not in the pom).
- `jdbc:tc:` test classes now declare
  `spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver`.
- `MemoryConfirmationTest`: seed date moved to 2026-06-20 (shared container DB
  collided with `JournalStalePropagationTest`) and `source_id` added to its
  raw INSERT (V3 made the column NOT NULL).
- Do not add `src/test/resources/application.yml`: it shadows the main
  `application.yml` wholesale in test contexts.

## Manual / Deferred

- Browser smoke of login/logout against a running stack: deferred to the next
  self-use session (frontend untouched; cookie name and 401 JSON preserved).
- Docker Compose full stack: unchanged policy — manual when registry access is
  available. Compose now fails fast without `FAMILYOS_OWNER_PASSWORD`.
- The API now refuses to start with a blank/weak owner password; local dev must
  set `FAMILYOS_OWNER_PASSWORD` in `.env`.
