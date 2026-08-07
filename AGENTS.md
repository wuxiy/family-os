# FamilyOS Agent 指南

本仓库采用 Attractor-Guided Engineering 风格的文档布局。
从 `docs/index.md` 开始，在修改产品、架构或实现之前，先阅读上下文文件。

## 阅读顺序

1. `docs/index.md` - 文档地图。
2. `docs/context/project-context.md` - 当前的产品与交付状态。
3. `docs/context/source-of-truth-and-precedence.md` - 文档冲突时以谁为准。
4. `docs/context/codebase-map.md` - 仓库与模块地图。
5. 相关的 Owner 文档：
   - 产品基线：`docs/design/product-plan.md`
   - UI 基线：`docs/design/app-overview.md`
   - 技术基线：`docs/architecture/system-baseline.md`
6. `docs/requirements` 或 `docs/plans` 下当前生效的需求或计划。

## 工作规则

- 除非任务明确要求修改，否则保持 P1 验收基线不变。
- 优先采用小步、可评审的变更，测试规模与风险相匹配。
- 不要以附带变更的方式引入多智能体编排、Redis、MinIO、pgvector 或原生移动端；
  这些需要显式的需求更新。
- Java 后端的构建接口是 Maven（`services/api/pom.xml`）。除非有 ADR 取代
  此决策，否则不要重新引入 Gradle wrapper/config。
- AI 提供商默认为 DeepSeek。根据当前产品决策，家庭数据可以发送到云端模型，
  但 UI 必须让云端 AI 许可保持可见。
- AI 生成的家庭行动在用户确认之前必须保持为草稿。
- Docker 验证默认手动执行，除非用户明确要求。

## 文档规则

- 文档以简体中文为主要记录语言；文件路径、代码、命令、类名/表名、API 路径等
  技术标识保留原文。
- 稳定的决策归入 `docs/design`、`docs/architecture` 或 `docs/context`
  下的 Owner 文档。
- 功能需求归入 `docs/requirements`。
- 执行计划归入 `docs/plans`。
- 验证记录归入 `docs/testing`。
- 审计报告归入 `docs/audits`。
- 原始参考资料与外部产品观察归入 `docs/input`。
- 日报或决策日志归入 `docs/logs`。

当决策发生变化时，更新 Owner 文档，并添加一条简短的日志条目，说明
先前决策为何改变。
