# P1.15 家庭时间线 — 2026-08-07

来源：`docs/design/product-plan.md` Phase 1 交付清单（家庭时间线）；
审计 `docs/audits/2026-08-06-release-readiness-audit.md` §4.3。

## 范围

- 新增 `/timeline` 页面：基于现有家庭数据的单一倒序时间流，
  只读、无 AI、不新增表（SQL 投影）。
- 本切片的条目类型：
  - `journal` 每日日记条目（按 `journal_date`），
  - `memory` 已确认的家庭记忆（按 `occurred_date`），
  - `trip` 家庭旅行（按 `start_date`），
  - `report` 家庭周报（按 `week_start`），
  - `child_review` 小小少年规则复盘（按 `review_date`）。
- 游标分页：`before` 复合不透明游标（日期、类型、ID），每页 50 条
  （服务端上限 100）；同时接受旧日期参数，客户端提供「加载更多」按钮。
- 类型筛选标签：全部 / 记录 / 记忆 / 旅行 / 周报 / 儿童复盘。
- 每个条目链接到其所属界面（`/journal?date=`、`/memory`、
  `/tasks?view=trips`、`/report`、`/child`）。
- 移动端导航：时间线加入「更多」溢出菜单。

## 验收标准

- 时间流将五种类型按正确的日期倒序合并。
- 类型筛选在服务端限制时间流。
- 使用 `before` 分页不产生重复、不产生缺口；`hasMore`
  准确。
- 非法的 `before` 返回 400；`limit` 超过 100 时被钳制。
- 页面在云端 AI 关闭时正常工作（本切片内完全没有 AI）。

## 范围外

- 情绪共调节事件（敏感；另行评估）。
- 任务/清单完成事件（噪音）、媒体条目、无限滚动、
  全文搜索、逐条目的敏感度过滤。
