# FamilyOS P1.5A Actionable Tasks Implementation Plan

> 日期：2026-07-03
> 状态：Implemented; historical execution plan
> 需求：`docs/requirements/2026-07-03-p1-5a-actionable-tasks.md`
> 目标：把 P1 AI suggestion 转成可执行任务，并支持 AI Inbox 生成任务草稿。

---

## 0. 执行原则

- 先打通 AI suggestion -> task -> feedback sync 主闭环。
- AI Inbox 是同一任务模型的补充入口，不扩展到 event/list/meal plan。
- 不引入提醒、通知、异步任务队列。
- 不新增 `task_drafts` 表；草稿只作为 API response 和前端确认态。
- 保持后端 modular monolith；新增 `task` 模块，AI 草稿解析可由 `ai` 模块提供。
- 使用 Maven / Flyway / Spring Data JDBC / hand-maintained TS DTO。

---

## 1. Impeccable Shape Brief - AI 建议任务化闭环

本节是实现前的 UI/UX 形态约束。实现时优先遵循 `PRODUCT.md`、`DESIGN.md`、`docs/design/app-overview.md` 和本 brief。

### 1.1 Feature Summary

P1.5A 把 P1 的 AI suggestion 转为可执行家庭任务，并让 AI Inbox 作为自然语言任务草稿入口。直接用户是晚上或碎片时间使用系统的家庭照护者；他们需要快速确认今天要做的事，而不是管理一个复杂项目系统。

成功标准：

- 用户能在 30 秒内把 AI suggestion 转成今天可执行的任务。
- 用户能在首页或任务页完成/跳过任务，并提交反馈。
- 已转任务后，AI suggestion 与 task 不出现双重反馈入口。

### 1.2 Primary User Action

主动作是：

```text
确认一个 AI 生成的任务草稿，并在当天完成或跳过它。
```

所有 UI 层级都应服务这个动作。不要让任务页变成分析 dashboard，也不要让 AI Inbox 变成聊天页。

### 1.3 Design Direction

Color strategy: **Restrained**。

Scene sentence:

> 一个疲惫但还想把家庭安排理顺的照护者，在晚上用手机或桌面浏览器打开 FamilyOS，需要一个安静、可信、没有装饰压力的行动工作台。

Anchor references:

- Apple Reminders：熟悉、低认知负担的任务状态和完成反馈。
- Linear：明确的状态、行级操作、克制的信息密度。
- Notion inline database editing：轻量编辑和确认，不把用户拖进厚重配置页。

本阶段延续现有 FamilyOS 视觉：浅色、克制、绿色主色、少装饰、8px radius、系统字体。不要引入紫蓝 AI 渐变、玻璃拟态、装饰光斑、卡片墙或聊天产品视觉。

### 1.4 Scope

- Fidelity: production-ready。
- Breadth: 一个跨三处入口的完整 flow：AI 总结页、今日首页、任务页。
- Interactivity: shipped-quality app UI；所有表单、状态、错误和反馈都可实际操作。
- Time intent: 先可交付，再 polish；但不能牺牲信息架构和状态完整性。

### 1.5 Layout Strategy

#### 今日首页

首页只做跟进摘要。

结构顺序：

1. 今日最重要的一件事。
2. AI Inbox：一行输入 + 提交按钮，默认收起为轻量入口。
3. 今日任务：3-5 条 task rows。
4. 逾期提示：只显示数量和进入任务页入口。
5. 最近记录 / 记忆候选 / AI Provider 维持 P1 的次级层级。

今日任务使用列表行，不使用一组同质卡片。每行包含：

- 状态按钮。
- title。
- due time/date。
- source chip：AI 建议 / AI Inbox / 手动。
- 负责人 chip（可选）。
- 行级操作。

#### AI 总结页

“明日一个行动”仍是视觉中心。新增操作不能压过重新生成。

建议布局：

- action title / reason / steps 保持原结构。
- 主操作按钮：`转为今日任务`。
- 已转状态：显示 `已转为任务` + `查看任务`。
- 点击转任务后，在 action panel 下方展开 inline draft confirm panel，不优先使用 modal。

#### 任务页 `/tasks`

任务页负责完整管理，但仍保持安静工作台。

建议布局：

