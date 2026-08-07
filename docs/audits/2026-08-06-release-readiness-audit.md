# Release Readiness Audit — 2026-08-06

Comprehensive audit of FamilyOS against "release-grade product" standards.
Scope: backend (`services/api`), frontend (`apps/web`), infrastructure/ops
(`infra`, root config, scripts), and product/documentation gap analysis
(`docs/` owner docs, backlog, requirements, testing records).

Method: read-only four-track review (backend, frontend, infra/ops, product gap)
with evidence at file:line granularity. Builds verified during the audit:
`mvn -q -DskipTests compile` passes; `pnpm typecheck` and `pnpm build` pass.

## Overall Judgment

Current form: a deeply-built single-user parenting-decision workbench for the
2-year-old rule-building topic. Engineering discipline is good (35 backend test
classes, Testcontainers integration tests, idempotency design, human-confirmed
AI draft loops). Against release-grade standards, three areas are effectively
greenfield: **security baseline, data protection, and operational capability**.
In addition, four Gate verifications already claimed by the docs remain open.

Release narrative should be "parenting decision workbench v1", not "family
operating system v1" — three of six vision modules are unimplemented.

---

## 1. Release Blockers

### 1.1 Security baseline

- **Session token is an in-memory singleton** generated at startup
  (`services/api/.../auth/SessionToken.java:11-15`). Restart logs everyone out;
  a leaked token cannot be revoked — logout only clears the browser cookie
  (`auth/AuthController.java:40-48`). All principals are hardcoded as
  `new User("owner", "", List.of())` (`shared/config/SecurityConfig.java:46-47`);
  no roles or per-member authorization.
- **Login has no rate limiting or lockout** (`auth/AuthController.java:29`),
  while the default password is `changeme` (`application.yml:21`,
  `infra/docker-compose.yml:30` both fall back to it). Missing env var =
  publicly brute-forceable deployment.
- **Cookie lacks `Secure`** (`AuthController.java:32-37`); CSRF fully disabled
  (`SecurityConfig.java:30`) while auth is cookie-based, relying solely on
  SameSite=Lax.
- **CORS hardcoded to localhost** (`SecurityConfig.java:54` with
  `allowCredentials=true`) — any real-domain deployment breaks the frontend.
- **Frontend API base is build-time inlined** (`apps/web/lib/api-client.ts:3-4`;
  `apps/web/Dockerfile:20` has no ARG), so `NEXT_PUBLIC_API_BASE_URL` injected
  at compose runtime (`infra/docker-compose.yml:48`) has no effect. The
  loopback repair in `api-client.ts:15-33` only covers local development.
- **HTTP 500 leaks internal exception messages** to clients
  (`shared/web/GlobalExceptionHandler.java:44-48`) — SQL errors and internals
  are exposed, and nothing is logged server-side.
- **AI calls run inside DB transactions with no timeout/retry**
  (`ai/FamilyCoachService.java:114-158`, multiple sites in `ChildService`;
  `ai/AiSummaryController.java:93` even annotates the controller). A hung
  DeepSeek call holds a pooled connection for tens of seconds and can exhaust
  the pool. No connect/read timeout or retry is configured for the DeepSeek
  client in `application.yml`.

### 1.2 Data protection

- **Zero backup, zero rollback**: `infra/postgres/` contains only `.gitkeep` —
  no pg_dump script, schedule, retention, or restore drill. Flyway V1–V12 is
  one-directional. All deletes are physical (e.g.
  `journal/JournalService.java:84-90`); no soft delete or trash. Child growth
  records lost by mistake are unrecoverable.
- **`application-dev.yml:5` sets `flyway.clean-disabled: false`** — a dev
  profile connected to a real database can wipe it.
- **Privacy compliance gap vs. the project's own promises**:
  - Child names are sent to DeepSeek in plaintext
    (`ai/ContextAssembler.java:33-38`, `ChildService.java:1333,1494`) with no
    pseudonymization.
  - Cloud AI is **opt-out, default on** (`FAMILYOS_AI_CLOUD_ALLOWED` defaults
    `true` in `application.yml:28`, compose line 35, `.env.example:10`), with
    no runtime toggle, no first-use consent record.
  - Export covers only monthly Markdown of journals + confirmed memories
    (`memory/ExportController.java:34-56`). Members, tasks, checklists, child
    co-regulation/decision/rule data, and trips are not exportable.
  - No "delete all family data" capability; deferred in
    `docs/design/app-overview.md:264` but never delivered.

### 1.3 Engineering gates

- **No CI/CD at all**: no `.github/workflows` or equivalent. 172 Maven tests,
  frontend build, and smoke script have no gate; no version strategy
  (`pom.xml:16` still `0.1.0`); no image build/push pipeline.
- **Failed queries silently render as empty states** (systemic frontend issue):
  no page except `/summary` reads `useQuery`'s `error`. When the API is down,
  lists render "no data yet" and users may act on it.
  Evidence: `apps/web/app/(app)/page.tsx:46-57,67-78`,
  `tasks/page.tsx:88-117` + `components/tasks/TaskSection.tsx:30-52` (no
  isLoading/error props), `memory/page.tsx:14`,
  `components/trips/FamilyTripsPanel.tsx:60-75`,
  `child/page.tsx:115-158`. Only `components/summary/AiSummaryPanel.tsx:28-57`
  implements the empty/loading/failed/stale split.
