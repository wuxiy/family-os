# P1.9 AI Inbox 家庭准备清单实施计划

> 日期：2026-07-25
> 状态：Phase A-F 已实施；真实 PostgreSQL V9→V10/API Gate 已通过（Flyway 对 PostgreSQL 18 有兼容性警告）；7 天自用待完成
> 需求：`docs/requirements/2026-07-25-p1-9-ai-inbox-family-checklists.md`
> UI：`docs/plans/2026-07-25-p1-9-ai-inbox-family-checklists-ui-shape.md`

## Phase 0 - 启动门

2026-07-25 决议：用户明确确认 list-only 范围并要求开始实施，允许先行完成
代码与非数据库验证；P1.8/P1.9 真实 PostgreSQL Gate 与自用证据继续保留。

1. 完成 P1.8 V9 与 P1.9 V10 真实 PostgreSQL migration/API Gate。
2. 记录至少 2 次 P1.8 回放到结构化反馈的自用闭环，或由用户明确跳过证据门。
3. 再次确认 P1.9 只有 task / list / question，不加入 event、偏好或组合计划。

验收：P1.8 交付状态与 P1.9 功能扩展不混淆；V10 已在真实 PostgreSQL
基线上验证。

## Phase A - 契约与模型

1. 在 `packages/types` 定义 discriminated `ActionDraft`：
   - `TaskActionDraft`
   - `ListActionDraft`
   - `QuestionActionDraft`
2. 定义 list type、status、source type、request/patch/item DTO。
3. 固定输入、标题、条目数、条目长度、日期、状态迁移和 family ownership 规则。
4. 为新 action draft 的 task / list 都增加 draft key 幂等契约。
5. 保留现有 `/task-drafts` 兼容接口，避免旧调用方和 P1.5A 测试回归。

验收：联合类型不允许同时携带 task/list payload；错误状态与字段限制有契约测试。

## Phase B - PostgreSQL 与清单领域

1. 新增 `V10__family_preparation_lists.sql`：
   - `family_lists`
   - `family_list_items`
   - `family_tasks.source_draft_key`
2. 添加 family/status/target_date、list/position 和 AI draft key 唯一索引。
3. 新建 `com.familyos.list` 模块，封装：
   - 清单确认与手动创建；
   - 标题、类型和日期编辑；
   - 条目增删改、勾选和排序；
   - complete / reopen / archive 状态迁移。
4. 清单与初始条目事务写入；重复 draft key 返回已有清单。
5. 所有 list/item 查询先校验当前 family，归档使用软状态。

验收：H2/单元层覆盖事务、幂等、跨家庭、错误 item 归属、最后一项删除、全部勾选和 reopen。

## Phase C - Action Draft Orchestrator

1. 新增 `com.familyos.copilot`：
   - `ActionDraftService`
   - `ActionDraftController`
   - type-specific normalizer
2. 新增 `POST /api/v1/action-drafts`，首次输入不要求 type。
3. DeepSeek prompt 只装配输入、家庭本地日期/时区和成员显示名/角色。
4. 输出只允许 task / list / question；list 最多 20 项。
5. 低置信度、组合对象和不支持类型归一化为 question。
6. 支持用户在 clarification 后传 `preferredType=task|list` 重新生成一次。
7. Fake AI 以确定性关键词覆盖：
   - 单行动 -> task
   - “清单 / 要带 / 准备哪些” -> list
   - event / 组合 / 模糊输入 -> question
8. task 分支复用现有任务规范化与确认面板语义，补齐 draft key 幂等。

验收：prompt 不含 journal/memory 原文；cloud off、provider missing、parse error 和非法多 payload 都返回明确错误。

## Phase D - 清单 API

1. 实现 list 查询、创建、编辑和状态接口。
2. 实现 item 新增、编辑、删除、勾选 / 取消勾选。
3. 明确最后一项勾选与 completed、取消勾选与 reopen 的一致行为。
4. 保证所有响应按 position 稳定排序。
5. 手动创建不需要 AI provider 或 cloud permission。

验收：完整 API 流程可在真实 PostgreSQL 上运行；失败写入不会留下孤立 item 或半张清单。

## Phase E - 首页 AI Inbox

1. 将 `AiInbox` 重构为按 intent 渲染的 action draft 入口。
2. 保留现有 task draft 行为，新增 list editor 和 question state。
3. 显示 provider、云模型许可、AI 草稿和“确认后保存”边界。
4. 确认 task/list 时传 draft key；重复点击不会产生重复对象。
5. 云模型关闭时保留“手动新建清单”链接。
6. 成功后清理草稿、刷新对应查询，并提供“去家庭计划查看”入口。

验收：首页主焦点不改变；idle/generating/task/list/question/error/confirmed 状态都只有一个明确主动作。

## Phase F - 家庭计划页

1. 保留 `/tasks` 路由，把显示名称和导航标签改为“家庭计划 / 计划”。
2. 增加“任务 / 清单”一级切换；任务视图不重写。
3. 新增 active/completed 清单视图、进度、条目原位勾选和展开。
4. 新增手动创建和编辑表单。
5. 完成、重新打开、归档与可撤销反馈清晰。
6. 不新增侧栏或移动端导航项目。

验收：旧 `/tasks` 链接继续可用；任务行为无回归；375px 条目和筛选无溢出。

## Phase G - 验证与自用

1. 后端单元测试：
   - 意图归一化；
   - list 领域规则；
   - family ownership；
   - 事务与 draft key 幂等；
   - cloud / prompt privacy。
2. 前端测试：
   - action draft 联合状态；
   - 草稿编辑；
   - list/item 操作；
   - query invalidation；
   - 旧任务视图回归。
3. 运行 Maven 测试、TypeScript、前端生产构建、`git diff --check`。
4. 真实 PostgreSQL 从 V9 升到 V10，完成：
   - list draft -> confirm；
   - duplicate confirm；
   - item check -> complete -> reopen；
   - manual create with cloud off。
5. 运行 Fake AI API/browser Gate，检查 1280px 与 375px。
6. 开始 7 天自用，只记录匿名次数、耗时、编辑比例和评分。

## 完成定义

- P1.9 requirement 验收项全部通过。
- 现有 task draft、任务反馈、P1.8 决策回放无回归。
- AI Inbox 可稳定区分 task / list / question，但一次只生成一个对象。
- 未确认草稿不产生业务数据，重复确认不重复创建。
- 手动清单不依赖 AI，AI 关闭时仍可完整使用。
- 真实 PostgreSQL V9 -> V10、API/browser、桌面/移动 Gate 通过。
- 不引入日程、提醒、偏好、组合计划或新基础设施。

## 当前实施进度

| 阶段 | 状态 |
| --- | --- |
| Phase A 契约与模型 | 已完成 |
| Phase B PostgreSQL 与清单领域 | 代码、迁移与真实 PostgreSQL Gate 已完成；Flyway 对 PG18 有兼容性警告 |
| Phase C Action Draft Orchestrator | 已完成 |
| Phase D 清单 API | 已完成；真实 PostgreSQL API Gate 已通过 |
| Phase E 首页 AI Inbox | 已完成 |
| Phase F 家庭计划页 | 已完成 |
| Phase G 验证与自用 | 自动化、Fake API/browser 与真实 PostgreSQL Gate 已通过；7 天自用待完成 |

详细证据见
`docs/testing/2026/07-25-p1-9-implementation-verification.md`。
