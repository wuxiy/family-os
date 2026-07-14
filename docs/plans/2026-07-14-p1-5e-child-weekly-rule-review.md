# FamilyOS P1.5E 小小少年 - 每周规则复盘与下周实验实施计划

> 日期：2026-07-14
> 状态：Phase A-E implemented; local API/browser Gate passed
> 需求：docs/requirements/2026-07-14-p1-5e-child-weekly-rule-review.md
> 目标：把每日规则剧本闭环收束为一次用户确认的周度决策，并让决策安全地进入下周行动。

---

## 0. 执行原则

- 在 P1.5D 的日常路径之上深化，不扩展育儿议题和家庭协作。
- 继续使用 Maven、Spring Data JDBC、Flyway、PostgreSQL、Next.js 和共享 TypeScript DTO。
- 默认 DeepSeek；任何进入 AI prompt 的来源 journal 必须遵守 ai_allowed。
- AI 草稿与实际写入分离：生成、保存周度结论、修改剧本/实验、创建任务、创建记忆候选是五个不同确认动作。
- 不引入 cron、队列、Redis、pgvector、MinIO、通知或新的服务边界。
- Docker 不作为本计划的自动验证项；由用户手工验证。

---

## 1. Gate 0 - 日常闭环与周度样本

目标：确认 P1.5D 的每日链路能提供足够周度证据，避免把周度结论建立在空数据之上。

任务：

1. 手动复核 /child：当前剧本、今晚行动、晚间 3 问、保存 entry、剧本更新、任务反馈和记忆候选。
2. 用本地 fake AI 或手工 fixture 准备一个 topic 的周度样本：至少 3 条不同日期的 child entry、1 条 task feedback、1 个 active playbook。
3. 确认 ai_allowed=false 的关联 journal 不会进入周度 prompt。
4. 执行 P1.5D 的移动端视觉 QA；若发现 P0/P1 问题先修复。
5. 记录 Gate 结果到 docs/testing。

验收：存在可复现的完整周度样本；日常数据足以回答什么有效、什么卡住；P1.5D 遗留问题不阻塞 weekly review 的数据输入。

---

## 2. Phase A - 周度快照模型与共享类型

目标：建立独立、可审计的周度结论，不污染日常 child_rule_reviews。

任务：

1. 新增 Flyway V7__child_weekly_rule_reviews.sql：
   - 创建 child_weekly_rule_reviews。
   - 建立 family_id、topic_id、week_start 的唯一约束。
   - 对 week_start/week_end、decision、正文长度和来源数组设置约束。
   - 为 topic 时间查询、playbook/experiment 回看建索引。
2. 更新 family_tasks.source_type 约束，增加 child_weekly_rule_review；增加该来源的一对一任务唯一索引。
3. 更新 memory_candidates.source_type 约束，增加 child_weekly_rule_review。
4. 新增 Java records：ChildWeeklyRuleReview、ChildWeeklyRuleReviewDraft、ChildWeeklyEvidenceCoverage、ChildWeeklyRuleReviewRequest、ChildWeeklyRuleReviewDraftRequest、ChildWeeklyExperimentUpdateDraft。
5. 新增 ChildWeeklyReviewRepository；所有查询必须以 family_id 约束。
6. 更新 packages/types/src/index.ts：周度 DTO、ChildRuleDecision 的 stabilize、新的 task/memory source types。

验收：空库 Flyway 迁移通过；同一 topic 同一周无法保存两条确认结论；Maven compile、test-compile 和共享 TypeScript 类型检查通过。

---

## 3. Phase B - 周度证据装配与草稿生成

目标：生成可解释、受隐私控制的周度决策草稿。

任务：

1. 在 ChildService 中增加 weeklyEvidence(familyId, topicId, weekStart)：
   - 验证 topic 所属家庭与周一起始日，计算周一至周日并禁止未来周。
   - 读取同周 child entries，过滤关联 journal 不允许 AI 的内容。
   - 读取同周 child-rule-review 和关联 task feedback。
   - 读取当前 experiment、active playbook、最近已确认 memory 的轻量上下文。
   - 产出 source IDs、计数、被隐私排除数量、缺失项和事实文本。
2. 新增 prompts/child-weekly-rule-review/v1.st：
   - 强制区分事实、暂定推断和下周建议。
   - 强制输出 continue、adjust、pause 或 stabilize。
   - 低证据时禁止过度结论，要求给出最小补充观察。
   - 生成 playbook/experiment 修改草稿但不写库。
3. fake AI 提供稳定、可断言的 weekly draft。
4. 新增接口：POST /api/v1/child/topics/{topicId}/weekly-review-drafts。
5. 在 service 层验证与归一化输入/输出长度、list item 数量、置信度和枚举。

验收：正常样本能生成含证据覆盖、事实、决策、下周行动的草稿；少于 3 条 entry 或无任务反馈时 missingEvidence 明确返回；ai_allowed=false 内容不出现在模型输入和输出中；草稿生成不修改持久状态。

---

## 4. Phase C - 确认结论与下游确认动作

