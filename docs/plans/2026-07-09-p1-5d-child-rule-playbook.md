# FamilyOS P1.5D 小小少年 - 规则剧本与晚间复盘沉淀实施计划

> 日期：2026-07-09
> 状态：Phase A-G implemented; desktop/mobile visual QA covered by the P1.5E local runtime Gate
> 需求：`docs/requirements/2026-07-09-p1-5d-child-rule-playbook.md`
> 目标：把 P1.5C 的“当前实验 -> 快速记录 -> 关键事实 -> 决策建议”升级为“规则剧本 -> 今晚行动 -> 晚间 3 问 -> 剧本更新 -> 反馈回流”。

---

## 0. 执行原则

- 先完成 P1.5C 手动验证，再进入 P1.5D 实现。
- 不横向扩展育儿议题。
- 不引入 Redis、pgvector、MinIO、通知、多人协作或移动端。
- AI 生成内容保持草稿，用户确认后才保存。
- 后端继续使用 Maven、Spring Data JDBC、Flyway。
- UI 保持安静、清晰、浅绿色签名色，不把 `/child` 变成聊天页或复杂 dashboard。

---

## 1. Gate 0 - P1.5C 验证门

目标：确认当前规则实验闭环真实可用，避免在未稳定链路上继续加层。

任务：

1. 手动验证 `/child` 完整链路：
   - create topic
   - create current experiment
   - quick capture draft
   - confirmed child entry
   - facts
   - review decision
   - task draft
   - confirm task
   - done / skipped task feedback
   - review sees feedback
2. 补充 `docs/testing` 验证记录。
3. 修复验证中发现的 P0/P1 问题。
4. 确认 `/journal` 暂不需要完整 mode switch，继续保留 `/child` 专用入口。

验收：

- `docs/testing` 有 P1.5C 浏览器/后端验证记录。
- `/child` 核心链路可在真实后端 fake AI 模式跑通。
- 没有阻塞 P1.5D 的数据或 UI 问题。

---

## 2. Phase A - 数据模型与共享类型

目标：建立规则剧本的最小持久模型。

任务：

1. 新增 Flyway migration：
   - `child_rule_playbooks`
   - `child_rule_reviews.playbook_id`
   - `child_rule_reviews.playbook_update_summary`
2. 新增 Java model：
   - `ChildRulePlaybook`
   - `ChildRulePlaybookRequest`
   - `ChildRulePlaybookStatus`
   - `ChildRulePlaybookDraft`
   - `ChildEveningReviewDraft`
3. 新增 repository：
   - find current active playbook by topic。
   - enforce one active playbook per topic。
   - archive / supersede playbook。
4. 更新 `packages/types`：
   - `ChildRulePlaybook`
   - `ChildRulePlaybookRequest`
   - `ChildRulePlaybookDraft`
   - `ChildEveningReviewDraft`
   - `ChildTonightAction`

验收：

- Maven compile 通过。
- TypeScript compile 通过。
- migration 可在空库执行。

---

## 3. Phase B - 当前规则剧本 API

目标：用户能创建、查看、编辑、归档当前规则剧本。

Status: implemented on 2026-07-09.

任务：

1. 实现 service 方法：
   - current playbook。
   - create playbook。
   - update playbook。
   - archive playbook。
   - supersede previous active playbook when needed。
2. 实现 API：

```text
GET   /api/v1/child/topics/{topicId}/playbooks/current
POST  /api/v1/child/topics/{topicId}/playbooks
PATCH /api/v1/child/playbooks/{id}
POST  /api/v1/child/playbooks/{id}/archive
```

3. 校验：
   - family ownership。
   - topic active。
   - 同 topic 最多一个 active playbook。
   - steps/scripts/fallback 长度限制。

验收：

- 可为睡前规则创建 active playbook。
- 同一 topic 重复创建 active playbook 会 supersede 或被明确拒绝，行为由 service 统一。
- archive 后可创建新的 active playbook。

---

## 4. Phase C - 规则剧本草稿生成

目标：让 AI 根据当前实验、关键事实和复盘生成可编辑剧本草稿。

Status: implemented on 2026-07-09 with deterministic fake AI output and
`prompts/child-rule-playbook/v1.st`.

任务：

1. 新增 prompt：
   - `prompts/child-rule-playbook/v1.st`
2. 实现 draft output：
   - title
   - goal
   - scenario
   - actionSteps
   - scripts
   - avoidances
   - fallbackSteps
   - successSignal
   - evidenceSummary
   - tonightAction
   - confidence
   - missingEvidence
