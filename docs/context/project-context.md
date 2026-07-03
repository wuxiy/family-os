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

P1.5 is planned as Family AI Copilot:

- AI Inbox / command bar for natural-language family instructions.
- AI-generated action drafts, confirmed by the user before persistence.
- Family tasks, events, lists, and today plan.
- Family preferences and lightweight memory context for better planning.

The active P1.5 requirement is `docs/requirements/2026-07-02-p1-5-family-ai-copilot.md`.
