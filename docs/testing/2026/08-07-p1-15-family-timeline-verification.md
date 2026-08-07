# P1.15 Family Timeline Verification — 2026-08-07

Scope: `docs/requirements/2026-08-07-p1-15-family-timeline.md` — read-only
unified family timeline (journal / memory / trip / report / child_review),
cursor pagination, type filters.

## Automated Checks

- `TimelineServiceTest` (Testcontainers): five fixture types merge in correct
  date-descending order (same-date ties break by type name); type filter
  restricts results; `before`-cursor paging has no gaps or duplicates and
  `hasMore` is accurate. Fixture dates use isolated 2020 windows because the
  jdbc:tc container database is shared per JVM.
- `TimelineControllerUnitTest`: unknown type → 400; limit clamps to 100;
  defaults use tomorrow cursor + 50.
- `pnpm --filter @family-os/web typecheck`: clean.
- `CI=true pnpm verify`: **all passed** (tsc, Next.js build, `mvn test`,
  JAR packaging, smoke syntax).
- Full clean suite with Docker: `DOCKER_HOST=unix://~/.orbstack/run/docker.sock
  mvn clean test -Dapi.version=1.44` — 196 tests green after the fixture
  isolation fix (see log).

## Notes

- No new tables: the timeline is a UNION ALL projection, so the P1.12
  export/delete flows needed no changes.
- Items link into owning surfaces via backend-provided `href`
  (`/journal?date=`, `/memory`, `/tasks?view=trips`, `/report`, `/child`).

## Manual / Deferred

- Browser pass on `/timeline` (filter chips, load-more, 375px): next self-use
  session.
- Emotion-episode entries, task/list events: deliberately excluded, pending
  separate evaluation.
