# P1.10 家庭旅行计划实施计划

> 日期：2026-07-30
> 状态：已完成
> 需求：`docs/requirements/2026-07-30-p1-10-family-travel-plans.md`

## Phase A - 文档与契约

1. 将原通用 event 规划标记为被 travel-first 需求取代。
2. 在 `packages/types` 增加 Trip、TripRequest、TripPatchRequest、
   TripItineraryItem 及其 request/patch 类型。
3. 固定旅行生命周期、日期范围、成员归属、条目排序和错误语义。

## Phase B - PostgreSQL 与旅行模块

1. 新增 V11 三张表及 family/status/date、trip/date/position 索引。
2. 新建 `com.familyos.trip` 深模块。
3. 旅行和成员在同一事务创建/更新。
4. 行程写入前校验旅行状态与日期范围。
5. 更新旅行日期前检查所有行程仍处于新范围内。

## Phase C - 家庭计划页

1. `/tasks` 增加“旅行”视图和 active/completed 切换。
2. 增加旅行编辑器、旅行卡片和行程编辑器。
3. 独立查询 task/list/trip；只有当前视图启用对应查询。
4. 写操作成功后只失效 trip query，避免影响任务和清单。
5. 复用现有 panel、tab、field 和 button 视觉语言。

## Phase D - 验证

1. 旅行模块接口测试：
   - 创建与文本规范化；
   - 日期范围；
   - 成员归属；
   - 行程时间；
   - complete/reopen/archive；
   - archived 与 completed 写保护。
2. 运行 Maven 测试、TypeScript、前端生产构建和 `git diff --check`。
3. 在真实 PostgreSQL 18.4 上执行 V10→V11。
4. 真实 API Gate：
   - create trip；
   - add/update/delete itinerary；
   - complete/reopen/archive；
   - 清理测试数据。

## 完成定义

- 旅行与行程记录可以在关闭 AI 时完整使用。
- 旅行模块通过小接口隐藏成员、日期、排序与生命周期复杂度。
- `/tasks` 兼容任务和清单，并增加可用的旅行入口。
- 所有自动化检查与真实 PostgreSQL Gate 通过。
- 不引入预订、费用、地图、提醒、同步或新基础设施。
