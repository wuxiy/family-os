# Work-OS / authentik 统一登录运行说明

## 当前交付边界

2026-10-06 已在 NAS 完成接入与真实 HTTPS 浏览器验收：

- FamilyOS：`https://dev-familyos.cywu.heiyu.space`；源码 `/home/dev/workspace/cywu/family-os`。
- 原生 `familyos-dev.service`：API `28080`、Web `23000`，保留原开发运行方式与服务单元。
- 现有身份中心：`https://auth.cywu.heiyu.space`；独立 client ID `workos-family-os`，issuer `https://auth.cywu.heiyu.space/application/o/family-os/`。
- 严格回调：`https://dev-familyos.cywu.heiyu.space/api/v1/auth/oidc/callback`；唯一准入为现有 active `cywu`，UUID subject 显式绑定本地 `owner`。
- Work-OS 启动页已增加 FamilyOS；原有六个客户端和入口保留，不修改统一账户密码。

真实 secret/subject 只存在受限运行文件，不写入此文档；不是全量家庭业务验收。

## 注册独立客户端

在现有 authentik 中新增 FamilyOS Application / OAuth2 Provider，不重跑 Work-OS 初始化：

1. 使用独立 client ID/secret、confidential 类型，Authorization Code、RS256 签名、`openid` scope、PKCE S256。
2. `sub_mode=user_uuid`，每 Provider 独立 issuer；取得 `cywu` 的真实 UUID subject，检查身份 active。
3. 注册严格回调 `https://<FamilyOS正式域名>/api/v1/auth/oidc/callback`；launch URL 为同一应用 origin，不使用通配符。
4. Application 的准入只绑定 `cywu`，policy mode 为 `all`；验证只有一个有效绑定。认证准入与本地 Owner 绑定分别检查。
5. 核验 discovery 的 issuer、authorization/token/JWKS endpoint 与受信任 HTTPS origin；不得通过忽略 TLS 解决网络问题。

依据：[authentik OAuth2 Provider 官方文档](https://docs.goauthentik.io/add-secure-apps/providers/oauth2/)、[OIDC Core](https://openid.net/specs/openid-connect-core-1_0.html)。

## 运行配置

以下值只在受限的运行环境文件中填写，禁止提交真实 secret：

```dotenv
FAMILYOS_COOKIE_SECURE=true
FAMILYOS_OIDC_ISSUER=https://auth.cywu.heiyu.space/application/o/<实际slug>/
FAMILYOS_OIDC_CLIENT_ID=<独立client-id>
FAMILYOS_OIDC_CLIENT_SECRET=<独立secret>
FAMILYOS_OIDC_CALLBACK_URL=https://<FamilyOS正式域名>/api/v1/auth/oidc/callback
FAMILYOS_OIDC_OWNER_SUBJECT=<cywu的已核验UUID-subject>
FAMILYOS_API_INTERNAL_BASE_URL=http://127.0.0.1:<API实际端口>
```

`FAMILYOS_API_INTERNAL_BASE_URL` 供 Next.js 服务端 OIDC 代理与业务 API fallback；当前 NAS 为 `http://127.0.0.1:28080`，Compose 为 `http://api:8080`。
NAS `.env` 保留原设置并收紧为 `0600`；API 以原服务的 root 身份读取现有专用 CA。
浏览器业务 API 仍由 `NEXT_PUBLIC_API_BASE_URL` 指定；正式部署应与 Web 使用同一 HTTPS origin 和 `/api/v1`。

如 NAS 无法直接连接 IdP 外层 HTTPS，原生 API 可配置 `FAMILYOS_OIDC_CA_FILE` 和 `FAMILYOS_OIDC_LOOPBACK=true`，
将正式 issuer 主机只在该 HTTP 客户端中拨号到 `127.0.0.1:443`，保留 Host/SNI/TLS 主机名验证。
CA 文件读取失败即拒绝启动，不能使用 trust-all。容器里的 loopback 是容器自身，不代表 NAS；容器部署应在受限网络中解析
正式 issuer 到可达的内部 TLS 服务并显式只读挂载 CA，再配置容器内 CA_FILE，不打开 LOOPBACK。

## 反向代理

当前 NAS 域名全部转发 Web。`apps/web/next.config.ts` 的 fallback 将其他 `/api/v1` 请求送到 API，
三个 OIDC action 由专用 Route Handler 优先处理。原来业务 API 返回 Web 404，现已恢复到真实 API 的权限检查。
Next.js 开发服务精确放行 `dev-familyos.cywu.heiyu.space`，并忽略 start/callback 的自动请求日志。

将 `/api/v1/auth/oidc/config`、`start`、`callback` 交给 Web 的专用 Route Handler，其他业务 API 保持既有后端路由。
该代理只转发 Cookie、固定认证路径和回调参数，禁止自动跟随 IdP 重定向；Set-Cookie 独立保留。
外层代理关闭这些路径的 query/access 日志和可能打印请求 URI 的错误日志，不能只依赖应用不打印异常。
例如 Nginx 配置片段见 [infra/nginx-oidc-location.conf](../../infra/nginx-oidc-location.conf)，需在当前代理中合入并核对实际 upstream。

## 发布、验证与恢复

本次私有备份与验证材料：`/home/dev/work-os/evidence/familyos-oidc-20261006/`（root `0700`，备份环境文件 `0600`）。
发布脚本 `/home/dev/work-os/evidence/familyos-publish.py` 通过源码哈希核对后只替换本次 16 个实现/测试文件。
NAS 定向测试与打包在独立 `api-validation/` 执行；运行仍由原服务启动源码。

需要恢复本次应用变更时：

```sh
sudo python3 /home/dev/work-os/evidence/familyos-publish.py rollback
sudo systemctl restart familyos-dev.service
```

这会恢复原源码和 `.env`（保留更严格的文件权限）；本次新增配置及依赖撤回，原密码仍在。
新增客户端可保留为未使用状态；如需清理，仅删除 FamilyOS 的绑定/Application/Provider，再恢复
`/home/dev/work-os/deploy/runtime/clients-before-familyos-20261006.json` 和
`services-before-familyos-20261006.yaml`，且先核对发布后没有新增其他客户端或入口，禁止整文件覆盖后续变更。
本次仅验证备份完整与恢复脚本，不进行真实服务回退演练。

- 先核验线上基线和差异，备份运行产物及环境；只更新 FamilyOS API/Web 和其路由。
- 无 migration；不得覆盖数据库、家庭内容、原 Owner 密码、AI 密钥或小程序配置。
- 实测配置端点、三个 GET 路由、受保护 API、原密码、正常 HTTPS 与真实一次登录；核对发行的主体为 `owner`。
- 从已登录的 Homepage 打开 FamilyOS 应复用 IdP；FamilyOS 退出后私有 API 拒绝，Homepage/其他应用保持登录。
- 身份禁用不会即时撤销已签发的本地会话；需要同时撤销 FamilyOS 会话，不能承诺全局单点退出。
- 原密码和 OIDC 登录互相独立；原密码登录限流继续执行，不由 SSO 登录重置。
- IdP 故障时已有会话保留原有效期，新 OIDC 失败；回调刷新/重放不能再生成会话。
- 回退时清空全部五项 OIDC 配置及 CA/LOOPBACK 配置并重启 API，或恢复备份产物/环境；密码恢复入口始终保留。
- 真实生产停机、临时负向身份与绑定切换属于额外验收，执行前需有对应维护授权；本次没有执行。

验证命令和未验收范围见 [2026-10-06 验证记录](../testing/workstation-sso-2026-10-06.md)。
