# P1.9 实现验证

> 日期：2026-07-25
> 范围：实现、Fake API/浏览器 Gate 与真实 PostgreSQL Gate
> 结果：通过；真实 PostgreSQL V9 -> V10/API Gate 通过，但 Flyway
> 对 PostgreSQL 18 存在兼容性警告；7 天自用仍待完成

## 已交付

- `POST /api/v1/action-drafts` 恰好返回一个 `task`、`list` 或 `question`
  载荷，并支持一步式的偏好类型纠正。
- 行动草稿的提示词上下文仅限于当前输入、本地日期/时区以及家庭成员的显示名称/角色。
- Flyway V10 定义了家庭准备清单、清单项以及任务/清单的来源草稿幂等性。
- 已确认清单与手动清单支持进行中/已完成/已归档查询、清单项的创建/编辑/删除/勾选、
  自动完成、重新打开与归档。
- 首页 AI 收件箱渲染可编辑的任务/清单草稿或澄清问题。已有的
  `/tasks` 路由以家庭计划的形式展示，包含任务/清单视图。

## 自动化验证

命令：

```bash
CI=true pnpm verify
```

结果：

- 前端 lint：通过。
- TypeScript：通过。
- Next.js 生产构建：通过。
- Maven 测试：运行 160 个，0 失败，0 错误，7 个因环境原因跳过。
- 跳过测试的 Maven package：通过；产出了可执行 JAR。
- `git diff --check`：在文档收尾前通过。

新增的后端聚焦覆盖包括：

- task/list/question 的 Fake AI 分类与偏好类型纠正；
- 行动草稿校验与提示词加载；
- 清单创建、草稿键幂等性、自动完成、重新打开与清单项生命周期；
- 任务草稿键幂等性回归覆盖。

## 浏览器 Gate

环境：

- Codex 应用内浏览器。
- 使用确定性本地 Fake API 的 Next.js 开发构建。

在 1280 x 900 与 375 x 812 两种尺寸下验证：

1. 首页 AI 收件箱生成了一份可编辑的清单草稿。
2. 确认草稿后打开了家庭计划的清单视图。
3. 勾选最后一个未完成项后，清单从进行中变为已完成。
4. 已完成视图显示了完整进度与重新打开操作。
5. 页面标识、加载/遮罩状态与主要交互均正确。
6. 浏览器控制台无错误或警告。
7. 两种尺寸下文档宽度均与视口宽度一致；无水平溢出。

## 真实 PostgreSQL Gate（2026-07-29）

- 开发服务器从官方 PGDG 仓库安装了 PostgreSQL 18.4；
  `postgresql-18` 已启用并处于活动状态。
- 本地 Spring Boot API 通过 SSH 隧道连接到远程 `familyos` 数据库。
  Flyway 校验并应用了截至 V10 的全部十个迁移。
- `/actuator/health` 返回 200；登录、`/families/me` 与清单查询均返回 200。
- 手动清单生命周期通过：创建 → 勾选最后一项 → 已完成 → 重新打开 →
  归档。返回的状态依次为 `active`、`completed`、`active`、`archived`。
- 重复使用相同的清单 `sourceDraftKey` 返回相同的清单 id；
  关闭云端模型时的行动草稿请求返回了预期的 `CLOUD_MODEL_DISABLED` 错误。
- 验证完成后删除了测试清单与清单项；远程数据库的 `family_lists` 和
  `family_list_items` 表中均为零行。
- Flyway 警告该版本仅测试过最高到 PostgreSQL 17 的支持。PostgreSQL 18.4
  迁移成功，但发布前应升级 Flyway 或评估严格的 PostgreSQL 17 兼容性。

## 剩余 Gate

以下事项有意不标记为通过：

1. 完成 P1.8/P1.9 的 7 天自用记录，并评估清单使用率、编辑比例、
   确认时长与遗漏减少评分。

按仓库约定，Docker API/Web 镜像验证仍保持手动执行。
