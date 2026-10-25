# P1.16F PWA 安装引导验证 — 2026-10-25

范围：`docs/requirements/2026-10-25-p1-16-web-usability-uplift.md`
切片 F 的 PWA 安装引导子项；纯前端变更。**语音输入子项未实施**
（需 Owner 对"音频经浏览器厂商云端转写"显式决策，本次会话未获
授权；设计保留在需求文档，授权后单独实施）。

## 自动化

- Web vitest：`92/92` 通过，新增
  `app/(app)/__tests__/install-hint.test.tsx` 6 例。
- Web ESLint、typecheck、生产构建通过。
- `CI=true pnpm verify` 退出码 0。

## 浏览器检查（Playwright Chromium + 合成事件）

伪造会话与首页/设置页全部接口；`page.evaluate` 合成携带
`prompt()/userChoice` 的 `beforeinstallprompt` 事件（Chromium
headless 不会自然触发），iOS 场景用 `addInitScript` 覆写 UA。
桌面 1440 与 375px 共 `11/11` 通过：

- 无事件且非 iOS：不显示。
- 合成事件后显示；点击"安装"实际调用 `prompt()`（页面内 spy
  断言）并消失；此后刷新与再次触发均不再出现（忽略已持久）。
- "忽略"按钮同样持久消失。
- 设置页"重新显示安装引导"重置后，回首页触发事件可重现。
- iOS UA：显示"怎么安装"，展开后呈现"分享 → 添加到主屏幕"指引。
- 1440/375px 无横向溢出；无页面错误与非预期控制台错误。

截图与脚本保存在仓库外 `/tmp/familyos-p1-16f/`。

## 未覆盖

- 真实 iOS Safari 与真实浏览器安装弹窗未实测（合成事件验证交互
  逻辑；安装弹窗本身由浏览器控制）。建议 Owner 在 iPhone 上进行
  一次真实"添加到主屏幕"自用验证。
- 语音输入子项：未实施，见上。
