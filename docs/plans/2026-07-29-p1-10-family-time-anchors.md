# P1.10 家庭时间锚点实施计划

> 日期：2026-07-29
> 状态：已被 `2026-07-30-p1-10-family-travel-plans.md` 取代
> 需求：`docs/requirements/2026-07-29-p1-10-family-time-anchors.md`
> UI：`docs/plans/2026-07-29-p1-10-family-time-anchors-ui-shape.md`

## Phase 0 - 启动门

1. 保留已通过的 P1.8/P1.9 真实 PostgreSQL V9 -> V10 migration/API Gate
   证据，并在 P1.10 实施时运行 V10 -> V11 Gate。
2. 完成或至少形成可判断的 P1.9 7 天自用摘要。
3. 确认 P1.10 只新增一次性 event 和 7 日议程。
4. 若 P1.9 证明外部日历重复录入是主要摩擦，停止本计划并先研究只读导入或 `.ics` 导出。

验收：代码实现不先于产品证据；未把提醒、同步、循环、协作或组合计划带入范围。

## Phase A - 契约

1. 在 `packages/types` 增加：
   - `FamilyEvent`
   - `FamilyEventRequest`
   - `FamilyEventPatchRequest`
   - `FamilyEventStatus`
   - `EventActionDraft`
2. 将 `ActionDraft` 扩展为 `task | list | event | question`。
3. 固定日期、同日时间、文本长度、成员归属、状态迁移和 draft key 幂等规则。
4. `preferredType` 增加 event；选择 event 不能绕过日期必填。
5. 保留现有 task/list 接口与联合类型行为。

验收：TypeScript 与 Java 契约都只能携带一个业务 payload；不支持输入稳定落到 question。

## Phase B - PostgreSQL 与领域

1. 新增 `V11__family_time_anchors.sql`：
   - `family_events`
   - `family_event_members`
2. 添加 family/date/status、member 和 AI draft key 索引。
3. 新建 `com.familyos.event` 模块：
   - `FamilyEvent`
   - `FamilyEventRepository`
   - `FamilyEventService`
   - request/patch records
4. 实现创建、编辑、取消、恢复、归档和日期范围查询。
5. event/member 在一个事务中写入。
6. 过去/未来分组使用 family timezone 和注入 Clock，不依赖服务器默认时区。

验收：单元层覆盖同日时间、跨家庭成员、幂等、非法迁移、过去/未来边界和 family ownership。

## Phase C - Action Draft

1. 扩展 action-draft prompt 和结构化输出：
   - event intent；
   - event payload；
   - question 的三种纠正类型。
2. normalization 必须：
   - 拒绝缺少 eventDate；
   - 拒绝 end <= start；
   - 清空不属于 family 的成员；
   - 不补造时间、地点或成员；
   - 拒绝多 payload。
3. Fake AI 覆盖：
   - 明确任务 -> task；
   - 准备事项 -> list；
   - 明确日期行程 -> event；
   - 模糊日期、循环、跨日或组合请求 -> question。
4. 保持 prompt 只包含当前输入、family date/timezone 和成员显示名/角色。

验收：task/list 回归测试通过；cloud off、provider missing、parse error 和非法日期均有明确错误。

## Phase D - Event API

1. 实现：
   - `GET /events` 日期范围和状态查询；
   - `GET /events/{id}`；
   - `POST /events`；
   - `PATCH /events/{id}`；
   - cancel / restore / archive。
2. 重复 AI draft key 返回已有 event。
3. cancelled 编辑不隐式恢复。
4. archived 禁止编辑、取消或恢复。
5. 手动创建不依赖 AI 配置。

验收：真实 PostgreSQL 上可跑完整 lifecycle，失败的 member 写入不留下半个 event。

## Phase E - Web 体验

1. `AiInbox` 增加 event 草稿编辑器和 event 纠正动作。
2. 新增 `apps/web/components/events`：
   - `EventDraftConfirmPanel`
   - `FamilyEventEditor`
   - `FamilyEventCard`
   - date/time copy helpers
3. `/tasks` 增加“行程”一级视图：
   - 未来 7 天；
   - 更晚；
   - 已过去；
   - 已取消。
4. 首页在主行动后显示最多一个 upcoming event。
5. 支持手动创建、编辑、取消、恢复和归档。
6. 保证 query invalidation 不影响任务和清单状态。

验收：旧 `/tasks` 链接和 task/list 行为无回归；375px 三项切换和 event editor 无溢出。

## Phase F - 验证

1. 后端：
   - domain validation；
   - family/date/timezone；
   - lifecycle；
   - action classification；
   - prompt privacy；
   - draft idempotency。
2. 前端：
   - event draft / question；
   - manual create/edit；
   - agenda grouping；
   - cancel/restore/archive；
   - home next event；
   - task/list regression。
3. 运行：

```bash
CI=true pnpm verify
git diff --check
```

4. Fake API/browser Gate：
   - 桌面 1280px；
   - 移动 375px；
   - task/list/event/question；
   - 时间待定；
   - 未来/过去日期边界；
   - cancel/restore。
5. 真实 PostgreSQL V10 -> V11 Gate：
   - action draft -> confirm；
   - duplicate confirm；
   - member replacement transaction；
   - cancel -> edit -> restore -> archive；
   - manual create with cloud off。

## Phase G - 7 天自用

按 requirement 的匿名指标记录：

- event 次数与来源；
- 输入到确认耗时；
- 日期/时间修改比例；
- 议程主动打开天数；
- 30 秒查找成功率；
- 重复录入放弃次数；
- 减少翻找/遗漏评分。

验收：形成继续、转向只读外部日历衔接、改做模板/偏好或停止 event 方向的明确结论。

## 完成定义

- P1.10 requirement 验收项全部通过。
- task/list/event/question 一次只生成一个对象。
- 未确认草稿不持久化，重复确认不重复创建。
- family timezone、日期范围和过去/未来分组正确。
- 手动 event 不依赖 AI。
- 真实 PostgreSQL、API/browser、桌面/移动 Gate 通过。
- 不引入循环、提醒、同步、邀请、协作、组合计划或新基础设施。
