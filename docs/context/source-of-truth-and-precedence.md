# Source of Truth and Precedence

When documents conflict, use this order:

1. Explicit user instruction in the current conversation.
2. Active requirement or plan under `docs/requirements` / `docs/plans`.
3. Stable owner docs under `docs/design`, `docs/architecture`, and `docs/context`.
4. Historical logs, old plans, and archived notes.
5. README snippets and compatibility redirect files.

## Owner Docs

| Area | Owner Doc |
|---|---|
| Product vision and roadmap | `docs/design/product-plan.md` |
| UI and interaction design | `docs/design/app-overview.md` |
| Technical architecture | `docs/architecture/system-baseline.md` |
| AI privacy and confirmation policy | `docs/context/ai-autonomy-policy.md` |
| Active requirements | `docs/requirements/README.md` |
| Delivery and verification state | `docs/testing/README.md` |

## Conflict Handling

- If a requirement intentionally changes an owner doc, update the owner doc in the
  same change or add a log entry explaining the temporary divergence.
- Do not treat old root redirect files as canonical.
- Do not infer implementation scope from long-term roadmap sections unless the
  active requirement includes it.
