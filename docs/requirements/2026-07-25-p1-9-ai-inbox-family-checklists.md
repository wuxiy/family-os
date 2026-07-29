# P1.9 AI Inbox 家庭准备清单

> 日期：2026-07-25
> 状态：已实施并通过真实 PostgreSQL V9→V10/API Gate（Flyway 对 PostgreSQL 18 有兼容性警告）；7 天自用待完成
> 上游：`docs/requirements/2026-07-02-p1-5-family-ai-copilot.md`、`docs/requirements/2026-07-03-p1-5a-actionable-tasks.md`、`docs/plans/2026-07-22-p1-5f-product-completion-calibration.md`、`docs/requirements/2026-07-24-p1-8-family-decision-replay.md`

## 1. 选型结论

P1.5A 已经支持：

```text
一句自然语言家庭事务 -> 可编辑任务草稿 -> 用户确认 -> 今日任务
```

因此，P1.9 不能把“AI Inbox”本身当成新功能。下一阶段应验证它能否安全地承载第二种家庭事务对象，同时保持一个足够薄、可自用验证的闭环。

候选方向比较：

| 方向 | 直接用户价值 | 新增复杂度 | 本阶段结论 |
| --- | --- | --- | --- |
| 一次支持任务、日程、清单、偏好和组合计划 | 高，但难以判断哪类真正有用 | 很高 | 不选；范围无法在一次迭代内验证 |
| 家庭日程 | 能减少时间安排遗漏 | 高；需要时间语义、冲突、全天事件和后续同步边界 | 后置 |
| 家庭准备清单 | 能直接减少出门、体检、活动准备遗漏 | 中低；不依赖提醒和外部日历 | 选择 |
| 家庭偏好上下文 | 能改善后续 AI 质量 | 中；短期用户闭环不直接 | 后置 |

P1.9 的唯一核心目标：

> 用户用一句话交代一次家庭准备事项，FamilyOS 生成可编辑的清单草稿；用户确认后逐项完成，不再临时翻找和回想。

```text
自然语言 -> task / list / question -> 编辑清单草稿 -> 人工确认
-> 逐项勾选 -> 完成清单
```

## 2. 用户场景

主场景：

1. “周六带孩子去公园，帮我列一下要带的东西。”
2. “奶奶明天体检，把证件和检查材料列成清单。”
3. “下周回老家，先列一个轻量准备清单，不要太复杂。”

次要场景：

- 用户不使用 AI，手动创建清单并逐项勾选。
- AI 无法判断输入是单个任务还是清单时，先要求用户选择“按任务整理”或“按清单整理”。
- 用户输入当前不支持的日程或组合计划时，系统明确说明当前只支持任务和清单，不伪造 event。

## 3. 范围

### 3.1 本阶段做

- 将首页现有 AI Inbox 从固定任务草稿升级为单对象 action draft。
- 第一版只支持三种结果：
  - `task`：复用现有任务草稿和确认闭环；
  - `list`：新增家庭准备清单草稿；
  - `question`：低置信度、歧义或不支持的输入需要澄清。
- 一个输入最多生成一个业务对象，不生成 task + list 的组合计划。
- 清单草稿可编辑标题、类型、目标日期、敏感等级和条目。
- AI 草稿只有用户点击确认后才写入 `family_lists` / `family_list_items`。
- 支持手动创建清单；关闭云模型时，手动清单仍可完整使用。
- 已确认清单支持：
  - 查看 active / completed；
  - 勾选与取消勾选条目；
  - 新增、编辑、删除条目；
  - 编辑标题、类型和目标日期；
  - 完成、重新打开和归档。
- AI 草稿确认带一次性 draft key；重复提交同一 draft key 返回已有对象，不产生重复任务或清单。
- 保留现有 `/tasks` 路由，导航显示名调整为“家庭计划”，在同一页面切换“任务 / 清单”，不增加移动端一级入口。

### 3.2 清单类型

```text
shopping   采购
packing    出门 / 旅行准备
medical    体检 / 就医材料
activity   家庭活动准备
other      其他
```

