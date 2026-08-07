# Project Context

## Product

FamilyOS is an AI-native family operating system for a single private household.
The first household is dad, mom, a 2-year-old child, and grandmother.

Long-term product direction:

- Family second brain.
- Parent growth coach.
- Child growth archive.
- Elder companionship and story capture.
- Relationship repair assistant.
- Family memory and inheritance system.

## Current Implementation State

P1 has implemented the first private-use loop:

```text
record today -> manual AI summary -> one tomorrow action -> memory candidate confirmation -> family memory
```

Current stack:

- Web: Next.js 16, React 19, TypeScript, Tailwind 4.
- API: Maven, JDK 21, Spring Boot 3.5.3, Spring AI DeepSeek starter 1.0.0.
- Auth: Sa-Token (in-memory sessions, revocable, login-attempt lockout).
- Data: PostgreSQL 17-compatible schema with Flyway; the remote development
  database is PostgreSQL 18.4 and currently carries a Flyway support warning.
- AI provider: DeepSeek first; fake AI supported for local smoke verification.

P1 non-Docker verification has passed. Docker image verification remains a manual
environment check when registry access is available.

## Active Direction

P1.5A is the execution foundation:

- Convert AI suggestions into editable task drafts.
- Confirm drafts into executable family tasks.
- Track tasks on the home page and `/tasks`.
- Require done/skipped feedback and sync it back to the source AI suggestion.
- Add AI Inbox only as a natural-language task draft entry point.

P1.5B established the first 小小少年 vertical scope:

- Add 小小少年 as the first vertical child-growth module.
- First slice focuses only on 2-year-old rule building.
- Add child rule topics and structured child growth entries as an extension of
  `daily_journals`.
- Support evening rule review and next-day action drafts.
- Reuse P1.5A tasks for confirmed actions and P1 memory candidates for growth
  memory.
- Allow quiet home-page prompts, but do not add notifications or family
  collaboration.

Initial P1.5B implementation is now in the codebase:

- Web route `/child`.
- API module `com.familyos.child`.
- Flyway migration `V3__child_rule_building.sql`.
- Child rule review prompt `prompts/child-rule-review/v1.st`.

P1.5C is now implemented on top of P1.5B:

- Current rule experiments with one active experiment per child rule topic.
- Natural-language quick capture to editable child entry drafts.
- Key facts API and UI for recent entries, task feedback, patterns, worked
  responses, and stuck points.
- Rule review decision support: continue / adjust / pause.
- Home-page 小小少年 prompt includes the current experiment when present.

P1.5D has implemented the core rule playbook loop:

- Turn rule experiments into reusable rule playbooks.
- Show one tonight action with script and fallback.
- Add evening 3-question review to reduce nightly recording friction.
- Let AI draft playbook updates from recent entries, facts, reviews, and task
  feedback, while the user confirms before durable changes.
- Let stable effective responses become memory candidates through the existing
  human-confirmed memory flow.
- Keep playbook memory candidates pending until the user confirms them.

P1.5E is implemented and has passed its local runtime Gate:

- Weekly rule review for the same 2-year-old rule-building topic.
- Consolidate one complete week of permitted entries, task feedback, daily reviews,
  current experiment and playbook into an editable weekly decision.
- Persist a user-confirmed weekly snapshot, then let the user independently
  confirm next-week tasks, playbook/experiment changes, and memory candidates.
- Use feedback completion time rather than source-review date for weekly evidence;
  preserve playbook/experiment snapshots so historical drafts cannot overwrite
  newer working methods.
- Only stabilize conclusions can create weekly memory candidates; pause and
  stabilize actions remain explicit user commands.
- Keep the scope free of notifications, collaboration, new child topics,
  background jobs and new infrastructure.
- PostgreSQL Flyway V7, API/browser Gate and desktop/mobile visual QA passed with
  local Fake AI. Docker Compose PostgreSQL was used successfully; API/Web image
  validation remains dependent on Docker Hub registry access.

P1.6A is implemented and locally Gate-verified; the 7-day self-use trial remains:

- Extend 小小少年 with one adjacent 2-year-old concern: emotion co-regulation
  and repair after rule conflict, without broadening into diagnosis or a general
  parenting question-answering product. The delivered loop is event -> AI draft
  -> confirmed review -> confirmed task -> feedback evidence.
- Reuse journals, confirmed task drafts and task feedback; do not add
  collaboration, notifications, new infrastructure or a separate page.

P1.7 and the P1.8 implementation are now in the codebase:

- Make existing child playbooks, reviews, task feedback and confirmed family
  memories usable at the moment of a similar parenting decision.
- Search stays PostgreSQL/application-based in the first slice; no pgvector or
  new infrastructure is introduced.
- Decision drafts show sources and still require user confirmation before a task
  is created.
- P1.8 extends this into a replayable decision session: task confirmation stores
  a server-rebuilt minimal source snapshot; the next similar search shows up to
  three prior actions with execution state, child response and parent judgment.
- Persist decision sessions only at task confirmation; unconfirmed AI drafts do
  not become long-term family data.
- Continue and adjust both regenerate an editable task draft; adjust requires a
  structured reason and retains the previous-session relationship.
