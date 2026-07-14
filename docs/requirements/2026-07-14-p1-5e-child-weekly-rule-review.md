# FamilyOS P1.5E 小小少年 - 每周规则复盘与下周实验

> 日期：2026-07-14
> 状态：Implemented; local runtime Gate passed
> 上游：docs/requirements/2026-07-09-p1-5d-child-rule-playbook.md
> 关系：P1.5E 不增加育儿议题；它将 P1.5C/P1.5D 的每日记录、任务反馈和规则剧本，收束为用户确认的周度判断。

---

## 0. 结论

P1.5E 的唯一核心目标：让照护者在周末 5 分钟内看清这周规则是否有效，并确认下周继续什么、调整什么或暂停什么。

它解决的不是再多一份 AI 周报，而是每日循环在一周后缺少清晰收束的问题：记录和任务反馈分散，难以判断偶发事件与稳定模式；剧本可以每日微调，却没有一次明确的阶段性取舍。

完成后，用户在周末打开 /child，应能在 30 秒内回答：

1. 这一周实际观察到了什么，证据够不够；
2. 哪个做法有效、哪个场景仍卡住；
3. 下周应继续、调整、暂停，还是把有效做法稳定沉淀；
4. 下周第一件要做的行动是什么。

---

## 1. 锁定决策

1. 仍只做 2 岁儿童的规则建立；不扩展睡眠、饮食、屏幕时间、情绪或家庭协作。
2. 周度复盘服务决策，不做数据仪表盘；只呈现本次选择所需的证据、模式和一个下周行动。
3. 只复盘完整自然周，即周一至周日；默认最近一个完整自然周，用户可选择历史完整周。
4. AI 只生成草稿。分析、决策、剧本修改、实验修改、任务和记忆均需用户分别确认，不能自动改变持久状态。
5. 用户确认的结论保存为独立的 child_weekly_rule_reviews 快照，而不是覆盖某次日常 review。
6. 少于 3 条 child entry 或没有任务反馈时，AI 必须降低结论强度并给出下周应补充的观察。
7. 不新增后台定时任务或通知；首页和 /child 仅可安静提示本周可复盘，生成由用户触发。
8. stabilize 只意味着建议沉淀有效做法；是否完成当前 experiment 或开启下一主题仍由用户决定。

---

## 2. 范围

### 2.1 本阶段做

- 周度证据快照：同一 topic 的 entries、关联 journal 的 AI 许可状态、在该自然周实际填写的 task feedback、日常 rule reviews、当前 experiment 和 playbook。
- AI 周度复盘草稿：事实概览、有效做法、卡点、证据不足、原因假设、下周决策和一个下周行动。
- 用户确认后保存周度结论，并支持按 topic 和周查看历史。
- 决策四态：continue、adjust、pause、stabilize。
- 从已确认结论生成独立草稿或确认动作：下周任务、当前剧本更新、当前实验更新或暂停/完成、周度规则记忆候选；剧本和实验草稿仅在最新结论与当前快照一致时可执行。
- /child 增加紧凑的本周复盘入口和历史结论列表；首页仅在最近完整周尚未确认结论时展示弱提示。

### 2.2 本阶段不做

- 不做完整家庭周报、伴侣/长辈周报、跨 topic 聚合评分、图表、连续打卡、趋势预测或儿童能力评估。
- 不做定时生成、Push、邮件、日历事件、多人协作或提醒。
- 不新增外部育儿资料库、联网问答、RAG、pgvector 或新基础设施。
- 不自动归档 topic、完成 experiment、替换 playbook、创建 task 或确认 memory。
- 不让 AI 作医学、心理或发展诊断；高强度反复困难只作为关注信号并建议咨询合适的专业人士。

---

## 3. 用户流程

### 3.1 周末复盘并确定下周方向

1. 用户在 /child 打开本周复盘；系统默认最近完整自然周。
2. 页面先展示证据覆盖，而非 AI 结论：例如 4 条记录、2 条任务反馈、当前剧本版本和最近一次日常复盘。
3. 用户点击生成周度草稿。
4. AI 返回可编辑的事实、有效做法、卡点、暂定判断、下周焦点和一个下周行动。
5. 用户点击保存本周结论。这只保存可回看结论，不改变剧本和实验。
6. 用户按需分别创建下周任务、应用剧本草稿、编辑实验、暂停/完成实验或创建记忆候选；只有 stabilize 结论可创建记忆候选。

### 3.2 证据不足时继续观察

1. 用户看到只有 1 条记录且没有任务反馈。
2. AI 草稿明确标记证据不足，不对孩子或规则下确定性结论。
3. 草稿建议下周只补一个观察点，例如记录每次切换前是否做了预告。
4. 用户仍可保存继续观察的周度结论，或直接返回日常记录。

### 3.3 稳定做法进入家庭记忆

1. 用户确认 stabilize 周度结论。
2. 页面展示从本周结论生成的记忆候选草稿。
3. 用户主动创建候选；候选继续走现有 /memory 的人工确认流程。
4. 候选创建不会自动完成 experiment 或归档 playbook。

---

## 4. 产品与数据约束

### 4.1 周度复盘快照

新增 child_weekly_rule_reviews，至少记录：

    id, family_id, topic_id, playbook_id, experiment_id
    week_start, week_end
    source_entry_ids, source_review_ids, source_task_ids
    evidence_coverage
    summary, observed_patterns, what_worked, stuck_points, possible_reasons
    decision, decision_reason, next_week_focus
    next_action_title, next_action_steps
    playbook_update_draft, experiment_update_draft, task_id
    created_at, updated_at