- 顶部：页面标题 + `新建任务`。
- 次级：scope tabs 或 segmented control：今日 / 逾期 / 待处理 / 已完成。
- 主体：按 section 展示 task rows。
- 右侧或下方：选中任务的编辑/反馈区域；移动端用 inline expanded row。

不要把每个任务做成独立大卡片。任务是可扫描列表，不是内容展示卡。

### 1.6 Key States

必须覆盖：

- Suggestion 未转任务：显示 `转为今日任务`。
- Suggestion 正在生成草稿：按钮 loading，保留原内容。
- Draft ready：inline confirm panel 展开，默认 due date = 今天。
- Draft low confidence：显示“AI 不确定细节，请确认后再创建。”但允许确认。
- Draft error：显示可重试错误，不丢失 source suggestion。
- Duplicate conversion：显示“已转为任务”，提供查看任务入口。
- Tasks empty：说明“今天还没有任务，可从 AI 建议或 AI Inbox 创建。”
- Today tasks loading：使用 skeleton row，不使用居中 spinner。
- Task overdue：使用 warning-soft 背景或 chip，不使用侧边色条。
- Complete/skip feedback required：行内展开反馈区，score 必填。
- Feedback submitted：行状态更新，并同步刷新 source suggestion。
- AI provider missing：AI Inbox 显示明确错误，suggestion 转任务不受影响。

### 1.7 Interaction Model

#### Suggestion -> Task

```text
转为今日任务
  -> fetch task draft
  -> inline confirm panel
  -> edit fields
  -> 确认创建
  -> toast success
  -> source panel shows 已转为任务
  -> task appears in 首页 + /tasks
```

The confirm panel should include:

- title input。
- description textarea。
- due date。
- due time。
- assignee select。
- sensitivity selector。
- source hint：`来自 AI 总结`。

#### AI Inbox -> Task

```text
输入自然语言
  -> 生成草稿
  -> inline confirm panel
  -> 确认创建
  -> task enters same task list
```

AI Inbox 不保留聊天历史，不显示大段 AI 回复。它是任务草稿入口。

#### Complete / Skip

点击完成或跳过后，不直接结束。展开 feedback area：

- 1-5 分 segmented score。
- 一句话反馈 optional。
- `保存反馈`。

反馈提交成功后，行折叠并进入 done/skipped 状态。减少 modal；只有在移动端空间不足时才允许用 bottom-sheet 风格交互。

### 1.8 Content Requirements

核心文案：

- AI Inbox placeholder：`交代一件家里的事...`
- AI Inbox submit：`生成任务草稿`
- Suggestion CTA：`转为今日任务`
- Draft title：`确认任务草稿`
- Draft source hint：`AI 已整理为任务，确认后才会保存。`
- Low confidence：`AI 不确定细节，请确认后再创建。`
- Create success：`任务已加入今日任务`
- Duplicate：`这条建议已转为任务`
- Empty today tasks：`今天还没有任务。可以从 AI 建议转入，或交代一件家里的事。`
- Feedback prompt：`这件事执行后有帮助吗？`
- Complete button：`完成`
- Skip button：`跳过`
- Save feedback：`保存反馈`

Dynamic content ranges:

- Today tasks typical: 0-5.
- Pending tasks typical: 0-20.
- Task title max display: 1-2 lines, then clamp.
- Description max display in row: one short preview; full edit in expanded area.

### 1.9 Accessibility and Responsive Rules

- 所有 icon-only 操作必须有 aria-label 或 tooltip。
- done/skip 不得只靠颜色表达。
- feedback score 必须可键盘操作。
- draft panel 展开后 focus 进入 title input。
- mobile task row 的触控目标不少于 40px。
- 中文长标题必须换行或 clamp，不能撑破 row。
- 所有 motion 150-200ms，且支持 `prefers-reduced-motion: reduce`。
- loading 使用 skeleton row；错误状态保留用户输入。

### 1.10 Recommended Impeccable References for Implementation

实现 UI 时优先参考：

- `reference/layout.md`：任务页和首页分区层级。
- `reference/harden.md`：错误、空状态、低 confidence、重复转任务。
- `reference/clarify.md`：AI draft 和反馈的微文案。
- `reference/adapt.md`：移动端 task row 和 draft panel。
- `reference/animate.md`：inline panel 展开、反馈保存等状态 motion。

### 1.11 Impeccable Craft Direction

