# FamilyOS P1.5 Family AI Copilot - 下一阶段功能规划

> 日期：2026-07-02
> 状态：Draft
> 上游：`docs/design/product-plan.md`、`docs/architecture/system-baseline.md`、`docs/design/app-overview.md`、`docs/requirements/2026-06-18-p1-mvp-loop-design.md`
> 参考产品：Nori（https://heynori.com/）

---

## 2026-07-03 范围收敛说明

本文件保留为 P1.5 Family AI Copilot 的上位草稿。实际下一步执行已收敛为 P1.5A：

> AI suggestion -> 可执行任务 -> 首页/任务页跟进 -> done/skipped 反馈同步。

执行级需求见 `docs/requirements/2026-07-03-p1-5a-actionable-tasks.md`。P1.5A 暂不实现 events、lists、meal plan、routine、真实提醒或日历同步。

---

## 0. 结论

P1 已跑通「记录 -> AI 总结 -> 明日行动 -> 记忆候选」闭环。下一阶段不应直接跳到多 Agent、移动 App 或大而全 dashboard，而应把 P1 的「明日一个行动」升级为可管理、可确认、可复盘的家庭事务执行层。

P1.5 的一句话目标：

> 从「AI 给出一个建议」升级为「用户用自然语言交代家庭事务，AI 生成可确认的任务、日程、清单、餐食计划，并在今日家庭中持续跟进」。

P1.5 的产品定位：

```text
FamilyOS = 家庭记忆 + 家庭教练 + 家庭事务协调器
```

P1.5 必做：

1. AI Inbox：自然语言捕捉家庭事务，生成待确认行动草稿。
2. 家庭任务与日程：把 AI 建议、用户交代、每日记录中的「要做」落成结构化对象。
3. 今日家庭计划：把任务、日程、明日行动、记忆候选统一展示。
4. 轻量家庭清单：购物、出门准备、体检材料、亲子活动准备。
5. 家庭偏好与记忆上下文：让 AI 规划时知道家庭成员、孩子阶段、饮食偏好、常见安排。

P1.5 明确不做：

1. 不做 WhatsApp / WeChat / iMessage 等外部消息入口。
2. 不做外部订座、订票、购物下单等真实世界自动执行。
3. 不做完整多 Agent 编排。
4. 不做多家庭、多成员复杂权限。
5. 不做原生移动端。
6. 不把 AI 输出直接落库执行，所有新增任务、日程、清单必须先经用户确认。

---

## 1. Nori 参考洞察

Nori 官网的公开定位是「Make family life easier with AI」，核心不是单点工具，而是把家庭生活中的日程、任务、餐食、购物和计划整合成一个 AI 入口。

参考网页：

1. Nori Home：https://heynori.com/
2. Nori Pricing：https://heynori.com/pricing
3. Nori Tools：https://heynori.com/tools

| Nori 公开信号 | 产品洞察 | FamilyOS 转化 |
|---|---|---|
| 主张让 AI 简化家庭生活 | 用户买的不是日历或待办，而是少操心、少遗漏、少临场沟通 | P1.5 从「家庭成长记录」扩展为「家庭事务协调」 |
| 通过自然语言让 AI 选择合适工具 | 入口应是「交代一句话」，而不是先选择任务/日程/清单类型 | 新增 AI Inbox / Command Bar，由 AI 识别意图并生成草稿 |
| 覆盖 calendar、tasks、recipes、meal plans、shopping list | 家庭事务高频对象很稳定：日程、任务、餐食、购物、例行事项 | P1.5 先做 tasks / events / lists / meal plan 的最小版本 |
| 付费能力强调 multi-step plans、birthdays、trips、routines | 家庭 AI 的价值在于跨步骤计划，不是单条回答 | P1.5 支持「计划草稿」，一次生成 event + tasks + checklist |
| 强调学习家庭口味、日程和饮食限制 | AI 需要家庭偏好与长期记忆，否则规划质量无法稳定提升 | 引入 preference/profile/retrieved memories 作为 Copilot 上下文 |
| 支持文本和语音快速增删改 | 家庭场景需要低摩擦输入 | 本阶段先做 Web/PWA 文本入口，语音留到移动端阶段 |

