# FamilyOS P1.5B 小小少年 - 规则建立复盘与次日行动

> 日期：2026-07-07
> 状态：Accepted for implementation planning
> 上游：`docs/design/product-plan.md` §7.2 小小少年、`docs/requirements/2026-07-03-p1-5a-actionable-tasks.md`
> 关系：本需求是 P1.5A 任务闭环之后的第一个垂直成长模块。P1.5A 仍是执行基础，P1.5B 只扩展孩子规则建立场景。

---

## 0. 结论

P1.5B 的主线不是继续扩大家庭事务工具，而是验证一个孩子成长决策支持闭环：

```text
小小少年专用记录 -> 规则建立复盘 -> 次日行动草稿 -> 用户确认任务 -> 反馈效果 -> 成长记忆候选
```

第一版只聚焦 2 岁孩子的**规则建立**，使用场景是：

1. 晚上复盘今天发生的规则建立事件。
2. 第二天计划怎么做时，快速获得基于近期记录的行动建议。

成功标准不是 AI 输出一段育儿知识，而是在真实育儿讨论时，用户能在 30 秒内找到关键事实、看到近期模式，并得到一个可执行的明日行动。

---

## 1. 锁定决策

1. **第一版只做规则建立**：不同时展开睡眠、饮食、屏幕时间、情绪、青少年心理健康等方向。
2. **只支持 2 岁孩子阶段**：不覆盖真正青少年阶段，不做儿童心理或医学诊断。
3. **小小少年记录是通用家庭日志的一部分**：保留 `daily_journals` 作为原始记录底座，新增孩子成长结构化扩展。
4. **AI 输出必须引用近期事实**：复盘和建议必须基于最近记录、规则议题和已有尝试，不能只给通用育儿建议。
5. **次日行动进入 P1.5A 任务闭环**：AI 只能生成行动草稿，用户确认后才创建 `family_tasks`。
6. **成长记忆仍需人工确认**：AI 只能生成 memory candidate，用户确认后才进入长期记忆。
7. **首页可以主动提示，不能通知打扰**：只在 Web 首页展示待复盘、重复模式、次日行动草稿入口，不做系统通知。
8. **第一版单 owner 使用**：不做家庭协作、成员账号、推送提醒或权限协同。

---

## 2. 范围

### 2.1 本阶段做

- 新增小小少年入口和规则建立视图。
- 新增规则议题模型，例如“睡前规则”“玩具收纳规则”“吃饭规则”。
- 新增小小少年专用记录，关联一条通用 `daily_journals`。
- 支持晚上复盘：
  - 最近相关事件。
  - 重复模式。
  - 孩子可能需求。
  - 家长处理效果。
  - 明天一个行动建议。
- 支持生成次日行动草稿，并复用 P1.5A 任务确认能力。
- 支持成长记忆候选，复用 P1 记忆确认能力。
- 首页展示小小少年主动提示：
  - 待复盘记录。
  - 重复出现的规则卡点。
  - 建议明天只坚持的一个规则。

### 2.2 本阶段不做

- 不做完整青少年心理健康模块。
- 不做心理诊断、医学诊断、治疗建议。
- 不做惩罚性或控制性育儿建议。
- 不做通知提醒、Push、PWA 后台提醒。
- 不做家庭成员协作、多人账号、家长共同编辑。
- 不做图片、语音、视频成长相册。
- 不做 pgvector、embedding、复杂 RAG。
- 不做外部育儿资料库抓取或联网问答。
- 不做完整日历、清单、餐食计划。

---

## 3. 用户场景

### 3.1 晚上复盘规则建立事件

1. 用户进入“小小少年”。
2. 选择或创建规则议题，例如“玩具收纳规则”。
3. 记录今天发生的具体事件：
   - 场景：睡前收玩具。
   - 规则：先收玩具，再讲故事。
   - 孩子反应：哭、拒绝、转移注意力。
   - 家长处理：解释、等待、给选择。
   - 结果：最后由爸爸一起收完。
4. 系统保存一条 `daily_journal`，同时保存结构化 `child_growth_entry`。
5. 用户点击“生成复盘”。
6. AI 基于最近同议题记录输出：
   - 今天发生了什么。
   - 可能原因。
   - 哪个处理有效。
   - 明天一个行动。
   - 是否有成长记忆候选。

### 3.2 第二天计划怎么做

1. 用户打开首页或“小小少年”。
2. 系统显示规则建立主动提示：

```text
最近 3 次睡前规则都卡在收玩具环节。
明天建议只坚持一个规则：先收玩具，再讲故事。
```

