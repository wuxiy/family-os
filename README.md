# family-os
FamilyOS 是一个 AI 原生的家庭操作系统。

它帮助一个家庭记录日常生活、理解孩子成长、陪伴老人、维护亲密关系，并沉淀家庭记忆与家族传承。

FamilyOS 的长期目标不是成为一个普通的家庭待办工具，也不是一个简单的育儿问答 App，而是成为：

- 一个家庭的第二大脑；
- 一个父母的成长教练；
- 一个孩子的成长档案；
- 一个老人被看见和被陪伴的空间；
- 一个家庭关系的修复工具；
- 一个家族故事、价值观和经验的传承系统。

一句话定义：

> FamilyOS 记录一个家庭如何生活、如何相爱、如何冲突、如何修复、如何成长，并把这些经验传承。

## P1 MVP 本地运行

当前实现覆盖第一版个人自用闭环：

```text
记录今天 -> 手动生成 AI 总结 -> 明日一个行动 -> 记忆候选确认 -> 家庭记忆沉淀
```

文档入口见 `docs/index.md`。P1 验收状态见 `docs/testing/2026/06-27-p1-mvp-acceptance-status.md`。

### 环境

- Node.js 24+
- pnpm 11.7+
- JDK 21
- Maven 3.9+
- PostgreSQL：外部实例（当前为阿里云），库名 `family-os`（含连字符，SQL 中需双引号）；表结构由 Flyway 启动时自动创建
- Docker 可选；`infra/docker-compose.yml` 仅包含 `api + web`（数据库走外部实例，API 不发布宿主端口），并提供健康 Gate

### 本地非 Docker 快速启动

端口约定：原端口 + 20000（API 8080→28080，Web 3000→23000），全部由根目录 `.env` 控制。

```bash
cp .env.example .env   # 填入数据库连接、FAMILYOS_OWNER_PASSWORD 等
pnpm install
pnpm dev:local         # 一键同时启动 API + Web（日志 logs/api.log、logs/web.log，Ctrl-C 全停）
```

也可以分开启动（便于单独调试）：

```bash
pnpm dev:api           # API  -> http://localhost:28080
pnpm dev:web           # Web  -> http://localhost:23000
```

`dev:local`/`dev`/`dev:api`/`dev:web` 都会先 source 根目录 `.env`；未设置 `SERVER_PORT`/`PORT` 时保持默认 8080/3000。

API 当前实现栈为 Maven + Spring Boot 3.5.3 + Spring AI DeepSeek starter 1.0.0；Spring Boot 4 / Spring AI 2 作为后续升级目标保留。

复制环境变量：

```bash
cp .env.example .env
```

如果想先不调用真实 DeepSeek，把 `.env` 里的 fake AI 打开；`pnpm dev:api` 和 `pnpm acceptance:smoke` 会读取根目录 `.env`：

```bash
FAMILYOS_AI_FAKE_RESPONSE_ENABLED=true
```

fake AI 会生成固定的合法结构化总结，适合先验收产品闭环。

默认 prompt 版本为 `v2`，可通过 `APP_AI_PROMPT_DAILY_SUMMARY_VERSION=v1` 回滚到上一版模板。

默认允许把家庭记录发送到云模型；如需临时关闭生成能力：

```bash
FAMILYOS_AI_CLOUD_ALLOWED=false
```

### 常用命令

```bash
pnpm install
pnpm lint
pnpm build
pnpm build:api
pnpm verify

pnpm dev:web
pnpm dev:api
```

`pnpm lint` 使用前端专用 `tsconfig.lint.json`，不依赖 `.next` 生成物；完整 Next.js 构建与类型检查由 `pnpm build` 覆盖。`pnpm build:api` 通过 Maven 打包 Spring Boot API。`pnpm verify` 会执行非 Docker 验证：lint、类型检查、Web 与小程序构建、后端测试、后端打包、小程序单测和 smoke 脚本语法检查。

后端测试：

```bash
pnpm test:api
```

手动验收脚本（需要 API 已启动，并且建议先打开 fake AI）：

```bash
pnpm acceptance:smoke
```

脚本会先检查 AI 前置条件：`FAMILYOS_AI_CLOUD_ALLOWED=true`，并且 fake AI 已开启或已配置 `DEEPSEEK_API_KEY`。若只想验证产品闭环，推荐使用 fake AI。

脚本覆盖家庭与成员、journal 按日/区间查询、`ai_allowed=false` 强制不进记忆候选、AI 设置与 prompt 版本、AI 总结生成与重新生成、summary 删除保护、suggestion `for_date`/`forDate` 查询别名、反馈保存与反馈约束、记忆候选编辑/确认/拒绝、家庭记忆编辑/删除、月度 Markdown 导出和关键校验错误。

脚本默认使用本地今天往前 30 天的验收日期，避免触发未来日期校验，并尽量减少和当天真实家庭数据混在一起。需要指定日期时：

```bash
DATE=2026-06-19 pnpm acceptance:smoke
```

Docker 部署启动（仅 `api + web`；PostgreSQL 为外部实例，连接信息来自 `.env`。
API 不发布宿主端口，由上层反向代理直达 docker 网络内的 `api:8080`；Web 经
`WEB_PORT`（默认 3000）发布，供 https 域名的反向代理转发）：

```bash
pnpm compose:up
pnpm compose:down
```

反代 https 部署前需在 `.env` 设置 `NEXT_PUBLIC_API_BASE_URL=https://<域名>/api/v1`、
`FAMILYOS_COOKIE_SECURE=true`、`FAMILYOS_TRUSTED_PROXIES=<代理网段>` 并重新构建
web 镜像（`NEXT_PUBLIC_*` 在构建期内联）。

Docker 发布健康 Gate（构建镜像、等待 API 容器 healthcheck 与 Web 宿主端口健康）：

```bash
bash scripts/docker-health-gate.sh
KEEP_STACK=false bash scripts/docker-health-gate.sh
```

真实 DeepSeek 冒烟前，在 `.env` 设置 `DEEPSEEK_API_KEY`，并将
`FAMILYOS_AI_FAKE_RESPONSE_ENABLED=false`、`FAMILYOS_AI_CLOUD_ALLOWED=true`，然后执行：

```bash
bash scripts/docker-health-gate.sh
bash scripts/deepseek-smoke.sh
```

脚本只输出 Provider、模型和结果状态，不会打印 API key；没有真实 key 时会直接失败，
不会把 Fake 响应当成真实 DeepSeek 结果。
