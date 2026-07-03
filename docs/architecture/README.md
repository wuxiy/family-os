# Architecture

Stable architecture owner docs live here.

- `system-baseline.md` - monorepo, Web/PWA, Spring Boot API, AI, data, and long-term architecture.

Current implementation is intentionally narrower than the long-term architecture:

- JDK 21 and Spring Boot 3.5.3 are the P1 runtime.
- Maven is the Java backend build interface.
- Spring Boot 4 / Spring AI 2 remain upgrade targets.
- PostgreSQL is active; pgvector, Redis, and MinIO are deferred unless a requirement
  explicitly activates them.
