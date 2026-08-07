# Maven 迁移验证

> 日期：2026-07-02
> 范围：后端 Java 构建接口从 Gradle 迁移到 Maven

## 结果

部分验证通过。

## 已通过

- 本地 Maven 可用：

```text
Apache Maven 3.9.12
Java version: 25.0.1
```

- 静态迁移已完成：
  - 新增 `services/api/pom.xml`。
  - 根目录 pnpm 脚本改为调用 Maven。
  - API Dockerfile 使用 Maven 构建阶段。
  - Gradle wrapper/配置文件已移除。
  - 架构 Owner 文档和 ADR 已更新。

## 受阻项

`mvn test` 无法在当前沙箱中完成，因为 Maven 需要写入
`~/.m2/repository`，该目录位于可写工作区之外。

曾尝试以提升权限重跑，但因当前用量上限已达而被环境拒绝。这是环境限制，
并非已确认的 Maven 配置失败。

## 手动验证

在本地运行：

```bash
cd services/api
mvn test
mvn package -DskipTests
```

或通过根目录脚本：

```bash
pnpm test:api
pnpm build:api
```
