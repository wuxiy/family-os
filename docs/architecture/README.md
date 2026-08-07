# 架构

稳定的架构 Owner 文档存放在这里。

- `system-baseline.md` - monorepo、Web/PWA、Spring Boot API、AI、数据与长期架构。

当前实现有意比长期架构更窄：

- JDK 21 与 Spring Boot 3.5.3 是 P1 运行时。
- Maven 是 Java 后端的构建接口。
- Spring Boot 4 / Spring AI 2 仍是升级目标。
- PostgreSQL 已启用；pgvector、Redis 和 MinIO 处于延后状态，除非某个需求
  明确激活它们。
