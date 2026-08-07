# FamilyOS Docs Index

FamilyOS uses an Attractor-Guided Engineering documentation layout: stable owner
docs define the direction, dated requirements/plans capture execution, and logs
record why decisions changed.

## Start Here

1. `context/project-context.md` - current project state.
2. `context/source-of-truth-and-precedence.md` - conflict resolution and doc ownership.
3. `context/codebase-map.md` - repo map and active modules.
4. `backlog/README.md` - active next work.

## Stable Owner Docs

- `design/product-plan.md` - product vision, user, modules, roadmap.
- `design/app-overview.md` - UI direction, interaction rules, design acceptance.
- `architecture/system-baseline.md` - technical architecture and long-term targets.
- `adr/README.md` - durable architecture decisions.
- `context/ai-autonomy-policy.md` - AI privacy, confirmation, and safety rules.
- `context/conventions.md` - repository and documentation conventions.

## Execution Docs

- `requirements/README.md` - feature specs and requirement index.
- `plans/README.md` - implementation plans.
- `testing/README.md` - acceptance records and known-good checks.
- `audits/` - dated release-readiness and quality audits.
- `input/README.md` - external references and raw source material.
- `logs/README.md` - dated decision and work logs.

## Current Baseline

- P1 MVP non-Docker path is implemented and accepted.
- P1.5A Actionable Tasks is the current execution foundation: AI suggestion ->
  confirmed task -> today follow-up -> done/skipped feedback synced back to the
  source suggestion.
- P1.5D 小小少年 is implemented for the non-Docker scope: 2-year-old rule
  experiments become reusable rule playbooks with tonight actions, evening
  3-question reviews, playbook updates, task feedback context, and
  human-confirmed playbook memory candidates.
- P1.5E 小小少年 is implemented and locally runtime-verified: summarize a complete
  week of rule evidence into a user-confirmed weekly decision and next-week action.
- P1.5F remains a non-blocking self-use and release-quality activity for the
  completed P1/P1.5 loops.
- P1.6A is implemented and locally Gate-verified; a 7-day self-use trial remains
  before broader child-topic expansion.
- P1.8 is implemented for the non-database scope: confirmed decisions can retain
  source snapshots, replay task outcomes, and generate continue/adjust drafts.
  The remote PostgreSQL connection/migration Gate passed; the full P1.8 replay
  business flow and 7-day self-use evidence remain active.
- P1.9 is implemented for the non-database scope: the AI Inbox now routes one
  input to a task, preparation checklist or clarification; confirmed checklists
  live in the compatible Family Plan `/tasks` page. Automated and desktop/375px
  Fake API browser checks pass. The real PostgreSQL V9 -> V10/API Gate passed
  with a Flyway compatibility warning for PostgreSQL 18; 7-day self-use
  evidence remains active.
- P1.10 is implemented and verified as a travel-first thin slice: Family Plan
  now keeps trip details and dated itinerary records, supports
  complete/reopen/archive lifecycle, and remains fully usable with cloud AI
  disabled. Automated verification, real PostgreSQL V10 -> V11/API lifecycle,
  and desktop/375px browser checks pass. The superseded one-off event proposal
  remains historical planning input.
- P1.11 is implemented and verified: trips can associate existing preparation
  checklists or create one transactionally, show progress, open the target
  checklist in context, and unlink without changing the checklist lifecycle.
- P1.12 adds release-readiness data management: runtime cloud-AI permission
  toggle, full-table JSON export, and double-confirmed full data deletion.
- P1.14 delivers the promised family weekly report: manual per-week reports
  with local statistics plus a cloud-permitted AI narrative, persisted per
  week with history on `/report`.
- P1.15 adds the family timeline: a read-only `/timeline` feed unifying
  journals, memories, trips, weekly reports and child rule reviews with
  cursor pagination and type filters.
  Automated verification, remote PostgreSQL V11 -> V12/API checks and
  desktop/375px browser checks pass.
- The broader P1.5 Family AI Copilot draft remains future direction for events,
  richer lists, meal planning, preferences, and multi-object natural-language
  operations.
- Docker full-stack verification is intentionally left for manual validation.
