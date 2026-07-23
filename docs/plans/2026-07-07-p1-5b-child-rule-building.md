# FamilyOS P1.5B 小小少年 - 规则建立复盘与次日行动实施计划

> 日期：2026-07-07
> 状态：Implemented; extended by P1.5C-E
> 需求：`docs/requirements/2026-07-07-p1-5b-child-rule-building.md`
> 目标：围绕 2 岁孩子“规则建立”打通记录、复盘、次日行动、任务反馈和成长记忆闭环。

---

## 0. 执行原则

- 先做一个真实可用的规则建立闭环，不扩展成泛育儿问答。
- 复用 P1 的 journal / memory，复用 P1.5A 的 task / task draft。
- 小小少年专用记录是通用家庭日志的结构化扩展。
- AI review 必须引用最近记录和已有尝试。
- 所有 AI 生成任务、记忆仍需用户确认。
- 不引入 pgvector、Redis、异步队列、通知、多人协作或原生移动端。
- 后端继续使用 Maven、Spring Boot、Spring Data JDBC、Flyway。

---

## 1. 交付切片

### Phase A - 数据模型与共享类型

目标：建立 child growth 的最小领域模型。

任务：

1. 新增 Flyway migration：
   - `child_growth_topics`
   - `child_growth_entries`
   - `child_rule_reviews`
2. 新增后端模块：
   - `com.familyos.child`
3. 新增实体和值对象：
   - `ChildGrowthTopic`
   - `ChildGrowthEntry`
   - `ChildRuleReview`
   - `ChildTopicStatus`
   - `ChildEntryIntensity`
4. 新增 repository：
   - topic CRUD。
   - entry 按 topic/date 查询。
   - latest review 查询。
5. 在 `packages/types` 增加共享 DTO：
   - `ChildGrowthTopic`
   - `ChildGrowthEntry`
   - `ChildRuleReview`
   - `CreateChildGrowthEntryRequest`
   - `ChildRuleReviewOutput`
6. 更新 codebase map，标记 `child` 模块和 `/child` 路由。

验收：

- 数据库 migration 可在空库执行。
- Java 编译通过。
- TypeScript 类型导出可被 web 使用。

---

### Phase B - 规则议题 API

目标：用户能创建和管理规则建立议题。

任务：

1. 实现 `ChildTopicService`。
2. 实现 `ChildTopicController`：

```text
POST /api/v1/child/topics
GET  /api/v1/child/topics?status=active
GET  /api/v1/child/topics/{id}
PATCH /api/v1/child/topics/{id}
POST /api/v1/child/topics/{id}/archive
```

3. 校验：
   - family ownership。
   - `childMemberId` 属于当前 family。
   - title 非空。
4. 默认 seed 或前端默认建议议题：
   - 睡前规则
   - 玩具收纳规则
   - 吃饭规则
   - 屏幕时间规则
5. 增加 controller/service 单元测试。

验收：

- 可创建一个 active rule building topic。
- archive 后默认列表不展示。
- 非本 family id 不可访问。

---

### Phase C - 小小少年专用记录 API

目标：一次提交同时保存通用 journal 和 child structured entry。

任务：

1. 实现 `ChildGrowthEntryService`。
2. 在 service 内复用 `JournalService` 创建 `daily_journals`。
3. 实现 `ChildGrowthEntryController`：

```text
POST /api/v1/child/entries
GET  /api/v1/child/entries?topicId=&dateFrom=&dateTo=
GET  /api/v1/child/entries/{id}
PATCH /api/v1/child/entries/{id}
```

4. 记录字段：
   - topicId
   - entryDate
   - content
   - ruleName
   - scene
   - childReaction
   - parentResponse
   - outcome
   - nextObservation
   - intensity
   - aiAllowed
   - memoryCandidateAllowed
   - sensitivityLevel
5. 写入 journal 时：
   - tags 包含 `育儿`。
   - involvedMemberIds 默认包含 child member，可允许为空兜底。
   - 保留 P1 的 ai/memory 权限规则。
6. 增加测试：
   - 创建 entry 会同时创建 journal。
   - `aiAllowed=false` 时 `memoryCandidateAllowed` 被归一化。
   - topic/journal family ownership 校验。

验收：

- 从 API 可创建一条规则建立记录。
- 记录能在通用 journal 和 child entry 两处被查到。

---

### Phase D - AI 规则复盘服务

目标：基于最近同议题记录生成结构化复盘。

任务：

1. 新增 prompt：
   - `services/api/src/main/resources/prompts/child-rule-review-system.md`
   - `services/api/src/main/resources/prompts/child-rule-review-user.md`
