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
