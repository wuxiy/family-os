# FamilyOS Agent 指南

FamilyOS 是面向单个私人家庭的 AI 原生家庭操作系统
（Next.js Web/PWA + Java Spring Boot API + PostgreSQL + DeepSeek）。

修改产品、架构或实现之前，从 `docs/index.md` 进入文档地图；
文档冲突时以 `docs/context/source-of-truth-and-precedence.md` 为准。

## 命令

- Node 侧使用 pnpm（不是 npm）+ Turborepo；Java 后端使用 Maven
  （`services/api/pom.xml`），不要引入 Gradle。
- 非 Docker 验证：`CI=true pnpm verify` 覆盖类型检查、构建与 Java
  单测，但不执行验收冒烟；冒烟另行运行 `pnpm acceptance:smoke`
  （需运行中的 API）。

## 硬性规则

- 文档以简体中文为主要记录语言；文件路径、代码、命令、类名/表名、
  API 路径等技术标识保留原文。
- 除非任务明确要求修改，否则保持 P1 验收基线不变。
- 不要以附带变更的方式引入多智能体编排、Redis、MinIO、pgvector 或
  原生移动端；这些需要显式的需求更新。
- AI 生成的家庭行动在用户确认之前必须保持为草稿；云端 AI 许可在
  UI 中保持可见。

## 按需阅读

| 主题 | 文档 |
|---|---|
| 仓库约定（实现 / 验证 / 文档归属 / Docker 手动验证） | `docs/context/conventions.md` |
| AI 隐私、确认与安全规则 | `docs/context/ai-autonomy-policy.md` |
| 当前交付状态与活跃需求 | `docs/context/project-context.md` |
| 代码结构与模块地图 | `docs/context/codebase-map.md` |
| 技术架构与长期方向 | `docs/architecture/system-baseline.md` |
