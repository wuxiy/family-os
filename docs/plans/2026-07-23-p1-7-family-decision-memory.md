# P1.7 家庭决策记忆实施计划

> 日期：2026-07-23
> 状态：Implemented（API Gate 已通过）
> 需求：`docs/requirements/2026-07-23-p1-7-family-decision-memory.md`

## Phase A - 契约与检索

- 新增 `ChildDecisionSource`、`ChildDecisionContext`、`ChildDecisionDraft`、请求和模型输出 DTO。
- 增加规则剧本、规则复盘、情绪复盘的家庭范围查询。
- 增加家庭记忆与已完成/跳过任务的轻量匹配。
- 结果最多返回 8 条，服务端重新按孩子和家庭装配来源，不信任客户端来源 ID。

## Phase B - AI 决策草稿

- 新增 `child-decision/v1.st`，强制事实、可能原因、下一步行动、话术、观察点和缺失证据结构。
- DeepSeek 为默认 provider，Fake AI 可确定地产生可断言结果。
- 决策草稿内嵌现有 `TaskDraft`，使用 `ai_inbox` 来源，不自动创建任务。

## Phase C - `/child` 入口

- 新增轻量自然语言查找条，规则建立和情绪共调模式共用。
- 先展示检索来源，再展示 AI 草稿；云模型权限和来源敏感等级可见。
- 复用 `TaskDraftConfirmPanel`，成功后刷新任务列表。

## Phase D - 验证

- 单测：匹配排序、家庭/孩子隔离、AI 权限过滤、空结果、Fake AI、高敏感提示。
- TypeScript 检查、Maven 测试、浏览器桌面/375px 检查。
- API Gate：问题 -> 来源 -> 草稿 -> 编辑确认任务 -> 完成反馈。

## 完成记录

- Phase A-C 已完成：DTO、家庭/孩子范围检索、决策草稿 prompt、Fake AI、`/child` 入口和任务确认已交付。
- Phase D 的单测、Maven、TypeScript、diff check 与桌面/375px 视觉检查已通过。
- 真实 API Gate 已在 OrbStack PostgreSQL + Fake AI 环境执行通过；验证记录见 `docs/testing/2026/07-23-p1-7-implementation-verification.md`。
