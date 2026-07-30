# P1.10 家庭时间锚点与 7 日议程

> 日期：2026-07-29
> 状态：已被 2026-07-30 的 travel-first P1.10 需求取代，保留作历史调研
> 后续：`docs/requirements/2026-07-30-p1-10-family-travel-plans.md`
> 上游：`docs/requirements/2026-07-25-p1-9-ai-inbox-family-checklists.md`
> 调研：`docs/input/2026-07-29-family-operations-calendar-research.md`

## 1. 选型结论

P1.9 已经建立：

```text
自然语言 -> task / list / question -> 编辑草稿 -> 人工确认
```

下一步不应直接实现一个完整家庭日历。P1.10 只验证一个更小的问题：

> FamilyOS 能否让一次性家庭行程在未来 7 天内足够可见，从而减少临时翻找和安排遗漏？

目标闭环：

```text
一句家庭安排
  -> task / list / event / question
  -> 编辑一次性行程草稿
  -> 人工确认
  -> 家庭计划 7 日议程
  -> 编辑 / 取消 / 恢复 / 归档
```

## 2. 用户场景

主场景：

1. “周六上午十点带孩子去打疫苗。”
2. “奶奶下周三下午两点体检，地点是市医院。”
3. “7 月 31 日晚上全家一起吃饭，时间还没定。”

次要场景：

- 用户关闭云模型后手动创建一次性家庭行程。
- 输入缺少可确定日期时，系统要求补充日期而不是猜测。
- 输入同时要求“安排体检并列准备清单”时，系统先要求用户选择行程或清单；一次不自动创建两个对象。

## 3. 范围

### 3.1 本阶段做

- 将 action draft 联合类型扩展为 `task | list | event | question`。
- 一个输入最多生成一个业务对象。
- 新增一次性家庭行程，支持：
  - 必填标题与家庭本地日期；
  - 可选开始时间、结束时间、地点、备注和涉及成员；
  - 敏感等级；
  - AI Inbox 或手动来源；
  - scheduled / cancelled / archived 生命周期。
- AI 行程草稿确认前可编辑所有字段。
- AI 草稿确认使用 draft key；重复提交返回已有行程。
- 在现有 `/tasks` 家庭计划页增加“行程”视图，不增加一级导航。
- 默认显示未来 7 天议程，并可查看更晚、已过去和已取消行程。
- 首页在主行动之后最多显示一个“接下来”行程，不把议程升级为首页 hero。

### 3.2 时间语义

- `eventDate` 必填，按家庭设置的 IANA 时区解释。
- `startTime` 可空；为空表示“当天事项，具体时间待定”，不等同于持续一整天。
- `endTime` 只有在 `startTime` 存在时才允许填写，且必须晚于开始时间。
- 第一版只允许同一自然日内的行程。
- “明天”“下周三”等可基于家庭本地日期唯一解析的表达可以生成草稿。
- “周末”“过几天”“月底找一天”等不能唯一确定日期的表达必须返回 question。
- AI 不得自行补造用户未提供的时间、地点或参与成员。

### 3.3 明确不做

- 不做月历、周时间网格、拖拽排期或自动冲突解决。
- 不做循环事件、多日事件、跨时区事件或旅行时间。
- 不做提醒、Push、邮件、短信或后台调度任务。
- 不做邀请、出席状态、多人编辑、评论或权限协作。
- 不做 Google / Apple / Outlook 双向同步、订阅或导入。
- 不做附件、地图检索、导航或位置触发。
- 不自动从行程创建任务、清单或组合计划。
- 不读取邮件、消息或外部日历来自动创建行程。
- 不引入 Redis、队列、多 Agent 或新部署组件。

## 4. 行为规则

### 4.1 意图与澄清

- 明确的执行动作仍生成 task；多项准备内容生成 list；有确定日期的家庭安排生成 event。
- 低置信度、日期不唯一、跨日、循环、多个对象或不支持的协作请求返回 question。
- question 界面提供“按任务整理 / 按清单整理 / 按行程整理”三个纠正动作。
- 用户强制选择 event 后，如果仍缺少唯一日期，服务端继续返回 question，不能用默认日期绕过。

### 4.2 草稿与确认

- 未确认草稿不得写入 `family_events`。
- 取消草稿不持久化输入、prompt 或模型原始输出。
- 确认后的 event 只保存最终编辑值、来源类型和 draft key。
- provider、云模型许可、“AI 草稿”和“确认后保存”继续在编辑区可见。
- 手动行程不需要 AI provider，也不伪装成 AI 来源。

### 4.3 生命周期

- 新行程状态为 scheduled。
- cancel 保留行程内容并记录取消时间；restore 恢复 scheduled。
- archive 从默认议程隐藏，不物理删除。
- “已过去”由家庭本地日期/时间与当前时间推导，不持久化 completed 状态。
- 修改 cancelled 行程不得隐式恢复；用户必须显式 restore。
- 归档行程不能再编辑或恢复，第一版不提供 unarchive。

## 5. 数据与接口

建议新增 Flyway `V11__family_time_anchors.sql`。