AI 每次最多生成 20 个条目。清单是轻量准备工具，不进入库存、预算、商品目录或多人分工。

### 3.3 明确不做

- 不做家庭 event、日历视图、提醒、Push 或外部日历同步。
- 不做 routine、meal plan、食谱或自动购物下单。
- 不做一次生成多个对象的 multi-step plan。
- 不做家庭偏好编辑或自动学习偏好。
- 不做语音、图片识别、外部消息接入或真实世界自动执行。
- 不做多人实时协作、条目负责人、评论或变更通知。
- 不做聊天历史；AI Inbox 仍是结构化草稿入口。
- 不引入 pgvector、Redis、消息队列、后台任务或多 Agent。

## 4. 行为规则

### 4.1 意图与澄清

- 初次输入不要求用户先选类型。
- 明确的单一行动生成 `task`；明确的准备事项或多项物品生成 `list`。
- `confidence < 0.7`、输入同时包含多个对象、目标无法判断，或明显属于 event / routine / meal plan 时，返回 `question`，禁止直接确认。
- 澄清不是聊天对话。界面只显示一句问题、可编辑原输入，以及“按任务整理 / 按清单整理”两个纠正动作。
- 用户纠正类型后可以重新生成一次草稿；不保留多轮聊天历史。

### 4.2 草稿与确认

- task 继续复用现有 `TaskDraftConfirmPanel` 和任务创建接口。
- list 使用独立 `ListDraftConfirmPanel`，确认前可增删改条目。
- AI 生成内容必须标明“草稿”“DeepSeek / Fake AI”“确认后保存”。
- 取消草稿不创建业务对象，也不把原始输入保存为长期家庭数据。
- 服务端为每次 action draft 返回随机 draft key。确认后的 task / list 只保存该 key 作为来源与幂等标识，不保存未确认版本或完整 prompt。
- 手动创建的清单不伪装成 AI 来源。

### 4.3 清单生命周期

- 新清单至少包含 1 个条目，最多 100 个持久化条目。
- 条目保持稳定顺序；本阶段通过编辑位置字段或上下移动调整，不做拖拽排序。
- 勾选最后一个未完成条目时，清单可进入 completed；界面必须提供立即重新打开。
- 取消勾选 completed 清单中的条目时，清单恢复 active。
- archive 只从默认列表隐藏，不物理删除。
- 目标日期只表示“希望在这天前准备好”，不创建日历事件或提醒。

## 5. 数据与接口

建议新增 Flyway `V10__family_preparation_lists.sql`。

```text
family_lists
id, family_id, title, list_type, target_date,
status, source_type, source_draft_key,
sensitivity_level, completed_at, created_at, updated_at

family_list_items
id, list_id, position, content, quantity, note,
checked, checked_at, created_at, updated_at
```

约束：

- 所有查询和写入按当前 family 隔离。
- `source_type` 第一版只有 `manual | ai_inbox`。
- `source_draft_key` 仅 AI 来源必填；同一 family、source type 和 draft key 唯一。
- task 同步增加可空 `source_draft_key`，让新 action draft 的 task 确认也具备幂等性。
- 列表和条目在一个事务中确认；任一条目失败不得留下半张清单。

建议接口：

```text
POST   /api/v1/action-drafts

GET    /api/v1/lists?status=active|completed|archived
POST   /api/v1/lists
PATCH  /api/v1/lists/{id}
POST   /api/v1/lists/{id}/items
PATCH  /api/v1/lists/{id}/items/{itemId}
DELETE /api/v1/lists/{id}/items/{itemId}
POST   /api/v1/lists/{id}/complete
POST   /api/v1/lists/{id}/reopen
POST   /api/v1/lists/{id}/archive
```

`POST /action-drafts` 返回可辨识联合类型：

```text
draftKey
intent: task | list | question
confidence
summary
taskDraft nullable
listDraft nullable
question nullable
```

服务端必须拒绝同时返回多个 draft payload 的模型结果。

## 6. AI、隐私与安全

- 继续使用 DeepSeek 作为默认 provider，Fake AI 覆盖 task / list / question 三类确定性测试。
- action-draft 分类和清单生成只装配：
  - 用户本次输入；
  - 家庭本地日期与时区；
  - 家庭成员显示名和角色。