3. 实现 API：

```text
POST /api/v1/child/topics/{topicId}/playbook-drafts/from-review
```

4. fake AI 输出 deterministic draft。
5. 前端必须展示为可编辑草稿，用户确认后才保存为 playbook。

验收：

- 有 active experiment 和 facts 时，可生成 playbook draft。
- 无足够 evidence 时，draft confidence 降低并提示补充记录。
- 草稿不会自动覆盖 active playbook。

---

## 5. Phase D - 晚间 3 问复盘草稿

目标：把晚间复盘从长表单压缩成 3 个问题，并能带出记录草稿和剧本更新草稿。

Status: implemented on 2026-07-09 with deterministic fake AI output and
`prompts/child-evening-review/v1.st`.

任务：

1. 新增 prompt：
   - `prompts/child-evening-review/v1.st`
2. 实现 API：

```text
POST /api/v1/child/topics/{topicId}/evening-review-drafts
```

3. 输出：
   - `ChildEntryDraft`
   - optional `ChildRulePlaybookRequest`
   - decision suggestion。
   - tonight action feedback prompt。
4. 接入现有 `ChildGrowthEntryForm`。
5. 剧本更新草稿需要独立确认，不随 entry 保存自动应用。

验收：

- 用户输入自然语言可得到 entry draft。
- 有 active playbook 时可得到 playbook update draft。
- 用户可以只保存 entry，不更新 playbook。

---

## 6. Phase E - `/child` UI 升级

目标：把页面升级为“规则剧本工作台”。

Status: minimal implementation completed on 2026-07-09. The current UI supports
current playbook display, tonight action, editable playbook drafts, evening
3-question drafts, entry draft handoff, independent playbook update
confirmation, and home prompt playbook priority.

任务：

1. 新增当前规则剧本卡：
   - title
   - goal
   - scenario
   - action steps
   - scripts
   - fallback
   - success signal
2. 新增今晚行动卡：
   - trigger
   - script
   - fallback
   - create task
   - feedback shortcut
3. 新增晚间 3 问 composer：
   - natural language input
   - generate draft
   - confirm entry
   - apply playbook update
4. 证据区域复用 P1.5C facts：
   - recent entries
   - task feedback
   - worked responses
   - stuck points
5. 首页小小少年区域展示 active playbook 和 tonight action。

验收：

- 桌面端首屏能看到剧本和今晚行动。
- 移动端不溢出。
- 文案和结构更接近行动清单，不像聊天页。

---

## 7. Phase F - 稳定做法沉淀

目标：让有效做法可以进入长期家庭记忆，但仍需人工确认。

Status: implemented on 2026-07-09.

任务：

1. 基于 playbook evidence / recent reviews 判断是否可生成 memory candidate。
2. 复用现有 endpoint 或新增 playbook 来源：

```text
POST /api/v1/child/playbooks/{id}/memory-candidates
```

3. `MemorySourceType` 增加 `child_rule_playbook`。
4. 记忆候选内容必须标明来源和敏感等级。

验收：

- 连续有效做法可生成记忆候选。
- 候选仍必须人工确认。
- 高敏感内容不自动保存为长期记忆。

---

## 8. Phase G - 测试与验收记录

目标：形成可回归的非 Docker 验证路径。

Status: non-Docker hardening completed on 2026-07-09. Compile/type
verification, API/browser Gate, playbook memory candidate Gate, and backend unit
coverage are recorded in:

- `docs/testing/2026/07-09-p1-5d-phase-b-e-verification.md`
- `docs/testing/2026/07-09-p1-5d-phase-f-verification.md`
- `docs/testing/2026/07-09-p1-5d-phase-g-verification.md`

任务：

1. 后端单元测试：
   - playbook ownership。
   - one active playbook constraint。
   - draft generation validation。
   - evening review draft validation。
   - prompt includes playbook, experiment, facts, task feedback。
2. 前端类型检查。
3. 手动浏览器验证：
   - create playbook。
   - generate playbook draft。
   - evening 3 question draft。
   - save entry。
   - apply playbook update。
   - create task from tonight action。
   - task feedback appears in next update context。
4. 新增 testing record。

验收：

- Maven compile / test-compile 通过。
- TypeScript 通过。
- Browser manual flow for Phase B-F 通过。
- Docker 仍留给手动验证，除非用户另行要求。

未覆盖：

- 移动端视觉 QA 尚未执行。
