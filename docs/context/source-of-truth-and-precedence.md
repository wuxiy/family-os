# 事实来源与优先级

当文档之间发生冲突时，按以下顺序处理：

1. 当前对话中用户的明确指示。
2. `docs/requirements` / `docs/plans` 下活跃的需求或计划。
3. `docs/adr` 下已接受的 ADR。
4. `docs/design`、`docs/architecture` 和 `docs/context` 下稳定的 Owner 文档。
5. 历史日志、旧计划与归档笔记。
6. README 片段与兼容性重定向文件。

## Owner 文档

| 领域 | Owner 文档 |
|---|---|
| 产品愿景与路线图 | `docs/design/product-plan.md` |
| UI 与交互设计 | `docs/design/app-overview.md` |
| 技术架构 | `docs/architecture/system-baseline.md` |
| 长期有效的架构决策 | `docs/adr` |
| AI 隐私与确认策略 | `docs/context/ai-autonomy-policy.md` |
| 活跃需求 | `docs/requirements/README.md` |
| 交付与验证状态 | `docs/testing/README.md` |

## 冲突处理

- 如果某项需求有意变更了 Owner 文档，应在同一次变更中更新 Owner 文档，
  或添加一条日志说明暂时性的偏离。
- 不要将旧的根目录重定向文件视为权威内容。
- 除非活跃需求包含，否则不要从长期路线图章节推断实现范围。
