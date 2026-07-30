# Codebase Map

## Top Level

```text
apps/web        Next.js Web/PWA experience
services/api    Maven-built Spring Boot API and AI orchestration
packages/types  Shared TypeScript DTOs
infra            Docker Compose and local infrastructure
docs             Product, architecture, requirements, plans, and logs
scripts          Acceptance and utility scripts
```

## Web App

Current app routes:

```text
/              今日家庭
/tasks         家庭计划（任务 / 清单 / 旅行）
/child         小小少年
/journal       记录今天
/summary       AI 总结
/memory        记忆
/settings      设置
/login         登录
```

Important folders:

```text
apps/web/app
apps/web/components/home
apps/web/components/journal
apps/web/components/child
apps/web/components/summary
apps/web/components/memory
apps/web/components/tasks
apps/web/components/lists
apps/web/components/trips
apps/web/components/shell
apps/web/lib
```

## API

Current modules:

```text
com.familyos.auth      minimal owner session
com.familyos.family    family and members
com.familyos.journal   journals and suggestions
com.familyos.ai        summary generation and prompt loading
com.familyos.memory    candidates, memories, export
com.familyos.task      family tasks, task drafts, task feedback sync
com.familyos.list      family preparation lists and list items
com.familyos.trip      family trips, members, dated itinerary records and preparation-list associations
com.familyos.copilot   task/list/question action drafts
com.familyos.child     child growth topics, entries, rule experiments, rule playbooks, facts, reviews, emotion co-regulation, and decision memory
com.familyos.shared    config and web errors
```

Backend build interface:

```text
services/api/pom.xml
mvn spring-boot:run
mvn test
mvn package -DskipTests
```

Later P1.5 planned modules:

```text
com.familyos.action      future events and routines
com.familyos.preference  family preferences
```
