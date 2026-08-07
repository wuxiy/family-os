# Sa-Token 安全加固验证 — 2026-08-06

范围：按照
`docs/audits/2026-08-06-release-readiness-audit.md` §1.1 进行的后端安全加固
—— 以 Sa-Token 替换
`SessionToken` + Spring Security；登录锁定；移除默认密码；
CORS/cookie-Secure 外部化；HTTP 500 信息脱敏；移除 dev-profile 中的
`flyway.clean-disabled`。

## 自动化检查

- `mvn clean test -Dapi.version=1.44`：**175 个测试，0 失败，0 错误，0
  跳过**。这是首次记录到所有 Testcontainers
  集成测试全部实际执行的一次运行（此前有 7–10 个被跳过）。
- `CI=true pnpm verify`：lint（tsc）、Next.js 生产构建、`mvn test`、
  可执行 JAR 打包、acceptance-smoke 语法检查 —— 见本文件下方的结果说明。
  本次变更未改动前端源码。
- 新增/变更的覆盖：
  - `AuthControllerTest`（Testcontainers）：登录设置 HttpOnly
    `familyos_token` cookie；密码错误返回 401；连续 5 次失败锁定账户
    （此后即使密码正确也会被拒绝并返回锁定提示）；登出在服务端吊销会话
    （之后使用同一 cookie 返回 401）；缺少 cookie 时返回前端所期望的
    精确 `UNAUTHORIZED` ApiError JSON。
  - `AuthControllerUnitTest`：密码错误的失败计数；已锁定账户
    被拒绝且不计数。
  - `OwnerPasswordValidatorTest`：空白/弱密码导致启动失败；强密码
    可通过。
  - `GlobalExceptionHandlerTest`：未知异常返回脱敏后的固定消息，
    不泄露内部细节；Sa-Token 异常映射为 401 ApiError 结构。

## 过程中顺手修复的潜在缺陷

- Testcontainers 1.20.0 -> 1.21.3；OrbStack 需要 `-Dapi.version=1.44`
  才能运行 Maven 测试（环境特定，未写入 pom）。
- `jdbc:tc:` 测试类现在声明
  `spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver`。
- `MemoryConfirmationTest`：种子日期移至 2026-06-20（共享容器数据库
  与 `JournalStalePropagationTest` 冲突），并在其原始 INSERT 中补充了
  `source_id`（V3 已将该列设为 NOT NULL）。
- 不要新增 `src/test/resources/application.yml`：它会在测试上下文中
  整体遮蔽主 `application.yml`。

## 手动 / 暂缓项

- 针对运行中的完整环境进行登录/登出的浏览器冒烟：暂缓到下一次
  自用会话（前端未改动；cookie 名称与 401 JSON 均保持不变）。
- Docker Compose 全栈：策略不变 —— 在可访问镜像仓库时手动执行。
  Compose 现在在缺少 `FAMILYOS_OWNER_PASSWORD` 时会快速失败。
- API 现在会拒绝以空白/弱 owner 密码启动；本地开发必须在
  `.env` 中设置 `FAMILYOS_OWNER_PASSWORD`。
