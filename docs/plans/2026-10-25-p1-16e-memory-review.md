# P1.16E 记忆候选高效审阅实施计划

> 日期：2026-10-25
> 状态：已完成
> 需求：`docs/requirements/2026-10-25-p1-16-web-usability-uplift.md` 切片 E

## 目标

让一次候选审阅可以用纯键盘完成；低敏感候选提供两步批量确认。
不改变任何既有 API 与鼠标流程。

## 实现（纯前端）

1. `MemoryCandidateItem`：卡片可聚焦（`tabIndex=0`，进入 Tab 序），
   聚焦时 Enter 确认、退格跳过——只响应落在卡片本身的按键，
   编辑框与按钮内不拦截。敏感候选沿用三步键盘流：Enter 展开
   查看 → Enter 装填（按钮文案切换）→ Enter 携带
   `confirmSensitive` 确认。卡片底部常驻一行快捷键提示；
   `:focus-visible` 提供与视觉一致的焦点环。
2. `MemoryBulkConfirmDialog`：原生 `dialog` 两步批量确认。第一步
   完整列出每条候选（标题、内容、理由、敏感等级、来源日期），
   仅"我已逐条看过"按钮；第二步才出现"确认全部保存（N 条）"。
   Escape/背景点击关闭，重开自动回到第一步。
3. 记忆页：`sensitivityLevel='normal'` 的候选 ≥2 条时显示
   "确认本页全部（N 条普通）"；批量执行为逐条串行调用既有
   `POST /memory-candidates/{id}/confirm`（语义与单条确认完全
   一致），中途失败即停并提示已完成数量；批量运行时列表禁用。
   私密/敏感候选永不进入批量。

## 验证

1. vitest `86/86`（新增 `memory-review.test.tsx` 8 例：Enter 一步
   确认、敏感三步、退格跳过、编辑态/按钮内不拦截、disabled 失效、
   两步对话框展示/触发/重置）。
2. `CI=true pnpm verify` 退出码 0（期间修复一次未使用 import 的
   lint 失败）。
3. Playwright 合成 API 1440/375px `14/14`：Tab 聚焦、退格触发
   PATCH 跳过、敏感三步 Enter 到 `POST confirm`、批量按钮只计
   普通候选、对话框完整展示且不含敏感候选、第一步无确认按钮、
   第二步逐条调用两次既有 confirm API、375 无溢出。
   结果见 `docs/testing/p1-16e-memory-review-2026-10-25.md`。

## 完成定义

- 键盘流零 API 变更；批量等价于逐条确认且候选先完整展示。
- 高敏感候选只能逐条确认。
