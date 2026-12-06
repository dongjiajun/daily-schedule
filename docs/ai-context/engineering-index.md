# Engineering Context Index

> Machine-verified architectural index & Golden Paths for `daily-schedule` (v3.5.1).

## Structure Counters
- Frontend feature modules: `frontend/src/modules/` <!-- GUARDRAIL: frontend-modules=3 -->
- Backend API controllers: `backend/src/main/java/com/dailyschedule/api/controller/` <!-- GUARDRAIL: backend-controllers=7 -->
- Flyway SQL migrations: `backend/src/main/resources/db/migration/` <!-- GUARDRAIL: flyway-migrations=10 -->

## Architecture & Contract References
- [System Architecture](../architecture.md) — DDD 4-layer backend, Monorepo layout, SSE/Cache/CI gates
- [API Overview](../api/overview.md) & [OpenAPI Spec](../../specs/openapi.yaml) — single source of truth
- [Database Schema](../database/schema.md) — 11 tables & Flyway V1–V10 history
- [Web Component Catalog](../frontend/component-catalog.md) & [Miniprogram Overview](../miniprogram/overview.md)
- [AI Collaboration Rules](../../AGENTS.md) · [Backend POM](../../backend/pom.xml) · [Workspace Root](../../package.json)

## Golden Paths
1. **Auth, JWT & WeChat Login**
   - Backend use case: [AuthApplicationService.java](../../backend/src/main/java/com/dailyschedule/application/auth/AuthApplicationService.java) <!-- GUARDRAIL: golden-path=backend/src/main/java/com/dailyschedule/application/auth/AuthApplicationService.java -->
   - Web auth interceptor: [authInterceptor.ts](../../frontend/src/core/lib/authInterceptor.ts) <!-- GUARDRAIL: golden-path=frontend/src/core/lib/authInterceptor.ts -->
2. **Event CRUD (OpenAPI → Controller → Application → Domain → Persistence)**
   - Controller entry: [EventController.java](../../backend/src/main/java/com/dailyschedule/api/controller/EventController.java) <!-- GUARDRAIL: golden-path=backend/src/main/java/com/dailyschedule/api/controller/EventController.java -->
   - Application service: [EventApplicationService.java](../../backend/src/main/java/com/dailyschedule/application/event/EventApplicationService.java) <!-- GUARDRAIL: golden-path=backend/src/main/java/com/dailyschedule/application/event/EventApplicationService.java -->
3. **Frontend Modular Platform & EventBus**
   - Web singleton bus: [eventBus.ts](../../frontend/src/core/lib/eventBus.ts) <!-- GUARDRAIL: golden-path=frontend/src/core/lib/eventBus.ts -->
   - Shared event contract: [shared/eventBus.ts](../../packages/shared/src/eventBus.ts) <!-- GUARDRAIL: golden-path=packages/shared/src/eventBus.ts -->

## Verification Gates
- Node/Monorepo guardrails: `pnpm run guardrails:check` (`--self-test` via `pnpm run guardrails:self-test`)
- Backend ArchUnit & repo checks: `cd backend; mvn -q -B test` (add `-s D:\self_maven_conf\settings.xml "-Dmaven.compiler.source=21" "-Dmaven.compiler.target=21"` if local settings exist)
- Docs & OpenSpec gates: `pnpm run docs:check` and `pnpm run openspec:check`
