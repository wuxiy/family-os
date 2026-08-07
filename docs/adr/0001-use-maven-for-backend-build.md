# ADR-0001：后端构建使用 Maven

> 日期：2026-07-02
> 状态：已接受

## 背景

后端最初使用 Gradle 搭建脚手架。项目负责人拥有完整的本地 Maven 环境，
且对 Maven 更为熟悉。继续保留 Gradle 作为 Java 后端构建接口，会在本地开发、
脚本、Docker 和文档之间制造摩擦。

## 决策

使用 Maven 作为 Java 后端的构建接口。

规范的后端构建模块是：

```text
services/api/pom.xml
```

主要命令：

```bash
cd services/api && mvn spring-boot:run
cd services/api && mvn test
cd services/api && mvn package -DskipTests
```

Gradle wrapper/配置已从后端移除。

## 影响

- 局部性提升：依赖、测试和打包的实现集中在 `pom.xml` 中。
- 杠杆效应提升：根目录 pnpm 脚本、Dockerfile 和手动开发者命令共用同一个 Maven 接缝。
- 未来的后端依赖变更应更新 `pom.xml`，而不是引入第二个 Java 构建适配器。
- 既有的历史计划可能提及 Gradle 作为先前背景，但当前的 Owner 文档和脚本必须使用 Maven。
