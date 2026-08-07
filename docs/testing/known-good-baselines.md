# 已知良好基线

## P1 非 Docker 基线

记录：`2026/06-27-p1-mvp-acceptance-status.md`

已知良好命令：

```bash
CI=true pnpm verify
```

范围：

- 前端 lint/构建。
- 后端测试与 Maven 打包。
- 冒烟脚本语法检查。
- P1 记录-总结-行动-记忆行为。

范围之外：

- Docker Compose 全栈验证。
- 真实 DeepSeek 自动化集成。

## Maven 迁移说明

记录：`2026/07-02-maven-migration-verification.md`

后端构建接口已迁移到 Maven。完整的 Maven 测试/打包验证尚待本地执行，
因为本次运行期间沙箱无法写入 owner 的 Maven 仓库。

## P1.10 旅行计划基线

记录：`2026/07-30-p1-10-family-travel-plans-verification.md`

已知良好命令：

```bash
CI=true pnpm verify
```

附加 Gate：

- 真实 PostgreSQL 18.4 从 V10 迁移到 V11。
- 行程创建/编辑、日程生命周期、完成/重开/归档均通过。
- 家庭计划旅行视图在 1280 x 900 和 375 x 812 下通过，
  无水平溢出或浏览器控制台错误。

## P1.11 出行准备清单基线

记录：`2026/07-30-p1-11-trip-preparation-lists-verification.md`

已知良好命令：

```bash
CI=true pnpm verify
```

附加 Gate：

- 真实 PostgreSQL 18.4 从 V11 迁移到 V12。
- 已有清单关联、事务性创建并关联、幂等、归属冲突、
  已完成行程保护和解除关联保留均通过。
- 家庭计划在 1280 x 900 和 375 x 812 浏览器检查中通过，
  无水平溢出、框架浮层或控制台错误/警告。
