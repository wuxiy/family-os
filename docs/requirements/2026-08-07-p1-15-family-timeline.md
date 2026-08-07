# P1.15 Family Timeline — 2026-08-07

Source: `docs/design/product-plan.md` Phase 1 delivery list (家庭时间线);
audit `docs/audits/2026-08-06-release-readiness-audit.md` §4.3.

## Scope

- New `/timeline` page: one reverse-chronological feed over existing family
  data, read-only, no AI, no new tables (SQL projection).
- Entry types in this slice:
  - `journal` daily journal entries (by `journal_date`),
  - `memory` confirmed family memories (by `occurred_date`),
  - `trip` family trips (by `start_date`),
  - `report` weekly family reports (by `week_start`),
  - `child_review` child rule reviews (by `review_date`).
- Cursor pagination: `before` date cursor, 50 per page (server cap 100),
  "load more" button on the client.
- Type filter chips: 全部 / 记录 / 记忆 / 旅行 / 周报 / 儿童复盘.
- Each entry links to its owning surface (`/journal?date=`, `/memory`,
  `/tasks?view=trips`, `/report`, `/child`).
- Mobile navigation: timeline joins the "更多" overflow.

## Acceptance Criteria

- The feed merges all five types in correct date-descending order.
- Type filters restrict the feed server-side.
- Paging with `before` produces no duplicates and no gaps; `hasMore` is
  accurate.
- An invalid `before` returns 400; `limit` above 100 is clamped.
- The page works with cloud AI disabled (no AI anywhere in the slice).

## Out of Scope

- Emotion co-regulation episodes (sensitive; separate evaluation).
- Task/list completion events (noise), media entries, infinite scroll,
  full-text search, per-entry sensitivity filtering.