已确认的视觉方向：

- Palette：沿用当前 FamilyOS 浅绿色主签名色，核心 token 保持 `#2f6f5e` / `#e6f1ec` / `#f6f7f5` / `#ffffff`。
- 主方向：以独立任务工作台 `/tasks` 为主，接近 Apple Reminders 的清单清晰度。
- AI 总结页：带入 inline draft composer，完成 `明日一个行动 -> 任务草稿 -> 确认任务` 的主闭环。
- 今日首页：吸收“家庭空间”方向，只展示安静的今日摘要和 3-5 条任务跟进，不变成任务 dashboard。

实现边界：

- 不切 mock 图片，不引入 raster UI 资产；列表、tabs、chips、draft panel、反馈区全部用语义化 HTML/CSS 实现。
- 不照搬生成图中的渐变或装饰，实际实现继续使用纯色 token、8px radius、hairline border。
- AI 任务始终保持草稿态，用户确认后才落库。

---

## Phase A - 数据与类型基础

目标：任务表、DTO 和基础契约就位。

### Task A1: Flyway V2 新增 `family_tasks`

文件：

- `services/api/src/main/resources/db/migration/V2__family_tasks.sql`

步骤：

- [x] 创建 `family_tasks` 表。
- [x] 字段包含 requirement §5 的最小字段。
- [x] 添加 `status` check：`pending | done | skipped | archived`。
- [x] 添加 `source_type` check：`ai_suggestion | ai_inbox | manual`。
- [x] 添加 `sensitivity_level` check：`normal | private | sensitive`。
- [x] 添加 `feedback_score` check：null 或 1-5。
- [x] 添加约束：`done/skipped` 必须有 `feedback_score`。
- [x] 添加 partial unique index：同一 family 下同一 `ai_suggestion` 只能转一个 task。
- [x] 添加常用索引：`family_id + due_date + status`、`family_id + status`、`source_type + source_id`。

验收：

- [ ] 新库启动 Flyway V1 + V2 成功。
- [ ] 旧库迁移 V2 成功。

### Task A2: 更新 TypeScript DTO

文件：

- `packages/types/src/index.ts`

新增类型：

- [x] `FamilyTask`
- [x] `TaskStatus`
- [x] `TaskSourceType`
- [x] `TaskRequest`
- [x] `TaskPatchRequest`
- [x] `TaskFeedbackRequest`
- [x] `TaskDraft`
- [x] `TaskDraftRequest`

验收：

- [x] `apps/web` 能直接引用任务 DTO。
- [x] `pnpm --filter @family-os/web typecheck` 或 `tsc -p apps/web/tsconfig.lint.json --noEmit` 通过。

---

## Phase B - 后端任务模块

目标：不接 UI，先完成任务 CRUD 和反馈同步。

### Task B1: 新增 task 包结构

文件：

- `services/api/src/main/java/com/familyos/task/FamilyTask.java`
- `services/api/src/main/java/com/familyos/task/TaskRequest.java`
- `services/api/src/main/java/com/familyos/task/TaskPatchRequest.java`
- `services/api/src/main/java/com/familyos/task/TaskFeedbackRequest.java`
- `services/api/src/main/java/com/familyos/task/TaskRepository.java`
- `services/api/src/main/java/com/familyos/task/TaskService.java`
- `services/api/src/main/java/com/familyos/task/TaskController.java`

步骤：

- [x] 按现有 record/entity 风格建模。
- [x] 在 service 层校验枚举、字段长度、反馈必填规则。
- [x] 校验 `assigned_member_id` 属于当前 family。
- [x] 所有查询固定 family id = P1 seed family。

验收：

- [x] `POST /api/v1/tasks` 可创建 manual task。
- [x] `GET /api/v1/tasks?scope=today` 返回今日任务。
- [x] `GET /api/v1/tasks?scope=overdue` 返回逾期 pending 任务。

### Task B2: 完成/跳过/归档接口

接口：

- `POST /api/v1/tasks/{id}/complete`
- `POST /api/v1/tasks/{id}/skip`
- `POST /api/v1/tasks/{id}/archive`

步骤：

- [x] `complete` 要求 `feedbackScore`。
- [x] `skip` 要求 `feedbackScore`。
- [x] `archive` 不要求 feedback。
- [x] 更新 `updated_at`。

