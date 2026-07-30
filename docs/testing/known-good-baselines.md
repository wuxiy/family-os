# Known Good Baselines

## P1 Non-Docker Baseline

Record: `2026/06-27-p1-mvp-acceptance-status.md`

Known-good command:

```bash
CI=true pnpm verify
```

Scope:

- Frontend lint/build.
- Backend tests and Maven package.
- Smoke script syntax check.
- P1 record-summary-action-memory behavior.

Out of scope:

- Docker Compose full-stack verification.
- Real DeepSeek automated integration.

## Maven Migration Note

Record: `2026/07-02-maven-migration-verification.md`

The backend build interface has moved to Maven. Full Maven test/package verification
is pending local execution because the sandbox could not write to the owner Maven
repository during this run.

## P1.10 Travel Plan Baseline

Record: `2026/07-30-p1-10-family-travel-plans-verification.md`

Known-good command:

```bash
CI=true pnpm verify
```

Additional Gate:

- Real PostgreSQL 18.4 migrated from V10 to V11.
- Trip create/edit, itinerary lifecycle, complete/reopen/archive passed.
- Family Plan travel view passed at 1280 x 900 and 375 x 812 without horizontal
  overflow or browser console errors.

## P1.11 Trip Preparation Checklist Baseline

Record: `2026/07-30-p1-11-trip-preparation-lists-verification.md`

Known-good command:

```bash
CI=true pnpm verify
```

Additional Gate:

- Real PostgreSQL 18.4 migrated from V11 to V12.
- Existing-list association, transactional create-and-associate, idempotency,
  ownership conflict, completed-trip protection and unlink preservation passed.
- Family Plan passed the 1280 x 900 and 375 x 812 browser checks without
  horizontal overflow, framework overlays or console errors/warnings.