- Maven tests, TypeScript, production build and desktop/375px Fake API browser
  checks pass. On 2026-07-29 the local API connected through an SSH tunnel to
  remote PostgreSQL 18.4 and Flyway applied V1→V10 successfully; Flyway's
  PostgreSQL 17 support warning is recorded. The full P1.8 replay business flow
  and 7-day self-use trial remain active.

The broader P1.5 Family AI Copilot direction remains later scope:

- AI Inbox / command bar for natural-language family instructions.
- Family events, broader list categories, and today plan.
- Family preferences and lightweight memory context for better planning.

P1.9 is implemented for the non-database scope:

- The existing task-only AI Inbox now supports exactly one new object: a
  user-confirmed family preparation checklist.
- The first action-draft union is `task | list | question`; one input creates at
  most one draft.
- Confirmed lists support manual creation, item editing and checking, automatic
  completion, reopening and archiving on the compatible `/tasks` route, now shown
  as Family Plan.
- AI draft confirmation is idempotent for both tasks and lists. Action-draft
  context stays limited to the current input, local date/timezone and member
  display names/roles.
- Events, reminders, preferences, routines, meal plans and multi-object plans
  remain out of scope.
- Maven tests, TypeScript, production build and desktop/375px Fake API browser
  checks pass. The real PostgreSQL V9 -> V10/API Gate passed on 2026-07-29 via
  remote PostgreSQL 18.4, with a Flyway compatibility warning; 7-day P1.8/P1.9
  self-use evidence remains active.

The active implementation and self-use requirements are
`docs/requirements/2026-07-24-p1-8-family-decision-replay.md` and
`docs/requirements/2026-07-25-p1-9-ai-inbox-family-checklists.md`.

P1.10 is implemented and verified as a travel-first Family Plan extension:

- Keep one trip's title, destination, date range, family members, notes and
  sensitivity in the compatible `/tasks` surface.
- Add dated itinerary records with optional times, location and notes, ordered
  stably inside the trip.
- Support active, completed and archived lifecycle; completed trips can be
  reopened, while archived trips remain read-only.
- Keep the slice manual and cloud-independent. AI planning, bookings, expenses,
  maps, reminders, calendar sync and automatic checklist linkage remain out of
  scope.
- Maven/TypeScript/production build, real PostgreSQL V10 -> V11/API lifecycle,
  and desktop/375px browser checks passed on 2026-07-30.

The delivered requirement is
`docs/requirements/2026-07-30-p1-10-family-travel-plans.md`. The prior
`docs/requirements/2026-07-29-p1-10-family-time-anchors.md` proposal is
superseded.

P1.11 is implemented and verified as the first travel follow-up:

- A trip can explicitly associate multiple existing or newly created
  preparation checklists; one checklist can belong to at most one trip.
- Creating a manual checklist inside a trip and associating it is one
  transaction. Repeating the same association is idempotent, while cross-trip
  ownership conflicts are rejected.
- Trip cards show lightweight checklist progress and can open the full checklist
  in Family Plan with the target prioritized and highlighted.
- Unlinking, completing or archiving a trip does not delete, archive or otherwise
  change the checklist lifecycle. Completed and archived trips keep read-only
  summaries.
- The slice remains manual and cloud-independent; no AI-generated items,
  templates, reminders, external synchronization or new infrastructure were
  introduced.
- Maven/TypeScript/production build, remote PostgreSQL V11 -> V12/API lifecycle,
  and desktop/375px browser checks passed on 2026-07-30. Gate data and the
  temporary database role were removed after verification.

The delivered requirement is
`docs/requirements/2026-07-30-p1-11-trip-preparation-lists.md`.

P1.12 is implemented as the first release-readiness follow-up from the
2026-08-06 audit:

- Cloud-AI permission is stored per family in `family_settings` (V13) and can
  be toggled at runtime from the settings page; the environment variable is
  only the initial default. All six AI services read the toggle live.
- `GET /api/v1/export/full` exports every table as one portable JSON
  document; the monthly Markdown export is unchanged.
- `POST /api/v1/families/me/data-deletion` irreversibly clears all family
  business data behind owner-password and typed-confirmation checks, keeping
  an empty family shell.
- The delivered requirement is
  `docs/requirements/2026-08-06-p1-12-data-management-privacy.md`.

P1.14 delivers the product-plan family weekly report:

- New `/report` page and `com.familyos.report` module: manual per-week
  reports combining local statistics (journal days/entries, tasks
  completed/skipped, confirmed memories, child rule reviews) with an AI
  narrative generated only when the runtime cloud permission allows it.
- Reports persist per (family, week_start) with overwrite on regenerate;
  week_start is always a Monday computed in the family timezone. No
  background jobs.
- V14 `family_weekly_reports`; the table is included in the full export and
  the delete-all flow.
- The delivered requirement is
  `docs/requirements/2026-08-07-p1-14-family-weekly-report.md`.

P1.15 adds the family timeline:

- New `/timeline` page and `com.familyos.timeline` module: a read-only
  UNION ALL projection unifying journals, confirmed memories, trips, weekly
  reports and child rule reviews into one reverse-chronological feed.
- Date-cursor pagination (50 per page, server cap 100) and server-side type
  filters; each entry links back to its owning surface. No new tables, no AI.
- The delivered requirement is
  `docs/requirements/2026-08-07-p1-15-family-timeline.md`.
