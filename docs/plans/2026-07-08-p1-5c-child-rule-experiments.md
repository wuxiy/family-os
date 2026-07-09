# FamilyOS P1.5C 小小少年 - 规则实验循环实施计划

> 日期：2026-07-08
> 状态：Implemented
> 需求：`docs/requirements/2026-07-08-p1-5c-child-rule-experiments.md`
> 目标：把 P1.5B 的规则复盘升级为“当前实验 -> 快速记录 -> 关键事实 -> 决策建议 -> 明日行动 -> 反馈回流”的连续循环。

---

## 0. 执行原则

- 先完成 P1.5B 手动验证，再进入 P1.5C 实现。
- 不横向扩展育儿议题。
- 不引入 Redis、pgvector、MinIO、通知、多人协作或移动端。
- AI 生成内容保持草稿，用户确认后才保存。
- 后端继续使用 Maven、Spring Data JDBC、Flyway。

---

## 1. Gate 0 - P1.5B 完成门

目标：确认当前实现真实可用，避免在不稳的闭环上继续叠功能。

任务：

1. 手动验证 `/child` 完整链路：
   - create topic
   - create entry
   - generate review
   - draft task
   - confirm task
   - complete / skip task with feedback
   - generate memory candidate
2. 补充 testing record。
3. 决定 `/journal` 是否需要完整 mode switch，或保留 `/child` 专用入口。
4. 修复手动验证中发现的 P0/P1 问题。

验收：

- `docs/testing` 有 P1.5B 验证记录。
- `/child` 核心链路可在真实后端跑通。

---

## 2. Phase A - 数据模型与共享类型

目标：建立规则实验的最小模型。

任务：

1. 新增 Flyway migration：
   - `child_rule_experiments`
   - 可选扩展 `child_rule_reviews.experiment_id`
   - 可选扩展 `child_rule_reviews.decision`
   - 可选扩展 `child_rule_reviews.decision_reason`
2. 新增 Java model：
   - `ChildRuleExperiment`
   - `ChildRuleExperimentRequest`
   - `ChildRuleExperimentStatus`
   - `ChildRuleDecision`
3. 新增 repository：
   - find current active experiment by topic。
   - enforce one active experiment per topic。
4. 更新 `packages/types`：
   - `ChildRuleExperiment`
   - `ChildRuleExperimentRequest`
   - `ChildRuleDecision`
   - `ChildEntryDraft`
   - `ChildTopicFacts`

验收：

- Maven compile 通过。
- TypeScript compile 通过。
- migration 可在空库执行。

---

## 3. Phase B - 当前规则实验 API

目标：用户能创建、查看、暂停、完成当前规则实验。

任务：

1. 实现 service 方法：
   - create experiment。
   - current experiment。
   - update experiment。
   - pause / complete。
2. 实现 API：

```text
GET   /api/v1/child/topics/{topicId}/experiments/current
POST  /api/v1/child/topics/{topicId}/experiments
PATCH /api/v1/child/experiments/{id}
POST  /api/v1/child/experiments/{id}/pause
POST  /api/v1/child/experiments/{id}/complete
```

3. 校验：
   - family ownership。
   - topic active。
   - 同 topic 最多一个 active experiment。
   - strategy steps 长度限制。

验收：

- 可为睡前规则创建 active experiment。
- 同一 topic 重复创建 active experiment 被拒绝。
- pause / complete 后可创建新的 active experiment。

---

## 4. Phase C - 自然语言快速记录草稿

目标：让 3-5 分钟记录更轻，降低结构化字段填写负担。

任务：

1. 新增 prompt：
   - `prompts/child-entry-draft/v1.st`
2. 实现 draft output：
   - ruleName
   - scene
   - childReaction
   - parentResponse
   - outcome
   - nextObservation
   - intensity
   - confidence
   - missingFields
3. 实现 API：

```text
POST /api/v1/child/entry-drafts/from-text
```

4. fake AI 输出 deterministic draft。
5. 前端草稿必须进入现有 `ChildGrowthEntryForm`，用户确认后才保存。

验收：

- 输入一段自然语言可生成结构化草稿。
- 草稿不会自动写入 journal / child entry。
- 低置信度或字段不足时提示用户补充。

---

## 5. Phase D - 关键事实与复盘上下文升级

目标：让 AI review 能真实利用实验、记录和任务反馈。

任务：

1. 新增 `ChildTopicFacts` service：
   - recent entries。
   - related task feedback。
   - latest review。
   - active experiment。
   - simple worked/stuck pattern extraction。
2. 实现 API：

```text
GET /api/v1/child/topics/{topicId}/facts?days=7
```

3. 升级 child rule review prompt：
   - active experiment。
   - recent entries。
   - task feedback。
   - relevant memories。
4. review output 增加：
   - decision。
   - decisionReason。

验收：

- review prompt 中包含当前 experiment 和 task feedback。
- review 输出能说明继续、调整或暂停的理由。
- 无 task feedback 时仍能生成 review。

---

## 6. Phase E - `/child` UI 升级

目标：把页面从“记录 + 复盘”升级为“当前实验工作台”。

任务：

1. 新增当前实验卡片：
   - title
   - hypothesis
   - strategy steps
   - success signal
   - status
2. 新增快速记录 composer：
   - natural language input
   - generate draft
   - edit and confirm
3. 新增关键事实面板：
   - recent entries
   - task feedback
   - worked responses
   - stuck points
4. 升级 review panel：
   - decision badge
   - decision reason
   - one tomorrow action
5. 首页小小少年区域展示 active experiment 和今日 one action。

验收：

- 桌面端仍保持三栏清晰。
- 移动端不溢出。
- 首屏能看到当前实验和今日行动。

---

## 7. Phase F - 测试与验收记录

目标：形成可回归的非 Docker 验证路径。

任务：

1. 后端单元测试：
   - experiment ownership。
   - one active experiment constraint。
   - draft generation validation。
   - review prompt includes experiment and feedback。
2. 前端类型检查。
3. 手动浏览器验证：
   - create experiment。
   - quick draft。
   - save entry。
   - review decision。
   - task feedback回流。
4. 新增 testing record。

验收：

- Maven compile / test-compile 通过。
- TypeScript 通过。
- Docker 仍留给手动验证，除非用户另行要求。
