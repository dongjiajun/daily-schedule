# Proposal: backend-deep-modules-v1

## Why
当前后端在高频演化中积累了多项接缝泄漏与潜伏缺陷：`AuthApplicationService.wechatLogin` 在 `@Transactional` 内通过接口调用微信 HTTPS 却绕过 ArchUnit 检查且无超时；`Event.update` 因 `tagIds` 默认空集合在部分更新时静默清空标签；`PetApplicationService`/`TodoApplicationService` 隐式依赖线程局部 `CurrentUserService` 导致非 HTTP 定时任务无法复用，且 `PetDomainService` 泄漏 Spring 注解并被冻结进 ArchUnit 基准；`ReminderScheduler` 绑死 `Event` 且通道全失败时仍无条件写入 `last_reminded_at`；49 个后端测试类均以 mock 替代真实 H2 SQL 验证。趁 Phase 2 M2.1（订阅消息）与 M2.3/M2.4（习惯、专注、宠物进化）展开前，需一次性完成后端深模块重组、缺陷修复与零冻结架构守卫加固。

**Workflow Schema 选型**：选用 `spec-driven-custom`（含 `test-plan.md`）。本变更为跨 DDD 四层的后端架构升级，涉及事务与外部 I/O 隔离、多租户 SQL 下沉、零冻结 ArchUnit 守卫以及单上下文 H2 垂直切片红绿测试账本追踪，符合 `AGENTS.md` 对跨模块/安全性能/红绿账本变更的 `custom` 档位约定。

## What Changes
- **宠物经济与跨模块发奖深模块重组（无 BREAKING）**：拆分为显式接收 `userId` 的 `PetRewards`（`onEventCompleted` / `onEventCancelled` / `onTaskCompleted` / `grant`，基于 `INSERT IGNORE` 原子抢占幂等且不污染外层事务）与 `PetCompanion`（互动、购买、卸下配饰与非大事务逐条衰减）；删除 `PetDomainService`，纯化 `Pet` 聚合（引入 `ShopItemType`、`DecayPolicy`、不可变结果值对象，去除 Spring 注解与隐藏系统时钟）。
- **多通道提醒投递与外部端口事务外隔离（无 BREAKING）**：用非事务的 `ReminderDelivery`（`deliverDue(fetcher, mapper, onDelivered)` 与 `deliverNow(Reminder)`）及真实多适配器接缝 `ReminderChannel` 替代绑死 `Event` 的 `NotificationChannel`（删无用 `supports(NotificationType)` 与 `EMAIL`/`SMS`）；引入非对称补发窗口 `[now - 120s, now + 30s]`、Spring 托管异步超时隔离、`SseEmitterManager.sendToUser` 送达计数返回与安全 `markReminded` 门控（仅在至少 1 通道送达或全为永久不可重试失败时写库）；新增纯领域 `@ExternalPort` 标注微信外部端口，将 `WechatAuthPort` 迁入 `domain/user`，移除 `AuthApplicationService.wechatLogin` 外层 `@Transactional` 改为短 `TransactionTemplate` 写入，并为 `WechatClient` 增加 `2s/3s` 超时与运行时非事务断言。
- **浅领域服务清理、缺陷修复与显式 `userId` 统一（无 BREAKING）**：删除未通过删除测试的 `TaskDomainService` 与 `EventDomainService`（冲突检测迁入 `Event.hasConflictWith`，默认值迁入 `Task.applyDefaults`）；修复 `Event.update` 缺省 `tagIds` 静默清空标签 Bug；全部分支统一由 Controller 边缘提取 `CurrentUserService` 并向应用层显式传入 `userId`，`Event`/`Task`/`Category`/`Tag` 单条查询下沉 SQL 级 `findByIdAndUserId`（跨租户仍返回 404）；`JwtAuthFilter` 改为单次解析 JWT，清理 `JwtUtil.generateToken`、`PetController.currentUserService`、`EventRepositoryImpl.tagMapper`、`EventTagMapper.selectByEventIds` 与 `TagRepository.findByEventId` 等死代码；`AuthController` SSE Cookie TTL 对齐 `tokens.expiresIn()`。
- **领域异常归位、零冻结架构守卫与 H2 垂直切片测试替换（无 BREAKING）**：将 `BusinessException`、`ResourceNotFoundException` 与认证领域异常迁至纯 `domain/exception`；保留 `@guardrails-managed` 的 `ArchitectureGuardrailTest` 不动，新增零冻结 `ProjectArchitectureTest` 机械拦截 Spring-in-Domain、上行 `application -> api`、`CurrentUserService` 渗入应用层与 `@Transactional` 调用 `@ExternalPort`；建立单共享 Spring Context + H2 `MODE=MySQL` 垂直切片测试套件并补齐 `domain/category`、`domain/tag` 单测，替换冗余 mock-mapper `*RepositoryImplTest` 与多脏上下文 mock `*ControllerTest`。

## Capabilities

### New Capabilities
- `backend-architecture-guardrails`: 纯领域层零框架与上层依赖、领域异常归位、`ProjectArchitectureTest` 零冻结架构守卫与单上下文 H2 垂直切片测试面约束

