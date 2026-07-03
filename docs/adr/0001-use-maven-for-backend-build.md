# ADR-0001: Use Maven For Backend Build

> Date: 2026-07-02
> Status: Accepted

## Context

The backend was originally scaffolded with Gradle. The project owner has a complete
local Maven environment and is more familiar with Maven. Keeping Gradle as the Java
backend build interface creates friction across local development, scripts, Docker,
and documentation.

## Decision

Use Maven as the Java backend build interface.

The canonical backend build module is:

```text
services/api/pom.xml
```

Primary commands:

```bash
cd services/api && mvn spring-boot:run
cd services/api && mvn test
cd services/api && mvn package -DskipTests
```

Gradle wrapper/config is removed from the backend.

## Consequences

- Locality improves: dependency, test, and package implementation concentrate in `pom.xml`.
- Leverage improves: root pnpm scripts, Dockerfile, and manual developer commands use one Maven seam.
- Future backend dependency changes should update `pom.xml`, not introduce a second Java build adapter.
- Existing historical plans may mention Gradle as prior context, but current owner docs and scripts must use Maven.
