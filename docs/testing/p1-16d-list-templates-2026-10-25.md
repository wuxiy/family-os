# P1.16D 手动清单模板验证 — 2026-10-25

范围：`docs/requirements/2026-10-25-p1-16-web-usability-uplift.md`
切片 D。后端在 `com.familyos.list` 新增模板 CRUD（V16 迁移、无 AI），
接入全量导出与全量删除；Web 清单视图新增模板面板、编辑器预填与
"保存为模板"。

## Java（Testcontainers PostgreSQL 17，DOCKER_HOST 指向 OrbStack）

- `FamilyListTemplateServiceTest` 3 例 + `DataManagementControllerTest`
  扩展 + `FullExportServiceTest`：合计通过。迁移 seed 断言采用
  assumption：共享容器中被全量删除测试先清空时跳过，全新容器单跑
  （3/3）验证 seed 内容。
- `CI=true pnpm verify` 退出码 0。

## Web

- vitest `78/78`（新增 7 例）；ESLint、typecheck、生产构建通过。
- Playwright Chromium + 合成 API 1440/375px `11/11`：模板面板与条目
  预览、预填（标题/类型/条目）、修改后创建走既有 `POST /lists`、
  保存为模板与删除模板的 API 调用、无横向溢出、无页面/控制台错误。

## 远程 PostgreSQL 迁移 Gate（真实开发库 18.4）

按历次 Gate 模式执行并完整清理：

1. 服务器创建临时角色 `familyos_gate_v16`（GRANT familyos 成员 +
   pg_hba 两条 scram 条目）。
2. 本地 JAR 直连：Flyway 校验 16 个迁移、应用 V15（该库此前停在
   V14，V15 属 C 端第一期已交付迁移）与 V16，库至 v16；API 启动，
   健康 200。Flyway 对 PostgreSQL 18 的兼容性警告为既有已知项。
3. API 冒烟：Owner 登录 200（Gate 专用运行时密码）；`GET
   /list-templates` 返回 seed"出门 / 旅行"（6 条目）；POST 创建
   "Gate 冒烟模板"成功，DELETE 200、重复 DELETE 404；搜索接口
   正常返回（模板不在搜索范围，符合设计）。
4. 清理：Gate 模板数据已删（终态模板表仅剩 seed 一行）；逐库
   `DROP OWNED` + `DROP ROLE familyos_gate_v16` 成功；pg_hba 两条
   gate 条目移除并 reload（服务器上不残留备份文件）；本地密码
   临时文件删除。终态核验：`flyway_schema_history` 版本 16、
   `family_list_templates` owner=familyos、角色列表无 gate 残留。

截图与脚本保存在仓库外 `/tmp/familyos-p1-16d/`。

## 未覆盖

- Safari 与实体手机未复测；未执行 NAS 发布。
- 模板无编辑接口（保存新模板代替修改），按需求最小面交付。
