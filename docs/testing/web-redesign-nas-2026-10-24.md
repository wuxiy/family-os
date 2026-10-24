# Web/PWA 改版 NAS 发布验证（2026-10-24）

## 发布结果

全页视觉改版已提交 `a4933fdcee661f8c822b6375dc929040851d943c` 并推送至
`origin/main`。首次发布后的真实公网验收发现渐进动效的 hydration 冲突；修复提交
`8706b3221005cd37f5905823eda6f774617b2081` 也已推送并定向发布。

最终线上 Web 使用前一次发布的 16 个视觉文件，再将
`apps/web/app/workbench.css` 与 `apps/web/components/shell/WorkspaceMotion.tsx`
更新到修复提交。保留原生 `familyos-dev.service`、API `28080`、Web `23000`、
OIDC 和 PostgreSQL 运行方式，没有修改后端、数据库或运行配置。

NAS 源码检出是长期脏工作区，Git HEAD 仍为 `137103f5203d654c82e7d1c4257bfefb27546778`。
线上版本以发布清单和文件摘要为准，没有执行 `git pull`、`git reset` 或整目录覆盖。

- 修复发布包含 2 个文件，包 SHA-256 为
  `35da7048412476f0aaabc16820a5f0753b1786bcad2749db27a9fcde62ada128`。
- 发布前两个目标文件分别与上一发布 `a4933fd` 的
  `356e0f1a…`、`2caab044…` 一致。
- 发布后两个目标文件分别与 `8706b32` 的
  `0a56042f…`、`bcc0cbe7…` 一致。
- `.env` 发布前后 SHA-256 均为 `3d9e5b41…`，权限保持 root `0600`。
- 两个目标源码保持 root:root `0644`；`familyos-dev.service` 恢复为 active。

## Hydration 问题与修复

首次公网全链路测试为 8/23。Owner 登录、Cookie 和页面数据请求正常，但
`WorkspaceMotion` 在 hydration 前把服务端标记为 `pending` 的 `data-reveal` 改为
`visible`，React 因此报告服务端与客户端属性不一致，并在多数工作台页展示 Next.js
错误遮罩。

修复在 `useEffect` 与首帧调度之后，用 Web Animations API 播放 `opacity` /
`transform` 动画，不再写任何参与 SSR 比较的属性；同时删除对应的 CSS 揭示选择器。
`prefers-reduced-motion: reduce` 继续跳过动效。修复后本地与 NAS 的 lint、类型检查、
31 项 Web 单测和生产构建均通过，设计静态检测无命中。

## 验证结果

| 检查 | 结果与范围 |
| --- | --- |
| NAS 定向发布 | 2/2 文件匹配清单；备份、停服替换、四项 Web 检查、服务恢复和哈希复核通过 |
| 本机服务就绪 | Web `/login` 200；API `/actuator/health` 200；未登录私有 API 401 |
| Owner 登录 | 真实公网密码登录成功进入 `/tasks`；Cookie 为 Secure、HttpOnly、`SameSite=Lax` |
| 工作台路由 | `/`、`/journal`、`/tasks`、`/child`、`/summary`、`/report`、`/timeline`、`/memory`、`/settings` 在 1440×900 与 375×812 下共 18 项检查通过 |
| 页面质量 | 18 个页面均为 HTTP 200、标题正确、无横向溢出、无 Next.js 错误遮罩 |
| 手机导航 | “更多”对话框打开、背景滚动锁定、Escape 关闭、焦点恢复和滚动恢复通过 |
| PWA / 字体 | Manifest 为 FamilyOS、standalone、主题色 `#F4F5F3`；匿名 Geist 字体请求 200 并实际加载 |
| 错误预算 | 页面异常、控制台错误、失败请求、失败 API 响应均为 0 |
| 会话清理 | 临时 Owner 会话退出 200；验收后删除本机密码临时文件 |

公网浏览器验收共 23/23 项通过，使用 Playwright Chromium、正式 HTTPS 和真实 API，
严格验证 TLS，没有模拟业务响应。浏览器截图复查了 1440px 与 375px 登录页，并通过滚动和
导航加载了全部九个工作台路由。

NAS 验证命令：

```sh
pnpm --filter @family-os/web lint
pnpm --filter @family-os/web typecheck
pnpm --filter @family-os/web test
pnpm --filter @family-os/web build
```

## 证据与恢复

本次受限证据目录：
`/home/dev/work-os/evidence/familyos-web-20261024-8706b32/`（root `0700`）。
其中 `before.json` 记录发布前摘要、所有者与权限，`files/` 保存原文件，
`validation.log` 保存四项检查，`result.json` 保存服务就绪结果；
`public-result.json` 保存修复后的 23/23 公网结果，
`public-result-before-hydration-fix.json` 保存 8/23 的问题证据。
公网验收截图以 root `0600` 保存在同目录。

前一次 16 文件发布及原 Web 源码备份位于
`/home/dev/work-os/evidence/familyos-web-20261024-a4933fd/`。
需要撤回修复提交的 2 个文件时：

```sh
sudo python3 /home/dev/work-os/evidence/familyos-web-20261024-8706b32/publish-web.py rollback
```

回滚脚本会先核对目标文件仍为本次发布内容，再停服恢复两份原文件、检查 `.env`
摘要未变、重启服务并等待就绪。本轮没有实际执行回滚故障演练。

## 验证边界

本次没有使用 Safari 或实体手机，没有完成完整 OIDC 重登录，也没有创建家庭记录、
确认 AI 行动、调用真实云端生成、修改云端许可或执行数据删除。真实页面读取、导航、
响应式布局和认证会话通过，不替代完整家庭业务写入与发布级安全检查。
