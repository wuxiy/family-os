# P1.16D 手动清单模板交付

P1.16 易用性程序第四片 D 于 2026-10-25 完成：清单支持手动模板——
清单视图新增"从模板新建"面板（选择模板仅预填编辑器，创建仍走既有
路径），编辑既有清单时可"保存为模板"（数量并入条目文本）；V16
`family_list_templates` 迁移为每个家庭预置可删除的"出门 / 旅行"
示例，模板参与全量导出与全量删除，与清单实例完全解耦，AI 不参与，
模板不进入跨对象搜索。

验证：Web vitest 78/78、Playwright 合成 API 1440/375px 11/11、
`CI=true pnpm verify` 退出码 0；Testcontainers 真实 PostgreSQL 17
覆盖 seed/CRUD/删除隔离与全量删除联动。**真实远程 PostgreSQL 迁移
Gate 完整执行**：临时角色 + pg_hba 条目 → 本地 JAR 直连，Flyway
应用 V15+V16（该库此前停在 V14）→ 健康/登录/模板 CRUD 冒烟通过 →
数据、角色与 pg_hba 全部清理，终态 schema v16、模板表 owner 回归
familyos、仅剩 seed。证据见
`docs/testing/p1-16d-list-templates-2026-10-25.md`，实施记录见
`docs/plans/2026-10-25-p1-16d-list-templates.md`，设计增量见
`docs/design/app-overview.md` §23。

过程中的两个可复用事实：远程 Gate 需要为新角色在 pg_hba.conf 增加
scram 条目（现有条目只覆盖 familyos/postgres 用户）；DROP ROLE 前
须在 familyos 与 postgres 两个库分别 DROP OWNED。下一片为 E（记忆
候选高效审阅，纯前端）。
