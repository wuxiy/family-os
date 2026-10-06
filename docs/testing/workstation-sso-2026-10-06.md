# Work-OS / authentik 接入验证（2026-10-06）

## 状态

本地接入、NAS 发布与真实 HTTPS 浏览器 SSO 已完成。验证时间为 2026-10-06 22:02（Asia/Shanghai）。
正式入口 `https://dev-familyos.cywu.heiyu.space`，现有 Work-OS 启动页已增加 FamilyOS。
参考聊天与当前 Work-OS/Teacher-OS 源码已读取；前轮 Nowledge 检索返回 530，本轮定向历史检索被自动审核拒绝（未授权向外部 Nowledge 发送项目元数据）。部署结论依据当前 NAS 和浏览器证据。

## 已验证

| 检查 | 结果及边界 |
| --- | --- |
| `mvn -o -q test` | 本轮全套 286 项，247 执行通过、39 跳过、0 failures/errors；跳过的是现有 Testcontainers 数据库套件，沙箱不能访问 Docker socket |
| 补验 `OidcFlowTest,OidcSessionTest,AuthControllerUnitTest` | 增加 HEAD 防误启动测试后 44 项全部通过、0 跳过；其中新增 OIDC 42 项 |
| OIDC 签名/claims/事务 | RS256、issuer、audience/azp、subject、nonce、iat/exp/nbf、S256、state/绑定、容量/过期、单次回调、provider 故障均验证 |
| Sa-Token / Spring 真实 Web 集成 | `owner` 会话、Secure/HttpOnly Cookie、绑定清除、独立 token、退出撤销、其他原密码会话存活、小程序成员权限不扩大；不连接数据库或真实 IdP |
| Web | lint、typecheck、24 项 Vitest、生产 build 通过；动态认证 Route Handler 包含于构建 |
| API 发布产物与配置 | `mvn -o -q -DskipTests package`、使用无密钥示例环境的 Compose `config --quiet`、改动文档链接及敏感模式检查通过；不启动线上服务 |
| UI 环境 | `http://127.0.0.1:23180/login`，生产 Web + 本机模拟 API；1440×960 和 390×844 |
| 页面 | 标题/非空/无框架遮罩、无横向溢出、统一入口与原密码可见、关闭配置后隐藏入口、故障时密码仍可用 |
| 交互 | 点击统一入口经实际 Web 代理触发模拟 start；原密码错误展示；配置 503 后回退；不是实际 IdP 身份登录 |
| 浏览器日志 | pageErrors=0；控制台仅预期 401（模拟密码错误）与 503（模拟配置故障），无其他相关错误 |

Browser 插件未提供，使用捆绑 Playwright 和现有本机 Chrome 的临时独立配置，未安装新浏览器。
临时截图/脱敏结果保存在 `/private/tmp/familyos-oidc-ui-evidence/`，未放入 Git。
四张截图和 JSON 已另存当前聊天的 `familyos-oidc` 可视化目录；模拟服务/Web/浏览器均已关闭。
初次 `networkidle` 等待在故障情景超时，随后改为等待实际配置响应和目标 UI；修正验证脚本后两视口通过，无产品代码改动。

Web 验证命令：

```sh
pnpm --filter @family-os/web lint
pnpm --filter @family-os/web typecheck
pnpm --filter @family-os/web test
pnpm --filter @family-os/web build
cd services/api
mvn -o -q -Dtest=OidcFlowTest,OidcSessionTest,AuthControllerUnitTest test
```

## NAS 与真实 HTTPS 验证

