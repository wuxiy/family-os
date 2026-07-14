# FamilyOS P1.5D 小小少年 - 规则剧本与晚间复盘沉淀

> 日期：2026-07-09
> 状态：Accepted for planning
> 上游：`docs/requirements/2026-07-08-p1-5c-child-rule-experiments.md`
> 关系：本需求不扩展新的育儿议题，而是把 P1.5C 的规则实验沉淀成可复用、可执行、可反馈的家庭规则剧本。

---

## 0. 结论

P1.5D 的唯一核心目标：

```text
把“小小少年规则实验”升级为“关键时刻能直接照着做的家庭规则剧本”。
```

P1.5C 已经建立：

- 当前规则实验。
- 自然语言快速记录。
- 关键事实面板。
- AI 继续 / 调整 / 暂停决策。
- 明日行动与任务反馈回流。

P1.5D 不继续堆新对象，而是解决一个更具体的问题：

> 晚上复盘或第二天计划时，打开 `/child` 能在 30 秒内知道：当前规则怎么做、为什么这么做、今晚具体说哪句话、失败时怎么调整。

7 天后判断有效的标准：

- 用户能在关键需要时找到当前规则剧本。
- 用户能直接拿到今晚行动和话术。
- 用户能通过 3 个问题完成晚间复盘。
- 至少一个有效做法被沉淀为可复用规则。
- 任务反馈和记录能影响下一次剧本调整建议。

---

## 1. 锁定决策

1. **继续只做 2 岁儿童规则建立**：不扩展到睡眠、饮食、屏幕时间等新议题，除非它们作为规则 topic 的名称出现。
2. **剧本优先于知识百科**：输出要能执行，不做外部育儿资料库、RAG 或泛问答。
3. **AI 是教练，不是诊断者**：AI 可以分析原因、提行动步骤和话术，不做医学、心理诊断。
4. **所有 AI 产物仍是草稿**：规则剧本、今晚行动、复盘更新、长期记忆候选都必须用户确认。
5. **一个晚上只推一个行动**：避免把家庭变成任务系统，保持“今天只做一件事”。
6. **失败路径必须被设计**：剧本必须包含孩子抗拒时的 fallback，而不是只写理想步骤。
7. **不做提醒打扰**：只在首页和 `/child` 主动呈现，不做通知、Push、后台定时任务。

---

## 2. 范围

### 2.1 本阶段做

- 规则剧本 Playbook：
  - 当前规则目标。
  - 适用场景。
  - 家长行动步骤。
  - 可直接使用的话术。
  - 避免做法。
  - 抗拒时 fallback。
  - 成功信号。
  - 证据摘要。
- 今晚行动卡：
  - 今天只做一个动作。
  - 触发时机。
  - 具体话术。
  - 孩子抗拒时怎么做。
  - 一键转任务或标记反馈。
- 晚间 3 问复盘：
  - 今天发生了什么？
  - 哪个做法有效 / 无效？
  - 明天继续、调整，还是暂停？
- 复盘到剧本的草稿更新：
  - AI 基于 child entries、facts、task feedback、latest review 生成剧本更新草稿。
  - 用户确认后更新 active playbook。
- 稳定做法沉淀：
  - 连续多次有效后，AI 建议沉淀为成长记忆候选。
  - 仍复用现有 memory candidate 确认机制。
- 首页小小少年区域：
  - 展示当前剧本标题。
  - 展示今晚行动。
  - 展示是否建议晚间复盘。

### 2.2 本阶段不做

- 不做新的育儿主题扩展。
- 不做青少年心理健康。
- 不做医学、心理诊断或治疗建议。
- 不做通知提醒、Push、后台定时任务。
- 不做家庭协作、多人账号、权限协同。
- 不做照片、语音、视频输入。
- 不做 pgvector、embedding、复杂 RAG。
- 不做外部育儿资料库或联网问答。
- 不做完整日历、清单、餐食计划。

---

## 3. 用户场景

### 3.1 第二天计划时查看今晚怎么做

1. 用户打开首页或 `/child`。
2. 系统显示当前规则剧本：

```text
睡前规则：第二本开始前说清楚“这是最后一本”
```

3. 今晚行动卡显示：

```text
触发时机：开始第二本绘本前
话术：读完这本我们就关灯。你可以选自己关灯，还是爸爸帮你关。
fallback：如果哭，先确认情绪，再只重复一次规则，不增加第三本。
```

4. 用户可把行动转成任务，也可以直接照着执行。

### 3.2 晚上 3 分钟复盘

