# P1.5D Phase G Verification

Date: 2026-07-09

Scope:

- Non-Docker regression path for P1.5D rule playbooks.
- Backend unit coverage for playbook service constraints and prompt context.
- Compile and frontend type verification after Phase F.

Commands run:

```bash
mvn -q -Dtest=ChildServiceUnitTest test
mvn -q -Dtest=TaskServiceUnitTest test
mvn -q test-compile
./node_modules/.bin/tsc -p packages/types/tsconfig.json --noEmit
./node_modules/.bin/tsc -p apps/web/tsconfig.lint.json --noEmit
```

Result:

- All commands above passed.
- Docker verification was not run.
- Full `mvn test` was not run because this phase intentionally avoids Docker
  validation unless requested.

Backend unit coverage added:

- `ChildServiceUnitTest#createPlaybookSupersedesExistingActivePlaybookAndIncrementsVersion`
  verifies one active playbook behavior at the service boundary.
- `ChildServiceUnitTest#updatePlaybookRejectsMissingOrForeignPlaybook` verifies
  playbook ownership/missing-id rejection.
- `ChildServiceUnitTest#draftPlaybookRejectsOutOfRangeEvidenceWindow` verifies
  playbook draft input validation.
- `ChildServiceUnitTest#draftEveningReviewRejectsFutureDate` verifies evening
  review date validation.
- `ChildServiceUnitTest#playbookDraftPromptIncludesPlaybookExperimentFactsAndTaskFeedback`
  verifies prompt context includes current playbook, current experiment, facts,
  recent entries, and task feedback.

Test environment note:

- Added test-only Mockito configuration at
  `services/api/src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker`
  to keep unit tests runnable on the current JDK 25 environment.
- Mockito still prints a JDK 25 self-attach warning during Mockito-based unit
  tests; the warning did not fail the targeted tests. A future cleanup can move
  Mockito to an explicit Maven javaagent if warning-free test output is needed.

Browser Gates referenced:

- Phase B-E browser/API Gate:
  `docs/testing/2026/07-09-p1-5d-phase-b-e-verification.md`
- Phase F playbook memory candidate browser/API Gate:
  `docs/testing/2026/07-09-p1-5d-phase-f-verification.md`

Known remaining work:

- Mobile viewport visual QA is still not covered.
- Docker verification remains manual.