需要注意：FamilyOS 不应照搬 Nori 的视觉或商业包装。Nori 更偏「家庭事务工具平台」，FamilyOS 的差异是「家庭成长、记忆、关系和传承」。P1.5 的正确方向是吸收 Nori 的操作系统思路，而不是把 FamilyOS 改成普通家庭日历。

---

## 2. P1.5 核心用户问题

P1 解决的是：

> 今天记录了什么？AI 明天建议做什么？哪些内容值得留下？

P1.5 解决的是：

> 家里接下来要做什么？谁负责？什么时候提醒？需要准备什么？这些安排是否考虑了家庭长期上下文？

典型场景：

1. 「奶奶周五体检，提前一天提醒我带医保卡和检查单。」
2. 「周末想带孩子去户外玩，帮我安排一个不太累的计划。」
3. 「这周晚饭尽量清淡，孩子最近不太爱吃青菜，帮我排一下。」
4. 「明天睡前流程我来负责，提醒我 8 点开始收玩具。」
5. 「这几天孩子睡不好，把近期记录看一下，给一个今晚能执行的办法。」
6. 「下周妈妈生日，帮我列准备事项，不要太复杂。」

这些场景共同点：

1. 输入是自然语言，不是表单。
2. 输出不是一段聊天回复，而是结构化行动。
3. AI 可以建议，但不能越过用户确认。
4. 行动要能回到今日家庭首页持续跟进。

---

## 3. 产品范围

### 3.1 AI Inbox

新增一个低摩擦输入入口：

```text
今日家庭顶部 Command Bar
占位文案：交代一件家里的事...
```

用户输入后，后端调用 DeepSeek 生成 `ActionDraftOutput`。前端展示草稿确认面板，用户可编辑、确认或丢弃。

支持识别的草稿类型：

```text
task          家庭任务
event         家庭日程
list          家庭清单
list_item     清单项
routine       例行事项
meal_plan     餐食计划
memory        记忆候选
question      信息不足时的追问
```

P1.5 只要求前 4 类稳定可用；`routine` 和 `meal_plan` 可先作为 beta。

确认原则：

1. `confidence < 0.7` 时不自动生成对象，只展示追问或建议用户编辑。
2. 时间不明确时必须追问，例如「周末」需要落到具体日期或日期范围。
3. 涉及健康、心理、冲突风险时，只生成提醒和关注动作，不给诊断结论。
4. AI 只能生成草稿；新增、修改、删除业务对象必须用户点击确认。

### 3.2 家庭任务

新增任务对象，承接三类来源：

1. 用户在 AI Inbox 中交代的任务。
2. AI 总结中的「明日行动」转任务。
3. 记录内容中被 AI 识别出的待办。

任务字段最小集：

```text
id
family_id
title
description
assigned_member_id nullable
due_date nullable
due_time nullable
status: pending | done | skipped | archived
source_type: manual | ai_inbox | daily_summary | journal_extract
source_id nullable
sensitivity_level
created_at
updated_at
```

P1.5 不做复杂项目管理，不做优先级矩阵，不做子任务树。家庭任务的核心是「不丢、可确认、可反馈」。

### 3.3 家庭日程

新增最小 event 对象：

```text
id
family_id
title
description
start_at
end_at nullable
all_day boolean
location nullable
involved_member_ids
source_type
source_id nullable
sensitivity_level
created_at
updated_at
```

P1.5 只做 FamilyOS 内部日程，不做 Google Calendar / Apple Calendar 双向同步。可选做 `.ics` 导出作为低成本外部同步。

### 3.4 家庭清单

清单用于购物、出门准备、体检材料、生日准备、旅行准备。

最小模型：

```text
family_lists
- id
- family_id
- title
- list_type: shopping | packing | medical | activity | other
- status: active | completed | archived
- source_type
- source_id nullable
- created_at
- updated_at

family_list_items
- id
- list_id
- content
- checked
- quantity nullable
- note nullable
- created_at
- updated_at
```

