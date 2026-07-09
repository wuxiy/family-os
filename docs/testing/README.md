# Testing

Verification records and known-good baselines live here.

Current records:

- `2026/06-27-p1-mvp-acceptance-status.md` - P1 non-Docker acceptance status.
- `2026/07-02-maven-migration-verification.md` - Maven migration verification attempt.
- `2026/07-08-p1-5c-implementation-verification.md` - P1.5C non-Docker implementation verification.

Known command:

```bash
CI=true pnpm verify
```

Docker verification is manual unless explicitly requested.
