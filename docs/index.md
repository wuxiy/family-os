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
- `input/README.md` - external references and raw source material.
- `logs/README.md` - dated decision and work logs.

## Current Baseline

- P1 MVP non-Docker path is implemented and accepted.
- P1.5A Actionable Tasks is the current execution foundation: AI suggestion ->
  confirmed task -> today follow-up -> done/skipped feedback synced back to the
  source suggestion.
- Active implementation scope is P1.5C 小小少年: 2-year-old rule experiment
  loop, quick capture, key facts, continue/adjust/pause decision support, and
  next-day action feedback.
- The broader P1.5 Family AI Copilot draft remains future direction for events,
  lists, meal planning, preferences, and richer natural-language operations.
- Docker full-stack verification is intentionally left for manual validation.