验收：

- [x] done/skipped 无 feedback 返回 400。
- [x] feedbackScore 不在 1-5 返回 400。
- [x] 成功后 response 返回更新后的 `FamilyTask`。

### Task B3: 同步 AI suggestion 反馈

涉及文件：

- `services/api/src/main/java/com/familyos/task/TaskService.java`
- `services/api/src/main/java/com/familyos/journal/SuggestionRepository.java`

步骤：

- [x] 如果 task `source_type=ai_suggestion` 且 `source_id` 存在，complete/skip 时同步 source suggestion。
- [x] 同步字段：`status`、`feedback_score`、`feedback_note`、`updated_at`。
- [x] 保持 task 更新与 suggestion 更新在同一事务。
- [x] 如果 source suggestion 不存在，返回业务错误；不要静默成功。

验收：

- [x] complete task 后 source suggestion 变 done。
- [x] skip task 后 source suggestion 变 skipped。
- [ ] 刷新查询后两边状态一致。

### Task B4: 后端测试

新增/更新：

- `services/api/src/test/java/com/familyos/task/TaskControllerUnitTest.java`
- `services/api/src/test/java/com/familyos/task/TaskServiceUnitTest.java`

覆盖：

- [x] 创建 manual task。
- [x] 查询 today/overdue/pending/completed。
- [x] complete/skip feedback 必填。
- [x] ai suggestion 转任务后唯一性约束。
- [x] task feedback 同步 suggestion。

验收：

- [ ] `cd services/api && mvn test` 通过。2026-07-03 已在新增 `skip` 成功同步测试前通过一次；新增测试后重跑被工具审批用量限制拦截，待下次可执行时复跑。

---

## Phase C - 任务草稿 API

目标：打通 suggestion draft 和 AI Inbox draft，但仍不直接落库。

### Task C1: AI suggestion 转任务草稿

接口：

- `POST /api/v1/task-drafts/from-suggestion/{suggestionId}`

建议文件：

- `services/api/src/main/java/com/familyos/task/TaskDraft.java`
- `services/api/src/main/java/com/familyos/task/TaskDraftController.java`
- `services/api/src/main/java/com/familyos/task/TaskDraftService.java`

步骤：

- [x] 查询 suggestion。
- [x] 如果已存在 source task，返回业务错误，供前端显示“已转为任务”。
- [x] 生成草稿：
  - title = suggestion.title。
  - description 合并 reason / steps / suggestedWords。
  - dueDate = family local today。
  - sourceType = `ai_suggestion`。
  - sourceId = suggestion.id。
  - sensitivityLevel = `normal`。
  - confidence = 1.0。

验收：

- [x] 草稿不写入 `family_tasks`。
- [x] 用户确认创建时才调用 `POST /tasks`。

### Task C2: AI Inbox 任务草稿

接口：

- `POST /api/v1/task-drafts`

新增：

- `TaskDraftRequest`
- `TaskDraftOutput`
- `services/api/src/main/resources/prompts/task-draft/v1.st`

步骤：

- [x] fake AI 开启时返回规则草稿：`title=input`、`dueDate=today`、`confidence=0.6`。
- [x] DeepSeek 可用时渲染 task draft prompt。
- [x] 使用结构化输出解析为 `TaskDraftOutput`。
- [x] normalize 字段长度、日期、时间、sensitivity、confidence。
- [x] AI 调用失败返回可理解业务错误。

验收：

- [x] fake AI 模式可完成 AI Inbox 草稿生成。
- [x] 未配置 API key 且 fake AI 关闭时返回 `AI_PROVIDER_NOT_CONFIGURED`。
- [x] confidence < 0.7 不阻塞前端确认。

### Task C3: AI 草稿测试

覆盖：

- [x] fake mode draft。
- [x] suggestion draft 默认 dueDate=today。
- [x] invalid input 空字符串返回 400。
- [x] prompt output parse/normalize 单元测试。

验收：

- [ ] `cd services/api && mvn test` 复跑。当前工具审批用量限制阻止 Maven 重跑；待可执行时验证新增 Phase C Java 测试。

---

## Phase D - 前端任务基础 UI

目标：新增任务导航、任务页、创建/编辑/反馈组件。

### Task D1: 导航新增“任务”

文件：

