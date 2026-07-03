# Conventions

## Documentation

- Use dated files for requirements, plans, testing records, and logs.
- Keep stable product/architecture/design decisions in owner docs.
- Put external references in `docs/input` before turning them into requirements.
- Avoid duplicating canonical content; use redirect files only for compatibility.

## Implementation

- Keep the backend as a modular monolith.
- Prefer repo patterns over new abstractions.
- Keep API business logic in `services/api`, not in Next.js server actions.
- Use Maven for the Java backend build; `services/api/pom.xml` is the build module interface.
- Keep shared DTOs in `packages/types` until OpenAPI generation is introduced.
- Use Flyway for database schema changes.

## Verification

- For code changes, run targeted tests at minimum.
- `CI=true pnpm verify` is the non-Docker full verification path.
- Docker Compose verification is manual unless explicitly requested.
