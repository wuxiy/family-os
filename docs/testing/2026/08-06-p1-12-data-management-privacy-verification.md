# P1.12 Data Management and Privacy Verification — 2026-08-06

Scope: `docs/requirements/2026-08-06-p1-12-data-management-privacy.md` —
runtime cloud-AI permission toggle, full JSON export, double-confirmed full
data deletion.

## Automated Checks

- `mvn clean test -Dapi.version=1.44`: **183 tests, 0 failures, 0 errors, 0
  skipped** (all Testcontainers integration tests execute; +8 vs. the
  Sa-Token baseline).
- `CI=true pnpm verify`: tsc lint, Next.js production build, `mvn test`,
  executable JAR packaging, smoke syntax — **all passed** (the verify run
  skips the 17 Docker-dependent tests because it does not pass
  `-Dapi.version=1.44`; the clean run above executes them).
- New coverage:
  - `CloudPermissionTest` (ordered, Testcontainers): first read lazily seeds
    from the env default; `setAllowed(false)` makes `requireAllowed` throw
    `CLOUD_MODEL_DISABLED`; re-enabling restores.
  - `DataManagementControllerTest` (ordered, Testcontainers): wrong password
    401; wrong confirmation 400; confirmed deletion empties business tables
    while keeping one `families` row; second call on the empty database still
    returns 200.
  - `FullExportServiceTest` (Testcontainers): export contains all 24 table
    keys; pg arrays export as JSON arrays; jsonb exports as parsed objects;
    dates as ISO strings.
  - `AiSettingsControllerUnitTest`: GET reads live permission; PUT delegates
    to `setAllowed` and returns the new state.
  - All six AI-service unit suites adapted to the `BooleanSupplier`
    constructor signature (38/38 green).
- Frontend: `pnpm typecheck` clean (settings page toggle, full-export
  download, danger-zone deletion flow).

## Behavior Notes

- `FAMILYOS_AI_CLOUD_ALLOWED` is now only the initial default; existing
  deployments see no behavior change until the user toggles the setting.
- Deletion requires login + owner password + the exact text `删除全部数据`,
  runs in one transaction, nulls the reviews<->experiments FK cycle first,
  and is logged server-side without privacy content.

## Manual / Deferred

- Browser pass over the settings page (toggle, JSON download, deletion flow)
  with Fake AI: deferred to the next self-use session; desktop/375px check
  recommended then.
- Data import/restore and backups remain operations-milestone scope.
