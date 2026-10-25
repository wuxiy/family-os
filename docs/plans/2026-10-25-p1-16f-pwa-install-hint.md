# P1.16F 移动输入与 PWA 安装引导实施计划

> 日期：2026-10-25
> 状态：PWA 安装引导已完成；语音输入子项悬置待 Owner 决策
> 需求：`docs/requirements/2026-10-25-p1-16-web-usability-uplift.md` 切片 F

## 目标

降低"安装到主屏幕"的发现成本：一次性、可忽略的引导，支持
`beforeinstallprompt` 的浏览器直接唤起安装，iOS Safari 给手动指引。

## 语音输入子项（未实施）

Web Speech API 的音频会经浏览器厂商云端转写处理。需求将其标注为
需要 Owner 显式决策的子项；本次会话中 Owner 未对该子项给出明确
授权，故不实现、不放置占位开关（避免制造 UI 噪声）。既定设计保留
在需求文档中：默认关闭、设置页独立开关、明示数据去向、失败回退
键盘输入。待 Owner 明确授权后按此设计单独实施。

## 实现（纯前端）

1. `lib/pwa-install.ts`：忽略状态存于
   `familyos:pwa-install-hint:v1`（localStorage）；`isStandaloneDisplay`
   兼容 iOS `navigator.standalone` 与 `display-mode: standalone`；
   `isIosSafariLike` 识别无安装事件的 iOS Safari。
2. `components/shell/InstallHint.tsx`（AppShell 全局挂载）：
   - 已安装或已忽略时永不显示；未忽略时监听
     `beforeinstallprompt`（preventDefault 保留事件），收到后显示
     底部浮动提示条，"安装"按钮调用 `prompt()` 后写入忽略。
   - iOS Safari（无事件）显示"怎么安装"手动指引（分享 → 添加到
     主屏幕），可展开收起。
   - 提示条在 hydration 后才出现（effect 中 setVisible），无 SSR
     属性差异；层级用 `--z-sticky`。
3. 设置页数据设置区新增"安装引导"行与"重新显示安装引导"按钮
   （清忽略状态 + toast 反馈）。

## 验证

1. vitest `92/92`（新增 `install-hint.test.tsx` 6 例：存储状态机、
   无事件不显示、安装调用 prompt 并写入忽略、忽略持久、已忽略
   不再显示、iOS 指引展开）。
2. `CI=true pnpm verify` 退出码 0。
3. Playwright 合成事件 1440/375px `11/11`：默认不显示、合成
   `beforeinstallprompt` 后显示、点击安装调用 `prompt()` 并消失、
   之后不再出现、忽略后消失、设置页重置后重现、iOS UA 手动指引
   展示"添加到主屏幕"、两档视口无溢出。
   结果见 `docs/testing/p1-16f-install-hint-2026-10-25.md`。

## 完成定义

- 引导在任何页面最多出现一次，忽略后不再出现，重置可用。
- 不引入通知、后台任务或新依赖；P1 验收基线不变。
