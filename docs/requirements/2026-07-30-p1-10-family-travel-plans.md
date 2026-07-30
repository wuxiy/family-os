# P1.10 家庭旅行计划与行程记录

> 日期：2026-07-30
> 状态：已实施并验证
> 上游：`docs/requirements/2026-07-25-p1-9-ai-inbox-family-checklists.md`
> 取代：`docs/requirements/2026-07-29-p1-10-family-time-anchors.md`

## 1. 决策

P1.10 不先做通用家庭日历。近期真实需求是为一次外出旅行保留一个稳定位置，
把旅行概况、同行成员和每天的行程安排存下来，并在旅程结束后继续可查。

目标闭环：

```text
新建旅行
  -> 保存目的地、起止日期、同行成员与备注
  -> 按日期添加行程条目
  -> 出发前持续编辑
  -> 完成旅行
  -> 作为家庭记录保留或归档
```

本需求把原 P1.10 的 event-only 方向调整为 travel-first。P1.8/P1.9 自用证据
继续采集，但用户在 2026-07-30 的明确指令放行该旅行薄切片实施。

## 2. 本阶段范围

### 2.1 旅行

- 标题、目的地、开始日期、结束日期必填。
- 可选同行成员、住宿/交通等自由备注和敏感等级。
- 状态只有 `active | completed | archived`。
- active 旅行可编辑；completed 可重新打开；archived 为终态。
- 不物理删除旅行，历史旅行可以继续查看。

### 2.2 每日行程

- 每条行程必须属于一趟旅行，并包含日期和标题。
- 可选开始时间、结束时间、地点和备注。
- 日期必须落在旅行起止日期内。
- 结束时间只有在开始时间存在时才允许填写，且必须晚于开始时间。
- 行程按日期、开始时间和创建顺序稳定排列；时间待定的条目排在当天有时间条目之后。
- active 旅行可以增删改行程；completed/archived 旅行不可修改行程。

### 2.3 页面

- 保留 `/tasks` 路由和“家庭计划”名称。
- 一级切换从“任务 / 清单”增加为“任务 / 清单 / 旅行”。
- 旅行视图分“进行中 / 已完成”。
- 旅行卡片展示日期范围、目的地、同行成员、备注和每日行程。
- 支持手动新建、编辑、完成、重新打开和归档旅行。
- 云模型关闭不影响旅行功能。

## 3. 明确不做

- 不接入 AI Inbox，不从一句话自动生成整趟旅行。
- 不做机票、酒店、订单、费用、预算或报销管理。
- 不做地图、导航、天气、景点搜索或外部内容抓取。
- 不做提醒、通知、循环事件、多人协作或外部日历同步。
- 不自动关联任务或清单；旅行准备清单复用现有 P1.9 功能，关联能力后续再评估。
- 不引入 Redis、队列、对象存储或新部署组件。

后续 P1.11 已单独放行显式旅行—准备清单关联，不改变本需求当时的范围。

## 4. 数据与接口

Flyway 新增 `V11__family_travel_plans.sql`：

```text
family_trips
id, family_id, title, destination, start_date, end_date,
status, notes, sensitivity_level, completed_at, created_at, updated_at

family_trip_members
trip_id, member_id, created_at

family_trip_itinerary_items
id, trip_id, item_date, start_time, end_time,
position, title, location, notes, created_at, updated_at
```

接口：

```text
GET    /api/v1/trips?status=active|completed|archived
GET    /api/v1/trips/{id}
POST   /api/v1/trips
PATCH  /api/v1/trips/{id}
POST   /api/v1/trips/{id}/complete
POST   /api/v1/trips/{id}/reopen
POST   /api/v1/trips/{id}/archive
POST   /api/v1/trips/{id}/itinerary-items
PATCH  /api/v1/trips/{id}/itinerary-items/{itemId}
DELETE /api/v1/trips/{id}/itinerary-items/{itemId}
```

`com.familyos.trip` 是一个深模块：调用方只理解旅行生命周期和行程操作，
日期范围、成员归属、排序、事务与 family 隔离都隐藏在模块实现中。

## 5. 规则

- 标题最多 120 字；目的地最多 200 字；旅行备注最多 4000 字。
- 行程标题最多 160 字；地点最多 240 字；行程备注最多 2000 字。
- 一趟旅行最多 200 条行程。
- 开始日期不得晚于结束日期，第一版单次旅行最长 90 天。
- 同行成员必须属于当前家庭；重复成员去重。
- 更新旅行日期时，已有行程必须仍全部处于新日期范围内，否则拒绝更新。
- archived 旅行不能编辑、完成、重新打开或变更行程。
- family ownership 在读取和写入时都校验。

## 6. 验收标准

1. 可以创建一趟旅行，并保存目的地、日期、同行成员、备注和敏感等级。
2. 可以在旅行日期范围内添加、编辑和删除每日行程。
3. 非法日期范围、超出旅行日期、非法结束时间和跨家庭成员均被拒绝。
4. 旅行完成后不可继续修改，重新打开后恢复编辑能力。
5. 归档是终态，不物理删除旅行和行程。
6. 任务和清单行为无回归，旧 `/tasks` 链接继续有效。
7. 375px 和 1280px 下三项切换、旅行编辑器和行程列表无横向溢出。
8. Maven、TypeScript、生产构建和真实 PostgreSQL V10→V11 Gate 通过。
