# C 端小程序第一期（核心闭环）需求

> 日期：2026-08-21
>
> 状态：已确认（作为实施输入）
>
> 计划：`docs/plans/2026-08-21-c-end-phase1-implementation-plan.md`
>
> 设计：`docs/design/c-end/v0.2`（UI v0.2 已确认）
>
> ADR：`docs/adr/0002-c-end-taro-wechat-adapter.md`

## 1. 范围

第一期交付：

1. 微信小程序登录、邀请加入、会话恢复和退出。
2. 今日、快速记录、记录历史、记录详情、今日回顾、家庭计划、记忆候选、
   我的及设置二级页。
3. Owner Web 设置页的"家庭邀请码"管理区块（Web 端唯一计划内可见变化）。
4. 平台中立账号身份、成员权限白名单、记录归属校验和操作事件。

第一期不包含（第二期独立立项）：

- 提醒编辑、消息中心、未读角标、订阅消息授权、定时调度及任何渠道投递。
- 在 C 端创建或管理家庭成员、修改全局 AI 许可、导出或删除全部数据。
- 多家庭切换、通过邀请码新增 Owner、通过昵称认领成员。

## 2. 角色与权限

- **Owner**：仅来自既有 Web Cookie 会话，保持访问全部既有已认证 API。
- **member**：来自小程序会话（`member:{accountId}` loginId）。默认拒绝，
  仅开放 §3 白名单。Owner 的微信身份在小程序中也按 member 授权。
- 记录归属：member 只能修改、删除自己创建的日常记录；Owner 可管理全部
  记录。读取家庭内容不按作者分割，也不按 `sensitivity_level` 分割。

member 白名单（方法 + 精确路径 + 归属规则）：

| 方法 | 路径 | 归属规则 |
|---|---|---|
| GET | `/api/v1/c/auth/me` | 已认证 |
| POST | `/api/v1/c/auth/logout` | 已认证 |
| GET | `/api/v1/c/ai-status` | 只读，不暴露管理配置 |
| GET | `/api/v1/members` | 只读成员列表 |
| GET | `/api/v1/journals` | 同家庭 |
| POST | `/api/v1/journals` | 作者由服务端会话强制决定 |
| GET | `/api/v1/journals/recent-days` | 同家庭 |
| GET | `/api/v1/journals/{id}` | 同家庭 |
| PUT | `/api/v1/journals/{id}` | 同家庭且仅本人作者 |
| DELETE | `/api/v1/journals/{id}` | 同家庭且仅本人作者 |
| GET | `/api/v1/summaries` | 同家庭 |
| POST | `/api/v1/summaries` | 保持既有 AI/隐私约束 |
| GET | `/api/v1/suggestions` | 同家庭 |
| POST | `/api/v1/task-drafts/from-suggestion/{id}` | 同家庭，建议先成草稿 |
| POST | `/api/v1/tasks` | 同家庭 |
| GET | `/api/v1/tasks`（`scope=today` / `scope=overdue`） | 同家庭，两次独立请求 |
| POST | `/api/v1/tasks/{id}/complete` | 同家庭，必须带既有反馈 |
| POST | `/api/v1/tasks/{id}/skip` | 同家庭，必须带既有反馈 |
| GET | `/api/v1/memory-candidates`（`status=pending`） | 同家庭 |
| PATCH | `/api/v1/memory-candidates/{id}` | 同家庭 |
| POST | `/api/v1/memory-candidates/{id}/confirm` | 同家庭，敏感候选双重确认 |

白名单外的一切方法与路径（含未来新增接口）对 member 返回 403，
不改写为 404 或 200。

## 3. 认证契约

| 端点 | 说明 |
|---|---|
| `POST /api/v1/c/auth/wechat-login` `{code}` | 公开。已绑定身份签发 member 令牌；未绑定返回 409 `JOIN_REQUIRED` |
| `POST /api/v1/c/auth/join` `{inviteCode, wechatCode}` | 公开。按指定成员邀请码绑定身份并签发令牌 |
| `GET /api/v1/c/auth/me` | 已认证。返回当前成员、家庭摘要和会话信息 |
| `POST /api/v1/c/auth/logout` | 已认证。注销服务端会话 |

- member 令牌通过 `familyos_token` 请求头携带（Sa-Token
  `is-read-header: true`）；Owner HttpOnly Cookie 流保持不变。
- 匿名仅放行上述两个公开端点（精确匹配），`/me`、`/logout` 未登录返回
  401，已登录无权限返回 403。
- 账号禁用立即踢出会话，后续请求拒绝。

关键错误契约：

| 场景 | HTTP | 业务码/响应要求 |
|---|---:|---|
| 平台身份未绑定 | 409 | `JOIN_REQUIRED`，不自动重试 |
| 邀请无效、过期、撤销或已由他人使用 | 400 | 统一 `INVITE_UNAVAILABLE`，不泄露具体状态 |
| 平台身份已绑定其他账号 | 409 | `IDENTITY_ALREADY_BOUND` |
| join 失败次数超限（10 分钟 5 次） | 429 | 带 `Retry-After` |
| 未登录或会话失效 | 401 | 客户端清除本地令牌 |
| member 访问白名单外接口 | 403 | 不改写为 404 或 200 |
| 微信服务失败或响应不可解析 | 502 | `retryable=true`，不创建身份 |