清单不进入复杂库存管理。购物清单只是下一步餐食计划和家庭准备事项的承载对象。

### 3.5 今日家庭计划

首页从 P1 的「明日行动中心」升级为「今日家庭计划」：

```text
今日最重要的一件事
今日任务
今日日程
待确认草稿
待确认记忆
最近记录
```

视觉上仍保持安静工作台，不做满屏 dashboard 卡片堆叠。第一视觉焦点仍是「今天最重要的一件事」，但它可以来自：

1. 昨日 AI suggestion。
2. 今日最高相关 task。
3. 今日最早 event。
4. 用户手动置顶。

### 3.6 家庭偏好与记忆上下文

P1 的记忆只做候选确认。P1.5 需要让 AI 在规划任务、餐食、活动时读取最小上下文。

上下文优先级：

1. 家庭成员档案。
2. 近期 7 天 journal。
3. 已确认 family memories。
4. 用户显式保存的 family preferences。
5. 任务和日程历史反馈。

新增 `family_preferences`：

```text
id
family_id
member_id nullable
category: food | schedule | parenting | elder_care | relationship | other
content
sensitivity_level
source_type: manual | memory | ai_inbox
source_id nullable
created_at
updated_at
```

RAG 策略：

1. P1.5A/B 不阻塞在 pgvector 上，先用家庭档案 + 近期 journal + 已确认 memories 的字符窗口。
2. P1.5C 再引入 `memory_chunks` / `memory_embeddings` / pgvector。
3. embedding provider 单独抽象，不强绑 DeepSeek；DeepSeek 继续作为 chat provider 优先。

---

## 4. 前端信息架构

P1.5 建议新增一个一级页面，并调整一个页面命名：

```text
今日家庭
记录今天
AI 总结
家庭计划        # 新增
记忆            # 原「记忆候选」，扩展为候选 + 已保存 + 搜索
设置
```

移动端底部导航最多 5 项，因此移动端建议：

```text
今日
记录
计划
记忆
设置
```

移动端不单独展示「AI 总结」为底部导航项，可从「今日」和「记录」进入。

关键组件：

```text
AiCommandBar
ActionDraftSheet
ActionDraftCard
TodayPlanPanel
TaskList
EventList
FamilyListPanel
MealPlanPreview
MemorySearchPanel
PreferenceEditor
```

设计约束：

1. 不复制 Nori 的营销式视觉；继续沿用 FamilyOS 安静、克制、可信的工作台风格。
2. Command Bar 是输入入口，不是聊天页；输出必须结构化为草稿和行动。
3. 草稿确认面板中，确认、编辑、丢弃三个动作必须清楚。
4. 任务、日程、清单使用图标和紧凑布局，避免卡片套卡片。
5. AI 生成内容必须标明来源和可编辑状态。

---

## 5. 后端架构

P1.5 继续使用 modular monolith，不引入微服务。

新增模块：

```text
services/api/src/main/java/com/familyos
├── action              # task / event / list / routine
├── copilot             # AI Inbox、意图识别、行动草稿
└── preference          # 家庭偏好
```

AI 层保持简单：

```text
CopilotService
  createActionDraft(familyId, input)
  applyActionDraft(familyId, draftId)
  rejectActionDraft(familyId, draftId)

ContextAssembler
  assembleActionContext(familyId, inputDate)

ActionDraftNormalizer
  validate dates, confidence, permissions, sensitivity
```

不建议 P1.5 立即使用多 Agent。原因：

1. 当前家庭规模单 owner，任务复杂度还不需要编排框架。
2. 核心风险是 AI 输出是否可靠、是否可编辑、是否能落到行动对象。
3. 先用一个 `CopilotService` 做稳定结构化输出，后续再拆 Child / Elder / Relationship Agent。

当出现以下条件时，再升级到多 Agent：

1. 同一输入需要并行调用多个专门能力。
2. Action Draft 需要跨多轮推理和工具调用。
3. 需要独立记忆检索、风险识别、计划拆解、日历冲突检测。

---

## 6. API 草案