- 同一 family、topic、week_start 最多保存一条确认结论；同一周重新生成只影响草稿，不覆盖已确认结论。
- week_start 必须为周一，week_end 必须为周日；不得晚于家庭时区的今天。
- source IDs、覆盖统计、playbook version 和 experiment updated_at 是保存时的快照，保证以后查看历史时仍能理解当时依据，也不把历史草稿误应用到已变化的当前方案。
- 两个 update draft 都是 JSON 草稿，不是自动应用命令。
- task_id 仅在用户把该周结论转为任务后写入；同一结论最多关联一个来源任务。

### 4.2 决策语义

| 决策 | 含义 | 可选确认动作 |
| --- | --- | --- |
| continue | 当前做法值得再观察一周 | 创建下周任务 |
| adjust | 某一环节需修改 | 应用编辑后的剧本或实验草稿，再创建任务 |
| pause | 当前实验暂时不适合继续 | 用户明确暂停 experiment；playbook 保留供回看 |
| stabilize | 做法已有重复证据 | 创建记忆候选；是否完成 experiment 由用户决定 |

### 4.3 AI 与隐私

- 仅把 ai_allowed=true 的来源 journal 及其对应 child entry 送入 prompt。
- 若有效证据被隐私设置排除，evidence_coverage 只显示数量，不泄露内容，并提示结论可能不完整。
- prompt 必须区分事实和推断；不把缺失记录推断为孩子的稳定特征。
- DeepSeek 保持默认 provider；前端沿用既有云模型许可可见性。

---

## 5. API 草案

    GET  /api/v1/child/topics/{topicId}/weekly-reviews?limit=8
    GET  /api/v1/child/topics/{topicId}/weekly-reviews/{weekStart}
    POST /api/v1/child/topics/{topicId}/weekly-review-drafts
    POST /api/v1/child/topics/{topicId}/weekly-reviews
    POST /api/v1/child/weekly-reviews/{id}/task-draft
    POST /api/v1/child/weekly-reviews/{id}/memory-candidates

草稿请求只需 weekStart。响应至少包括 period、evidenceCoverage、summary、observedPatterns、whatWorked、stuckPoints、possibleReasons、decision、decisionReason、nextWeekFocus、nextAction、可选 playbook/experiment update draft、confidence 和 missingEvidence。

确认保存使用用户编辑后的周度结论；服务端重新装配来源 IDs 与覆盖统计，不信任客户端证据数组。保存只持久化结论快照。任务、记忆、剧本和实验仍走独立确认路径。

- TaskSourceType 增加 child_weekly_rule_review；同一 weekly review 只能创建一个来源任务。
- MemorySourceType 增加 child_weekly_rule_review；候选继续是 pending，不能自动确认。

---

## 6. UI 要求

### /child

在当前剧本与晚间复盘之后加入本周复盘，保持单列、列表式信息密度：

1. 周期选择：最近完整周、历史完整周；不使用日历大面板。
2. 证据覆盖：记录数、任务反馈数、当前剧本版本和证据不足提示。
3. 周度草稿：事实、有效、卡点、下周焦点和一个行动按清单展示；推断标为 AI 的暂定判断。
4. 确认区：保存本周结论是主操作；应用剧本/实验、创建任务、创建记忆候选都是独立、具名操作。
5. 历史结论：最多显示最近 8 周的日期、决定和一句摘要，展开可看保存的事实、模式、有效做法、卡点、原因和行动；旧版本剧本/实验草稿只读，不能覆盖当前方案。

保持 FamilyOS 浅绿色签名色与 Apple Reminders 式列表清晰度。不新增卡片瀑布流、趋势图或儿童化插画。桌面首屏不挤压当前剧本和今晚行动；移动端每个确认操作独占一行，长文不遮挡底部导航。

### 首页

仅当最近完整周有 active topic 没有已确认周度结论时，显示低打扰入口：本周规则复盘待完成：把这周的有效做法和下周一个行动收束下来。多个 topic 待复盘时只聚焦其中一个，并显示剩余数量。点击进入 /child 的相应周度复盘；不自动生成、不显示红点、不发送通知。

---

## 7. 验收标准

1. 用户可为 active rule topic 生成一个完整自然周的周度复盘草稿。
2. 草稿输入包含同周允许 AI 分析的 entries、该周实际完成或跳过时填写的 task feedback、当前 experiment/playbook 和近期日常 reviews。
3. 证据不足时响应有明确 missingEvidence，且不输出确定性诊断。
4. 用户编辑并确认后，周度结论作为独立快照保存并可回看。
5. 保存结论本身不会改变 playbook、experiment、task 或 memory。
6. 用户可从已确认结论生成可编辑的下周任务草稿，并通过现有任务确认流程创建任务。
7. adjust 的剧本/实验修改必须逐项确认后才持久化；只有最新结论且与当前快照一致时才可应用；pause/complete 必须由用户明确触发。
8. stabilize 可生成 pending 记忆候选，其他决定不得生成；候选仍需在记忆页确认。
9. 首页只显示弱提示，不新增通知、后台任务或多人协作。
10. Maven 单元测试、TypeScript 类型检查、桌面与移动端浏览器主路径通过；Docker 验证仍由人工执行。

---

## 8. 成功指标

首轮以真实自用观察而非埋点为主，连续两周记录：

- 每周至少完成 1 次周度结论；
- 每次从打开 /child 到确认下周方向不超过 5 分钟；
- 周度结论至少带来 1 个明确的下周行动或一次明确的暂停/稳定决定；
- 用户能回看并说出本周为什么调整或继续，而不是只看到一段 AI 总结。