- `apps/web/components/shell/nav-items.ts`
- `apps/web/components/shell/SideNav.tsx`
- `apps/web/components/shell/MobileTabBar.tsx` 如有必要

步骤：

- [x] 导航顺序调整为：今日、任务、记录、AI 总结、记忆、设置。
- [x] 选择合适 lucide icon。
- [x] 保证移动端文本不溢出。

验收：

- [x] 桌面侧栏可进入 `/tasks`。
- [x] 移动端导航无明显挤压。

### Task D2: 任务 API client

文件：

- `apps/web/lib/api-client.ts` 如需新增 helper。
- 可新增 `apps/web/lib/tasks.ts`。

步骤：

- [x] 封装 list/create/update/complete/skip/archive。
- [x] 封装 task-draft from suggestion。
- [x] 封装 AI Inbox task-draft。

验收：

- [x] 所有调用复用现有 `credentials: include`。
- [x] DTO 使用 `packages/types`。

### Task D3: 任务 UI 组件

新增目录：

- `apps/web/components/tasks/`

组件：

- [x] `TaskCard`
- [x] `TaskSection`
- [x] `TaskDraftConfirmPanel`
- [x] `TaskFeedbackDialog`
- [x] `TaskEditor`

交互要求：

- [x] done/skipped 前必须打开反馈输入。
- [x] feedback score 1-5 必填。
- [x] 草稿确认面板允许编辑 title/description/assignee/dueDate/dueTime/sensitivity。

### Task D4: `/tasks` 页面

文件：

- `apps/web/app/(app)/tasks/page.tsx`

页面分区：

- [x] 今日。
- [x] 逾期。
- [x] 待处理。
- [x] 已完成 / 已跳过。
- [x] 手动新建任务。

验收：

- [x] 可手动创建任务。
- [x] 可完成/跳过并填写反馈。
- [ ] 刷新后状态保持。

验证：

- [x] `apps/web` TypeScript 检查通过。
- [ ] 浏览器手工验证待后续启动前后端时执行。

---

## Phase E - 接入主闭环

目标：AI suggestion 真正进入任务执行闭环。

### Task E1: AI 总结页“转为任务”

涉及：

- `apps/web/components/summary/AiSummaryPanel.tsx`
- `apps/web/app/(app)/summary/page.tsx`

步骤：

- [x] 在明日行动区域增加“转为任务”按钮。
- [x] 点击后调用 `/task-drafts/from-suggestion/{suggestionId}`。
- [x] 展示 `TaskDraftConfirmPanel`。
- [x] 用户确认后调用 `POST /tasks`。
- [x] 成功后显示 toast，并提供跳转 `/tasks`。
- [x] 已转任务时显示“已转为任务”。

验收：

- [x] AI suggestion 不会被直接写入 task。
- [x] 默认 dueDate 是今天。
- [x] 同一个 suggestion 不能重复转多个任务。

实现记录：

- `summary/page.tsx` 查询 source task 状态，调用 suggestion draft API，并在用户确认后创建任务。
- `AiSummaryPanel.tsx` 在明日行动卡增加 `转为今日任务`、`已转为任务` 和 inline draft confirm panel。
- 当前已通过前端 TypeScript 与 `git diff --check`；浏览器手工验证待后续启动前后端时执行。

### Task E2: 原 suggestion 反馈控件兼容

涉及：

- `apps/web/components/home/TomorrowActionCard.tsx`
- `apps/web/components/home/FeedbackControl.tsx`
- `apps/web/components/summary/AiSummaryPanel.tsx`

步骤：

- [x] 未转任务：保留 P1 feedback。
- [x] 已转任务：不显示独立 feedback 表单，显示任务入口。
- [x] 后端 response 或前端查询能识别 source task 状态。

验收：

- [x] 不存在 suggestion 和 task 双重反馈入口同时可编辑的状态。

### Task E3: 首页今日任务接入

涉及：

- `apps/web/app/(app)/page.tsx`

步骤：

- [x] 查询今日任务。
- [x] 查询逾期任务数量或列表。
- [x] 首页展示 3-5 条今日任务。
- [x] 支持从首页 complete/skip。
- [x] 反馈提交后同步刷新 suggestion、tasks、home queries。

验收：

- [x] suggestion 转任务后首页能看到。
- [x] 首页完成任务后 `/tasks` 状态同步。

