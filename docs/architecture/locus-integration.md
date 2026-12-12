# Locus 家庭待办只读接入

Family OS 拥有家庭任务；Locus 只缓存指定家庭的 pending 任务展示投影，不提供修改任务的能力。此实现要求部署中恰有一个家庭；不接受请求指定家庭。不能使用 Owner Cookie 或成员 token 替代机器凭证。

## 机器凭证

Owner 已认证后调用 `/api/integrations/locus/v1/credentials`：POST 签发、GET 列出；POST `/credentials/{id}/revoke` 撤销。管理请求必须带 `X-Locus-Management: 1`，凭证只在签发响应出现一次（`token` 与 `subjectRef`），服务端仅保存 SHA-256 摘要；将 token 安全传给 Locus 服务端，禁止放入 URL、日志、仓库或浏览器代码。列表提供 id、主体引用、签发和撤销时间，不含 token。轮换时先给 Locus 配置新连接再撤销旧凭证；两者快照不混用。HTTP 连接须由可信 HTTPS 入口保护；未使用的凭证应撤销。

`GET /api/integrations/locus/v1/pending-tasks?purpose=display` 只接受专用 Bearer，检查凭证绑定的唯一家庭；只返回 id（字符串）、title、pending、dueDate 和 `modelUse: unknown`，超过 1000 条或 1 MiB 拒绝返回。缺授权、撤权、额外查询参数拒绝。任务内容、成员信息和来源链不返回。`purpose=model` 对所有连接拒绝（403 `MODEL_USE_DISABLED`）：目前无法可靠判定来源链和模型许可，不能把展示数据发给模型。接口不会调用会初始化设置的 `CloudPermission.isAllowed()`。读取使用数据库只读一致性事务；日志仅记录操作类型，不记录令牌或任务内容。

## 配置与验收

1. 先备份 Family OS 数据并验证恢复，按既有发布流程应用 Flyway V17；启用 HTTPS 并核验目标证书和单家庭范围。
2. 用 Owner 会话和上述管理 API 签发凭证；保存 token 到仅 Locus 进程所有者可读的普通文件（0600），记录 subjectRef。凭证不应在聊天或工单中传递。
3. Locus 配置 `LOCUS_FAMILY_OS_ORIGIN`（HTTPS origin）、`LOCUS_FAMILY_OS_IP`（预期连接 IP）、`LOCUS_FAMILY_OS_SUBJECT_REF` 和 `LOCUS_FAMILY_OS_TOKEN_FILE`，同步后在 Family OS 验证任务数量和日期。
4. 停用时先停止 Locus 同步、撤销凭证，按数据保留规则清理快照；不向 Family OS 回写。

在真实部署使用前，仍须检查用户授权、TLS 信任链、备份恢复和目标环境。家庭模型许可、来源链与跨源 Hermes/Magpie 尚未接入。
