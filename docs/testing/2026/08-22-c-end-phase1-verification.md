# C 端小程序第一期实施验证记录

> 日期：2026-08-22
>
> 基线提交：`ccf3196`（工作区含本日未提交实施变更）
>
> 实施依据：`docs/plans/2026-08-21-c-end-phase1-implementation-plan.md`
>
> 验收清单：`docs/plans/2026-08-21-c-end-phase1-acceptance-checklist.md`

## 环境

- macOS（darwin 25.6.0 arm64），Node 24.12.0，pnpm 11.7.0，
  Maven/Temurin JDK 21，OrbStack Docker（Postgres 17 容器 `familyos-postgres`）。
- 后端启动方式：

  ```bash
  pnpm compose:postgres
  bash -lc 'set -a; source .env; set +a; \
    export SPRING_PROFILES_ACTIVE=local FAMILYOS_C_END_ENABLED=true \
    FAMILYOS_WECHAT_FAKE_ENABLED=true \
    FAMILYOS_INVITE_CODE_PEPPER="c-end-smoke-pepper-2026-08-22" \
    FAMILYOS_AI_FAKE_RESPONSE_ENABLED=true; \
    cd services/api && mvn spring-boot:run'
  ```

  即 local profile + 假微信身份（`fake-wechat-miniapp` 命名空间）+ Fake AI。

## 自动化与构建（GATE-01）

`CI=true pnpm verify` 退出码 `0`，包含：

- turbo lint：`@family-os/types`、`@family-os/web`、`@family-os/miniapp`
  全部通过（miniapp 为 eslint flat config，typescript-eslint）。
- turbo typecheck：web（`tsconfig.lint.json`）与 miniapp（`tsc --noEmit`）通过。
- turbo build：types 构建、web `next build`、miniapp `taro build --type weapp`
  （webpack5，`Compiled successfully`，产物 `apps/miniapp/dist/`，包含
  10 个页面与 4 个 tabBar 页配置的 `app.json`）。
- `mvn test`：**Tests run: 226, Failures: 0, Errors: 0**（含
  `CEndPhase1IntegrationTest` 的 Testcontainers 集成测试，GATE-04）。
- `mvn package -DskipTests`：BUILD SUCCESS。
- miniapp vitest：**7 个测试文件 / 43 个用例全部通过**，覆盖：
  - API 错误映射（业务码/502 非解析体/网络失败 → `NETWORK_ERROR` retryable）。
  - `familyos_token` 请求头、401 清令牌 + `reLaunch` 登录页（ERR-01）、
    403 语义保持（ERR-02）、429 `Retry-After` 解析（大小写与数组 header，ERR-04）。
  - 会话 Storage 与本机草稿持久化（保存/恢复/清理/损坏输入）。
  - 日期工具、记录标题派生（首个非空句 + 40 字截断，ARC-10）、
    按日分组、他人记录只读判定（AUTH-11）。
  - 任务 today/overdue 合并去重与行副标题（FLOW-08）。
  - 邀请码 8 位输入规范化（过滤 `0/O/1/I/L`，AUTH-04）。
  - 微信与 H5 适配器实现同一平台接口（ARC-02/03，ADP-07）。
- `bash -n scripts/acceptance-smoke.sh scripts/c-end-smoke.sh` 语法检查通过。

## Owner 基线冒烟（GATE-02）

`pnpm acceptance:smoke` 通过（脚本未改动，P1/P1.5 基线无用例修改），
输出 `Acceptance smoke passed for 2026-07-23 via http://localhost:8080/api/v1`。

## C 端 API 冒烟（GATE-03）

新增 `scripts/c-end-smoke.sh`（`pnpm c-end:smoke`），本次实跑通过。
覆盖点与证据（全部为真实 HTTP 断言，非 mock）：

1. Owner 登录 → 为指定成员签发 8 位易读码；`GET /invite-codes` 列表
   只有 `codeHint`、无明文（AUTH-04）。
2. 未绑定身份 `POST /c/auth/wechat-login` → 409 `JOIN_REQUIRED`（AUTH-03）。
3. `POST /c/auth/join` 成功绑定并签发令牌，`joinedNow=true`（FLOW-01）。
4. 同身份再次登录 → 同一 accountId、`joinedNow=false`，邀请码不重复消耗
   （FLOW-02）。
5. 匿名 `GET /c/auth/me` → 401；member header 会话 `/me` 返回正确成员
   （AUTH-01/02）。
6. member 对 Owner-only 接口全部 403：`GET/POST /invite-codes`、
   `PUT /families/me`、`POST /members`、`PUT /ai/settings/cloud-permission`、
   `GET /export/full`、`POST /families/me/data-deletion`，以及白名单外的
   `GET /timeline`（AUTH-09/10）。
