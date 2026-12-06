# 工程上下文索引

> daily-schedule（v3.5.1）架构索引与 Golden Paths 导航，由 guardrails:check 校验链接与关键路径有效性。

## 架构与契约参考
- [系统架构](../architecture.md) — DDD 四层后端、Monorepo 工作区布局、SSE/缓存/CI 门禁与各端测试规模基线
- [API 概览](../api/overview.md) 与 [OpenAPI 契约](../../specs/openapi.yaml) — 单源接口契约
- [数据库表结构](../database/schema.md) — 11 张业务表与 Flyway V1–V10 迁移记录
- [Web 组件目录](../frontend/component-catalog.md) 与 [微信小程序概览](../miniprogram/overview.md)
- [AI 协作规则](../../AGENTS.md) · [后端 POM](../../backend/pom.xml) · [工作区根配置](../../package.json)

## Golden Paths
1. **认证、JWT 与微信登录**
   - 后端用例入口：[AuthApplicationService.java](../../backend/src/main/java/com/dailyschedule/application/auth/AuthApplicationService.java) <!-- GUARDRAIL: golden-path=backend/src/main/java/com/dailyschedule/application/auth/AuthApplicationService.java -->
   - Web 鉴权拦截器：[authInterceptor.ts](../../frontend/src/core/lib/authInterceptor.ts) <!-- GUARDRAIL: golden-path=frontend/src/core/lib/authInterceptor.ts -->
2. **日程 CRUD（OpenAPI → Controller → Application → Domain → Persistence）**
   - 控制器入口：[EventController.java](../../backend/src/main/java/com/dailyschedule/api/controller/EventController.java) <!-- GUARDRAIL: golden-path=backend/src/main/java/com/dailyschedule/api/controller/EventController.java -->
   - 应用服务：[EventApplicationService.java](../../backend/src/main/java/com/dailyschedule/application/event/EventApplicationService.java) <!-- GUARDRAIL: golden-path=backend/src/main/java/com/dailyschedule/application/event/EventApplicationService.java -->
3. **前端模块化平台与 EventBus**
   - Web 单例总线：[eventBus.ts](../../frontend/src/core/lib/eventBus.ts) <!-- GUARDRAIL: golden-path=frontend/src/core/lib/eventBus.ts -->
   - 共享事件契约：[shared/eventBus.ts](../../packages/shared/src/eventBus.ts) <!-- GUARDRAIL: golden-path=packages/shared/src/eventBus.ts -->
