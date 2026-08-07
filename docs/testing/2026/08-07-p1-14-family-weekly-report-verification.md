# P1.14 Family Weekly Report Verification — 2026-08-07

Scope: `docs/requirements/2026-08-07-p1-14-family-weekly-report.md` —
manual weekly family report with local statistics and cloud-permitted AI
narrative.

## Automated Checks

- `mvn clean test -Dapi.version=1.44` (DOCKER_HOST pointed at the OrbStack
  socket): **190 tests, 0 failures, 0 errors, 0 skipped**.
- `CI=true pnpm verify`: tsc lint, Next.js production build, `mvn test`,
  JAR packaging, smoke syntax — **all passed** (the verify run skips the 24
  Docker-dependent tests without the OrbSocket overrides; the clean run above
  executes them, 0 skipped).
- New coverage (`WeeklyReportServiceTest`, Testcontainers):
  - cloud off → stats-only report, narrative/provider fields null;
  - cloud on + Fake model → narrative persisted (`deepseek`/`v1`), and
    regenerating the same week overwrites the same row (unique constraint
    holds);
  - week statistics count journals/tasks inserted in the week window;
  - non-Monday and future-week `weekStart` rejected with `VALIDATION_ERROR`;
  - history is newest-first; delete removes the row;
  - `normalize` rejects a blank summary.
- P1.12 follow-through: `family_weekly_reports` is now in
  `DataExportService.EXPORT_TABLES`, in `DataManagementController`'s delete
  order, and asserted empty after delete-all.

## Environment Note

- OrbStack restarted overnight: `/var/run/docker.sock` disappeared, so
  Testcontainers silently skipped the Docker suites again. The reliable local
  invocation is
  `DOCKER_HOST=unix:///Users/wuxi/.orbstack/run/docker.sock mvn test -Dapi.version=1.44`.
  Consider making the OrbStack "docker.sock symlink" option permanent.

## Manual / Deferred

- Browser pass on `/report` (week switching, generate, history, delete,
  375px) with Fake AI: deferred to the next self-use session.
- Real DeepSeek narrative quality: still covered by the pending real-model
  smoke in the backlog.
