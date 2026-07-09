# FamilyOS P1.5C 小小少年 - 规则实验循环与关键事实面板

> 日期：2026-07-08
> 状态：Accepted and implemented
> 上游：`docs/requirements/2026-07-07-p1-5b-child-rule-building.md`
> 关系：本需求不扩展新的育儿议题，而是把 P1.5B 的规则复盘升级为可连续迭代的规则实验循环。

---

## 0. 结论

P1.5C 的唯一核心目标：

```text
把“小小少年规则建立”从一次性 AI 复盘，升级为 7 天可观察、可调整、可反馈的规则实验循环。
```

下一阶段不优先做睡眠、饮食、屏幕时间、家庭协作、通知提醒或移动端。继续聚焦 2 岁孩子规则建立，强化两个真实使用场景：

1. 晚上复盘时，30 秒内看到关键事实、近期模式和 AI 的原因分析。
2. 第二天计划时，看到当前规则实验、今日只做一个行动，并能把结果反馈回系统。

成功标准不是“AI 看起来更聪明”，而是用户在育儿讨论和次日计划时能快速回答：

- 最近几次卡在哪里？
- 哪个家长处理方式有效？
- 昨天行动有没有用？
- 明天应该继续、调整，还是暂停这个做法？

---

## 1. 锁定决策

1. **继续只做规则建立**：不横向扩展到更多育儿主题。
2. **以规则实验为中心**：每个 active topic 可有一个当前实验，记录当前假设、做法、成功信号和周期。
3. **AI 给决策支持，不做诊断**：AI 输出原因分析、有效做法、调整建议和 next action，不输出医学或心理诊断。
4. **自然语言快速记录可以进入 AI 结构化草稿**：草稿必须由用户确认后才保存为 child entry / journal。
5. **任务反馈必须回流到复盘上下文**：done/skipped 和反馈分数是下一次 review 的重要输入。
6. **所有 AI 产物仍是草稿**：规则实验、任务、记忆候选都不能自动落库为最终状态。
7. **不做提醒打扰**：只在首页和 `/child` 展示主动提示，不做系统通知、Push 或家庭协作。

---

## 2. 范围

### 2.1 本阶段做

- 当前规则实验卡片：
  - 当前假设。
  - 正在尝试的做法。
  - 成功信号。
  - 起止日期和状态。
- 关键事实面板：
  - 最近 7 天同规则议题记录。
  - 最近任务反馈。
  - 哪些做法有效 / 无效。
  - 重复出现的卡点。
- 自然语言快速记录：
  - 用户输入一段自然语言。
  - AI 生成结构化 child entry 草稿。
  - 用户编辑确认后保存。
- 规则复盘升级：
  - 基于当前实验、近期记录、任务反馈和成长记忆。
  - 输出 `continue | adjust | pause` 决策建议。
  - 输出一个明日行动草稿。
- 首页小小少年区域升级：
  - 当前实验。
  - 今日建议行动。
  - 晚上是否建议复盘。

### 2.2 本阶段不做

- 不做新的育儿议题扩展。
- 不做青少年心理健康。
- 不做心理诊断、医学诊断、治疗建议。
- 不做通知提醒、Push、后台定时任务。
- 不做多人协作、家庭成员账号、权限协同。
- 不做照片、语音、视频输入。
- 不做 pgvector、embedding、复杂 RAG。
- 不做外部育儿资料库或联网问答。
- 不做完整日历、清单、餐食计划。

---

## 3. 用户场景

### 3.1 晚上 3 分钟快速记录

1. 用户进入 `/child`。
2. 看到当前实验，例如“睡前提前 10 分钟预告最后一本”。
3. 在快速记录框输入：

```text
今晚读完第二本后还是哭了，但给他选择自己关灯以后，大概 2 分钟就好了。
```

4. AI 生成结构化草稿：
   - 场景：读完第二本绘本后关灯。
   - 孩子反应：哭闹约 2 分钟。
   - 家长处理：给出自己关灯的选择。
   - 结果：较快平复。