1. 用户进入 `/child`。
2. 系统展示晚间 3 问：
   - 今天发生了什么？
   - 哪个做法有效 / 无效？
   - 明天继续、调整，还是暂停？
3. 用户输入简短自然语言。
4. AI 生成结构化记录草稿和剧本更新建议。
5. 用户确认保存。

### 3.3 稳定做法沉淀

1. 最近多次记录显示“给两个选择”有效。
2. AI 建议：

```text
可以把“给两个可接受选择”沉淀为睡前规则剧本的一部分。
```

3. 用户确认后更新 playbook。
4. 系统可生成成长记忆候选：

```text
孩子在睡前规则中，对“自己选择关灯”反应更好。
```

---

## 4. 数据模型草案

### 4.1 `child_rule_playbooks`

```text
id
family_id
topic_id
experiment_id nullable
title
goal
scenario
action_steps jsonb
scripts jsonb
avoidances jsonb
fallback_steps jsonb
success_signal
evidence_summary
status: active | superseded | archived
version
created_from_review_id nullable
created_at
updated_at
```

规则：

- 同一 topic 同一时间最多一个 active playbook。
- playbook 必须属于同 family 的 active child topic。
- experiment_id 可为空，以兼容没有当前实验但已有规则剧本的情况。
- AI 可以生成 playbook draft，但用户确认后才保存或更新 active playbook。

### 4.2 `child_rule_reviews` 可选扩展

```text
playbook_id nullable
playbook_update_summary nullable
```

规则：

- review 可以不关联 playbook，兼容 P1.5B/P1.5C。
- 如果关联 playbook，prompt 必须包含 playbook、active experiment、recent entries、task feedback 和 facts。

---

## 5. API 草案

### 5.1 当前规则剧本

```text
GET   /api/v1/child/topics/{topicId}/playbooks/current
POST  /api/v1/child/topics/{topicId}/playbooks
PATCH /api/v1/child/playbooks/{id}
POST  /api/v1/child/playbooks/{id}/archive
```

### 5.2 规则剧本草稿

```text
POST /api/v1/child/topics/{topicId}/playbook-drafts/from-review
```

输入：

```text
reviewId nullable
experimentId nullable
days default 7
```

输出：

```text
ChildRulePlaybookRequest draft
tonightAction
confidence
missingEvidence
```

规则：

- 草稿不能自动覆盖 active playbook。
- missingEvidence 不为空时，前端提示用户补充记录或降低置信度。

### 5.3 晚间复盘草稿

```text
POST /api/v1/child/topics/{topicId}/evening-review-drafts
```

输入：

```text
text
entryDate nullable
```

输出：

```text
entryDraft
playbookUpdateDraft nullable
decisionSuggestion
tonightActionFeedbackPrompt
```

规则：

- entryDraft 仍需用户确认保存。
- playbookUpdateDraft 仍需用户确认应用。

---

## 6. UI 需求

### `/child`

页面从“规则实验工作台”升级为“规则剧本工作台”。

新增或强化区域：

- 当前规则剧本卡：
  - 目标。
  - 适用场景。
  - 步骤。
  - 话术。
  - fallback。
  - 成功信号。
- 今晚行动卡：
  - 只显示一个行动。
  - 可转任务。
  - 可记录执行反馈。
- 晚间 3 问复盘：
  - 输入自然语言。
  - 生成结构化记录草稿。
  - 生成剧本更新草稿。
- 证据区域：
  - 最近记录。
  - 最近任务反馈。
  - worked / stuck pattern。
  - 最近一次决策。

设计要求：

- 延续 FamilyOS 浅绿色签名色。
- 接近 Apple Reminders 的清晰列表。
- 不做儿童化装饰。
- 不做复杂 dashboard。
- 剧本正文要像行动清单，不像聊天记录。

### 首页

小小少年区域展示：

- 当前规则剧本标题。
- 今晚行动。
- 晚间复盘入口。
- 进入 `/child`。

---

## 7. 验收标准

1. 用户能为一个 active topic 创建或确认 active playbook。
2. `/child` 首屏能看到当前剧本和今晚行动。
3. 用户能在晚间 3 问里输入自然语言并生成 entry draft。
4. AI 能基于最近 entries、task feedback、facts 和 review 生成 playbook update draft。
5. 用户确认后才能更新 playbook。
6. 今晚行动能转成 task，并保留 source relation。
7. done / skipped 反馈能出现在下一次 playbook update 上下文中。
8. 连续有效做法能生成 memory candidate 草稿。
9. 不引入通知、多人协作、复杂 RAG 或新基础设施。
