# P1.16E 记忆候选高效审阅验证 — 2026-10-25

范围：`docs/requirements/2026-10-25-p1-16-web-usability-uplift.md`
切片 E；纯前端变更（记忆页与候选组件），未动 API、数据库与小程序。

## 自动化

- Web vitest：`86/86` 通过，新增
  `app/(app)/__tests__/memory-review.test.tsx` 8 例（键盘流 5 例 +
  批量两步对话框 3 例）。
- `CI=true pnpm verify` 退出码 0；首次运行因测试文件残留未使用的
  `waitFor` import 触发 lint 失败，删除后复绿。

## 浏览器检查（Playwright Chromium + 合成 API）

伪造会话，合成 3 条待确认候选（2 普通 + 1 敏感）；桌面 1440 与
375px 共 `14/14` 通过：

- 键盘流：卡片进入 Tab 序并可聚焦；聚焦卡片按退格触发乐观移除
  与 `PATCH /memory-candidates/{id}` 跳过；敏感候选三次 Enter
  完成"展开查看 → 装填（按钮文案切换）→ 携带 confirmSensitive
  确认"，`POST /memory-candidates/3/confirm` 恰好一次。
- 批量两步：按钮只统计普通候选（"2 条普通"）；对话框完整列出
  标题/内容/理由/敏感等级且不含敏感候选；第一步无"确认全部"
  按钮，"我已逐条看过"后才出现；第二步逐条串行调用两次既有
  `POST confirm`（`/1/confirm`、`/2/confirm`）。
- 布局：1440/375px 无横向溢出；无页面错误与非预期控制台错误。

截图与脚本保存在仓库外 `/tmp/familyos-p1-16e/`。

## 未覆盖

- Safari 与实体手机键盘（外接/虚拟退格）未实测，快捷键语义在
  桌面 Chromium 验证；移动端主要依赖按钮流程，不受影响。
