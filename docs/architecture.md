# 系统架构

> **相关文档**：[文档总索引](README.md) · [API 概览](api/overview.md) · [数据库设计](database/schema.md) · [领域模型与状态机](uml/README.md) · [Web 前端清单](frontend/component-catalog.md) · [微信小程序概览](miniprogram/overview.md)

## 整体架构

```mermaid
flowchart TB
  subgraph Clients["客户端（跨端共用 @daily-schedule/shared）"]
    Web["Web 前端 · React 19 + Vite 8\ncalendar · todo · pet"]
    MP["微信小程序 · Taro 4.2 + React 18\napps/miniprogram"]
    Shared["@daily-schedule/shared\nholiday · pet · EventBus 契约"]
    Web --> Shared
    MP --> Shared
  end

  subgraph Backend["后端 · Spring Boot 3.4 (Java 21, DDD 四层)"]
    API["API 层\n7 Controllers · Assemblers · GlobalExceptionHandler\n(HTTP 边缘解析 CurrentUserService)"]
    App["应用层\nauth · event · category · tag · pet · todo · notification\n(显式 userId · PetRewards / PetCompanion / ReminderDelivery)"]
    Domain["领域层\nEntity · Value Object · Policy · @ExternalPort · Repository 接口"]
    Infra["基础设施层\nMyBatis-Plus · Flyway · Security/JWT · Caffeine · SSE\nTaskScheduler (pool=3) · reminderDispatchExecutor"]
    API --> App --> Domain
    Infra --> Domain
  end

  subgraph Data["存储与实时通道"]
    DB[("MySQL 8.0 (InnoDB)\nuser · category · tag · event · event_tag\npets · pet_accessories · pet_interactions · pet_rewards\ntasks · task_tags")]
    Cache["Caffeine 本地缓存 (TTL 5m)"]
    SSE["SSE /api/v1/sse/notifications"]
  end

  Web -- "REST (Bearer) / SSE (Cookie)" --> API
  MP -- "REST (Bearer)" --> API
  Infra --> DB
  App --> Cache
  Infra --> SSE
```

## API 契约与代码生成流水线

```mermaid
flowchart LR
  Spec["specs/openapi.yaml\n(API 唯一真相源)"]
  Spec -- "Maven openapi-generator" --> BackGen["backend/target/generated-sources\nController 必须实现生成接口"]
  Spec -- "@hey-api/openapi-ts" --> FrontSDK["frontend/src/api/\n(sdk.gen.ts · types.gen.ts)"]
  FrontLib["frontend/src/core/lib/\nauthInterceptor.ts · unwrap.ts"] -. "包装与拦截（不触碰 src/api/）" .-> FrontSDK
  Spec -. "CI frontend job" .-> Fresh["SDK Freshness 校验"]
```

- 契约变更流程：先改 [specs/openapi.yaml](../specs/openapi.yaml) → 同步 [specs/CHANGELOG.md](../specs/CHANGELOG.md)、`backend/pom.xml`、`frontend/package.json` 版本号 → 编译后端并重新生成前端 SDK（详见 [api/overview.md](api/overview.md)）。

## 认证与安全

- **JWT 无状态认证**：Spring Security + `JwtAuthFilter`（单次解析 JWT 注入 `userId`）保护 `/api/v1/**`，仅放行公开认证端点（`POST /api/v1/auth/register`、`login`、`refresh`、`wechat-login`）及 `/actuator/health`、`/swagger-ui/**`、`/api-docs/**`；**`/api/v1/auth/logout` 与 `/api/v1/auth/me` 均须认证**；`AuthController` 下发的 `dsa_sse_session` HttpOnly Cookie `Max-Age` 严格对齐 `accessTtl`。
- **微信小程序登录**：`POST /api/v1/auth/wechat-login` 经领域外部端口 `WechatAuthPort`（`@ExternalPort`）与 `WechatClient`（2s connect / 3s read 超时 `RestClient`）调用微信 `jscode2session`；`AuthApplicationService.wechatLogin` 采用「事务外解析 `openid` → 短 `TransactionTemplate` 查库/静默建户 + 6 默认分类 → 进程内签发 JWT」两段式隔离，杜绝 HTTP 阻塞占用数据库连接（`code` 无效返回 `400`，上游异常返回 `502`）。
- **多用户数据隔离**：所有业务表均包含 `user_id`，`CurrentUserService` 严格收口于 API 边界并将显式 `userId` 透传至应用层；`Event`/`Task`/`Category`/`Tag` 四仓储统一通过 `findByIdAndUserId(id, userId)` 执行 SQL 租户过滤（跨用户访问返回 `404`）。
- **前端与小程序鉴权**：Web 端令牌存 `localStorage`，`frontend/src/core/lib/authInterceptor.ts` 负责 Bearer 注入、过期前 30s 单飞续签与 401 强制登出；小程序端由 `apps/miniprogram/src/lib/auth.ts` 与 `lib/api.ts` 独立实现（401 清态并静默重登）。

## 实时提醒通道与 SSE 时序

