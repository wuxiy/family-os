# Web/PWA 改版 NAS 发布验证（2026-10-16）

## 发布结果

已将实现提交 `738e6705c90a9165bee05c58e885325406fb1608` 推送至 `origin/main`，并发布到
[FamilyOS](https://dev-familyos.cywu.heiyu.space)。保留原生 `familyos-dev.service`、
API `28080` / Web `23000` 及既有开发运行方式，没有切换运行架构。

用户明确要求提交、推送和 NAS 部署，并授权使用此前 NAS 凭据完成发布。
本次只更新已审查的 26 个 Web 源码、测试和设计/日志文件，未更新后端、数据库或运行配置。
NAS 既有 OIDC 部署是逐文件更新，Git HEAD 仍为 `137103f`；本次继续使用逐文件清单发布，
不执行 `git reset` 或整目录覆盖。线上版本以发布清单与文件摘要为准。

- 发布包 SHA-256：`031b8b02a8faf7ab27bd059505ea5e17b387e94dfae9388e1b700bf9c4d31a27`。
- 发布前：26 个目标路径均符合实现提交的父提交 `25836aa` 对应文件摘要，包括新增文件原先不存在。
- 发布后：26 个文件均符合实现提交清单；`.env` 的发布前后摘要一致，权限保持 root `0600`。
- 服务恢复为 active，API `/actuator/health` 返回 `UP`。

本记录是后续文档提交，不改变上述部署清单或线上代码版本。

## 验证结果

| 检查 | 结果与范围 |
| --- | --- |
| 本地 Web 验证 | lint、独立 typecheck、31 项 Vitest 与生产 build 通过 |
| NAS Web 验证 | 在服务停止期间依次执行相同四项命令，全部通过；5 个测试文件、31 项测试，未跳过 |
| 本机服务就绪 | Web `/login` 200；未登录私有 API `/api/v1/ai/settings` 401 |
| 公网登录页 | 1440×900 / 375×900，标题、统一登录入口和家庭密码输入可见，共 2 次检查 |
| 公网工作台 | 两种视口遍历 `/`、`/journal`、`/tasks`、`/child`、`/summary`、`/report`、`/timeline`、`/memory`、`/settings`，共 18 次检查；HTTP 200、正确标题、无横向溢出和框架错误遮罩 |
| 公网浏览器日志 | 上述工作台页面运行时错误、控制台错误和失败 API 响应均为 0 |
| 手机导航 | 底部 5 项；“更多”展开、Escape 关闭并恢复焦点、从“更多”跳转时间线并关闭菜单通过 |
| 登录会话 | 用 NAS 原有 Owner 密码在本机 API 创建独立临时会话；公网私有 API 200；验收后退出 200，原会话再请求返回 401 |
| PWA / 鉴权入口 | `manifest.webmanifest` 200，名称 FamilyOS、standalone、主题色 `#F7F7F4`；统一登录配置 enabled；两视口下未登录未知路由先跳登录并保留返回地址 |
| TLS | 浏览器和请求均使用正式 HTTPS，未跳过证书校验；页面使用真实 API，未模拟响应 |

NAS 验证命令：

```sh
pnpm --filter @family-os/web lint
pnpm --filter @family-os/web typecheck
pnpm --filter @family-os/web test
pnpm --filter @family-os/web build
```

Browser 插件未提供，使用已有 Playwright 与本机 Chromium；没有安装新依赖。
截图复查了实际登录页、手机首页和小小少年页面。
本轮仅执行读取与导航，没有新增家庭记录、确认 AI 行动、调用云端生成、修改许可或执行数据删除。
本地模拟响应下的 44 次页面检查与 16 项异常状态检查见
[改版日志](../logs/2026-10-16-web-visual-refinement.md)，不与本次真实 API 结果混算。

## 证据与恢复

NAS 私有目录：`/home/dev/work-os/evidence/familyos-web-20261016-738e670/`（root `0700`）。
其中 `before.json` 记录原文件摘要、所有者和权限，`files/` 保存原源码，
`validation.log` 保存四项检查输出，`result.json`、`browser-result.json` 和 `public-result.json` 保存脱敏结果。
原始截图和本机浏览器结果位于 `/tmp/familyos-redesign/nas-live/`，不提交 Git。
临时会话文件在验收后删除，真实密码和令牌不写入仓库。

需要撤回本次改版时：

```sh
sudo python3 /home/dev/work-os/evidence/familyos-web-20261016-738e670/publish-web.py rollback
```

脚本会先核对目标文件仍为发布前或本次发布内容，再停服恢复原文件及权限、删除本次新增文件，
检查 `.env` 摘要未变，重启原服务并等待就绪。后续若修改了目标文件，会拒绝覆盖。
本次未实际执行服务回退演练。

## 验证边界

没有执行本轮根目录 `CI=true pnpm verify`、`pnpm acceptance:smoke`、后端/小程序全量验证、
真实云端生成、OIDC 完整重登录、实体手机或 PWA 安装/离线验收。
这次结论覆盖 Web 改版发布、真实 API 页面读取和导航，不代表全量家庭业务验收。
