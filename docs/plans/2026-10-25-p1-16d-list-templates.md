# P1.16D 手动清单模板实施计划

> 日期：2026-10-25
> 状态：已完成
> 需求：`docs/requirements/2026-10-25-p1-16-web-usability-uplift.md` 切片 D

## 目标

把重复型家庭清单（如出门准备）从逐项手输降为一次模板建单；模板是
纯手动的家庭数据，AI 不生成、不推荐。

## 实现

### API（`com.familyos.list` 内新增模板类，V16 迁移）

1. `V16__family_list_templates.sql`：`family_list_templates`
   （family_id、title ≤120、list_type 白名单、items TEXT[] ≤100、
   时间戳），不引用清单实例；为每个家庭预置一行可删除的
   "出门 / 旅行"示例模板。
2. `FamilyListTemplateController/Service/Repository`：
   `GET /api/v1/list-templates`、`POST`（标题 strip 非空、类型白名单、
   条目 strip 去空 ≤100；Bean Validation 拒绝空元素）、
   `DELETE /{id}`（不存在 404）。
3. `DataExportService.EXPORT_TABLES` 与
   `DataManagementController.DELETE_ORDER` 均纳入新表。

### Web

4. `packages/types`：`FamilyListTemplate`、`FamilyListTemplateRequest`；
   `lib/family-lists.ts` 增加模板三函数。
5. `FamilyListEditor`：新增 `seed`（模板预填标题/类型/条目，仅 mount
   生效，tasks 页用 key 重建）与 `onSaveAsTemplate`（仅编辑模式显示
   "保存为模板"，条目文本并入数量如 `纸尿裤 ×2 包`）。
6. `ListTemplatePanel`：清单视图"从模板新建"按钮展开；模板卡展示
   类型、条目数与前 6 条预览；"用这个模板"仅预填编辑器种子，
   创建仍走既有 `POST /lists` 路径（生命周期与 P1.11 关联语义不变）；
   模板可删除（含 toast 反馈）。

## 验证

1. `FamilyListTemplateServiceTest`（Testcontainers PG 17）：迁移 seed
   内容（共享容器被全量删除测试先清空时按 assumption 跳过，全新
   容器单跑验证）、创建校验与 strip、删除模板不影响由其创建的
   清单。`DataManagementControllerTest` 扩展：seed 模板随全量删除
   清空。`FullExportServiceTest` 因 EXPORT_TABLES 扩展自动覆盖。
2. Web vitest `78/78`（新增 `list-templates.test.tsx` 7 例：面板
   渲染/选择回调/删除与失败 toast/空态；编辑器 seed 预填与创建
   请求、保存为模板文本并入、按钮条件显示）。
3. `CI=true pnpm verify` 退出码 0。
4. Playwright 合成 API 1440/375px `11/11`：面板与预览、预填标题/
   条目、修改条目后创建走 `POST /lists`、保存为模板调
   `POST /list-templates`、删除模板调 `DELETE /list-templates/3`、
   两档视口无溢出。
5. 远程 PostgreSQL 迁移 Gate（真实库 18.4）：临时角色
   `familyos_gate_v16`（pg_hba 增条目）→ 本地 JAR 直连，Flyway
   校验 16 个迁移并应用 V15+V16（该库此前停在 V14）→ 健康/登录
   200 → `GET /list-templates` 返回 seed → POST/DELETE/重复 DELETE
   冒烟通过 → Gate 数据清理、`REASSIGN/DROP OWNED/DROP ROLE`、
   pg_hba 条目移除；终态：schema v16、模板表 owner=familyos、
   仅剩 seed 一行。结果见
   `docs/testing/p1-16d-list-templates-2026-10-25.md`。

## 完成定义

- 从模板建单等价于手动新建（同一路径），模板与清单实例互不影响。
- 模板进入全量导出与全量删除；无 AI 参与。