7. member `POST /journals`：客户端伪造 `authorMemberId=null` 被服务端强制
   为当前成员（AUTH-11/FLOW-04）；按日期读取包含该记录。
8. Owner 创建的他人记录：member 可读，`PUT`/`DELETE` 返回 403（AUTH-11）。
9. `POST /summaries`（Fake AI）→ 返回 suggestion/candidates/modelName
   （FLOW-06）；重复生成不落半成品。
10. `POST /task-drafts/from-suggestion/{id}` → 草稿 → `POST /tasks` 创建
    任务（FLOW-07）；同一建议重复建任务被服务端 400 拒绝。
11. `GET /tasks?scope=today` 与 `?scope=overdue` 两次独立请求；
    `POST /tasks/{id}/complete` 带 `feedbackScore=5` → `status=done`（FLOW-08）。
12. `POST /memory-candidates/{id}/confirm` → 确认入长期记忆（FLOW-09）。
13. 已用邀请码 + 其他身份再次 join → 400 `INVITE_UNAVAILABLE`（AUTH-05）。
14. 同 IP 同邀请码连续失败第 6 次 → 429 且响应带 `Retry-After`（AUTH-07）。
15. `POST /c/auth/logout` 后旧令牌访问 `/me` → 401（FLOW-11）。

## 微信开发者工具手动验收（GATE-05/GATE-06）— 待执行

本环境无微信开发者工具 GUI，以下条目**尚未执行**，需在开发者工具中
导入 `apps/miniapp`（`project.config.json` 已配置 `touristappid` +
`urlCheck: false`，后端保持上述 fake 模式启动）完成：

- 首次加入、再次登录、记录、回顾、任务反馈、记忆确认、退出的全流程
  手动走查（STATE/ERR/ADP 的 W 类条目）。
- 9 个主流程页面 + 设置二级页截图、骨架屏/空态/错误态截图（VIS-18、GATE-06）。
- iOS/Android 尺寸与安全区检查（ADP-04/05/06）。
- 控制台无错误/警告检查（VIS-17）。

## 阶段差异与实现决策（供复核）

1. tabBar 使用原生 text-only（无 iconPath）：设计 v0.2 tab 图标为
   lucide SVG，微信原生 tabBar 需要 PNG 资源；第一期以文字 tab 保持
   视觉克制，不引入额外二进制资源。
2. 计划页只显示待执行任务：member 白名单仅允许
   `GET /tasks?scope=today|overdue`（两者都只返回 pending），member
   无法读取已完成任务列表；完成后任务行从列表消失并给出 Toast 反馈。
   这是权限模型（默认拒绝 + 精确白名单）导致的预期阶段行为。
3. 记录标签使用服务端枚举（育儿/伴侣/老人/冲突/记忆/健康/其他），
   替换设计稿示例文案（"孩子成长"等不在 `JournalService.TAGS` 中会被
   400 拒绝）。
4. 页面级组件渲染测试未纳入 vitest（需要 Taro 渲染 harness）；
   页面状态覆盖依赖上述 lib 层 43 用例 + 开发者工具手动验收（W 类）。
   如需补齐可用 `@tarojs/test-utils` 后续追加。
5. `apps/miniapp/src/platform/index.ts` 通过 `process.env.TARO_ENV`
   在编译期选择 wechat/h5 适配器（ADP-02：H5 mock 仅供开发）。
6. oklch 设计 token 按同一数学定义（OKLab → sRGB）换算为 hex 写入
   `src/styles/_tokens.scss`，避免小程序内核 oklch 兼容性问题。

## 已知限制

- 冒烟脚本每次运行创建独立成员（`C端冒烟成员-<timestamp>`）：同一账号在
  同一 provider 下只能绑定一个身份（ARC-06），复用成员会触发
  409 `IDENTITY_ALREADY_BOUND`；本地验收库会累积少量冒烟成员，不影响功能。
- 真实微信登录（`WxMaWechatIdentityProvider`）需要真实 AppID/Secret 与
  微信开发者环境，本次以 fake provider 验证（计划允许的模拟绕过）。
- 小程序请求网关在源码中固定为 `http://localhost:8080/api/v1`
  （开发者工具本地联调）；发布前需切换为正式域名并在微信平台配置
  合法域名。

## 结论

自动化与构建、Owner 基线冒烟、C 端 API 冒烟、Testcontainers 集成测试
全部通过；代码审查类条目（R）随本记录与验收清单更新完成。发布签收
尚缺微信开发者工具手动验收（GATE-05/06 的 W/V 类条目），完成后再勾选
最终签收。
