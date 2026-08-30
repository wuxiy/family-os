# 约定

## 文档

- 文档以简体中文为主要记录语言；文件路径、代码、命令、类名/表名、API 路径等
  技术标识保留原文。
- 需求、计划、测试记录与日志使用带日期的文件。
- 稳定的产品/架构/设计决策保留在 Owner 文档中。
- 归属：稳定的决策归入 `docs/design`、`docs/architecture` 或
  `docs/context` 下的 Owner 文档；功能需求归入 `docs/requirements`；
  执行计划归入 `docs/plans`；验证记录归入 `docs/testing`；审计报告
  归入 `docs/audits`；原始参考资料与外部产品观察归入 `docs/input`；
  日报或决策日志归入 `docs/logs`。
- 当决策发生变化时，更新对应 Owner 文档，并在 `docs/logs` 添加一条
  简短的日志条目，说明先前决策为何改变。
- 外部参考先放入 `docs/input`，再转化为需求。
- 避免重复存放权威内容；重定向文件仅用于兼容。

## 实现

- 后端保持为模块化单体。
- 优先使用仓库既有模式，而不是引入新抽象。
- API 业务逻辑保留在 `services/api` 中，不要放进 Next.js server actions。
- Java 后端构建使用 Maven；`services/api/pom.xml` 是构建模块接口。
  除非有 ADR 取代此决策，否则不要重新引入 Gradle wrapper/config。
- 在引入 OpenAPI 生成之前，共享 DTO 保留在 `packages/types` 中。
- 数据库 schema 变更使用 Flyway。

## 验证

- 代码变更至少要运行针对性测试。
- `CI=true pnpm verify` 是非 Docker 的构建与单测验证路径，覆盖：Web
  与小程序 lint（`turbo lint`）、类型检查（`turbo typecheck`）、
  Web 与小程序构建（`turbo build`）、Java 单测（`mvn test`）、
  Java 打包（`mvn package -DskipTests`）、小程序单测
  （`pnpm --filter @family-os/miniapp test`）与冒烟脚本语法检查
  （`bash -n scripts/acceptance-smoke.sh`、`scripts/c-end-smoke.sh`）。
- `pnpm verify` 不执行验收冒烟；验收冒烟需另行运行
  `pnpm acceptance:smoke`（要求运行中的 API）。
- GitHub Actions（`.github/workflows/ci.yml`）在 push/PR 时执行
  `CI=true pnpm verify` 与 Web 单测。
- Docker Compose 验证为人工执行，除非被明确要求。