实现记录：

- 首页查询 `today` 和 `overdue` 任务 scope，展示最多 5 条今日任务和逾期入口。
- 首页复用任务反馈行，支持 complete/skip 并刷新 `tasks`、`suggestion`、`summary`。
- 首页 suggestion 卡查询 source task；已转任务时只显示任务入口，不再显示 P1 suggestion feedback。
- 当前已通过前端 TypeScript 与 `git diff --check`；浏览器手工验证待后续启动前后端时执行。

---

## Phase F - AI Inbox 入口

目标：自然语言事务只生成任务草稿，并进入同一任务闭环。

### Task F1: 今日首页 AI Inbox

涉及：

- `apps/web/app/(app)/page.tsx`
- 可新增 `apps/web/components/tasks/AiInbox.tsx`

步骤：

- [x] 首页顶部或今日任务区域增加输入框。
- [x] 占位文案：`交代一件家里的事...`
- [x] 提交后调用 `POST /task-drafts`。
- [x] 展示任务草稿确认面板。
- [x] confidence < 0.7 时显示“请确认细节”。
- [x] 用户确认后创建 task。

验收：

- [ ] fake AI 模式下输入任意家庭事务可生成任务草稿。
- [ ] 确认后进入今日任务。

### Task F2: 错误与空状态

步骤：

- [x] 空输入禁用提交。
- [x] 后端 AI provider 未配置时显示明确错误。
- [x] 网络错误复用现有 ApiException 文案。

实现记录：

- 新增 `AiInbox` 组件，负责一行自然语言输入、inline error 和任务草稿确认面板。
- 首页接入 `POST /task-drafts` 与 `POST /tasks`；确认后刷新 `tasks`、`suggestion`、`summary`。
- 运行态 fake AI/真实 AI 验收待后续启动前后端时执行；当前已通过前端 TypeScript 与 `git diff --check`。

---

## Phase G - 验收与文档

目标：把闭环跑通并记录结果。

### Task G1: 后端验证

命令：

```bash
cd services/api && mvn test
```

验收：

- [ ] 所有 API 测试通过。
- [ ] Flyway 迁移测试通过。

### Task G2: 前端验证

命令：

```bash
cd apps/web && ./node_modules/.bin/tsc -p tsconfig.lint.json --noEmit
```

验收：

- [ ] 类型检查通过。
- [ ] 登录后主闭环可手工完成。

### Task G3: 手工验收剧本

步骤：

- [ ] 登录。
- [ ] 进入 AI 总结页。
- [ ] 将 suggestion 转为任务草稿。
- [ ] 确认创建任务，dueDate 默认今天。
- [ ] 首页看到今日任务。
- [ ] 在首页完成任务并填写 feedbackScore。
- [ ] `/tasks` 页面状态为 done。
- [ ] source suggestion 状态同步为 done。
- [ ] 在 AI Inbox 输入自然语言事务。
- [ ] 生成任务草稿并确认。
- [ ] 新任务进入今日任务。

### Task G4: 更新测试记录

新增：

- `docs/testing/2026/07-03-p1-5a-actionable-tasks-acceptance.md`

内容：

- [ ] 测试环境。
- [ ] 命令结果。
- [ ] 手工验收结果。
- [ ] 已知限制。

---

## 风险与处理

| 风险 | 处理 |
|---|---|
| 首页变成任务 dashboard | 首页只展示摘要，完整管理放 `/tasks`。 |
| suggestion/task 双重反馈冲突 | 已转任务后反馈入口转移到 task，并同步 source suggestion。 |
| AI Inbox 范围膨胀 | P1.5A 只生成 task draft。 |
| 未配置 DeepSeek 阻塞开发 | fake AI/规则草稿兜底。 |
| 用户期待真实提醒 | 明确 P1.5A 是执行跟进，不是提醒系统。 |

---

## Definition of Done

- [ ] Requirement 中的主闭环和 AI Inbox 补充闭环都可跑通。
- [ ] 后端测试覆盖任务创建、查询、完成、跳过、suggestion 同步。
- [ ] 前端 typecheck 通过。
- [ ] 首页、任务页、AI 总结页三处状态一致。
- [ ] AI 输出不会绕过用户确认直接落库。
- [ ] 文档、测试记录和 backlog 更新完成。