目标：将用户编辑后的结论保存为快照，并复用既有任务、剧本、实验和记忆闭环。

任务：

1. 新增接口：

    GET  /api/v1/child/topics/{topicId}/weekly-reviews?limit=8
    GET  /api/v1/child/topics/{topicId}/weekly-reviews/{weekStart}
    POST /api/v1/child/topics/{topicId}/weekly-reviews
    POST /api/v1/child/weekly-reviews/{id}/task-draft
    POST /api/v1/child/weekly-reviews/{id}/memory-candidates

2. 保存接口重新由服务端装配来源 ID 与覆盖统计，不信任客户端来源数组；同一周已存在时返回明确冲突，不静默覆盖。
3. task-draft 只从已确认 weekly review 创建 TaskDraft，来源为 child_weekly_rule_review；仍经过现有任务确认 UI。
4. memory-candidates 只从 stabilize 的已确认 weekly review 创建 pending candidate，敏感等级继承周度来源中的最高等级。
5. 保存周度快照时同时保存当前 playbook version 与 experiment updated_at；只有最新结论且快照仍与当前对象一致时，才允许复用 updateChildPlaybook、updateChildExperiment、pauseChildExperiment、completeChildExperiment。历史草稿只能回看，不能覆盖当前对象。
6. 扩展 TaskService 来源校验和来源任务关联；不破坏 child_rule_review 的既有唯一行为。

验收：保存周度结论不自动改变任何执行对象；同一结论可生成一个来源任务草稿并最终创建一个任务；周度记忆候选为 pending；跨家庭或不存在的 weekly review 被拒绝。

---

## 5. Phase D - /child 与首页体验

目标：让周度复盘在周末自然出现，不挤掉日常今晚行动。

任务：

1. apps/web/lib/child-api.ts 增加 weekly review 请求。
2. /child 新增 WeeklyRuleReviewSection；页面达到复用复杂度后再抽 components/child：
   - 周期切换：最近完整周、历史完整周。
   - evidence coverage 行。
   - 生成周度草稿与 loading/error/empty 状态。
   - 可编辑草稿字段与决定选择控件。
   - 保存结论后展示任务、剧本、实验、记忆候选等独立确认动作。
   - 最近 8 周结论的折叠列表。
3. 首页 ChildHomeInsight 扩展 weeklyReviewDue、dueWeekStart、prompt；只在最近完整周未确认时显示低打扰入口。
4. 视觉沿用浅绿色、细边界、Apple Reminders 式行列；不引入图表、彩色状态墙或堆叠卡片。
5. 历史结论以原生展开区展示完整保存快照；pause/stabilize 在结论下给出明确的暂停/完成或记忆动作。
6. 首页在多个 active topic 待周复盘时只提示一个主题，并显示剩余数量。
7. 响应式：桌面保留当前剧本优先级；移动端确认操作依次排列，长文本和底部导航不重叠。

验收：用户可完成选周、生成、编辑、保存和选择下游动作；日常晚间 3 问与周度复盘不混淆；首页只给入口；375px 和桌面宽度无横向溢出或不可点击控件。

---

## 6. Phase E - 测试、验证与文档闭环

目标：给带 AI 草稿和多个确认点的功能留下可回归路径。

任务：

1. 后端单元测试：周一日期、未来周、topic ownership、AI 许可过滤、跨周来源任务在本周填写反馈、证据不足、stabilize、同周保存冲突、task/memory source 一对一限制、保存不修改执行对象。
2. 前端类型检查。
3. 浏览器 Gate：准备完整周 fixture；草稿生成、编辑、保存；创建并确认任务；应用编辑后的剧本或 experiment；创建并确认/拒绝记忆候选；隐私排除与证据不足提示。
4. 移动与桌面视觉 QA。
5. 更新 docs/testing、docs/backlog、docs/context/project-context.md 和日志。

验收：Maven 目标单测、test-compile、TypeScript 检查和 git diff --check 通过；Browser Gate 覆盖正常和证据不足样本；Docker 仍留给用户手动验证。

---

## 7. 实施顺序与风险

    Gate 0
      -> A: schema/types/repository
      -> B: evidence + prompt + draft API
      -> C: confirm snapshot + task/memory integration
      -> D: /child and home UI
      -> E: regression and documentation

| 风险 | 处理方式 |
| --- | --- |
| 周度内容变成泛泛 AI 周报 | prompt 和 UI 固定为事实、有效、卡点、一个下周行动；没有证据就明确不足。 |
| AI 草稿被误当作自动执行 | 将保存结论、应用剧本/实验、创建任务、创建记忆拆成独立动作与接口。 |
| 日常数据不足 | 覆盖统计与最小补充观察优先，允许保存继续观察。 |
| 隐私内容进入模型 | 证据装配按关联 journal 的 ai_allowed 过滤，并为该路径加测试。 |
| 组件继续膨胀 | 周度区块先以清晰 API 边界实现；达到可复用复杂度后再抽组件。 |
| 来源类型扩展造成任务回归 | 集中更新 migration、TaskService 白名单与单元测试，不绕过 task domain。 |