```mermaid
sequenceDiagram
  participant S as "ReminderScheduler (TaskScheduler)"
  participant D as "ReminderDelivery (非事务)"
  participant R as "EventRepository"
  participant C as "SseReminderChannel"
  participant E as "Browser EventSource"

  Note over S: 每 30s 委托 ReminderDelivery 扫描 [now-120s, now+1h] PLANNED 日程
  S->>D: deliverDue(fetcher, mapper, onDelivered)
  D->>R: findUpcoming(from, to)
  R-->>D: candidate events
  alt ReminderWindowPolicy.isDue 命中 [remindAt-30s, remindAt+120s] 且未提醒
    D->>C: deliver(reminder) (事务外并行 AsyncTaskExecutor)
    C->>E: SSE reminder (凭 dsa_sse_session HttpOnly Cookie 鉴权)
    alt 存在 Delivered 或全为永久不可重试失败
      D->>R: markReminded(id, now)
    else 可重试失败或 NO_ACTIVE_SESSION
      Note over D,R: 不写 last_reminded_at，保留在 120s 补发窗内重连/重试
    end
  end
  Note over C,E: 每 30s 发送 heartbeat；EventSource 无法读取 HTTP 状态码，断线仅指数退避重连（上限 30s），401 清态登出仅由 REST authInterceptor 触发
```

## 前端模块平台与通信

```mermaid
flowchart LR
  Shell["AppShell / Sidebar"] <-- "注册与槽位查询" --> Reg["ModuleRegistry\nroutes · navItems · sidebarComponent\nsidebarFooterComponent · globalOverlayComponent"]
  Cal["modules/calendar"] -- "emit" --> Bus["EventBus 单例\n(frontend/src/core/lib/eventBus.ts)"]
  Todo["modules/todo"] -- "emit" --> Bus
  Bus -- "on (SystemEvent 10 种)" --> Pet["modules/pet"]
  SharedBus["packages/shared/src/eventBus.ts\nSystemEvent 类型契约"] -. "类型单源" .-> Bus
```

- **模块边界隔离**：`core/`、`components/layout/` 与 `modules/{calendar,todo,pet}` 间零直接相互 import（由 `moduleBoundary.test.ts` 静态守卫），跨模块通信仅通过 `EventBus` 与 `ModuleRegistry` 扩展槽位（`getRoutes()`、`getSidebarFooters()`、`getGlobalOverlays()`）。
- **按需分割与 PWA（Vite 8 Rolldown + `vite-plugin-pwa`）**：路由页（`HomePage`/`TodoPage`/`PetPage`）与重型粒子特效（`FireworkEffect`/`LanternFallEffect`）采用 `React.lazy()` 懒加载；`output.codeSplitting.groups` 拆分 vendor chunk，`workbox.globIgnores` 将粒子分片排除出首装 SW 预缓存并在触发时经 `CacheFirst` 运行时缓存。

## 宠物系统架构

```mermaid
flowchart LR
  Act["日程完成 / 任务迁入 DONE\n或 日程取消 / 前端习惯专注事件"] --> Gate["PetRewards (显式 userId)\nPetRewardRepository.tryClaim 唯一键幂等"]
  Gate -- "抢占成功且有宠物" --> Calc["Pet.applyReward(RewardSource, now)\n纯领域数值钳制与等级计算"]
  Companion["PetCompanion (显式 userId)\n互动 · 购买 · 卸下配饰 · 非大事务逐条 decayAll"] --> Shop["商店消费 (POST /shop/purchase)\nFOOD 即时消费 / ACCESSORY 购买即装备"]
  Shop --> Render["渲染层 (useEquippedAccessoryName)\nAccessoryOverlay 叠放 | 皮肤 CSS filter"]
```

- **经济闭环与幂等**：`RewardSource` 枚举统一产出数值（任务 +10 币/+20 经验、日程 +20/+30、专注 +5/+10、签到 +15/+10、习惯 +5/+10、取消日程 -10 心情）；`PetRewards` 经 `PetRewardRepository.tryClaim`（`INSERT IGNORE` + `pet_rewards` 唯一索引）实现不污染外层事务的幂等发放（无宠物或重复发放静默返回 `RewardOutcome.Skipped`）。`PetCompanion` 承接主人操作与 `PetStatusScheduler` 非全局大事务逐条衰减（`DecayPolicy` 由 `PetConfig` 装配）。`PetRepository`、`PetAccessoryRepository`、`PetInteractionRepository` 与 `PetRewardRepository` 构成完整仓储端口。
- **装扮与持久化**：V8 迁移 11 款节日配饰与 `@daily-schedule/shared/holiday` 对齐（皮肤类以 CSS filter 近似，暂不支持多件库存与节日自动穿戴）；Web 端 `petStore` 仅将 `{ position, facing, isResting, emotionState }` 持久化至 `localStorage`（`pet-roaming-state`，瞬态情绪落盘前归一为 `idle`，恢复时按视口夹紧），后端数值态仍由 `pets` 表与 30s 轮询承载。

## 缓存与可观测性