```text
POST   /api/v1/copilot/action-drafts
GET    /api/v1/copilot/action-drafts?status=pending
GET    /api/v1/copilot/action-drafts/{id}
POST   /api/v1/copilot/action-drafts/{id}/apply
POST   /api/v1/copilot/action-drafts/{id}/reject

GET    /api/v1/today-plan?date=YYYY-MM-DD

GET    /api/v1/tasks?date=YYYY-MM-DD
POST   /api/v1/tasks
PATCH  /api/v1/tasks/{id}

GET    /api/v1/events?from=YYYY-MM-DD&to=YYYY-MM-DD
POST   /api/v1/events
PATCH  /api/v1/events/{id}

GET    /api/v1/lists?status=active
POST   /api/v1/lists
PATCH  /api/v1/lists/{id}
PATCH  /api/v1/lists/{listId}/items/{itemId}

GET    /api/v1/preferences
POST   /api/v1/preferences
PATCH  /api/v1/preferences/{id}
```

`POST /copilot/action-drafts` 请求：

```json
{
  "input": "奶奶周五体检，提前一天提醒我带医保卡和检查单",
  "inputDate": "2026-07-02",
  "sensitivityLevel": "normal",
  "aiAllowed": true
}
```

响应：

```json
{
  "id": 12,
  "status": "pending",
  "summary": "已识别为一次体检日程和一条提前准备任务。",
  "actions": [
    {
      "type": "event",
      "title": "奶奶体检",
      "startAt": "2026-07-03T09:00:00+08:00",
      "confidence": 0.62,
      "needsUserEdit": true
    },
    {
      "type": "task",
      "title": "准备医保卡和检查单",
      "dueDate": "2026-07-02",
      "confidence": 0.88,
      "needsUserEdit": false
    }
  ],
  "questions": [
    "体检具体是周五几点？"
  ]
}
```

如果关键字段不明确，允许生成 pending draft，但不允许一键 apply，必须先补齐。

---

## 7. 数据库迁移建议

建议新增 `V2__p1_5_action_copilot.sql`，包含：

```text
ai_action_drafts
family_tasks
family_events
family_lists
family_list_items
family_preferences
```

`ai_action_drafts`：

```text
id
family_id
input_text
input_date
draft_json JSONB
status: pending | applied | rejected
model_provider
model_name
prompt_version
sensitivity_level
created_at
updated_at
```

后续 P1.5C 再追加：

```text
memory_chunks
memory_embeddings
```

迁移原则：

1. 不改 P1 已有表的语义。
2. `ai_suggestions` 可以通过 `source_type=daily_summary` 转为 `family_tasks`，但不做强制历史迁移。
3. 新对象必须带 `source_type/source_id`，保证可审计。
4. 所有 AI 草稿保留原始 input 和 prompt/model 信息，便于校准。

---

## 8. AI Prompt 与结构化输出

新增 prompt：

```text
services/api/src/main/resources/prompts/action-draft/
  v1.st
```

输出 record：

```java
public record ActionDraftOutput(
    String summary,
    List<DraftAction> actions,
    List<String> questions,
    List<RiskFlag> riskFlags
) {
  record DraftAction(
      String type,
      String title,
      String description,
      String date,
      String time,
      List<String> members,
      List<String> listItems,
      double confidence,
      boolean needsUserEdit,
      String reason
  ) {}
}
```

Prompt 必须包含：

1. 今天日期和家庭时区。
2. 家庭成员档案。
3. 最近 7 天 journal 摘要。
4. 已确认 memories / preferences 的有限上下文。
5. 输出 schema。
6. 安全边界。
7. 禁止直接执行外部操作。

安全边界沿用 P1：

1. 不做医疗诊断。
2. 不做心理诊断。
3. 不鼓励控制、监视、操纵家庭成员。
4. 儿童、老人、高压冲突只做关注提醒和专业求助建议。
5. 输出必须是 JSON，不得加自然语言前言。

---

## 9. 实施里程碑

### Phase A：Action 数据底座

交付：

