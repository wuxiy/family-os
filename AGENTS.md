# FamilyOS Agent Guide

This repo follows an Attractor-Guided Engineering style documentation layout.
Start from `docs/index.md`, then read the context files before changing product,
architecture, or implementation.

## Read Order

1. `docs/index.md` - documentation map.
2. `docs/context/project-context.md` - current product and delivery state.
3. `docs/context/source-of-truth-and-precedence.md` - which docs win when they conflict.
4. `docs/context/codebase-map.md` - repo and module map.
5. The relevant owner doc:
   - Product baseline: `docs/design/product-plan.md`
   - UI baseline: `docs/design/app-overview.md`
   - Technical baseline: `docs/architecture/system-baseline.md`
6. The active requirement or plan under `docs/requirements` or `docs/plans`.

## Working Rules

- Preserve the P1 acceptance baseline unless the task explicitly changes it.
- Prefer small, reviewable changes with tests scaled to risk.
- Do not introduce multi-agent orchestration, Redis, MinIO, pgvector, or native mobile
  as incidental changes; these require an explicit requirement update.
- The Java backend build interface is Maven (`services/api/pom.xml`). Do not
  reintroduce Gradle wrapper/config unless an ADR supersedes this decision.
- AI provider defaults to DeepSeek. Family data may be sent to cloud models under the
  current product decision, but the UI must keep cloud permission visible.
- AI-generated family actions must be drafts until the user confirms them.
- Docker verification is manual unless the user asks for it.

## Documentation Rules

- Stable decisions belong in owner docs under `docs/design`, `docs/architecture`,
  or `docs/context`.
- Feature requirements belong in `docs/requirements`.
- Execution plans belong in `docs/plans`.
- Verification records belong in `docs/testing`.
- Audit reports belong in `docs/audits`.
- Raw references and external product observations belong in `docs/input`.
- Daily or decision logs belong in `docs/logs`.

When a decision changes, update the owner doc and add a short log entry that explains
why the prior decision changed.