3. 用户查看复盘和次日行动草稿。
4. 用户编辑并确认任务。
5. 任务进入 `/tasks` 和今日首页任务跟进。
6. 完成或跳过任务后，用户填写反馈。
7. 反馈可用于后续规则复盘。

### 3.3 沉淀成长记忆

1. AI 识别到阶段性变化，例如：

```text
孩子开始接受“先收玩具再讲故事”的顺序，并能在爸爸给出两个选择后完成收纳。
```

2. 系统生成成长记忆候选。
3. 用户编辑、确认或拒绝。
4. 确认后进入 `family_memories`。

---

## 4. 信息架构

主导航建议新增：

```text
今日
任务
小小少年
记录
AI 总结
记忆
设置
```

### 4.1 今日首页

首页只展示轻量主动提示，不承载完整复盘。

小小少年区域展示：

- 待复盘规则记录数量。
- 最近重复出现的规则卡点。
- 一个次日建议行动。
- 进入“小小少年”入口。

### 4.2 小小少年 `/child`

页面目标：让用户快速进入规则复盘和次日计划。

最小结构：

- 顶部：孩子阶段说明，固定为 2 岁规则建立。
- 规则议题列表。
- 选中议题详情：
  - 最近记录。
  - 最近尝试。
  - AI 复盘。
  - 次日行动草稿。
  - 成长记忆候选。
- 新增记录入口。

### 4.3 记录页 `/journal`

保留通用记录。

新增“小小少年记录”模式或入口，提交时同时写入：

- `daily_journals`：原始文字、成员、标签、敏感等级、AI 权限。
- `child_growth_entries`：规则建立结构化字段。

---

## 5. 数据模型

### 5.1 `child_growth_topics`

规则议题。

```text
id
family_id
child_member_id
title
category: rule_building
description nullable
status: active | archived
created_at
updated_at
```

约束：

- `title` 必填，建议最大 80 字。
- 第一版 `category` 固定为 `rule_building`。
- `child_member_id` 必须属于当前 family，角色建议为 child。

### 5.2 `child_growth_entries`

小小少年专用记录。

```text
id
family_id
topic_id
journal_id
entry_date
rule_name
scene
child_reaction
parent_response
outcome
next_observation nullable
intensity: low | medium | high nullable
created_at
updated_at
```

约束：

- 必须关联同 family 的 `daily_journals`。
- `scene`、`child_reaction`、`parent_response`、`outcome` 至少要求 2 项非空。
- 不单独存储敏感等级，沿用关联 journal 的敏感等级和 AI 权限。

### 5.3 `child_rule_reviews`

AI 规则复盘结果。

```text
id
family_id
topic_id
review_date
source_entry_ids
summary
possible_reasons
what_worked
what_to_adjust
tomorrow_action_title
tomorrow_action_steps
task_id nullable
created_at
updated_at
```

规则：

- `source_entry_ids` 只允许引用同 family 且 AI allowed 的 child entries。
- `task_id` 在用户确认任务后写入。
- 复盘结果不是医学或心理诊断。

### 5.4 `family_tasks` 来源扩展

P1.5B 需要扩展 P1.5A 的任务来源：

```text
source_type: ai_suggestion | ai_inbox | manual | child_rule_review
source_id: child_rule_reviews.id when source_type = child_rule_review
```

规则：

- 从规则复盘生成的任务必须使用 `source_type=child_rule_review`。
- 同一 review 最多确认创建一个 task。
- 默认 `due_date = review_date + 1 day`，用户可在确认草稿时编辑。
- 任务完成/跳过反馈是后续规则复盘上下文的一部分。

---

## 6. API 需求

### 6.1 规则议题 API

```text
POST /api/v1/child/topics
GET  /api/v1/child/topics?status=active
GET  /api/v1/child/topics/{id}
PATCH /api/v1/child/topics/{id}
POST /api/v1/child/topics/{id}/archive
```

### 6.2 小小少年记录 API

```text
POST /api/v1/child/entries
GET  /api/v1/child/entries?topicId=&dateFrom=&dateTo=
GET  /api/v1/child/entries/{id}
PATCH /api/v1/child/entries/{id}
```

`POST /api/v1/child/entries` request：

```json
{
  "topicId": 1,
  "entryDate": "2026-07-07",
  "content": "睡前让孩子先收玩具再讲故事，孩子哭着说不要。",
  "ruleName": "先收玩具，再讲故事",
  "scene": "睡前",
  "childReaction": "哭、拒绝收玩具",
  "parentResponse": "先共情，再给两个选择：自己收或爸爸一起收",
  "outcome": "最后和爸爸一起收完",
  "nextObservation": "明天提前 10 分钟提醒",
  "intensity": "medium",
  "aiAllowed": true,
  "memoryCandidateAllowed": true,
  "sensitivityLevel": "normal"
}
```