## 4. 邀请码

- Owner 仅为指定现有家庭成员签发 8 位易读大写码（排除 `0/O/1/I/L`），
  默认 24 小时有效、一次性使用、可撤销；不支持昵称认领或自动建成员。
- 服务端只保存 HMAC-SHA256 摘要（密钥来自
  `FAMILYOS_INVITE_CODE_PEPPER`）与 `code_hint`（前 2 位 + 长度），
  明文只在创建响应中返回一次。
- join 按来源 IP 与邀请码摘要限制失败尝试（单实例内存实现，默认
  10 分钟 5 次）；核销在事务中锁定邀请码行，失败不消耗邀请码。
- 同一身份重复提交同一已成功 join 请求幂等签发会话；邀请码已被其他
  身份使用时拒绝。
- Owner 管理接口：`POST /api/v1/invite-codes`（需 `memberId`）、
  `GET /api/v1/invite-codes`、`DELETE /api/v1/invite-codes/{id}`
  （仅撤销未使用）。均为 Owner-only。

## 5. 数据模型（Flyway V15）

- `member_accounts`：`member_id` 唯一 FK `family_members`；不含
  `openid`、不含 Owner 权限字段；familyId 由成员派生。
- `account_identities`：`provider/provider_app_id/provider_subject`
  非空；`UNIQUE (provider, provider_app_id, provider_subject)`；同一
  账号同一 provider/App 只有一个身份。真实微信 `wechat-miniapp` 与假
  微信 `fake-wechat-miniapp` 命名空间隔离。
- `family_invite_codes`：`code_digest` 唯一；绑定
  `target_member_id`；一次性（`used_at`/`redeemed_account_id`）。
- `family_activity_events`：只追加；记录
  `actor_type/actor_account_id/actor_member_id/event_type/entity_type/entity_id/metadata/occurred_at`；
  metadata 只保存最小引用，不复制日记正文等敏感内容。

## 6. 事件目录

以下变更与业务数据同事务写入 `family_activity_events`：

| eventType | entityType | 触发 |
|---|---|---|
| `journal.created` / `journal.updated` / `journal.deleted` | journal | 日常记录写操作 |
| `task.created_from_suggestion` | task | 建议确认并创建任务 |
| `task.completed` / `task.skipped` | task | 任务完成/跳过（含反馈分） |
| `memory_candidate.confirmed` / `memory_candidate.rejected` | memory_candidate | 记忆候选处理 |
| `invite_code.redeemed` | invite_code | 邀请码核销 |
| `identity.bound` | account_identity | 平台身份绑定 |

事件只做审计与第二期通知事实来源；第一期没有消费者、投递状态或调度器。

## 7. 配置项

| 变量 | 默认 | 说明 |
|---|---|---|
| `FAMILYOS_C_END_ENABLED` | `false` | C 端总开关；关闭时不注册 C 端端点 |
| `FAMILYOS_WECHAT_APPID` / `FAMILYOS_WECHAT_SECRET` | 无 | 真实微信小程序凭证 |
| `FAMILYOS_WECHAT_FAKE_ENABLED` | `false` | 仅 `local/test` 可开启 |
| `FAMILYOS_INVITE_CODE_PEPPER` | 无 | 邀请码 HMAC 密钥；C 端启用后必须为强值 |
| `FAMILYOS_INVITE_CODE_TTL_HOURS` | `24` | 邀请码有效期 |
| `FAMILYOS_TRUSTED_PROXIES` | 空 | 可信反向代理列表（精确 IP 或 IPv4 CIDR，逗号分隔）。只有来自这些地址的请求才解析 `X-Forwarded-For` 计算加入限流来源；为空时一律使用直连地址，直连伪造 header 无法绕过限流 |

C 端启用后：假模式开启但环境不允许、或真实模式缺 AppID/Secret、或
pepper 缺失/弱值时，启动失败，不自动降级。

部署边界：API 直接暴露（无反向代理）时保持 `FAMILYOS_TRUSTED_PROXIES`
为空；经 Nginx 等反代转发时必须将其内网地址加入该列表，否则所有请求
会按代理 IP 共享一个限流桶。

## 8. AI 与隐私约束（不回退）

- AI 生成的行动在用户确认前保持草稿（先 `task-drafts/from-suggestion`
  再 `tasks`）。
- 单条记录可关闭 AI（`aiAllowed=false` 不进入 AI 上下文）；云端 AI
  许可在 C 端始终可见但 member 不可修改（只读 `GET /c/ai-status`）。
- 记忆候选人工确认前不进入长期记忆；敏感候选继续双重确认。
- 不新增 `daily_journals.title`；列表标题由正文首个非空句派生。

## 9. 验收标准

见 `docs/plans/2026-08-21-c-end-phase1-acceptance-checklist.md`；
发布门槛为该清单全部条目通过并留有证据。
