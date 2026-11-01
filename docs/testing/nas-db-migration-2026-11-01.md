# NAS 数据库切换：阿里云 PG → NAS 本机 PG（2026-11-01）

## 背景与动机

2026-11-01 上午公网访问 `https://dev-familyos.cywu.heiyu.space` 时，
带登录态的业务接口（members / suggestions / ai/settings / journal 等）
批量返回 500。排查结论：

- 直接原因是 API（`familyos-dev.service`）的 Hikari 连接池到阿里云
  PostgreSQL（`8.137.125.213:5432/family-os`）的连接全部失效，
  事务拿不到连接，`CannotCreateTransactionException` → 500。
- 根因是 NAS 家宽出口 ↔ 公网 PG 之间的中间设备会静默掐断空闲约
  1–2 分钟的 TCP 连接：自 10-28 09:24 服务重启后 2 分钟起，
  housekeeper 持续报 `connection has been closed`（累计 2269 次），
  而服务端 PG 日志无任何终止记录（成功/被掐连接均不落日志）。
  10-28~10-31 无人访问（DispatcherServlet 直至 11-01 11:18 才初始化），
  首次访问即全量失败。
- 服务端 PG 本身健康：`pg_isready` 通、明文连接可走到密码校验层；
  应用此前以 `postgres` 账号经 `host all postgres 0.0.0.0/0` 行准入。
- 仓库内 `application.yml` 仅设 `max-lifetime: 29min`，远大于掐断阈值。

按 Owner 决策，改为连接 NAS 本机已有的共享 PostgreSQL 实例，
彻底消除公网链路这一不稳定因素（原计划的 Hikari keepalive 加固
随之不再必要，未做附带变更）。

## 目标实例

- NAS 本机共享 PG：`/home/dev/svc/postgres`，Docker 容器 `postgres`
  （`everglow/postgres:18.6-vector0.8.6`，PG 18.6），宿主发布 5432。
- 该实例为多项目共享（radar / health_os / teacher_os / coder_os /
  workos_authentik / everglow），命名约定 `<项目>_nas` 库 +
  `<项目>_app` 角色。
- FamilyOS 按约定新增：库 `family_os_nas`、角色 `familyos_app`
  （密码仅存 NAS `.env`，root `0600`）。
- `pg_hba.conf` 追加一行（与既有各项目一致）：
  `host family_os_nas familyos_app 172.22.0.1/32 scram-sha-256`
  （宿主机经发布端口进容器的固定源 IP），`pg_reload_conf()` 生效。

## 数据迁移与切换

- 迁移方式：阿里云 `sudo -u postgres pg_dump -Fc family-os` 流式
  恢复到本机 `pg_restore -U familyos_app -d family_os_nas
  --no-owner --no-privileges`。源库约 10 MB、31 张表。
- 核验：表数量 31、`flyway_schema_history` 版本 16、
  `family_list_templates` seed 1 行，且全部 18 张有数据表的
  `n_live_tup` 与源库逐表一致。
- NAS `.env` 切换（改前备份为 `.env.bak-20261101-nasdb`）：
  - `DATABASE_URL=jdbc:postgresql://127.0.0.1:5432/family_os_nas`
  - `DATABASE_USERNAME=familyos_app`
  - `DATABASE_PASSWORD=<新生成强密码>`
- `familyos-dev.service` 重启后：Hikari 连接池对本机库 Start
  completed，Flyway 识别 schema 已在 v16（未执行迁移，仅一条
  "Flyway 未测试 PG 18.6" 的告警，与源库 18.4 时的性质相同）。

## 验收

- 公网登录探测返回业务错误「密码错误」（0.22s，真实读库），
  `/api/v1/members` 未登录 401，Web `/login` 200。
- `/actuator/health` 返回 `{"status":"UP"}`（切换前该端点因等连接
  会挂起 30s）。
- 本机 PG `pg_stat_activity`：`familyos_app` 10 条连接，空闲窗口
  （>2 分钟，超过原公网掐断阈值）后复检保持 10，`api.log` 中
  `Failed to validate` / ERROR 为 0。

## 回滚

阿里云 `family-os` 库未做任何修改，完整保留为回滚源：
将 `.env.bak-20261101-nasdb` 恢复为 `.env` 后
`sudo systemctl restart familyos-dev.service` 即回到切换前状态
（回到公网链路，原空闲连接问题会复现，仅作应急）。

## 遗留与建议

- 阿里云 PG（8.137.125.213:5432）公网明文暴露且日志中持续出现
  扫描爆破；本应用不再依赖它后，建议后续收紧安全组/关闭公网
  5432 或至少开启 SSL（该服务器 `ssl=off`）。未在本次操作中处理。
- 本机 PG 的 `backup/` 目录已由实例维护方使用，FamilyOS 未额外
  配置备份策略；建议后续纳入实例级备份时覆盖 `family_os_nas`。
