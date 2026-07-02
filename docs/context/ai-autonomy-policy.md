# AI Autonomy Policy

FamilyOS handles private family data. AI should reduce coordination load, but it
must not silently act on behalf of the family.

## Current Defaults

- Default chat provider: DeepSeek.
- Cloud model use: allowed by current owner decision.
- Single owner account model.
- Sensitive records can opt out of AI analysis.

## Hard Rules

1. `ai_allowed=false` content must not be sent to AI.
2. AI-generated memory candidates require user confirmation.
3. AI-generated family actions require user confirmation before creating or changing
   tasks, events, lists, or preferences.
4. AI must not provide medical diagnosis, psychological diagnosis, or legal advice.
5. Children, elders, health, and high-conflict relationship situations should be
   handled as attention signals with professional-help guidance when appropriate.
6. The UI must keep AI provider and cloud permission visible.

## P1.5 Draft Policy

Action drafts can include tasks, events, lists, meal plans, routines, and memory
candidates. A draft may be edited, applied, or rejected. Low-confidence or ambiguous
drafts must ask for clarification before apply.
