# P1.16F PWA 安装引导交付与 P1.16 程序收官

P1.16 易用性程序最后一片 F 的 PWA 安装引导子项于 2026-10-25 完成
（纯前端）：全局一次性提示条在浏览器抛出 `beforeinstallprompt` 后
出现，"安装"直接唤起浏览器安装流程；iOS Safari 显示"分享 → 添加
到主屏幕"手动指引。忽略或安装后不再出现，设置页数据设置区可
"重新显示安装引导"。已安装（standalone）时永不显示；提示条在
hydration 后出现以避免 SSR 属性差异。

语音输入子项未实施：Owner 未对"音频经浏览器厂商云端转写"给出
显式授权，不放置占位开关；既定设计（默认关闭 + 设置页独立开关 +
明示数据去向 + 失败回退键盘）保留在需求文档，授权后单独实施。

验证：Web vitest 92/92（新增 6 例）、`CI=true pnpm verify` 退出码 0、
Playwright 合成事件 1440/375px 11/11（含 prompt() 实际调用断言、
忽略持久、设置重置重现、iOS UA 指引）。真实 iOS Safari 的安装
弹窗建议 Owner 真机自用验证一次。证据见
`docs/testing/p1-16f-install-hint-2026-10-25.md`，实施记录见
`docs/plans/2026-10-25-p1-16f-pwa-install-hint.md`，设计增量见
`docs/design/app-overview.md` §25。

P1.16 程序至此基本收官：A/C/B/D/E 六片全交付，提交链
`7d81205` → `e1f020d` → `936cdc3` → `f2fddaf` → `48d8381` →
（本片）。后续自然步骤是 7 天自用试用证据与下一次 NAS 发布
（含 D 片迁移后的真实库冒烟与 F 片真机安装验证）；语音子项等
Owner 决策。