1. Flyway V2：任务、日程、清单、草稿、偏好表。
2. Java domain/application/repository/controller。
3. `packages/types` DTO。
4. 单元测试覆盖任务状态、日期、来源审计、家庭隔离。

验收：

1. 可手动创建/编辑/完成 task。
2. 可手动创建/编辑 event。
3. 可创建清单并勾选 item。
4. 首页可读取 today plan。

### Phase B：前端家庭计划页

交付：

1. 新增 `/plan`。
2. 今日家庭首页接入 `TodayPlanPanel`。
3. 任务、日程、清单最小交互闭环。
4. 移动端底部导航调整。

验收：

1. 375px 和 1280px 断点可用。
2. 首页主焦点仍清晰。
3. 不出现卡片套卡片和文本溢出。

### Phase C：AI Inbox 与草稿确认

交付：

1. `CopilotService.createActionDraft`。
2. DeepSeek prompt `action-draft/v1.st`。
3. `ActionDraftSheet` 草稿确认面板。
4. apply/reject API。

验收：

1. 输入「奶奶周五体检，提前一天提醒我带医保卡」能生成 event + task 草稿。
2. 输入「这周晚饭清淡一点」能生成 meal/list beta 草稿或追问。
3. 时间不明确时不会直接 apply。
4. 用户确认后对象进入 today plan。

### Phase D：上下文增强

交付：

1. `family_preferences` 管理。
2. Copilot prompt 引入 preferences。
3. 最近 journal / memory context assembler。
4. 可选：memory search 页面从「候选」升级为「记忆」。

验收：

1. 餐食计划能避开已记录的饮食偏好。
2. 育儿建议能引用孩子当前阶段和近期记录。
3. AI 输出能说明使用了哪些上下文类别，而不是暴露完整隐私原文。

### Phase E：P1.5 验收与校准

交付：

1. Smoke 脚本覆盖 action draft -> apply -> today plan。
2. Fake AI 响应覆盖 event/task/list。
3. 真实 DeepSeek 手动校准 10 条家庭样例。
4. P1.5 验收文档。

验收：

1. `CI=true pnpm verify` 通过。
2. Docker 不作为本阶段自动验收前提，按用户当前策略手动验证。
3. 至少 10 条真实家庭输入中，7 条能无需重写即可编辑确认。

---

## 10. 成功标准

产品成功标准：

1. 每天记录后，至少有一个行动能自然进入 today plan。
2. 用户能用一句话创建任务/日程/清单，而不是先找入口。
3. 家庭计划页能回答「今天要做什么、准备什么、哪些东西别忘」。
4. AI 输出不再停留在建议，而能变成可确认的执行对象。
5. 家庭记忆和偏好开始影响计划质量。

技术成功标准：

1. AI 输出全结构化，可测试、可回放、可校准。
2. 任何 AI 生成对象都有来源和确认记录。
3. P1 表结构和闭环不被破坏。
4. 新模块仍是 modular monolith，无异步队列和多 Agent 依赖。
5. DeepSeek 仍是默认 chat provider，云模型许可继续显式可见。

---

## 11. 需要确认的产品决策

建议默认决策如下：

1. P1.5 先做内部日程，不做 Google/Apple Calendar 双向同步。
2. P1.5 先做 Web/PWA 文本输入，不做语音输入。
3. 餐食计划作为 beta，优先级低于 task/event/list。
4. 记忆检索先做 lightweight context，pgvector 放在 P1.5C，不阻塞 AI Inbox。
5. AI 草稿必须人工确认，不做自动执行。

如果要调整优先级，最可能的分叉是：

```text
路线 A：任务/日程优先
适合目标：先把家庭事务不遗漏做扎实。

路线 B：餐食/购物优先
适合目标：更贴近 Nori 的家庭生活效率场景。

路线 C：记忆/RAG 优先
适合目标：强化 FamilyOS 的长期差异化，但短期体感不如行动层明显。
```

推荐路线 A。原因是 FamilyOS 当前已有「明日行动」，任务/日程是最自然的下一步，技术风险低，用户体感直接，也能为后续餐食、购物、例行事项提供统一承载。
