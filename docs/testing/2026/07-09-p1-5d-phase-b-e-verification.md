# P1.5D Phase B-E Verification

Date: 2026-07-09

Scope:

- Phase B current rule playbook API.
- Phase C playbook draft generation API and prompt.
- Phase D evening 3-question review draft API and prompt.
- Phase E minimal `/child` rule playbook workbench UI.
- Home 小小少年 prompt now prefers active playbook and tonight action.
- API smoke and browser Gate for the new B-E flow.

Commands run:

```bash
mvn -q -DskipTests compile
mvn -q test-compile
./node_modules/.bin/tsc -p packages/types/tsconfig.json --noEmit
./node_modules/.bin/tsc -p apps/web/tsconfig.lint.json --noEmit
git diff --check
```

Result:

- All commands above passed.
- Docker verification was not run.
- API smoke passed after restarting the backend on `18080`.
- Browser Gate passed in the in-app Browser on `http://localhost:3000/child`.

Implemented behavior verified by compile/type checks:

- `GET /child/topics/{topicId}/playbooks/current`
- `POST /child/topics/{topicId}/playbooks`
- `PATCH /child/playbooks/{id}`
- `POST /child/playbooks/{id}/archive`
- `POST /child/topics/{topicId}/playbook-drafts/from-review`
- `POST /child/topics/{topicId}/evening-review-drafts`
- `/child` renders playbook, tonight action, editable playbook draft, and
  evening 3-question composer through typed API calls.

API smoke:

- Used existing Gate topic `Gate睡前规则-1783563744041` (`topicId=2`).
- Generated a playbook draft from latest review/current experiment.
- Saved the draft as active playbook `id=1`, `version=1`.
- Verified `GET /playbooks/current` returned the saved playbook.
- Generated an evening review draft with:
  - `decisionSuggestion=continue`
  - entry draft present
  - playbook update draft present

Browser Gate:

- `/child` loaded after login with URL `http://localhost:3000/child`, title
  `FamilyOS`.
- The page was nonblank and showed:
  - 当前规则剧本
  - 今晚行动
  - 晚间 3 问
  - existing facts/review/memory panels
- No framework error overlay was detected.
- Console `error`/`warn` logs were empty.
- Entered text into 晚间 3 问 and clicked `生成复盘草稿`.
- Verified:
  - `记录草稿已放入下方表单`
  - `剧本更新草稿`
  - `应用到剧本` button enabled
  - `保存记录` button visible
- Did not save the browser-generated entry or apply the browser-generated
  playbook update; reloaded the page afterward to clear unsaved state.

Browser note:

- Browser `domSnapshot()` still fails in the current runtime with
  `TypeError: o.incrementalAriaSnapshot is not a function`, so the browser Gate
  used read-only DOM evaluation plus locator interactions and screenshot
  evidence.

Known remaining work:

- Phase F playbook-based memory candidates.
- Deeper backend unit tests for playbook ownership, one-active constraint, and
  prompt context.
- Mobile viewport verification.