- 基线：NAS 源码 `137103f` 与本地一致；既有修改仅自动生成的 `apps/web/next-env.d.ts`，保留该文件。
- 源码目录：`/home/dev/workspace/cywu/family-os`；原生 `familyos-dev.service`，API `28080` / Web `23000`。
- 发布前逐文件哈希校验，备份原源码、`.env` 和服务单元；更新 16 个实现/测试文件。原密码、数据库、AI 配置及服务单元逐项保留；`.env` 收紧为 `0600`，未增加 migration。
- NAS 独立 `api-validation` 中执行同样 44 项认证测试，failures/errors/skipped 均为 0；离线打包通过。未连接测试数据库或修改真实家庭内容。
- 创建独立 `workos-family-os`：confidential、UUID subject、per-provider issuer、严格 authorization 回调、唯一 active `cywu` 绑定及 `all` policy；原有 Homepage/Everglow/Health/Teacher/Mark/Radar 六个客户端配置逐项一致。
- 发现正式域名原来把业务 API 送到 Web，返回 404；增加 Next.js fallback 代理，专用 OIDC Route Handler 优先。发现开发服务拦截正式域名脚本；只增加该域名的 `allowedDevOrigins`。补改后 Web lint/typecheck/生产 build 再次通过。

| 真实浏览器检查 | 结果 |
| --- | --- |
| Homepage → FamilyOS | 全新浏览器仅输入一次 `cywu` 统一密码，FamilyOS 不再提示 IdP 密码；正式 discovery、授权码交换、JWKS 和 claims 验证完成，签发原 Owner 会话 |
| Cookie | `familyos_token` 仅在 FamilyOS host，Secure/HttpOnly/Lax/Path=/；事务 Cookie 清除；Homepage 独立安全 Cookie 保留 |
| 私有 API | 登录后 `/api/v1/families/me` 200；退出后 401；外部未登录业务 API 401 |
| 原密码 | 使用既有密码通过实际页面登录；生成另一个 token，退出该密码会话后统一登录会话仍可访问 |
| UI 退出/重入 | 设置页“退出”真实 POST 200，跳转登录页，原 token 拒绝；重入复用 IdP；手机/桌面均通过 |
| 其他应用 | Everglow 复用同一 IdP 登录；FamilyOS 退出后 Homepage 与 Everglow 会话保持有效 |
| 回调重放 | 重放真实已消费回调返回 403，未签发 FamilyOS Cookie；授权码与 state 仅留在测试进程内存 |
| UI | 1440×960 / 390×844，无横向溢出，pageErrors=0；仅截取未填写密码的公开登录页 |
| TLS | NAS Chromium 经本机回环字节转发使用客户端真实 DNS 与外层 HTTPS；未跳过 TLS、未终止 TLS；四个域名证书 issuer 均为 `ZeroSSL ECC DV SSL CA 2` |
| 运行与日志 | FamilyOS 服务 active、16 个文件匹配发布清单；应用日志/服务 journal/authentik server/内部 TLS 自发布时间以来真实 secret 命中和 FamilyOS callback query 行均为 0 |

NAS 浏览器初次因正式域名脚本被拦截而失败，修复精确允许域名后登录通过。随后退出测试点击早于设置页 hydration，
增加等待实际家庭 API 响应后再点击，最终全流程通过；无需修改原退出实现。
浏览器控制台包含既有 Everglow favicon/未登录 session 响应，不将 `pageErrors=0` 表述为所有控制台条目均为空。

原始脱敏结果与登录页截图：`/home/dev/work-os/evidence/familyos-oidc-20261006/`（root `0700`）。
客户端注册证明：`/home/dev/work-os/deploy/runtime/familyos-client-proof.json`（`0600`）。
恢复步骤见运行说明。浏览器测试结束撤销本轮 FamilyOS/Everglow 会话并关闭浏览器；临时回环转发与 SSH 管理会话在交付前关闭。

## 验证限制

- 外层懒猫平台网关日志未在此 Debian 主机核验；日志无泄露结论只覆盖上表列出的进程与日志范围。
- 未创建真实负向身份、切换绑定、停机模拟 IdP 故障或执行完整回滚；这些需要另行明确的维护授权。对应应用行为已有本地签名/会话测试。
- 手机为浏览器视口，未进行实体手机、微信或全量家庭业务验收。
- 未运行本轮 `CI=true pnpm verify`、数据库业务冒烟或 Docker Compose 启动；不将认证验证表述为全量验收。
- 源码和文档未提交或推送 Git。真实凭据只进入 NAS 受限运行文件，不进入源代码或本记录。
