# P1.13 Frontend Experience Hardening Verification — 2026-08-07

Scope: pure-UX fixes from
`docs/audits/2026-08-06-release-readiness-audit.md` frontend findings
B1/B2, H1–H7, M2/M7. Toolchain (ESLint/CI/e2e) deliberately excluded.

## Delivered

- **Unified query states (B1)**: new `components/ui/query-state.tsx`
  (loading / error card with retry / empty / content). Integrated on the home
  page (today+overdue tasks, recent journals, memory candidates, 7-day
  chips), tasks page (`TaskSection` gained `isLoading`/`error`/`onRetry`,
  no more empty-state flash), memory page, trips panel (4 queries), and the
  child page (topics, entry timeline, facts, AI review, weekly reviews).
- **Route fallbacks (B2)**: `app/(app)/error.tsx` (retry + home),
  `app/not-found.tsx` (Chinese 404), `app/(app)/loading.tsx`.
- **Login error classification (H7)**: `NETWORK_ERROR` / `UNAUTHORIZED`
  (backend message passthrough, incl. lockout text) / generic 500 message.
- **Child-member onboarding card (H5)**: `/child` shows a guide card linking
  to /settings when no child member exists (gated on query success, no flash).
- **Cloud-permission tri-state (H6)**: AiInbox and the home sidebar show
  "权限读取中/权限读取失败" and disable submission while the permission query
  is unresolved; failure no longer renders as "allowed".
- **Dynamic child age (H4)**: `formatAge()` in `lib/date.ts`; the hardcoded
  "2 岁" is gone.
- **Family-timezone "today" (H3)**: `todayIsoInZone()`; used by the child
  page's week computation and playbook task dates. Home page needs no change —
  the server already computes today/overdue in the family timezone.
- **Keyboard focus (H1)**: global `:focus-visible` outline for
  `.button/.chip/.task-tab/.icon-button/.select`.
- **aria-labels (H2)**: journal edit/delete icon buttons, child AI-review
  refresh button.
- **Enum labels (M2)**: sensitivity levels and task statuses render via
  `sensitivityLabel()`/`taskStatusLabel()` everywhere the audit flagged.
- **Confirm pattern (M7)**: `window.confirm` replaced by sonner confirm
  toasts on journal and memory deletions.

## Checks

- `pnpm --filter @family-os/web typecheck`: clean (0 errors).
- `CI=true pnpm verify`: tsc lint, Next.js production build, `mvn test` (183
  green, Docker-dependent 17 skipped without `-Dapi.version`), JAR packaging,
  smoke syntax — **all passed**.
- No backend changes in this slice; Maven suite untouched.

## Manual / Deferred

- Browser pass recommended in the next self-use session: API-down error cards
  on home/tasks/memory/trips/child; login under 401/500/offline; /child guide
  card; 375px confirm toasts.
- Deferred per plan: ESLint/CI/e2e, CSP headers, Docker build args,
  deep-link flicker (M6), PWA PNG icons.
