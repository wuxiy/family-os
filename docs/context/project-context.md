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

P1 non-Docker verification has passed. Docker verification remains manual.

## Active Direction

P1.5A is the active implementation scope:

- Convert AI suggestions into editable task drafts.
- Confirm drafts into executable family tasks.
- Track tasks on the home page and `/tasks`.
- Require done/skipped feedback and sync it back to the source AI suggestion.
- Add AI Inbox only as a natural-language task draft entry point.

The broader P1.5 Family AI Copilot direction remains later scope:

- AI Inbox / command bar for natural-language family instructions.
- Family events, lists, and today plan.
- Family preferences and lightweight memory context for better planning.

The active requirement is `docs/requirements/2026-07-03-p1-5a-actionable-tasks.md`.