```text
family_events
id, family_id, title, event_date, start_time, end_time,
location, notes, status, source_type, source_draft_key,
sensitivity_level, cancelled_at, created_at, updated_at

family_event_members
event_id, member_id, created_at
```

约束：

- `source_type` 仅 `manual | ai_inbox`。
- AI 来源必须有 draft key；同一 family/source/draft key 唯一。
- end time 不能脱离 start time，且必须晚于 start time。
- event member 必须属于当前 family。
- 所有查询按当前 family 和日期范围隔离。
- event 与 member 关系在一个事务中创建或更新。

建议接口：

```text
GET    /api/v1/events?from=YYYY-MM-DD&to=YYYY-MM-DD&status=scheduled|cancelled|archived
GET    /api/v1/events/{id}
POST   /api/v1/events
PATCH  /api/v1/events/{id}
POST   /api/v1/events/{id}/cancel
POST   /api/v1/events/{id}/restore
POST   /api/v1/events/{id}/archive
```

`POST /api/v1/action-drafts` 增加：

```text
intent: event
eventDraft:
  title
  eventDate
  startTime
  endTime
  location
  notes
  involvedMemberIds
  sensitivityLevel
```

服务端继续要求 task/list/event payload 三者最多且只能有一个。

## 6. AI、隐私与安全

- 默认 provider 仍为 DeepSeek，Fake AI 覆盖 task/list/event/question。
- event 分类和生成只装配：
  - 用户本次输入；
  - 家庭本地日期与时区；
  - 成员显示名和角色。
- 不自动装配 journal、memory、child review、task feedback 或未来 preference。
- 敏感医疗行程只整理用户明确提供的时间、地点和成员，不生成诊断、检查结论或治疗建议。
- 云模型关闭时不调用 AI，并保留手动行程入口。
- 行程不会触发外部邀请、提醒或真实世界操作。

## 7. 交互要求

详细形态见
`docs/plans/2026-07-29-p1-10-family-time-anchors-ui-shape.md`。

核心要求：

- 家庭计划一级切换为“任务 / 清单 / 行程”，移动端一行可触达且不横向滚动。
- 行程默认使用议程列表，不实现空白月历网格。
- 未来 7 天按日期分组；每张卡优先显示日期、时间、标题、涉及成员和地点。
- 时间待定必须显示“当天 · 时间待定”，不能显示虚构的全天或默认时间。
- 取消、恢复和归档有明确状态反馈。
- 首页“接下来”最多一项，位置低于今日主行动。
- 桌面 1280px 与移动 375px 无横向溢出。

## 8. 验收标准

1. 明确日期的家庭安排生成 event draft，日期、时间、地点、成员和备注可编辑。
2. 无唯一日期、循环、跨日、多对象或低置信度输入返回 question，不能确认。
3. task/list 行为无回归；联合类型不允许多个 payload。
4. 取消草稿不写库；重复确认 draft key 不产生重复行程。
5. 手动行程在云模型关闭时可创建、编辑、取消、恢复和归档。
6. 日期范围、scheduled/cancelled/archived、过去/未来分组在家庭时区下正确。
7. end time、跨家庭成员、错误 family ownership、超长文本和非法状态迁移有保护测试。
8. 首页只显示一个最近行程，不抢占今日主行动。
9. `/tasks` 旧链接和任务/清单视图保持可用；桌面与 375px 无溢出。
10. Prompt 不包含 journal/memory 原文；provider、云许可和人工确认边界可见。
11. Maven、TypeScript、生产构建、Fake AI API/browser Gate 与真实 PostgreSQL V10 -> V11 Gate 通过。

## 9. 7 天成功指标

- 至少创建 5 个真实家庭行程，其中至少 3 个来自 AI Inbox。
- AI 行程从输入到确认的中位耗时不超过 45 秒。
- 至少 80% 的日期和时间无需修改即可确认；AI 不得出现一次虚构时间或地点。
- 至少 4 天主动打开家庭计划议程，并在 5 次查找中至少 4 次于 30 秒内找到下一安排。
- “减少临时翻找 / 安排遗漏”主观评分平均至少 4/5。
- 若超过一半行程已在外部日历维护、出现 2 次以上因重复录入而放弃，或议程在无提醒时无人打开，则不扩展循环、提醒或双向同步；先评估只读导入、`.ics` 导出或停止该方向。

只记录匿名次数、耗时、修改比例和评分，不提交真实家庭行程内容。

## 10. 实施启动门

本文件是规划草案，不代表 P1.10 已进入实现。启动前需要：

1. P1.8/P1.9 的真实 PostgreSQL V9 -> V10 migration/API Gate 已通过（Flyway
   对 PostgreSQL 18 的兼容性提示已记录）；P1.10 自身仍需 V10 -> V11 Gate。
2. P1.9 7 天自用至少证明家庭计划和准备清单被真实使用；若 P1.9 失败，先修清单入口或草稿质量。
3. 用户确认下一版唯一新增对象为一次性 event，不同时加入提醒、同步、循环、协作、偏好或另一育儿议题。
