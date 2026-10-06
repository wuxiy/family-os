# FamilyOS 接入 Work-OS 统一认证

> 2026-10-06；用户要求参考聊天 `01a10317-fd12-7df1-8bd9-56d9d2666c77` 接入现有 authentik。

## 范围与行为

- 每个应用独立 OIDC Provider / Application；复用 Work-OS 的 authentik 身份中心。
- 指定 `cywu` 的已核验 `(issuer, subject)` 显式绑定现有 `owner`，不按邮箱自动开户或授予权限。
- 服务端 Authorization Code + PKCE S256；验证 state、单次浏览器绑定、nonce、签名、issuer、audience、azp、有效期和 subject。
- 成功签发原有 `familyos_token` 会话；家庭数据、Owner 权限、密码登录/密码确认、小程序身份保持既有契约。
- 登录页按运行时配置显示“通过工作站统一登录”，同时保留家庭密码；关闭 OIDC 时继续原登录方式。
- 退出只撤销 FamilyOS 当前会话，其他应用及 IdP 会话不受影响。再次进入可复用 IdP 会话。
- IdP 不可用时新统一登录失败，原密码和已签发会话仍按原契约工作。

## 安全与部署

- 五项配置必须同时填写；不完整配置拒绝启动，全空时关闭 OIDC，不在启动时访问 IdP。
- HTTPS 固定 issuer、精确 `/api/v1/auth/oidc/callback`；Cookie 为 Secure、HttpOnly、host-only。
- 仅三个精确 GET 路由公开，不扩大 C 端成员白名单。事务十分钟过期、容量 128、单次消费。
- 每次 HTTP 请求限定 issuer origin，验证 TLS；禁止跟随重定向，设置超时和响应大小上限。
- NAS 可配置该客户端专用 CA 与 issuer-only loopback；不改全局 hosts/truststore，不跳过证书校验。
- Web 同源代理保留独立 Set-Cookie；回调完成只跳本站 `/`。失败不反射或记录授权码、token、secret。
- NAS 正式域名只进入 Web；业务 `/api/v1` 使用 fallback 转发 API，OIDC 专用 Route Handler 优先。开发服务仅放行该域名，并抑制认证回调请求日志。
- 无数据库 migration；不修改 AI 云端许可、行动确认、P1 验收基线或小程序业务闭环。

## 验收

1. 正常身份映射 `owner`，所有原 Owner API 可按原权限使用。
2. 错误 subject、state/binding/nonce/签名/issuer/audience/时间、重放均拒绝，不签发会话。
3. C 端成员的私有权限不扩大；统一登录只凭已核验身份成功。
4. 本站退出后旧 token 被拒绝，其他独立会话继续有效。
5. IdP/代理故障不开放访问或泄露凭据，密码恢复仍可用。
6. 桌面、手机视口验证入口和回退；真实 NAS 的 Homepage → FamilyOS 一次登录、独立 Cookie、退出/重入。

2026-10-06：上述行为已按本地测试、NAS 定向测试及真实浏览器分层验证，具体范围与未覆盖项以验证记录为准。

配置与发布步骤见 [运行说明](../operations/workstation-sso.md)，证据见 [验证记录](../testing/workstation-sso-2026-10-06.md)。
