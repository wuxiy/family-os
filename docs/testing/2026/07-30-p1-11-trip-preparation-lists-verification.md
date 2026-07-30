# P1.11 Trip Preparation Lists Verification

> Date: 2026-07-30
> Scope: implementation, automated checks, real PostgreSQL Gate and browser Gate
> Result: passed; Flyway retains a PostgreSQL 18 compatibility warning

## Delivered

- Flyway V12 associates family trips with preparation checklists and enforces
  one-trip ownership for each checklist.
- `com.familyos.trip` owns association state, active-trip write protection,
  family isolation, idempotency, ownership conflict handling and the
  create-and-associate transaction.
- `com.familyos.list` remains the owner of checklist fields, items, progress and
  lifecycle.
- Family Plan trip cards show lightweight checklist summaries and support
  associating an existing checklist, creating one in context, opening the full
  checklist and unlinking it without deleting it.
- Opening a linked checklist switches to the checklist view, prioritizes the
  target and gives it a restrained visual highlight.

## Automated Verification

Command:

```bash
CI=true pnpm verify
```

Result:

- Frontend lint and TypeScript: passed.
- Next.js production build: passed.
- Maven tests: 172 run, 0 failures, 0 errors, 7 environment-dependent skips.
- Maven package with skipped tests: passed; executable JAR produced.
- Acceptance shell syntax check: passed.

Focused trip coverage verifies:

- transactional manual checklist creation and association;
- idempotent relinking to the same trip and rejection when another trip owns the
  checklist;
- rejection for archived checklists and non-active trips;
- unlinking while preserving the independent checklist and its items.

## Real PostgreSQL And API Gate

Environment:

- Remote PostgreSQL 18.4 development database.
- Local Spring Boot executable JAR connected through an SSH tunnel.
- Cloud AI disabled; all P1.11 operations are manual and provider-independent.

Verified:

1. Flyway validated V1 through V11 and applied V12 successfully.
2. Health and owner login returned 200.
3. Created two trips and one standalone checklist.
4. Associated the checklist with the first trip and confirmed a `0 / 1` summary.
5. Repeated the association without creating a duplicate.
6. Tried to associate the same checklist with the second trip and received
   `VALIDATION_ERROR`.
7. Created a two-item checklist inside the first trip and confirmed it was
   associated in the same operation.
8. Completed the trip and confirmed unlinking was rejected, then reopened it.
9. Unlinked the original checklist and confirmed its item still existed as an
   independent checklist.
10. Deleted the exact Gate trips and checklists and confirmed no Gate rows
    remained.

The temporary Gate role was dropped after `REASSIGN OWNED`; the V12 association
table is owned by the stable `familyos` role. Local ports 3000, 15432 and 18080
were closed after verification.

Flyway warns that the current dependency has tested PostgreSQL support through
version 17. PostgreSQL 18.4 migration and runtime behavior passed, but the
dependency warning remains release follow-up.

## Browser Gate

Environment:

- Codex in-app browser.
- Local Next.js development server and local Spring Boot API.
- API connected to the remote PostgreSQL 18.4 database.
- Real API workflow at the desktop application window and 375 x 812 mobile
  viewport.
- Additional 1280 x 900 exact responsive-layout check with representative local
  API state.

Verified:

1. Opened Family Plan directly in the travel view.
2. Opened one active trip's checklist manager and chose “新建准备清单”.
3. Confirmed the trip title, trip start date, `packing` type and sensitivity
   were prefilled, then added “身份证” and “儿童常用药”.
4. Created and associated the checklist; the trip summary showed `0 / 2`.
5. Opened the checklist from the trip; the checklist view selected the active
   range, placed the target first and highlighted it.
6. Completed one item and returned to the trip; the summary refreshed to
   `1 / 2` and 50%.
7. Unlinked the checklist and confirmed the trip returned to zero associations
   while the checklist and its completed item remained.
8. At 375 x 812, document width equaled viewport width and all checklist actions
   remained reachable.
9. At 1280 x 900, document width equaled viewport width and the trip, summary,
   progress and actions rendered without clipping.
10. No framework error overlay, browser console error or browser console warning
    appeared in either responsive check.

## Remaining Product Evidence

The implementation Gate is complete. The next evidence is actual travel use:
whether a linked preparation checklist reduces omissions and whether the next
planning slice should be one-off family time anchors or read-only calendar export.