2. 实现 `ChildRuleReviewPromptBuilder`：
   - family 信息。
   - child 信息。
   - topic。
   - 最近 7 天同 topic entries，最多 10 条。
   - 相关 task feedback。
   - 简单相关 memory，可先按 topic/title/content keyword 匹配。
3. 实现 `ChildRuleReviewAiService`：
   - DeepSeek 结构化输出。
   - fake AI deterministic output。
   - JSON parse fallback 和错误处理。
4. 实现 `ChildRuleReviewService`：
   - 校验至少 1 条 AI allowed entry。
   - 保存 review。
   - source entry ids 必须同 family。
5. 实现 API：

```text
POST /api/v1/child/topics/{id}/reviews
GET  /api/v1/child/topics/{id}/reviews/latest
```

6. 测试：
   - `aiAllowed=false` entry 不进入 prompt。
   - prompt 包含 recent entries 和 topic。
   - fake AI 可生成稳定 review。
   - source entry ownership 校验。

验收：

- 对一个 topic 生成 latest review。
- AI 输出包含 summary / possibleReasons / whatWorked / whatToAdjust / tomorrowAction。
- 无可用 AI 记录时返回明确业务错误。

---

### Phase E - 复盘转任务与成长记忆候选

目标：把复盘结果接入已有任务和记忆闭环。

任务：

1. 扩展 `family_tasks.source_type`：
   - 新增 `child_rule_review`。
   - `source_id` 指向 `child_rule_reviews.id`。
   - 同一 review 最多创建一个 task。
2. 实现 review -> task draft：

```text
POST /api/v1/child/reviews/{id}/task-draft
```

3. task draft 映射：
   - title = `tomorrow_action_title`
   - description = tomorrow action steps + review context
   - dueDate = `review_date + 1 day`
   - sourceType = `child_rule_review`
   - sourceId = review id
   - sensitivityLevel = normal，允许用户编辑
4. 用户确认后创建 `family_tasks`，并将 `child_rule_reviews.task_id` 写回。
5. 实现 review -> memory candidates：

```text
POST /api/v1/child/reviews/{id}/memory-candidates
```

6. 复用现有 memory candidate 确认/拒绝 UI 和 API。
7. 测试：
   - 任务草稿不会直接创建 task。
   - 确认后 review 关联 task。
   - 同一 review 不能重复创建 task。
   - memory candidate 必须引用允许记忆化的 source journals。

验收：

- 用户能从 review 生成任务草稿。
- 用户确认后任务出现在 `/tasks`。
- 成长记忆候选仍需人工确认。

---

### Phase F - Web API Client 与状态管理

目标：前端能稳定读写 child 模块。

任务：

1. 新增 `apps/web/lib/child-api.ts`。
2. 增加 query keys：
   - `childTopics`
   - `childEntries`
   - `childReview`
3. 处理 React Query 规则：
   - queryFn 不返回 `undefined`。
   - empty list 返回 `[]`。
   - latest review 不存在返回 `null`。
4. 增加错误提示：
   - AI provider missing。
   - no eligible entries。
   - unauthorized / 401。
5. 保持 cloud permission visible，不在 child 页面重复做设置。

验收：

- 页面加载空状态无 console error。
- 未登录场景仍走现有登录逻辑。

---

### Phase G - 小小少年页面 `/child`

目标：提供规则议题、最近记录、复盘和次日行动的主工作台。

设计输入：

- `docs/input/2026-07-07-p1-5b-imagegen-ui-design.md`
- `docs/input/2026-07-07-p1-5b-child-rule-building-ui-mock.png`

任务：

1. 新增路由：
   - `apps/web/app/(app)/child/page.tsx`
2. 新增组件：
   - `ChildTopicList`
   - `ChildTopicForm`
   - `ChildEntryTimeline`
   - `ChildGrowthEntryForm`
   - `ChildRuleReviewPanel`
   - `ChildTomorrowActionPanel`
3. 页面布局：
   - 顶部：小小少年 / 2 岁 / 规则建立。
   - 左侧或上方：规则议题列表。
   - 主区域：选中议题详情。
   - 右侧或下方：复盘与行动。
4. 交互：
   - 创建 topic。
   - 新增 entry。
   - 生成 review。
   - 生成 task draft。
   - 确认任务。
   - 生成 memory candidate。
5. 移动端：
   - topic list 变为顶部 segmented/list。
   - entry form inline。
   - review panel 不使用大 modal。
6. 视觉：
   - 延续浅绿色签名色。
   - 不做儿童化视觉。
   - 使用清单、分组和结构化摘要，避免聊天气泡。

验收：

- 从 `/child` 可完成：创建 topic -> 新增 entry -> 生成 review -> 创建 task draft。
- 主要表单在移动端不溢出。
- 空状态给出下一步动作，不显示长说明文。

---

### Phase H - 记录页集成