- **Caffeine 缓存**：`categories` 与 `tags` 列表缓存 TTL 5 分钟，键按 `userId` 隔离；写操作按 `userId` 精确 `@CacheEvict`；测试环境（H2）通过 `spring.cache.type=none` 禁用。
- **CORS 单轨**：`SecurityConfig` 的 `CorsConfigurationSource` 读取 `cors.allowed-origin-patterns`（默认 `http://localhost:*`，生产通过 `CORS_ORIGINS` 注入）。
- **日志与全链路追踪**：`logback-spring.xml` 在 prod 写入按天滚动的 `logs/daily-schedule.log`（保留 7 天）；`RequestIdFilter`（置于 Security 链前）解析或生成 `X-Request-Id` 写入 MDC 与响应头，`GlobalExceptionHandler` 在错误消息末尾附带 `（requestId: xxx）`。
- **调度线程池与探活**：`ScheduleConfig` 配置 `TaskScheduler`（`poolSize=3`、`scheduler-` 前缀），隔离提醒扫描、宠物衰减与 SSE 心跳；Actuator 仅暴露并放行 `/actuator/health` 供容器健康检查探测。

## 后端与 Monorepo 模块结构

### 后端 DDD 四层（`backend/src/main/java/com/dailyschedule/`）

| 层 | 包路径 | 职责 |
|----|--------|------|
| API | `api/controller/`, `api/assembler/`, `api/exception/` | 7 个 Controller（实现 OpenAPI 生成接口，边缘注入 `userId`）、DTO↔Domain 转换、全局异常映射 |
| 应用 | `application/{auth,event,category,tag,pet,todo,notification}/` | 用例编排（`PetRewards`/`PetCompanion`/`ReminderDelivery`）、显式 `userId`、事务边界与缓存驱逐 |
| 领域 | `domain/{user,event,category,tag,pet,task,notification,exception,port}/` | 纯 Java 实体、值对象、策略（`DecayPolicy`/`ReminderWindowPolicy`）、`@ExternalPort` 与仓储接口（<!-- DOCS-CHECK: domain-files=46 -->） |
| 基础设施 | `infrastructure/{persistence,security,config,scheduled,notification,wechat}/` | MyBatis-Plus 持久化、JWT/Filter、CORS/Cache/Scheduler/`reminderDispatchExecutor`、SSE 通道、微信客户端 |

### Monorepo 工作区分层

| 路径 | 职责与边界 |
|------|------------|
| `frontend/` | React 19 + Vite 8 Web 应用（`core/` 基础设施 + `modules/{calendar,todo,pet}` + `components/layout/` + `api/` 自动生成 SDK）；详情见 [frontend/component-catalog.md](frontend/component-catalog.md) |
| `apps/miniprogram/` | Taro 4.2 + React 18 微信小程序（5 个 TabBar 页面与 `lib/` 数据层）；详情见 [miniprogram/overview.md](miniprogram/overview.md) |
| `packages/shared/` | 无 React/DOM 依赖的共享包，通过 `@daily-schedule/shared/holiday`、`@daily-schedule/shared/pet` 与 `eventBus` 子路径导出 |
| `specs/` & `openspec/` | OpenAPI 契约与变更日志；OpenSpec 主规格（<!-- DOCS-CHECK: specs-count=73 -->）与三档 schema 模板 |

- **包管理与编排**：根目录强制使用 `pnpm`（`.npmrc` `engine-strict=true`）；`pnpm run build` 按拓扑顺序构建（`shared → frontend / miniprogram`）；`pnpm run verify` 经 Turborepo 跨包并行、包内串行执行各端检验。

## 测试基线、CI 与容器化

- **后端**：34 个测试类，169 条用例，H2 内存库（MySQL 兼容模式，含单上下文垂直切片集成测试、零冻结 `ProjectArchitectureTest` 与配置/迁移护栏）（<!-- DOCS-CHECK: backend-test-classes=34 -->）
- **Web 前端**：59 个测试文件，325 条用例，Vitest + jsdom（<!-- DOCS-CHECK: frontend-test-files=59 -->）
- **Playwright E2E**：16 个 spec 文件，76 条用例（71 条功能用例 + 5 条 `@visual` 截图基线，视觉快照本地执行）（<!-- DOCS-CHECK: e2e-files=16 -->）
- **微信小程序**：8 个测试文件，86 条用例，Vitest 纯逻辑（<!-- DOCS-CHECK: miniprogram-test-files=8 -->）
- **共享包（`@daily-schedule/shared`）**：8 个测试文件，117 条用例，Vitest（<!-- DOCS-CHECK: shared-test-files=8 -->）
- **GitHub Actions CI**：5 个并行阻断任务（`version-check` 含版本/文档/工程护栏、`openspec-validation`、`backend`、`frontend`、`miniprogram`）+ 1 个非阻断 `e2e` 任务（`needs: [backend, frontend]`，`continue-on-error: true`）。OpenSpec 10 项守卫与指令分层规则见 [openspec-conventions](../openspec/specs/openspec-conventions/spec.md)。
- **容器化部署**：`docker compose up -d` 启动 MySQL 8.0 + 后端（`8080`）+ 前端（`5173`）。
