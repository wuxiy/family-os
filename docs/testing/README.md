# Testing

Verification records and known-good baselines live here.

Current records:

- `2026/06-27-p1-mvp-acceptance-status.md` - P1 non-Docker acceptance status.
- `2026/07-02-maven-migration-verification.md` - Maven migration verification attempt.
- `2026/07-08-p1-5c-implementation-verification.md` - P1.5C non-Docker implementation verification.
- `2026/07-09-p1-5c-gate-verification.md` - P1.5C API and browser Gate verification.
- `2026/07-09-p1-5d-phase-a-verification.md` - P1.5D Phase A non-Docker implementation verification.
- `2026/07-09-p1-5d-phase-b-e-verification.md` - P1.5D Phase B-E non-Docker compile/type verification.
- `2026/07-09-p1-5d-phase-f-verification.md` - P1.5D Phase F playbook memory candidate verification.
- `2026/07-09-p1-5d-phase-g-verification.md` - P1.5D Phase G backend unit and non-Docker regression verification.
- `2026/07-14-p1-5e-implementation-verification.md` - P1.5E weekly rule review local runtime verification.
- `2026/07-23-p1-7-implementation-verification.md` - P1.7 family decision memory implementation and visual verification.
- `2026/07-24-p1-8-implementation-verification.md` - P1.8 decision replay non-database implementation and browser verification.
- `2026/07-25-p1-9-implementation-verification.md` - P1.9 action draft and
  family preparation checklist non-database implementation and browser verification.
- `2026/07-30-p1-10-family-travel-plans-verification.md` - P1.10 trip and
  dated-itinerary implementation, real PostgreSQL and responsive browser Gate.
- `2026/07-30-p1-11-trip-preparation-lists-verification.md` - P1.11 explicit
  trip/checklist association, real PostgreSQL/API lifecycle and responsive
  browser Gate.

Known command:

```bash
CI=true pnpm verify
```

Docker verification is manual unless explicitly requested.