- P1.9 不自动装配最近 journal、家庭记忆或未来 preferences，避免为简单准备清单发送不必要的家庭原文。
- 云模型关闭时不调用 AI，显示明确错误并保留手动新建入口。
- AI 不能生成医疗诊断、药物剂量、心理判断或效果承诺；medical list 只整理用户明确提到的证件、材料和一般准备项。
- AI 不能自动创建、修改、完成或归档任务和清单。
- 云模型许可、provider 和“确认后保存”在 AI Inbox 草稿区域可见。

## 7. 交互要求

详细形态见 `docs/plans/2026-07-25-p1-9-ai-inbox-family-checklists-ui-shape.md`。

核心要求：

- 首页仍以“明日一个行动 / 今日最重要的一件事”为第一视觉焦点，AI Inbox 不升级为 hero 或聊天页。
- AI Inbox 主按钮由“生成任务草稿”改为“整理为草稿”。
- 草稿按 intent 显示任务编辑器、清单编辑器或澄清状态，任一时刻只出现一种。
- `/tasks` 路由保留，页面显示名为“家庭计划”；一级切换为“任务 / 清单”。
- 不新增移动端导航项，避免已经拥挤的导航继续扩张。
- active 清单优先显示标题、目标日期、完成进度和未完成条目；completed 默认折叠。
- 桌面 1280px 与移动 375px 均不能横向溢出；清单条目输入、勾选和删除动作必须可触达。

## 8. 验收标准

1. 明确任务输入仍生成可编辑 task draft，确认后进入现有任务闭环。
2. 明确准备场景生成 list draft，标题、类型、目标日期和条目可在确认前编辑。
3. 低置信度、组合对象或不支持的 event 输入返回 question，不能确认成伪造对象。
4. 取消 list draft 不写入清单；确认后 list 和全部 items 在同一事务中保存。
5. 重复确认同一 draft key 不产生重复 task 或 list。
6. 用户可以手动创建清单，并在云模型关闭时完成新增、编辑、勾选、完成和重新打开。
7. 勾选、取消勾选、新增、编辑、删除条目后，进度和 active / completed 状态正确。
8. family 隔离、错误 list/item 归属、空清单、超长输入、超过条目上限和非法状态迁移均有保护测试。
9. AI prompt 不包含近期 journal 或 memory 原文；provider、云许可和人工确认边界在 UI 中可见。
10. `/tasks` 兼容旧链接；导航不新增一级项目；桌面和 375px 无横向溢出。
11. Maven 测试、TypeScript、前端生产构建、Fake AI API/browser Gate 和真实 PostgreSQL V9 -> V10 migration Gate 通过。

## 9. 7 天成功指标

- 至少创建 5 张真实准备清单，其中至少 3 张来自 AI Inbox。
- 至少完成 2 张清单，并累计勾选 20 个条目。
- 从输入到确认清单的中位耗时不超过 60 秒。
- 至少 70% 的 AI 生成条目无需改写即可保留；删除无关条目不超过总生成数的 20%。
- “准备时少翻找 / 少遗漏”主观评分平均至少 4/5。
- 若 AI list 使用少于 3 次、两次以上需要整体重写，或手动创建明显更快，则不继续扩到 event；先修入口、分类或草稿编辑。

自用记录只保存匿名计数、耗时、修改比例和评分，不提交真实家庭内容。

## 10. 实施启动门决议

2026-07-25 用户明确要求开始实施，等同于：

1. 放行在 P1.8 自用证据完成前进入开发；P1.8 自用证据不取消，继续作为产品扩展判断依据。
2. 确认本阶段只新增 list，不同时加入 event、偏好或组合计划。
3. 允许先完成代码、单元测试和 Fake API/browser Gate。

P1.8 V9 与 P1.9 V10 的真实 PostgreSQL migration/API Gate 已于 2026-07-29
通过；Flyway 对 PostgreSQL 18 的兼容性提示已记录在验证文档中。7 天自用
完成前，本需求不能标记为完整验收。
