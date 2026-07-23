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
- Data: PostgreSQL 17, Flyway.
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

P1.7 is now the active implementation direction:

- Make existing child playbooks, reviews, task feedback and confirmed family
  memories usable at the moment of a similar parenting decision.
- Search stays PostgreSQL/application-based in the first slice; no pgvector or
  new infrastructure is introduced.
- Decision drafts show sources and still require user confirmation before a task
  is created.

The broader P1.5 Family AI Copilot direction remains later scope:

- AI Inbox / command bar for natural-language family instructions.
- Family events, lists, and today plan.
- Family preferences and lightweight memory context for better planning.

The active requirement is `docs/requirements/2026-07-22-p1-6a-child-emotion-co-regulation.md`.
