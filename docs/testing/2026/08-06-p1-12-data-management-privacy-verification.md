# P1.12 数据管理与隐私验证 — 2026-08-06

范围：`docs/requirements/2026-08-06-p1-12-data-management-privacy.md` ——
运行时云端 AI 许可开关、完整 JSON 导出、双重确认的全部数据删除。

## 自动化检查

- `mvn clean test -Dapi.version=1.44`：**183 个测试，0 失败，0 错误，0
  跳过**（所有 Testcontainers 集成测试均实际执行；较
  Sa-Token 基线 +8）。
- `CI=true pnpm verify`：tsc lint、Next.js 生产构建、`mvn test`、
  可执行 JAR 打包、冒烟语法 —— **全部通过**（verify 运行因未传递
  `-Dapi.version=1.44` 而跳过 17 个依赖 Docker 的测试；
  上方的 clean 运行则执行了它们）。
- 新增覆盖：
  - `CloudPermissionTest`（有序，Testcontainers）：首次读取时从
    环境变量默认值惰性初始化；`setAllowed(false)` 使 `requireAllowed`
    抛出 `CLOUD_MODEL_DISABLED`；重新开启后恢复。
  - `DataManagementControllerTest`（有序，Testcontainers）：密码错误
    返回 401；确认文本错误返回 400；确认删除后业务表清空但保留一行
    `families` 记录；对已清空的数据库再次调用仍返回 200。
  - `FullExportServiceTest`（Testcontainers）：导出包含全部 24 个表
    键；pg 数组导出为 JSON 数组；jsonb 导出为解析后的对象；
    日期导出为 ISO 字符串。
  - `AiSettingsControllerUnitTest`：GET 读取实时许可状态；PUT 委托给
    `setAllowed` 并返回新状态。
  - 全部六个 AI 服务单元测试套件已适配 `BooleanSupplier`
    构造函数签名（38/38 全绿）。
- 前端：`pnpm typecheck` 干净通过（设置页开关、完整导出
  下载、危险区删除流程）。

## 行为说明

- `FAMILYOS_AI_CLOUD_ALLOWED` 现在仅作为初始默认值；已有部署在用户
  切换该设置之前不会出现任何行为变化。
- 删除操作要求登录 + owner 密码 + 精确输入文本 `删除全部数据`，
  在单个事务中执行，先将 reviews<->experiments 的外键环置空，
  并在服务端记录日志且不包含隐私内容。

## 手动 / 暂缓项

- 使用 Fake AI 对设置页（开关、JSON 下载、删除流程）进行浏览器
  走查：暂缓到下一次自用会话；届时建议同时检查桌面端/375px。
- 数据导入/恢复与备份仍属于运维里程碑范围。