目标：让小小少年记录成为通用记录的一部分。

任务：

1. 在 `/journal` 增加“小小少年记录”入口或 mode switch。
2. 复用 `ChildGrowthEntryForm` 的核心字段。
3. 提交成功后：
   - toast 明确“已保存到记录和小小少年”。
   - 提供“去复盘”入口。
4. 保持通用 journal 表单不被复杂字段压垮。
5. 测试：
   - 普通记录不受影响。
   - 小小少年记录同时写入 journal 和 child entry。

验收：

- 用户可以从通用记录入口创建规则建立记录。
- 原有 P1 journal flow 不回归。

---

### Phase I - 首页主动提示

目标：首页能在合适时机提醒用户复盘和计划，但不做通知。

任务：

1. 新增 home child insight API 或复用 child summary query。
2. 计算：
   - 待复盘 topic。
   - 最近 7 天重复最多的规则卡点。
   - latest review 的 tomorrow action。
3. 首页新增轻量模块：

```text
小小少年
最近 3 次睡前规则都卡在收玩具环节。
建议明天只坚持一个规则：先收玩具，再讲故事。
[去复盘] [转为任务]
```

4. 不做推送、不做浏览器通知、不做定时后台任务。
5. 测试空态：
   - 无 topic。
   - 有 topic 无 entry。
   - 有 entry 无 review。

验收：

- 首页能显示 child rule insight。
- 无数据时不制造焦虑，只提示“记录一次规则事件”。

---

### Phase J - 验收与文档

目标：形成可复现的 7 天验收路径。

任务：

1. 更新 `docs/testing/README.md` 或新增 testing record：
   - `docs/testing/2026-07-07-p1-5b-child-rule-building.md`
2. 记录手动验收步骤：
   - 创建 topic。
   - 创建 5 条 entries。
   - 生成 3 次 reviews。
   - 转 1 个 task。
   - 完成/跳过 task 并反馈。
   - 确认 1 条 memory。
3. 更新 backlog 状态。
4. 更新 project context 当前 active direction。
5. 不做 Docker 验证，除非用户明确要求。

验收：

- 文档中有明确的 manual acceptance checklist。
- 新增测试命令结果记录完整。

---

## 2. 执行顺序

建议按以下顺序实施：

1. Phase A：数据模型与类型。
2. Phase B：规则议题 API。
3. Phase C：小小少年专用记录 API。
4. Phase D：AI 规则复盘。
5. Phase E：复盘转任务与成长记忆候选。
6. Phase F：Web API client。
7. Phase G：`/child` 页面。
8. Phase H：记录页集成。
9. Phase I：首页主动提示。
10. Phase J：验收与文档。

前 5 个 phase 先把后端闭环打通，后 4 个 phase 做用户可用体验。

---

## 3. 风险与控制

| 风险 | 控制 |
|---|---|
| 做成泛育儿问答 | 第一版只允许 rule_building category |
| AI 输出空泛 | prompt 强制引用 recent entries 和 previous attempts |
| 过早引入 RAG | 只做 topic/date/keyword 轻量上下文 |
| 破坏 P1 journal | child entry 通过 service 复用 journal 创建，不改 journal 核心语义 |
| 任务 source enum 扩散 | 只新增 `child_rule_review` 一个来源，并限制同一 review 最多创建一个 task |
| 用户记录负担变重 | 表单字段保持 3-5 分钟可填完，至少 2 项结构化字段即可提交 |
| 医疗/心理安全边界不清 | prompt 和后端 review policy 明确禁止诊断，只做关注信号 |

---

## 4. 推荐第一批测试

后端：

- `ChildTopicServiceTest`
- `ChildGrowthEntryServiceTest`
- `ChildRuleReviewPromptBuilderTest`
- `ChildRuleReviewServiceTest`
- `ChildControllerIntegrationTest`

前端：

- `child-api` request/response smoke。
- `/child` empty states。
- entry form validation。
- review panel no undefined query data。
- task draft confirm flow。

手动验收：

1. 创建“玩具收纳规则”。
2. 连续录入 3 条不同日期的收纳规则事件。
3. 生成规则复盘。
4. 从复盘生成次日任务草稿。
5. 确认任务并在 `/tasks` 完成。
6. 回到小小少年查看 latest review 与 task 关联。
7. 生成并确认一条成长记忆。

---

## 5. Definition of Done

- 需求文档验收标准全部有对应实现或明确延期记录。
- `/child` 能完成端到端闭环。
- 首页能展示小小少年轻量提示。
- P1 journal、summary、memory、P1.5A tasks 不回归。
- AI fake mode 可稳定跑通本阶段主要交互。
- DeepSeek provider 配置不变，云模型权限仍在 UI 可见。
- Docker 验证仍由用户手动执行。
