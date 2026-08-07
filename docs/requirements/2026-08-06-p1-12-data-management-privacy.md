# P1.12 Family Data Management and Privacy — 2026-08-06

Source: `docs/audits/2026-08-06-release-readiness-audit.md` §1.2 (privacy
compliance gap) and §4.4 (missing release-grade capabilities).

## Scope

1. **Runtime cloud-AI permission toggle.**
   - Cloud permission is stored in the database (`family_settings`), not only
     in the `FAMILYOS_AI_CLOUD_ALLOWED` environment variable.
   - The environment variable becomes the initial default used when no
     database row exists yet (lazy seeding keeps current first-run behavior).
   - The settings page can switch it at runtime; the change takes effect
     immediately across every AI entry point (daily summary, task drafts, AI
     Inbox, child rule review/weekly review/regulation/decision).
   - `family_settings.updated_at` records when the user granted or withdrew
     cloud consent.

2. **Full data export.**
   - `GET /api/v1/export/full` downloads one JSON document containing every
     table's rows for the family: members, journals, AI summaries/suggestions,
     memory candidates and memories, tasks, preparation lists, trips and
     itinerary, all child-growth module tables, and family settings.
   - The existing monthly Markdown export stays unchanged.

3. **Delete all family data.**
   - `POST /api/v1/families/me/data-deletion` requires the owner password and
     the exact confirmation text `删除全部数据`.
   - One transaction deletes all business data in dependency order and removes
     the `family_settings` row (cloud permission re-seeds from the environment
     default on next read). The `families` shell row is kept so the app
     returns to an empty, re-initializable state.
   - The settings page exposes this as a danger-zone action with password +
     typed confirmation, then signs the user out.

## Acceptance Criteria

- Toggling cloud permission off in settings immediately makes every AI entry
  point fail with `CLOUD_MODEL_DISABLED`; toggling back on restores them.
- The full export JSON parses cleanly and contains all 23 table keys
  (22 business tables + `family_settings`).
- Deletion with a wrong password returns 401; with a wrong confirmation text
  returns 400; with both correct it empties all business tables while keeping
  the `families` row, and a second call still succeeds (idempotent on empty).
- Existing behavior is unchanged for deployments that never touch the new
  controls (env default seeds the same value as before).

## Out of Scope

- Data import/restore, backup strategy (operations milestone).
- Soft delete / trash.
- Per-record deletion beyond what already exists.
- Consent UX beyond the settings toggle (no first-run dialog).