- **No route-level error boundaries**: no `error.tsx`, `global-error.tsx`,
  `not-found.tsx`, or `loading.tsx` under `apps/web/app/`.
- **Zero frontend tests, zero ESLint/Prettier** (`apps/web/package.json:8`
  "lint" is only `tsc --noEmit`; `turbo.json` has no `test` task).
- **Docker full stack never verified**, and compose has deterministic defects:
  runtime-injected `NEXT_PUBLIC_API_BASE_URL` is ineffective (build-time
  inlined); plaintext weak passwords committed (`POSTGRES_PASSWORD: familyos`,
  owner password default `changeme`); no restart policy, no api/web
  healthcheck, no resource limits, no log rotation; both Dockerfiles run as
  root with floating base-image tags; compose pins `postgres:17-alpine` while
  the real database is PostgreSQL 18.4 — neither version path is proven.
- **No TLS termination or reverse proxy** anywhere; compose exposes 8080/3000
  (and 5432) directly.

---

## 2. High Priority

- **No observability**: no logging config, no structured logs, no metrics
  registry (actuator has health only), no alerting, no error tracking.
  **No AI cost/token accounting** — grep for `usage|token|cost` finds only
  auth tokens; prompts assemble 8000–12000 chars of family context
  (`ContextAssembler.java:14-16`) and a retry bug could burn money invisibly.
- **No audit log**: logins, suggestion confirmations, memory confirmations,
  deletions, exports leave no trace. Conversely,
  `FamilyCoachService.java:224` logs memory-candidate titles (child privacy)
  into logs — logging the wrong things.
- **No API rate limiting**, especially on `/api/v1/ai/**` which spends real
  money per call.
- **Flyway ↔ PostgreSQL 18 support-matrix risk open**: Spring Boot 3.5.3's
  managed Flyway is tested to PG17; the real DB is 18.4 and every migration
  warns (`docs/logs/2026/2026-07-29.md:57-59`). No version override in
  `pom.xml`. Docs repeatedly say "resolve before release".
- **Timezone mismatch**: frontend `lib/date.ts:1-9` computes "today" in the
  browser timezone while family timezone is a configurable setting
  (`settings/page.tsx:141-143`) — today/overdue boundaries diverge across
  devices, exactly in the travel scenario this product now serves.
- **Broken first-run journey**: with no child member created, `/child` core
  buttons are silently disabled (`child/page.tsx:510`) with no guidance. No
  onboarding flow exists anywhere.
- **Login page reports server 500 as "wrong password"**
  (`app/(auth)/login/page.tsx:69-74`).
- **Cloud-permission state degrades to "allowed" on query failure**
  (`components/ai-inbox/AiInbox.tsx:70` renders the allowed state when the
  query is `undefined`), against the cloud-permission-visible principle;
  `ChildDecisionSearchPanel.tsx:225` has the correct loading pattern.
- **Accessibility gaps**: no global `:focus-visible` style for buttons/tabs
  (`globals.css:152` handles inputs only); missing aria-labels on icon buttons
  (`journal/page.tsx:153-163`, `child/page.tsx:1649-1651`); child age
  hardcoded as "2 岁" (`child/page.tsx:441`) instead of derived from
  `birthDate`.

---

## 3. Medium

- Input validation is handwritten in services (thorough) but Bean Validation
  is only used in `auth/LoginRequest.java:5`; controllers lack `@Valid`.
- Idempotency is partial: good on task confirmation (`TaskService.java:126-131`
  sourceDraftKey) and `ai_summaries` uniqueness, but journal creation and
  memory confirmation have no client idempotency keys.
- Frontend form validation: `dueTime` without `dueDate` submittable
  (`TaskEditor.tsx:125-146`); family timezone is free text accepting invalid
  IANA values (`settings/page.tsx:141-143`); member names have no length cap.
- English enums rendered raw in the Chinese UI: sensitivity levels
  (`journal/page.tsx:173-175`, `FamilyMemoryList.tsx:135-136`,
  `AiSummaryPanel.tsx:366-368`), task status (`child/page.tsx:1560`) — label
  helpers exist in `components/tasks/task-copy.ts` but are not reused.
- No security headers / CSP in `next.config.ts`.
- Docker image cannot re-point the API base at runtime (build-time inlining).
- Mobile "more" menu lacks Esc/outside-click close and focus management
  (`components/shell/MobileTabBar.tsx:35-66`).
- Deep links (`?view=trips`, `?date=`) applied in `useEffect` cause first-frame
  flicker.
- `spring-boot-devtools` is a runtime dependency (`pom.xml:60-65`).
- Single-family assumption is hardcoded (`FamilyRepository.single()`);
  acceptable for current scope but schema has no guard against a second row.
