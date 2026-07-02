# Application Development Workflow

1. Read `docs/index.md` and the current requirement.
2. Confirm whether the change is product, UI, architecture, implementation, or test-only.
3. Update or create the requirement when behavior changes.
4. Implement in small slices:
   - data model and API
   - shared DTOs
   - frontend UI
   - tests and smoke coverage
5. Update the relevant plan or testing record.
6. Add a dated log entry when the decision changes the product or architecture.

## Quality Gates

- Product: does this reduce real household coordination or memory load?
- UI: is the primary action clear within 3 seconds?
- Architecture: does this preserve modular monolith boundaries?
- AI: is every model output structured, auditable, and confirmable?
- Privacy: does sensitive or AI-disallowed content stay out of prompts?
