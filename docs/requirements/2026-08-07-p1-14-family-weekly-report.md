# P1.14 Family Weekly Report — 2026-08-07

Source: `docs/design/product-plan.md` P0 item 7 (家庭周报) and Phase 1 delivery
list; audit `docs/audits/2026-08-06-release-readiness-audit.md` §4.3.

## Scope

- New `/report` page with a per-week family report.
- A report combines:
  - **Local statistics** (always available, cloud-independent): journal days
    and entry count, tasks completed/skipped during the week (by feedback
    time), confirmed family memories, child rule reviews.
  - **AI narrative** (only when cloud permission is on and a provider is
    configured): highlights, points of attention, next-week suggestions.
- Manual generation only — a button per week; regenerating the same week
  overwrites (`upsert` on `(family_id, week_start)`), matching `ai_summaries`
  persistence semantics. No background jobs.
- Week boundaries use the family timezone; `week_start` is always a Monday.
- History list of recent reports (12) with week switching.
- Delete one week's report (parity with daily summary delete).
- Mobile navigation keeps five primary tabs; 家庭周报 lives in the "更多"
  overflow.

## Acceptance Criteria

- With cloud permission off, generating produces a stats-only report and the
  UI states why the narrative is absent; no AI call is attempted.
- With Fake AI on, generate → view → history list → regenerate (overwrite) →
  delete all work; duplicate generation never creates a second row.
- A non-Monday `weekStart` is rejected with 400.
- All list queries render through `QueryState` (loading/error/empty).

## Out of Scope

- Monthly/yearly reports, automatic/scheduled generation, report
  export/sharing, notifications, multi-agent architecture.
