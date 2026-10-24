# Web/PWA 视觉重审与改版

用户明确要求使用 `high-end-visual-design` 重新审核并设计，范围延续全部 Web/PWA 页面。现有设计的容器细框、接近的字重和密集重复区块削弱了行动重点，因此调整为 Soft Structuralism：柔白与银灰背景、深家庭绿、明确标题层级，以及主行动与辅助信息不等权的布局。

本次更新统一样式与设计 tokens，桌面导航改为独立侧轨，手机保留五项悬浮导航，更多入口改为全屏原生 `dialog`。行动与登录使用外壳 / 内面，普通面板以同心外缘与内侧高光表达层次；主要按钮采用 pill 与内部箭头圆形。拉丁字体随 Web 自托管 Geist，中文正文保留系统回退，登录展示标题使用宋体。区块呈现和菜单动效以 `opacity` / `transform` 完成，并支持减少动态效果。

此前系统字体专用、8px 圆角、220px 侧栏和禁止全部容器嵌套的约束已同步更新至 `docs/design/app-overview.md`。大幅留白用于登录入口；工作表单维持记录效率。现有九个工作台路由、业务 API、AI 草稿人工确认、敏感等级与云端许可规则保持，未涉及后端、小程序或数据库。

## 验证

- Web ESLint、TypeScript、Vitest 31/31 与 Next.js production build 均通过，构建生成了预期路由。
- 使用 Playwright Chromium 与合成 API 数据检查了 `/`、`/journal`、`/tasks`、`/child`、`/summary`、`/report`、`/timeline`、`/memory`、`/settings`、`/login` 和 404，共 11 个页面在 1440、768、375px 三档宽度下完成 33/33 项检查；没有页面横向溢出、框架错误遮罩或运行时异常。
- 交互检查覆盖更多菜单的 Escape / 焦点恢复、导航跳转、记录输入与权限控件、计划切换、敏感候选折叠、时间线筛选、总结空态与错误重试、儿童原生折叠、云端许可关闭后的手动清单入口，以及匿名字体加载。首次焦点自动化用例对焦点短暂落到 `body` 的断言过严；修正测试后复测 13/13 通过，菜单现已约束对话框内焦点、锁定背景滚动并在关闭后恢复触发按钮。
- 360、375px 粗指针检查确认记录筛选、儿童入口等触控目标达到至少 44px，并修复任务筛选横向溢出。原生 `dialog` 跨 840px 断点回到桌面时自动关闭并解除滚动锁；`IntersectionObserver` 对 40,000px 超高面板也能正常揭示。
- 最终运行时错误为 0。控制台中的 404/503 仅来自刻意验证 404 页面与 API 错误恢复的合成请求。自托管 Geist 字体的匿名资源请求返回 200 并成功应用。
- 截图与机器可读结果保存在仓库外的 `/tmp/familyos-visual-20261024/`。Browser 插件不可用时改用 Playwright Chromium，验证没有使用 NAS 凭据或真实家庭数据。

## 交付边界

实现以 `a4933fdcee661f8c822b6375dc929040851d943c` 提交并推送。首次 NAS 公网验收发现，`WorkspaceMotion`
在 React hydration 前写入 `data-reveal`，使服务端与客户端属性不一致，并在多数工作台页触发 Next.js
错误遮罩。修复使用 hydration 后的 Web Animations API 动画 `opacity` / `transform`，移除会制造
SSR 属性差异的 CSS 揭示规则，同时保留 `prefers-reduced-motion` 行为；修复以
`8706b3221005cd37f5905823eda6f774617b2081` 提交并推送。

NAS 继续采用逐文件清单发布，最终 Web 视觉文件来自上述两个已推送提交，原生服务、API、PostgreSQL、
OIDC 配置和 `.env` 均未改变。修复后的真实 HTTPS 验收为 23/23：Owner 登录与安全 Cookie、9 个路由在
1440 / 375px 下的 18 项页面检查、手机更多菜单、Manifest、匿名 Geist 字体和错误预算全部通过，临时会话
退出返回 200。页面错误、控制台错误、失败请求和 API 错误均为 0。

本轮没有使用 Safari 或实体手机复测，没有创建家庭记录、确认 AI 行动、调用云端生成、修改许可、执行
数据删除或完整 OIDC 重登录，也没有执行回滚故障演练。发布细节、证据位置和剩余边界见
[NAS 发布验证](../testing/web-redesign-nas-2026-10-24.md)。
