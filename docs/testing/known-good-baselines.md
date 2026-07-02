# Known Good Baselines

## P1 Non-Docker Baseline

Record: `2026/06-27-p1-mvp-acceptance-status.md`

Known-good command:

```bash
CI=true pnpm verify
```

Scope:

- Frontend lint/build.
- Backend tests and bootJar.
- Smoke script syntax check.
- P1 record-summary-action-memory behavior.

Out of scope:

- Docker Compose full-stack verification.
- Real DeepSeek automated integration.
