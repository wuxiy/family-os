# FamilyOS P1.5A Actionable Tasks - AI 建议任务化闭环

> 日期：2026-07-03
> 状态：Implemented; superseded as the active slice by P1.5B-E
> 上游：`docs/requirements/2026-07-02-p1-5-family-ai-copilot.md`
> 关系：本需求是 P1.5 Family AI Copilot 的第一条可执行薄片，优先级高于 P1.5 草稿中的 events / lists / meal plan / routine 范围。

---

## 0. 结论

P1.5A 的主线不是做完整家庭事务平台，而是先验证一个最小闭环：

```text
AI suggestion -> 转为任务草稿 -> 用户确认 -> 今日/任务页跟进 -> done/skipped 反馈 -> 同步回 AI suggestion
```

补充入口：

```text
AI Inbox 自然语言输入 -> 任务草稿 -> 用户确认 -> 今日/任务页跟进
```

产品判断：

- P1 的 AI 建议如果不能进入执行和反馈，就会停留在“好建议”而不是“家庭行动系统”。
- P1.5A 只把任务打穿，不做日程、清单、餐食计划、真实提醒和外部同步。
- 任务不是提醒系统，而是执行跟进系统。

---

## 1. 锁定决策

1. **主闭环选 AI suggestion 任务化**：P1.5A 优先把 P1 的明日行动变成可执行任务。
2. **AI Inbox 只生成任务草稿**：自然语言入口可做，但本阶段只产出 task draft，不产出 event/list/meal plan/routine。
3. **不做真实提醒**：不做系统通知、浏览器后台提醒、PWA push、循环提醒、日历同步。
4. **新增独立任务页**：主导航新增“任务”，放在“今日”和“记录”之间；首页只展示任务跟进摘要。
5. **所有 AI 结果先确认**：AI suggestion 转任务、AI Inbox 生成任务，都先进入可编辑草稿，用户确认后才写入 `family_tasks`。
6. **AI suggestion 转任务默认 due_date = 今天**：用户可在确认面板编辑日期。
7. **转成任务后的反馈以 task 为主**：任务完成/跳过的反馈同步回 source `ai_suggestions`。
8. **允许 fake/规则兜底**：`FAMILYOS_AI_FAKE_RESPONSE_ENABLED=true` 时，AI Inbox 返回规则草稿；真实 DeepSeek 场景仍是最终验收目标。

---

## 2. 范围

### 2.1 本阶段做

- 新增 `family_tasks` 数据模型。
- 新增任务 API：创建、查询、更新、完成、跳过、归档。
- 新增任务草稿 API：
  - 从 AI suggestion 生成任务草稿。
  - 从 AI Inbox 自然语言生成任务草稿。
- 新增 `/tasks` 页面。
- 今日首页展示：
  - 今日任务。
  - 逾期任务。
  - 待确认任务草稿入口或状态。
- AI 总结页在明日行动旁增加“转为任务”。
- 任务完成/跳过时要求 1-5 分反馈。
- 如果任务来源是 `ai_suggestion`，反馈同步回原 suggestion。

### 2.2 本阶段不做

- 系统通知、定时提醒、浏览器后台提醒。
- 日程 `events`。
- 清单 `family_lists` / `family_list_items`。
- 餐食计划、购物清单、routine。
- 多轮 AI 对话。
- 多用户协作、家庭成员登录和通知。
- Google Calendar / Apple Calendar / `.ics` 同步。
- 外部消息入口，例如 WeChat / WhatsApp / iMessage。

---

## 3. 用户场景

### 3.1 AI 建议转任务

1. 用户在 AI 总结页看到某日 AI suggestion。
2. 用户点击“转为任务”。
3. 系统生成任务草稿：
   - title 来自 suggestion title。
   - description 来自 reason / steps / suggestedWords。
   - due_date 默认为今天。
   - source_type = `ai_suggestion`。
   - source_id = suggestion id。
4. 用户编辑草稿并确认。
5. 任务出现在 `/tasks` 和首页今日任务。
6. 用户完成或跳过任务。
7. 系统要求填写 1-5 分有用度。
8. 任务反馈同步回原 AI suggestion。

### 3.2 AI Inbox 生成任务

1. 用户在今日首页输入自然语言，例如：

```text
今天晚上 8 点开始孩子睡前流程
```

2. 系统返回任务草稿。
3. 如果 confidence < 0.7，前端提示“请确认细节”。
4. 用户编辑并确认。
5. 任务进入同一套任务跟进闭环。

### 3.3 手动任务

用户可在 `/tasks` 手动创建任务。手动任务不需要 AI draft，但仍使用相同任务模型和完成/跳过反馈规则。

---

## 4. 信息架构

主导航调整为：

```text
今日
任务
记录
AI 总结
记忆
设置
```

### 4.1 今日首页

首页负责“今天要跟进什么”，不负责完整任务管理。

首页展示：

- 今日最重要的一件事。
- 今日任务，最多 3-5 条。
- 逾期任务提示。
- 待确认任务草稿提示。
- 查看全部任务入口。

### 4.2 任务页 `/tasks`

任务页负责完整管理。

最小分区：

- 今日。
- 逾期。
- 待处理。
- 已完成 / 已跳过。
- 手动新建任务。
- 任务详情编辑、完成、跳过、归档。

### 4.3 AI 总结页

