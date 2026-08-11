# Docker API/Web 健康 Gate 与 DeepSeek 冒烟

日期：2026-08-09；复验：2026-08-11

## 已通过

- `infra/docker-compose.yml` 的 API、Web 镜像成功构建。
- PostgreSQL、API、Web 容器健康状态均为 `healthy`。
- API `http://localhost:8080/actuator/health` 返回 `status=UP`。
- Web `http://localhost:3000/` 返回 HTTP 200。
- Web 依赖 API 健康后才启动；Web 探针使用容器内 `127.0.0.1`，避免 IPv6
  `localhost` 解析造成误报。
- 本地浏览器冒烟通过：登录页提交 owner 密码后进入 `/`，点击“记录今天”进入
  `/journal`，打开 `/settings` 可见 DeepSeek、云模型许可、Fake AI 与 API key
  状态；浏览器控制台无 error/warn。
- API Maven 回归使用 Testcontainers 2.0.5，201 个测试全部通过、0 失败、0 跳过，
  真实 PostgreSQL 集成用例已执行。

执行入口：

```bash
bash scripts/docker-health-gate.sh
```

脚本默认保留栈运行；需要自动停止时设置 `KEEP_STACK=false`。

## AI 网关运行时 Gate

2026-08-11 使用容器内 Fake AI 将分钟限额设置为 1，运行：

```bash
bash scripts/ai-gateway-smoke.sh
```

第一次日总结调用成功，第二次调用返回 `AI_CALL_FAILED` 并包含“频繁”错误；API
日志分别记录 `status=success` 和 `status=rate_limited`。`/api/v1/ai/settings` 同时
确认 `gatewayProtected=true`，证明生产 Spring 上下文实际使用带超时、并发/分钟
限流、熔断与 token/成本记录的网关，而不是测试用直通路径。

## 真实 DeepSeek Gate

2026-08-11 在 `.env` 配置真实 key、关闭 Fake AI 并允许云端 AI 后，重新运行
Docker 健康 Gate，再运行：

```bash
bash scripts/deepseek-smoke.sh
```

结果通过：响应 `provider=deepseek`、`model=deepseek-v4-flash`，且包含
summary/suggestion。最终镜像第一次复验在原 30 秒外层期限触发了真实
`status=timeout`，未产生伪成功；考虑到 DeepSeek 的瞬时响应错误可能触发内部重试，
发布默认外层期限调整为 60 秒。重建后的调用耗时 37187ms，通过并记录估算输入
1001 tokens、输出 159 tokens、成本 USD 0.00044517。脚本未输出 key，并已自动
清理隔离数据。最终 PostgreSQL、API、Web 保持 `healthy`。

这些结果关闭 Docker API/Web 健康与真实 Provider 冒烟 Gate；不替代发布审计中
仍待处理的安全、数据保护、运维和 7 天自用证据。