- Docs drift: `docs/architecture/system-baseline.md:1130-1191` still describes
  the Redis/MinIO/pgvector DevOps stack rejected by ADR-0001.

---

## 4. Product Gaps

### 4.1 Verification debt already claimed by docs (closest work)

1. P1.8 decision-replay full business flow on the real PostgreSQL baseline
   (`docs/backlog/README.md:5-7`).
2. 7-day self-use evidence covering P1.6A–P1.11 (`docs/backlog/README.md:8-10`).
3. Docker API/Web image build and container-health Gate
   (`docs/backlog/README.md:14-15`).
4. **Real DeepSeek smoke never executed** — every Gate ran with Fake AI
   (`docs/plans/2026-07-22-p1-5f-product-completion-calibration.md:58-60`).
   For an AI-native product, the core value has not been end-to-end confirmed.
5. P1.5F 14-day self-calibration never run; 7 Testcontainers cases skipped
   without Docker (`docs/logs/2026/2026-07-30.md:30-31`).

### 4.2 Vision module status

| Vision module | Status |
|---|---|
| Child growth archive (小小少年) | Deepest; only the 2-year-old rule topic + emotion co-regulation |
| Family second brain | Core loop working |
| Parent growth coach | Partial; coach output exists but no independent parent-growth surface |
| Elder companionship (暖暖长辈) | Zero implementation |
| Relationship repair | Zero (only a conflict tag on journals) |
| Family memory & inheritance | Minimal: memory list + monthly Markdown export; no timeline, weekly/monthly reports, yearbook, story capture |

### 4.3 Promised but undelivered

- **Family weekly report and family timeline** are in the Phase 1 delivery
  list (`docs/design/product-plan.md:964-971`, P0/P1 lists `:694-713`) — no
  implementation and no route.
- Six AI Agents vision vs. one `FamilyCoachService` in reality (multi-agent is
  deliberately deferred per backlog; acceptable, but the narrative must match).
- P1.5 Family AI Copilot breadth (events, richer lists, meal plans,
  preferences, multi-object NL operations) remains future direction.
- **Reminders/notifications are promised in product-plan yet explicitly
  excluded in backlog** — an unresolved doc-level conflict to decide before
  release, not merely a gap.

### 4.4 Missing release-grade capabilities

- Data deletion (single-record only; no full wipe) and backup/restore UX.
- Runtime cloud-permission toggle with consent record (currently env-driven,
  read-only).
- Full data export (child data, tasks, checklists, trips, members).
- Onboarding (first-run family/member/AI-key setup).
- Offline strategy (PWA manifest exists; no service worker or doc decision).
- Independent member accounts — blocker only if mom/grandmother are expected
  to use it at release; acceptable if the release is dad-only single-user.

### 4.5 Deliberately deferred (per ADR-0001 / backlog — NOT defects)

Multi-agent orchestration, Redis, MinIO, pgvector/embeddings, native mobile,
multi-household tenancy, collaboration and notifications, external message
ingress, real-world execution, media capture (photos/voice/video are P2).

---

## 5. Recommended Release Path

Decide positioning first: private single-household v1 vs. public release —
the gap differs substantially.

1. **Security hardening**: revocable server-side sessions, login rate
   limiting, remove `changeme` fallbacks (fail startup on defaults),
   environment-driven CORS and API base, 500-message sanitization, Secure
   cookie, remove `flyway.clean-disabled: false` from dev profile.
2. **Data protection**: scheduled pg_dump + restore drill, soft delete or
   trash, full export/delete, cloud-AI opt-in with consent record.
3. **Reliability**: move AI calls out of DB transactions, add
   timeout/retry/circuit breaking, AI cost accounting; unify frontend query
   states (generalize the `AiSummaryPanel` deriveState pattern), add
   route-level error boundaries.
4. **Close the claimed Gates**: Docker full stack, real DeepSeek smoke, P1.8
   replay flow, 7-day self-use evidence.
5. **Engineering gates**: minimal CI (lint + Maven test + web build + smoke
   against an isolated database), ESLint, one frontend e2e smoke of the main
   loop, non-root Dockerfiles with pinned digests and healthchecks.

---

## Appendix — Things Done Well (do not rework)

- AI drafts universally require human confirmation, including double
  confirmation for sensitive memory candidates
  (`components/memory/MemoryCandidateItem.tsx:110-122`).
- Optimistic updates with rollback are correct (`memory/page.tsx:26-40`,
  `page.tsx:86-106`).
- Journal-level `ai_allowed` / `memory_candidate_allowed` dual authorization,
  asserted in the acceptance smoke script.
- `.env.example` fully aligned with `application.yml` placeholders; no
  hardcoded secrets anywhere.
- 35 backend test classes with Testcontainers-based real-PostgreSQL
  integration; key flows (suggestion confirm, task feedback, weekly review,
  decision replay, security chain) covered.
- `scripts/acceptance-smoke.sh` is a high-quality manual E2E script (but
  pollutes the database and runs in no gate).
- Mobile 44px touch targets, safe-area-inset, `prefers-reduced-motion`,
  accessible tab keyboard logic; typecheck and production build clean.