后端行为：

- 创建一条 `daily_journals`，tags 包含 `育儿`。
- 创建一条关联的 `child_growth_entries`。
- 如果 `aiAllowed=false`，该 entry 不进入 AI review 上下文。

### 6.3 规则复盘 API

```text
POST /api/v1/child/topics/{id}/reviews
GET  /api/v1/child/topics/{id}/reviews/latest
POST /api/v1/child/reviews/{id}/task-draft
POST /api/v1/child/reviews/{id}/memory-candidates
```

规则：

- review 默认使用最近 7 天同 topic entries，最多 10 条。
- 如果少于 1 条可用 AI 记录，返回明确错误。
- task draft 复用 P1.5A `TaskDraft` 结构。
- memory candidates 复用现有候选确认流程。
- `task-draft` 默认 `dueDate = reviewDate + 1 day`，`sourceType = child_rule_review`。

---

## 7. AI 需求

### 7.1 输入上下文

AI review context 只能包含：

- 当前 family 基础信息。
- 当前 child 基础信息：年龄阶段固定为 2 岁。
- 当前规则议题。
- 最近 7 天同议题、AI allowed 的 entries。
- 已完成/跳过的相关 task feedback。
- 已确认的相关 family memories，可先用简单关键词或 topic 关联检索，不引入 pgvector。

### 7.2 输出结构

```json
{
  "summary": "今天的主要卡点是睡前收玩具。",
  "possibleReasons": [
    "孩子可能还没有从玩耍状态切换出来。",
    "规则发生在疲劳时段，执行难度更高。"
  ],
  "whatWorked": [
    "先共情再给选择，比直接命令更容易被接受。"
  ],
  "whatToAdjust": [
    "提前 10 分钟预告，减少突然中断。"
  ],
  "tomorrowAction": {
    "title": "睡前提前 10 分钟预告收玩具",
    "steps": [
      "讲故事前 10 分钟提醒还剩一次游戏。",
      "给出两个选择：自己收，或和爸爸一起收。",
      "收完后立即进入讲故事，强化规则顺序。"
    ]
  },
  "memoryCandidates": [
    {
      "title": "开始接受先收玩具再讲故事",
      "content": "孩子在爸爸共情并给出选择后，能一起完成收纳。",
      "reason": "这是规则建立和过渡能力的阶段性进展。",
      "sensitivity": "normal"
    }
  ],
  "riskFlags": []
}
```

### 7.3 安全边界

AI 必须遵守：

- 不诊断 ADHD、自闭症、焦虑、心理障碍等。
- 不使用羞辱、威胁、体罚、冷暴力建议。
- 不把一次行为扩大为人格判断。
- 高强度、持续伤害、自伤他伤、疑似发育异常时，只做关注提醒和专业求助建议。
- 输出必须是可执行家庭行动，不能只输出科普段落。

---

## 8. UX 约束

- 视觉延续 FamilyOS 当前浅绿色签名色和安静清单风格。
- 小小少年页面不要儿童化、卡通化。
- 复盘不是聊天页，应是结构化卡片和行动清单。
- 记录表单要能 3-5 分钟填完。
- 明日行动必须能一键进入任务草稿确认。
- AI provider 和云模型权限仍需在设置中可见。
- AI 生成内容必须标明“需要你确认后才会创建任务或记忆”。

---

## 9. 验收标准

### 9.1 7 天产品验收

- 至少创建 1 个规则议题。
- 至少记录 5 条小小少年专用记录。
- 至少完成 3 次晚上规则复盘。
- 至少生成 3 个次日行动草稿。
- 至少确认 1 个行动进入任务系统。
- 至少完成或跳过 1 个由规则复盘产生的任务，并填写反馈。
- 至少确认 1 条成长记忆。
- 在真实育儿讨论时，能在 30 秒内看到最近相关事实和下一步建议。

### 9.2 技术验收

- Maven tests pass for new backend service and controller coverage.
- Frontend typecheck / lint / existing verification command passes.
- `aiAllowed=false` 的小小少年记录不会进入 AI review context。
- 复盘 source entry id 必须校验 family ownership。
- AI 生成的任务和记忆都必须经过用户确认。
- Fake AI 模式可返回稳定结构，支持本地 smoke verification。

---

## 10. 后续扩展

P1.5B 验证通过后，再考虑：

- 规则建立议题模板。
- 情绪、睡眠、饮食、屏幕时间等更多孩子成长议题。
- 每周孩子成长回顾。
- 家庭偏好和规则库。
- 轻量记忆检索增强。
- 青少年身心健康方向。

这些都不是 P1.5B 第一版范围。
