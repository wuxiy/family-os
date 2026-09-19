<div align="center">

<img src="./apps/web/app/icon.svg" alt="FamilyOS 图标" width="88" height="88" />

<h1>FamilyOS</h1>

<p><strong>面向单个私人家庭的 AI 原生家庭操作系统</strong></p>

<p>记录生活，形成行动，沉淀记忆，让家庭经验可以被理解、复用与传承。</p>

[![CI](https://img.shields.io/github/actions/workflow/status/wuxiy/family-os/ci.yml?branch=main&style=flat-square&label=CI)](https://github.com/wuxiy/family-os/actions/workflows/ci.yml)
[![Node.js 24](https://img.shields.io/badge/Node.js-24-339933?style=flat-square&logo=nodedotjs&logoColor=white)](https://nodejs.org/)
[![pnpm 11.7](https://img.shields.io/badge/pnpm-11.7-F69220?style=flat-square&logo=pnpm&logoColor=white)](https://pnpm.io/)
[![Java 21](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://openjdk.org/)

[核心能力](#核心能力) · [快速开始](#快速开始) · [本地开发](#本地开发) · [部署](#部署) · [验证](#验证) · [项目文档](#项目文档)

</div>

FamilyOS 不是一个普通的家庭待办工具，也不以聊天框作为产品中心。它把家庭记录、AI 总结、可执行行动、反馈证据和长期记忆组织成一条由用户掌控的闭环：

```text
记录今天 → 手动生成 AI 总结 → 确认行动 → 跟踪与反馈 → 确认家庭记忆
```

> [!IMPORTANT]
> 当前交付边界是**单个私人家庭、自托管使用**。项目不是多租户 SaaS，也不能仅凭构建或健康检查结果视为已达到公开发布标准。最新交付与验收状态以 [`docs/context/project-context.md`](./docs/context/project-context.md) 为准。

## 核心能力

| 领域 | 当前能力 |
| --- | --- |
| 家庭记录 | 按日记录家庭事件、成员、情绪、敏感度，以及是否允许 AI 分析 |
| AI 总结 | 手动生成结构化总结、明日行动、建议话术和风险提醒；支持 fake AI 本地验证 |
| 家庭计划 | 管理任务、准备清单、旅行与行程，并记录完成或跳过反馈 |
| 小小少年 | 记录儿童成长条目，运行规则实验、晚间复盘、周度复盘与决策回放 |
| 家庭记忆 | AI 只生成候选；编辑并人工确认后才进入长期记忆 |
| 回顾与数据 | 家庭周报、统一时间线、月度 Markdown 导出、全量 JSON 导出与全量数据删除 |
| 家庭成员端 | Taro 4 微信小程序覆盖记录、回顾、计划、记忆候选与个人页；默认由功能开关隔离 |

## 设计原则

- **用户确认优先**：AI 生成的任务、清单、行动和记忆在确认前保持为草稿。
- **隐私边界清晰**：单条记录可禁止 AI 分析，云端 AI 许可在界面中持续可见。
- **数据可控**：核心数据保存在 PostgreSQL，可导出、可删除，并支持自托管。
- **安静且可信**：界面更像家庭日志和私人工作台，而不是企业后台或通用 AI 聊天产品。
- **业务集中在 API**：Web 与小程序负责体验，家庭数据、权限和 AI 编排由 Java API 统一承载。

> [!WARNING]
> FamilyOS 不提供医学诊断、心理诊断或法律建议。处理儿童、老人、健康和高冲突关系内容时，应结合专业人员意见。

## 架构概览

```text
┌────────────────────────┐       ┌────────────────────────┐
│ Owner Web              │       │ 家庭成员端             │
│ Next.js 16 / React 19  │       │ Taro 4 / React 18      │
└───────────┬────────────┘       └───────────┬────────────┘
            └───────────────┬────────────────┘
                            ▼
                ┌────────────────────────┐
                │ Spring Boot API        │
                │ 业务 / 权限 / AI 编排 │
                └───────────┬────────────┘
                            │
             ┌──────────────┴──────────────┐
             ▼                             ▼
   ┌──────────────────┐          ┌──────────────────────┐
   │ PostgreSQL       │          │ AI Gateway          │
   │ Flyway migrations│          │ DeepSeek / fake AI  │
   └──────────────────┘          └──────────────────────┘
```

| 层级 | 技术 |
| --- | --- |
| Monorepo | pnpm workspace、Turborepo、共享 TypeScript DTO |
| Owner Web | Next.js 16、React 19、TypeScript、Tailwind CSS 4、TanStack Query |
| C 端小程序 | Taro 4、React 18、TypeScript、微信小程序 / H5 构建 |
| API | JDK 21、Spring Boot 3.5.3、Spring Data JDBC、Sa-Token、Maven |
| AI | Spring AI 1.0、DeepSeek、结构化输出、限流、超时与熔断保护 |
| 数据 | PostgreSQL 兼容 schema、Flyway |
| 部署 | Docker Compose（API + Web）连接外部 PostgreSQL |

## 快速开始

### 前置条件

- Node.js 24+
- pnpm 11.7+（推荐通过 Corepack 启用）
- JDK 21
- Maven 3.9+
- 一个可访问的 PostgreSQL 实例

### 1. 获取项目并安装依赖

```bash
git clone https://github.com/wuxiy/family-os.git
cd family-os
corepack enable
pnpm install
cp .env.example .env
```

### 2. 配置本地环境

在 `.env` 中填写 PostgreSQL 连接和 Owner 密码。首次体验建议启用 fake AI，避免发送真实家庭数据到云端模型：

```dotenv
DATABASE_URL=jdbc:postgresql://localhost:5432/familyos
DATABASE_USERNAME=familyos
DATABASE_PASSWORD=replace-with-your-database-password
FAMILYOS_OWNER_PASSWORD=replace-with-a-strong-password
FAMILYOS_AI_FAKE_RESPONSE_ENABLED=true
```

`.env.example` 默认将本地端口整体偏移 `+20000`：API 使用 `28080`，Web 使用 `23000`，以减少和其他本地服务冲突。

> [!CAUTION]
> `.env` 包含数据库密码和 API Key，不要提交到版本库。准备使用真实 DeepSeek 前，请先检查 `FAMILYOS_AI_CLOUD_ALLOWED`、单条记录的 AI 许可和数据敏感度。

### 3. 启动本地服务

```bash
pnpm dev:local
```

该命令同时启动 API 与 Web、持续输出日志，并在 `Ctrl-C` 后停止两者。日志保存在 `logs/api.log` 和 `logs/web.log`。

默认访问地址：

- Web：<http://localhost:23000>
- API 健康检查：<http://localhost:28080/actuator/health>

## 本地开发

需要单独调试时，可分别启动两个服务：

```bash
# 终端 1
pnpm dev:api

# 终端 2
pnpm dev:web
```

`dev:local`、`dev`、`dev:api` 和 `dev:web` 都会读取根目录 `.env`。如果未配置 `SERVER_PORT` 或 `PORT`，API/Web 分别回落到 `8080`/`3000`。

常用命令：

| 命令 | 用途 |
| --- | --- |
| `pnpm dev:local` | 同时启动 API 与 Web，并统一管理日志和退出 |
| `pnpm dev:web` | 启动 Next.js 开发服务器 |
| `pnpm dev:api` | 启动 Spring Boot API |
| `pnpm build` | 构建 Web、小程序及 workspace 包 |
| `pnpm build:api` | 打包 Spring Boot API |
| `pnpm test:api` | 运行 Java 测试 |
| `pnpm --filter @family-os/web test` | 运行 Web 单元测试 |
| `pnpm --filter @family-os/miniapp dev:weapp` | 监听构建微信小程序 |

### 使用真实 DeepSeek

在 `.env` 中配置：

```dotenv
DEEPSEEK_API_KEY=your-api-key
DEEPSEEK_MODEL=deepseek-chat
FAMILYOS_AI_CLOUD_ALLOWED=true
FAMILYOS_AI_FAKE_RESPONSE_ENABLED=false
```

云端 AI 许可也可在 FamilyOS 设置页按家庭动态关闭。关闭后，依赖云模型的能力不可用，但手动记录、计划、旅行、清单、时间线等本地能力仍可使用。

### C 端小程序

C 端默认由 `FAMILYOS_C_END_ENABLED=false` 关闭，不影响现有 Owner Web/API。启用后还需要微信凭证或仅限 `local/test` 的假微信配置、强邀请码密钥，以及发布时注入的 `TARO_APP_API_BASE`。

完整范围、配置和验收条件见：

- [C 端第一期需求](./docs/requirements/2026-08-21-c-end-phase1-core-loop.md)
- [C 端实施计划](./docs/plans/2026-08-21-c-end-phase1-implementation-plan.md)
- [C 端验收清单](./docs/plans/2026-08-21-c-end-phase1-acceptance-checklist.md)

## 部署

当前 Docker Compose 拓扑只包含 `api + web`，不会创建 PostgreSQL：

```bash
pnpm compose:up
pnpm compose:down
```

- PostgreSQL 连接由 `.env` 中的 `DATABASE_URL`、`DATABASE_USERNAME` 和 `DATABASE_PASSWORD` 注入。
- API 仅在 Docker 网络内暴露 `8080`，不发布宿主端口。
- Web 通过 `WEB_PORT` 发布到宿主机，默认端口为 `3000`。
- 上层反向代理需要能够访问 Docker 网络内的 `api:8080`。

HTTPS 反向代理部署前，需要在 `.env` 中设置并重新构建 Web 镜像：

```dotenv
NEXT_PUBLIC_API_BASE_URL=https://your-domain.example/api/v1
FAMILYOS_COOKIE_SECURE=true
FAMILYOS_TRUSTED_PROXIES=your-proxy-ip-or-cidr
```

> [!NOTE]
> `NEXT_PUBLIC_API_BASE_URL` 会在 Web 构建阶段内联；修改后必须重新构建镜像。`pnpm compose:down` 只停止 API/Web，不会操作外部 PostgreSQL。

## 配置

核心环境变量可从 [`.env.example`](./.env.example) 复制；C 端附加配置见上方专项文档：

| 变量 | 说明 |
| --- | --- |
| `DATABASE_URL` | PostgreSQL JDBC 地址 |
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | PostgreSQL 凭证 |
| `SERVER_PORT` / `PORT` | 本地 API/Web 端口 |
| `NEXT_PUBLIC_API_BASE_URL` | Web 构建与运行时使用的 API 地址 |
| `FAMILYOS_OWNER_PASSWORD` | 必填；缺失或使用已知弱密码时 API 拒绝启动 |
| `FAMILYOS_AI_CLOUD_ALLOWED` | 云端 AI 初始许可，默认 `true` |
| `FAMILYOS_AI_FAKE_RESPONSE_ENABLED` | 使用固定结构化假响应，默认 `false` |
| `DEEPSEEK_API_KEY` / `DEEPSEEK_MODEL` | 真实 DeepSeek 调用凭证与模型 |
| `FAMILYOS_COOKIE_SECURE` | HTTPS 部署时设为 `true` |
| `FAMILYOS_CORS_ALLOWED_ORIGINS` | 允许携带凭证访问 API 的 Web 来源 |
| `FAMILYOS_TRUSTED_PROXIES` | 允许提供转发来源地址的可信代理 IP/CIDR |
| `FAMILYOS_C_END_ENABLED` | C 端总开关，默认 `false` |
| `WEB_PORT` | Docker Web 服务发布到宿主机的端口 |

## 验证

非 Docker 的主验证路径：

```bash
CI=true pnpm verify
pnpm --filter @family-os/web test
```

`pnpm verify` 覆盖 lint、类型检查、Web/小程序构建、Java 测试与打包、小程序单测，以及冒烟脚本语法检查。

> [!NOTE]
> `pnpm verify` **不会**执行验收冒烟。以下命令要求 API 已运行，并会实际读写验收数据。

```bash
# Owner 核心闭环；API_BASE 默认跟随脚本配置，可按环境覆盖
API_BASE=http://localhost:28080/api/v1 pnpm acceptance:smoke

# C 端 API 闭环；需以 local profile、C 端开关、假微信和 fake AI 启动 API
pnpm c-end:smoke
```

Docker 与真实 Provider Gate：

```bash
pnpm docker:health-gate
pnpm deepseek:smoke
```

Docker Gate 会构建并检查 API 容器健康状态和 Web 宿主端口，不会创建或验证一个本地 PostgreSQL 容器。真实 DeepSeek 冒烟要求有效的 `DEEPSEEK_API_KEY` 且 fake AI 已关闭。

## 项目结构

```text
apps/web         Owner Web/PWA
apps/miniapp     Taro 微信小程序与 H5 客户端
services/api     Spring Boot 模块化单体 API
packages/types   前端共享 TypeScript DTO
infra            Docker Compose 部署拓扑
scripts          本地启动、验收、健康检查与 Provider Gate
docs             产品、架构、需求、计划、审计与验证记录
```

## 当前状态

- Owner Web/API 的记录、总结、行动、记忆、家庭计划、儿童成长、周报、时间线和数据管理能力已进入代码库。
- Docker API/Web 健康与真实 DeepSeek Gate 有历史通过记录；当前环境是否可用仍应重新运行对应 Gate 验证。
- C 端第一期代码整改和自动化验证已完成，正式网关/AppID/合法域名、微信开发者工具验收与真实 `code2session` 仍属于外部签收条件。
- P1.8–P1.11 的完整自用证据和更宽泛的公开发布准备仍在收口中。

详见 [项目上下文](./docs/context/project-context.md)、[测试索引](./docs/testing/README.md) 与 [当前待办](./docs/backlog/README.md)。

## 项目文档

- [文档地图](./docs/index.md)
- [产品方向](./docs/design/product-plan.md)
- [前端设计原则](./docs/design/app-overview.md)
- [当前技术架构](./docs/architecture/system-baseline.md)
- [AI 隐私与确认策略](./docs/context/ai-autonomy-policy.md)
- [代码库地图](./docs/context/codebase-map.md)
- [事实来源与文档优先级](./docs/context/source-of-truth-and-precedence.md)

> [!TIP]
> 修改产品、架构或实现前，从 [`docs/index.md`](./docs/index.md) 进入文档地图；当文档冲突时，以 [`docs/context/source-of-truth-and-precedence.md`](./docs/context/source-of-truth-and-precedence.md) 的顺序处理。
