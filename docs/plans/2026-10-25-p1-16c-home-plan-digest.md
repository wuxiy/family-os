# P1.16C 首页今日一览补全实施计划

> 日期：2026-10-25
> 状态：已完成
> 需求：`docs/requirements/2026-10-25-p1-16-web-usability-uplift.md` 切片 C

## 目标

把家庭计划里的两类被动信息补进首页：到期清单与近期出行，
让首页一屏回答"今天家里的计划维度有什么要留意的"。不产生提醒、
通知或后台任务。

## 实现

纯客户端变更，无 API 与数据库影响；复用既有查询
（`['family-lists', 'active']`、`['family-trips', 'active']`、
`['family']`），与 `/tasks` 页共享缓存与失效。

1. 新增 `apps/web/lib/home-plan.ts` 纯函数：
   - `summarizeDueLists(lists, today)`：按清单 `targetDate` 区分
     今日到期与已逾期，并统计各自未完成条目数（条目本身无日期，
     到期以清单为准——此为对需求措辞的澄清，已回写需求文档）。
   - `summarizeTrips(trips, today, 7)`：筛选进行中与未来 7 天内
     出发的旅行，计算进行天数或倒计时，并按"今天起最早日期、
     同日按 position"选取下一个日程；进行中排序在前。
   - `diffDays` 按日历日计算日期差。
2. 新增 `apps/web/components/home/HomePlanPanel.tsx`：
   - 首页主栏"家庭计划一览"面板：到期/逾期清单行（逾期为警示
     色）链接 `/tasks?view=lists`；最多两趟旅行行（阶段 chip +
     标题/目的地 + 下一个日程摘要）链接 `/tasks?view=trips`。
   - 出发倒计时文案区分"今天出发 / 明天出发 / 还有 N 天出发"。
   - 无内容且无读取错误时整体安静退场；清单或旅行读取失败时
     显示独立错误与重试，不互相掩盖。
3. `apps/web/app/(app)/page.tsx`：接入三个查询与面板，"今天"按
   家庭时区计算（`todayIsoInZone(family?.timezone)`，未加载时
   回退浏览器时区）；放置在任务/少年支持网格之后。
4. `workbench.css` 新增 `.home-plan-*` 行样式，复用既有 tokens。

## 验证

1. `lib/__tests__/home-plan.test.ts`：日期差、到期/逾期计数与
   未完成统计、视界内外与已结束旅行、日程选取与排序（8 例）。
2. `app/(app)/__tests__/home-plan-panel.test.tsx`：安静退场、
   计数与链接、进行中/倒计时/日程展示、最多两趟、错误与重试、
   一侧错误不影响另一侧（8 例）。
3. `CI=true pnpm verify` 退出码 0。
4. Playwright Chromium + 合成 API 的 1440/375px 检查 14/14：
   到期/逾期计数、进行中天数、倒计时、下一日程、深链正确、
   无内容安静退场、清单 500 时错误与重试且旅行区正常、两档
   视口无横向溢出、无页面/控制台错误。
   结果见 `docs/testing/p1-16c-home-plan-2026-10-25.md`。

## 完成定义

- 只读呈现，无提醒、通知、后台任务、新表或 AI 参与。
- 云端许可关闭时功能完整。
- P1 验收基线不变。
