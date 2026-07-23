# FamilyOS P1.6A 小小少年 - 情绪共调与规则冲突修复

> 日期：2026-07-22
> 状态：Implemented（待 7 天自用试验）
> 上游：`docs/requirements/2026-07-14-p1-5e-child-weekly-rule-review.md`
> 关系：P1.6A 是规则建立闭环的相邻薄切片，不替代或重写 P1.5B-E。

---

## 0. 结论

P1.6A 的唯一目标：当 2 岁孩子在规则、转换或分离场景中出现强烈抗拒时，帮助照护者在晚上复盘和下一次计划前，基于近期事实确认一个可执行的共调与边界动作。

```text
情绪事件记录 -> AI 共调草稿 -> 用户编辑确认 -> 下一次行动任务 -> done/skipped 反馈
```

它解决的是“孩子情绪上来时，我下次先做什么”，不是给孩子贴标签、诊断发展问题或建立泛育儿问答库。

---

## 1. 锁定决策

1. 只支持 2 岁孩子的日常情绪共调，聚焦规则冲突、活动转换和分离三类触发场景。
2. 不新建一级页面；在 `/child` 中以清晰的分段模式进入“情绪共调”，默认仍停留在既有“规则建立”。
3. 原始内容继续复用 `daily_journals`；新增结构化情绪事件和已确认的共调复盘，避免把规则字段硬套到情绪事件上。
4. AI 必须区分已观察到的事实、可能解释和下一次可尝试动作；所有动作均为草稿，必须人工确认。
5. 共调复盘可以生成一个可编辑任务草稿；任务完成/跳过后的反馈将成为后续复盘证据。
6. P1.6A 不生成情绪记忆候选、不做独立周报、不做行为评分、打卡、排行榜或趋势图。
7. 高强度或反复困难只显示中性的关注提示和“考虑咨询合适专业人士”；不提供医疗、心理诊断或治疗建议。
8. 保持单 owner、Web、无通知、无协作、无外部资料抓取和无实时危机处理承诺。

---

## 2. 用户流程

### 2.1 晚上复盘一次冲突

1. 用户在 `/child` 切换到“情绪共调”。
2. 用一段自然语言记录：触发点、孩子可见反应、自己先做了什么、边界是否说清、如何收尾。
3. 系统创建通用 journal 和结构化 emotion episode；journal 的 `ai_allowed` 与敏感等级仍由用户可见控制。
4. 用户选择“生成下一次共调草稿”。
5. AI 基于近期允许分析的情绪事件、相关任务反馈和当前规则剧本，输出：
   - 观察到的事实；
   - 可验证的触发假设；
   - 一句连接/共情话术；
   - 一句边界话术；
   - 一个修复动作；
   - 下次只观察的一个信号。
6. 用户编辑并确认复盘，再把“下一次行动”转为任务。

### 2.2 下一次发生类似事件

1. 用户在首页任务或 `/child` 查看已确认的行动。
2. 完成或跳过后填写反馈；只记录“是否更容易恢复”和一句可选说明。
3. 下一次生成草稿时，系统把本次反馈作为事实证据，而非把它当成对孩子的结论。

---

## 3. 领域与 API

### 3.1 数据模型

新增 `child_regulation_episodes`：

```text
id, family_id, child_member_id, journal_id, episode_date
trigger, observed_signals, parent_first_response, boundary_used
repair_attempt, recovery_outcome, intensity, created_at, updated_at
```

新增 `child_regulation_reviews`：

```text
id, family_id, child_member_id, source_episode_ids, source_task_ids
window_start, window_end, facts, possible_triggers
connection_script, boundary_script, repair_action, next_observation
confidence, evidence_coverage, task_id, created_at, updated_at
```

- `journal_id` 是原始隐私与长期记录的唯一来源；prompt 仅使用关联 journal 的 `ai_allowed=true` 事件。
- review 保存的是用户确认后的快照；不信任客户端提交的 source IDs。
- TaskSourceType 新增 `child_regulation_review`，同一 review 最多创建一个来源任务。

### 3.2 API

```text
POST /api/v1/child/regulation/episodes
GET  /api/v1/child/regulation/episodes?dateFrom=&dateTo=
POST /api/v1/child/regulation/review-drafts
POST /api/v1/child/regulation/reviews
GET  /api/v1/child/regulation/reviews?limit=8
POST /api/v1/child/regulation/reviews/{id}/task-draft
```

草稿窗口默认最近 14 天，最大 30 天。少于 2 个允许分析的事件或没有任务反馈时，必须返回明确 `missingEvidence`，而不是制造模式。

---

## 4. 体验约束

- `/child` 使用图标化 segmented control：`规则建立` / `情绪共调`；不添加新的侧栏入口。
- 情绪记录首屏只有一个自然语言输入和四个可选补充字段，不要求在冲突后回填长表单。
- 复盘按“事实 -> 下次先连接 -> 再说边界 -> 如何修复 -> 观察什么”的顺序呈现；不使用红黄绿行为状态墙。
- 任务确认沿用现有 inline draft composer 与 Apple Reminders 式行级反馈。
- 移动端优先确保输入、草稿编辑和任务确认按单列排列，不被底部导航遮挡。

---

## 5. 范围外

- 周度情绪报告、情绪记忆候选和跨模块画像。
- 自伤、他伤、紧急危机响应或实时干预。
- 父母协作、通知提醒、心理量表、外部医生/课程推荐。
- 睡眠、饮食、屏幕时间等其他育儿议题。

---

## 6. 验收与成功指标

1. 一次情绪事件能同时保存为 journal 与结构化 episode，且 family ownership 和隐私设置正确。
2. `ai_allowed=false` 的 episode 不进入 AI prompt 或草稿事实区。
3. 草稿不修改持久状态；保存 review 不自动创建任务；任务仍需单独确认。
4. 已确认任务的反馈会进入后续 review 证据，且按反馈写入时间过滤。
5. 少量证据时明确提示补充观察；高强度事件不产生诊断性措辞。
6. 桌面和 375px 移动端可完成记录、草稿、保存和任务确认，无横向溢出或控制台错误。
7. 7 天自用试验中至少记录 5 个事件、确认 2 个行动任务，并在晚上或下一次计划时能说出一个更具体的处理步骤。

## 7. 实施状态

- 已交付：Flyway V8、episode/review/task source、DeepSeek/Fake AI 草稿、`/child` 分段体验与任务确认闭环。
- 已保持：原始文本只存于 journal；`ai_allowed=false` 不进入 prompt；review 保存不自动创建任务；不生成情绪记忆。
- 待完成：本地 PostgreSQL/浏览器 Gate 与 7 天自用试验，Docker 仍由人工验证。