### Modified Capabilities
- `pet-economy-loop`: 拆分为显式 `userId` 的 `PetRewards` / `PetCompanion` 深模块、删除 `PetDomainService`、纯化 `Pet` 聚合与 `INSERT IGNORE` 原子抢占幂等
- `reminder-scheduler`: 升级为非事务 `ReminderDelivery`（`deliverDue`/`deliverNow`）、非对称补发窗口 `[now-120s, now+30s]`、真实多适配器 `ReminderChannel` 与送达门控 `markReminded`
- `wechat-auth`: `@ExternalPort` 标记与 `WechatAuthPort` 迁入 `domain/user`、`wechatLogin` 事务外解析 `openid` + 短事务落库、`WechatClient` `2s/3s` 超时与运行时非事务断言
- `event-lifecycle`: 删 `EventDomainService` 迁入 `Event.hasConflictWith`，并修复 `Event.update` 缺省 `tagIds` 时静默清空既有标签的缺陷
- `multi-user-isolation`: 统一全部应用层显式 `userId` 接缝与 SQL 级 `findByIdAndUserId`（404 语义不变），`JwtAuthFilter` 单次解析 JWT 及 SSE Cookie TTL 对齐 `accessTtl`

## API Contract Impact
无变更、**无 BREAKING**。`specs/openapi.yaml`（v3.5.1）保持不变；全部 REST 端点路径、HTTP 状态码（200/201/204/400/401/404/409/502）、请求/响应 DTO 字段与 SSE `"reminder"` JSON 载荷格式（`{id, title, startTime, reminderMinutes}`）100% 向后兼容；无需重新生成后端接口或前端 SDK。

## DDD Layer Impact
- **领域层 (`domain/`)**：新增 `domain/exception/`、`domain/port/ExternalPort`；纯化 `domain/pet`（删 `PetDomainService`）、`domain/notification`（`Reminder`/`ReminderPayload`/`ReminderWindowPolicy`/`ChannelOutcome`/`DeliveryReport`/`ReminderChannel`）、`domain/user`（迁入 `WechatAuthPort`）、`domain/event`（删 `EventDomainService`、修 `Event.update`）、`domain/task`（删 `TaskDomainService`）；核心仓储增 `findByIdAndUserId` 与 `PetRewardRepository.tryClaim`。
- **基础设施层 (`infrastructure/`)**：新增 `PetConfig`，增强 `ScheduleConfig` 异步执行器、`PetRewardMapper.insertIgnore`、`SseEmitterManager` 返回送达计数、`SseReminderChannel` 替换 `BrowserNotificationService`、`ReminderScheduler` 与 `PetStatusScheduler` 瘦身为单句委托、`WechatClient` 配超时与非事务断言、`JwtAuthFilter` 单次解析 JWT、4 仓储实现 `findByIdAndUserId` 与死代码清理。
- **应用层 (`application/`)**：新增 `PetRewards`、`PetCompanion`（替代 `PetApplicationService`）与非事务 `ReminderDelivery`；`AuthApplicationService.wechatLogin` 改两段式非事务外部调用 + 短事务落库；`Event`/`Todo`/`Category`/`TagApplicationService` 统一显式 `userId` 与 SQL 归属查询。
- **API 层 (`api/`)**：7 个 Controller 统一在 HTTP 边缘注入 `CurrentUserService`；更新 `PetAssembler`、`EventAssembler`（修复 `EventUpdateRequest.tagIds` 缺省清空语义）；`GlobalExceptionHandler` 映射 `domain/exception`；`AuthController` SSE Cookie `maxAge` 对齐 `tokens.expiresIn()`。

## Database Impact
无需新增 Flyway 迁移（继续沿用 V1–V10 与 `backend/src/test/resources/schema-h2.sql`）。复用既有 `pet_rewards.uk_reward_pet_source_ref`、`event.last_reminded_at`、`pets.current_accessory` 与 `user.openid` 约束；仅在持久化层增加基于标准 SQL / MySQL `INSERT IGNORE`（H2 `MODE=MySQL` 原生兼容）与 `WHERE id = #{id} AND user_id = #{userId}` 的查询/写入语句。

## Impact
- **受影响后端代码**：`backend/src/main/java/com/dailyschedule/{domain,infrastructure,application,api}/` 及 `backend/src/test/java/com/dailyschedule/`（新增零冻结 `ProjectArchitectureTest` 与单上下文 H2 垂直切片集成测试，替换冗余 mock 测试）。
- **前端与小程序**：`frontend/src/`、`apps/miniprogram/`、`packages/shared/` 零代码修改（保持 100% 契约与 SSE 协议兼容）。
- **文档同步**：`docs/architecture.md`（同步 `domain-files` 与 `backend-test-classes` 计数及架构描述）、`docs/ai-context/engineering-index.md`（核对 Golden Paths）、`docs/planning/tech-debt-backlog.md`（消账 `O5/O6/O7/O11/O13` 与 `domain/category`/`domain/tag` 测试盲区）。
