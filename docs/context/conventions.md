# 约定

## 文档

- 文档以简体中文为主要记录语言；文件路径、代码、命令、类名/表名、API 路径等
  技术标识保留原文。
- 需求、计划、测试记录与日志使用带日期的文件。
- 稳定的产品/架构/设计决策保留在 Owner 文档中。
- 外部参考先放入 `docs/input`，再转化为需求。
- 避免重复存放权威内容；重定向文件仅用于兼容。

## 实现

- 后端保持为模块化单体。
- 优先使用仓库既有模式，而不是引入新抽象。
- API 业务逻辑保留在 `services/api` 中，不要放进 Next.js server actions。
- Java 后端构建使用 Maven；`services/api/pom.xml` 是构建模块接口。
- 在引入 OpenAPI 生成之前，共享 DTO 保留在 `packages/types` 中。
- 数据库 schema 变更使用 Flyway。

## 验证

- 代码变更至少要运行针对性测试。
- `CI=true pnpm verify` 是非 Docker 的完整验证路径。
- Docker Compose 验证为人工执行，除非被明确要求。