在明日行动区域新增“转为任务”。

规则：

- 未转任务：显示“转为任务”。
- 已转任务：显示“已转为任务”，并提供跳转到任务详情或任务列表的入口。
- 已转任务后，不再在原 suggestion 卡片展示独立反馈控件；反馈应在任务上完成。

---

## 5. 数据模型

新增 `family_tasks`。

```text
id
family_id
title
description nullable
assigned_member_id nullable
due_date nullable
due_time nullable
status: pending | done | skipped | archived
source_type: ai_suggestion | ai_inbox | manual
source_id nullable
sensitivity_level: normal | private | sensitive
feedback_score nullable
feedback_note nullable
created_at
updated_at
```

约束：

- `title` 必填，建议最大 120 字。
- `description` 最大 2000 字。
- `status in ('done', 'skipped')` 时 `feedback_score` 必填。
- `feedback_score` 范围 1-5。
- `source_type='ai_suggestion' and source_id is not null` 时，同一 family 下最多创建一个任务。
- `assigned_member_id` 如果存在，必须属于同一 family。

不新增 `task_drafts` 表。任务草稿是前端确认态和 API 响应，不持久化。

---

## 6. API 需求

### 6.1 任务 API

```text
POST /api/v1/tasks
GET  /api/v1/tasks?status=&date=&scope=
GET  /api/v1/tasks/{id}
PATCH /api/v1/tasks/{id}
POST /api/v1/tasks/{id}/complete
POST /api/v1/tasks/{id}/skip
POST /api/v1/tasks/{id}/archive
```

`scope` 可选值：

```text
today | overdue | pending | completed
```

### 6.2 任务草稿 API

```text
POST /api/v1/task-drafts/from-suggestion/{suggestionId}
POST /api/v1/task-drafts
```

`POST /api/v1/task-drafts` request：

```json
{
  "input": "今天晚上 8 点开始孩子睡前流程"
}
```

response：

```json
{
  "title": "开始孩子睡前流程",
  "description": "提前收玩具，减少睡前拉扯。",
  "dueDate": "2026-07-03",
  "dueTime": "20:00",
  "assignedMemberId": null,
  "sensitivityLevel": "normal",
  "confidence": 0.82,
  "clarificationQuestion": null
}
```

规则：

- fake AI 开启时：返回规则草稿，`title=input`，`dueDate=today`，`confidence=0.6`。
- DeepSeek 可用时：返回结构化 `TaskDraftOutput`。
- `confidence < 0.7` 时，前端提示用户确认细节，但不阻止确认。
- 不做多轮追问；`clarificationQuestion` 只是提示用户补充或编辑字段。

---

## 7. 反馈同步

任务来源为 `ai_suggestion` 时：

### 7.1 完成任务

用户提交：

```text
status = done
feedback_score = 1-5
feedback_note optional
```

系统同步：

- `family_tasks.status = done`
- `family_tasks.feedback_score = score`
- `family_tasks.feedback_note = note`
- `ai_suggestions.status = done`
- `ai_suggestions.feedback_score = score`
- `ai_suggestions.feedback_note = note`

### 7.2 跳过任务

用户提交：

```text
status = skipped
feedback_score = 1-5
feedback_note optional
```

系统同步：

- `family_tasks.status = skipped`
- `ai_suggestions.status = skipped`
- feedback 同步规则同上。

### 7.3 未转任务的兼容路径

如果 suggestion 没有转任务，P1 的原 suggestion 反馈入口仍可使用。

---

## 8. AI 行为

P1.5A 只要求 AI 做任务草稿解析，不做计划编排。

DeepSeek prompt 输入应包含：

- 用户输入。
- family profile。
- members。
- family local date。
- 最近 7 天 journal 摘要，字符窗口即可。
- 已确认 family memories，字符窗口即可。

输出为结构化 `TaskDraftOutput`。

风险限制：

- 健康、心理、冲突风险场景只生成提醒和关注动作，不做诊断结论。
- 时间不明确时可返回低 confidence 和 clarificationQuestion。
- AI 输出不直接落库。

---

## 9. 验收标准

### 9.1 主闭环

- 用户登录。
- AI 总结页展示 AI suggestion。
- 用户点击“转为任务”。
- 出现任务草稿确认面板。
- due_date 默认今天。
- 用户可编辑标题、描述、负责人、日期、时间、敏感度。
- 用户确认后任务进入 `/tasks`。
- 今日首页展示该任务。
- 用户标记 `done` 并填写 1-5 分反馈。
- 刷新页面后任务仍为 done。
- source `ai_suggestion` 同步为 done，feedback_score 同步。

### 9.2 AI Inbox

- 今日首页展示 AI Inbox 输入框。
- 用户输入一句自然语言家庭事务。
- 系统返回任务草稿。
- fake AI 开启时也能返回可确认草稿。
- 用户确认后任务进入同一任务闭环。

### 9.3 非目标验证

- 不出现系统通知权限请求。
- 不出现日程、清单、餐食计划入口。
- 不允许 AI 生成结果绕过用户确认直接写入任务。

---

## 10. 后续阶段

P1.5A 验证通过后，再考虑：

- P1.5B：events / calendar。
- P1.5C：lists / checklist。
- P1.5D：meal plan / shopping list。
- P2：真实提醒、PWA/mobile、外部同步。