5. 用户确认保存。

### 3.2 晚上复盘当前实验

1. 用户点击“复盘当前实验”。
2. 系统展示关键事实：
   - 最近 3 次睡前规则都卡在活动切换。
   - 给两个选择的处理方式连续 2 次有效。
   - 昨日任务反馈为 done / 4 分。
3. AI 输出：
   - 可能原因。
   - 有效做法。
   - 需要调整。
   - 决策建议：continue / adjust / pause。
   - 明天一个行动。

### 3.3 第二天计划

1. 用户打开首页。
2. 小小少年区域显示：

```text
当前实验：睡前提前 10 分钟预告最后一本
今日只做一个行动：第二本开始前提醒这是最后一本
```

3. 用户确认任务或查看详情。
4. 当天完成或跳过任务后，反馈进入下一次复盘。

---

## 4. 数据模型草案

### 4.1 `child_rule_experiments`

```text
id
family_id
topic_id
title
hypothesis
strategy_steps jsonb
success_signal
start_date
end_date nullable
status: active | completed | paused | archived
created_from_review_id nullable
created_at
updated_at
```

规则：

- 同一 topic 同一时间最多一个 active experiment。
- experiment 必须属于同 family 的 active child topic。
- AI 可以生成 experiment 草稿，但用户确认后才保存。

### 4.2 `child_rule_reviews` 扩展

可选扩展字段：

```text
experiment_id nullable
decision: continue | adjust | pause nullable
decision_reason nullable
```

规则：

- review 可以不关联 experiment，兼容 P1.5B。
- 如果关联 experiment，prompt 必须包含 experiment、recent entries 和 task feedback。

---

## 5. API 草案

### 5.1 当前规则实验

```text
GET   /api/v1/child/topics/{topicId}/experiments/current
POST  /api/v1/child/topics/{topicId}/experiments
PATCH /api/v1/child/experiments/{id}
POST  /api/v1/child/experiments/{id}/pause
POST  /api/v1/child/experiments/{id}/complete
```

### 5.2 自然语言记录草稿

```text
POST /api/v1/child/entry-drafts/from-text
```

输入：

```text
topicId
text
entryDate nullable
```

输出：

```text
ChildGrowthEntryRequest draft
confidence
missingFields
```

规则：

- AI 草稿不能直接保存。
- `aiAllowed=false` 的记录不能进入 draft prompt。
- 低置信度或缺关键字段时，前端提示用户补充。

### 5.3 关键事实

```text
GET /api/v1/child/topics/{topicId}/facts?days=7
```

输出：

```text
recentEntries
taskFeedback
patterns
workedResponses
stuckPoints
```

---

## 6. UI 需求

### `/child`

新增或强化区域：

- 当前规则实验卡片。
- 快速记录 composer。
- 关键事实面板。
- AI 决策建议：继续 / 调整 / 暂停。
- 明日行动草稿仍复用现有任务确认 UI。

设计要求：

- 保持浅绿色签名色。
- 接近 Apple Reminders 的清晰列表，而不是聊天界面。
- 不增加儿童化装饰。
- 不把页面变成复杂 dashboard。

### 首页

小小少年区域展示：

- 当前 active experiment。
- 今日 one action。
- 晚上是否建议复盘。
- 进入 `/child`。

---

## 7. 验收标准

1. 用户能为一个规则 topic 创建当前实验。
2. 用户能用自然语言生成 child entry 草稿，并确认保存。
3. AI review 能引用：
   - 当前实验。
   - 最近同 topic entries。
   - 最近任务反馈。
4. AI review 能给出 `continue | adjust | pause` 决策建议。
5. 用户能把 review 的明日行动转成任务。
6. 任务完成/跳过反馈能出现在下一次 review 的上下文中。
7. 首页能在 30 秒内给出当前实验和今日行动。
8. 不引入通知、多人协作、复杂 RAG 或新基础设施。
