# Tasks: backend-deep-modules-v1

## 1. 数据库迁移
- [x] 1.1 N/A — 本次变更无新增表/列，复用现有 Flyway V1–V10 与 `backend/src/test/resources/schema-h2.sql`（`uk_reward_pet_source_ref`、`event.last_reminded_at`、`pets.current_accessory`、`user.openid` 均已就位）

## 2. 领域层 (domain/)
- [x] 2.1 新增纯领域注解 `domain/port/ExternalPort.java`；新增 `domain/exception/{BusinessException,ResourceNotFoundException,DuplicateAccountException,InvalidCredentialsException}.java`（纯 `RuntimeException`，零 Spring/HTTP 依赖）
- [x] 2.2 将 `WechatAuthPort` 从 `infrastructure/wechat` 迁入 `domain/user/WechatAuthPort.java` 并标注 `@ExternalPort`
- [x] 2.3 纯化 `domain/pet/`：删除 `PetDomainService`（移除全部 `@Component/@Autowired/@Value`）；新增 `ShopItemType`、`DecayPolicy`、`PetDelta`、`PurchaseOutcome`、`RewardOutcome`、`PetDomainException`；收口 `Pet`（`adopt`/`rename`/`feed`/`play`/`purchase`/`unequip`/`applyReward`/`applyDecay`/`calculateLevel`，显式接收 `LocalDateTime at`，移除隐式 `LocalDateTime.now`）；`PetRewardRepository` 新增 `boolean tryClaim(PetReward reward)`
- [x] 2.4 重塑 `domain/notification/`：删除旧 `NotificationChannel` 与 `NotificationType`；新增 `Reminder`、`ReminderPayload`（`EventReminderPayload`）、`ReminderWindowPolicy`（`[remindAt-30s, remindAt+120s]`）、`ChannelId`、`ChannelOutcome`、`DeliveryReport`、`ReminderChannel`
- [x] 2.5 纯化 `domain/event/` 与 `domain/task/`：删除 `EventDomainService` 与 `TaskDomainService`；`Event` 新增 `hasConflictWith(Collection<Event>)` 并将 `tagIds` 默认初始值设为 `null`；`Task` 新增 `applyDefaults(int nextSortOrder)`
- [x] 2.6 在 `EventRepository`、`TaskRepository`、`CategoryRepository`、`TagRepository` 统一新增 `Optional<T> findByIdAndUserId(Long id, Long userId)`；删除 `TagRepository.findByEventId` 死方法
- [x] 2.7 编写/更新领域层纯 Java 单元测试：`PetTest`（钳制/等级/购买/衰减/非 FOOD 拦截）、`ReminderWindowPolicyTest`（前导/补发边界与幂等）、`EventTest`（`hasConflictWith` 半开区间与 `update` `tagIds` 为 `null`/`[]`/新集合语义）、`TaskTest`（`applyDefaults`/`isValid`）及补齐 `CategoryTagDomainTest`

## 3. 基础设施层 (infrastructure/)
- [x] 3.1 新增 `infrastructure/config/PetConfig.java`（`@ConfigurationProperties("pet.decay")` 装配不可变 `DecayPolicy`）；在 `ScheduleConfig.java` 新增 Spring 托管异步执行器 `AsyncTaskExecutor reminderDispatchExecutor`（非 test profile 启用虚拟线程/有界并发，test profile 可覆盖为同步执行器）
- [x] 3.2 `PetRewardMapper` 新增 `int insertIgnore(PetRewardPO po)`，`PetRewardRepositoryImpl` 实现 `tryClaim(PetReward)`；`EventRepositoryImpl` / `TaskRepositoryImpl` / `CategoryRepositoryImpl` / `TagRepositoryImpl` 实现 `findByIdAndUserId`
- [x] 3.3 清理持久层死代码与标签对称性缺陷：移除 `EventRepositoryImpl` 未使用 `TagMapper` 注入并补齐 `save()` 标签列表回填，删除 `EventTagMapper.selectByEventIds`，优化 `TaskRepositoryImpl` 标签插入为批量写入
- [x] 3.4 升级 `SseEmitterManager.sendToUser` 返回实际送达数 `int`；以 `SseReminderChannel` 替换 `BrowserNotificationService`（保留 v3.5.1 `"reminder"` JSON 载荷与特殊字符转义）；`ReminderScheduler` 改为 1 句委托 `ReminderDelivery.deliverDue(...)`；`PetStatusScheduler` 改为 1 句委托 `PetCompanion.decayAll()`
- [x] 3.5 `WechatClient` 实现 `domain/user/WechatAuthPort`，为 `RestClient` 配置 `2s` connect / `3s` read 超时，并在发请求前校验 `!TransactionSynchronizationManager.isActualTransactionActive()`
- [x] 3.6 `JwtUtil` 删除死方法 `generateToken` 并提供单次解析方法；`JwtAuthFilter` 改为单次解析 JWT 注入 `userId`
- [x] 3.7 编写/更新基础设施层单测：`WechatClientTest`（超时装配、事务内误调拦截、`40029`/5xx/正常解析）、`SseEmitterManagerTest`（送达计数与失效连接清理）、`SseReminderChannelTest`（v3.5.1 JSON / 转义 / `Skipped`）、`JwtAuthFilterTest`（单次解析验证）

## 4. 应用层 (application/)
- [x] 4.1 拆分替换 `PetApplicationService` 为 `application/pet/PetRewards.java`（`onEventCompleted` / `onEventCancelled` / `onTaskCompleted` / `grant`，先 `tryClaim` 后改库、显式 `userId`）与 `application/pet/PetCompanion.java`（显式 `userId` 建档/查询/改名/互动/购买/卸下配饰及非大事务逐条 `decayAll()`）
- [x] 4.2 新增非事务 `application/notification/ReminderDelivery.java`（`deliverDue(fetcher, mapper, onDelivered)` 与 `deliverNow(Reminder)`，封装 `ReminderWindowPolicy`、Spring 托管异步超时隔离、仅在 `Delivered` 或全为永久失败时回调 `onDelivered`）
- [x] 4.3 更新 `AuthApplicationService`：移除 `wechatLogin` 上 `@Transactional` 改两段式（事务外 `WechatAuthPort.resolveOpenId` → 短 `TransactionTemplate` 查找/静默注册 + 6 默认分类 + 更新登录时间 → 签发 JWT），并改用 `domain/exception/*`
- [x] 4.4 更新 `EventApplicationService`、`TodoApplicationService`、`CategoryApplicationService`、`TagApplicationService`：统一显式传入 `Long userId`（彻底移除 `CurrentUserService` 注入）、改调 `findByIdAndUserId`、发奖改调 `PetRewards`；`EventApplicationService.create` 改调 `Event.hasConflictWith`、`TodoApplicationService.createTask` 改调 `Task.applyDefaults`、`EventApplicationService.update` 遵循 `tagIds == null` 保留既有标签语义
- [x] 4.5 建立单共享 `@SpringBootTest` 测试基类 `integration/BackendIntegrationTestSupport.java`（H2 `MODE=MySQL`、真实 `JwtAuthFilter` 与 Mapper、仅 `@MockitoBean WechatAuthPort`）并编写 5 个垂直切片集成测试：`PetEconomyIntegrationTest`、`ReminderDeliveryIntegrationTest`、`AuthWechatIntegrationTest`、`EventLifecycleIntegrationTest`、`MultiUserIsolationIntegrationTest`；随后按 Replace, Don't Layer 原则清理被覆盖的冗余 mock-mapper `*RepositoryImplTest` 与全 mock `*ApplicationServiceTest`

## 5. API 层 (api/)
- [x] 5.1 核查 `backend/target/generated-sources/.../EventUpdateRequest.java` 生成的 `tagIds` 默认初始化行为，确保 `EventAssembler.toDomain(EventUpdateRequest)` 在 JSON 缺省 `tagIds` 时向领域对象保留 `null`（不误清空标签）
- [x] 5.2 统一 7 个 Controller 在 HTTP 边缘调用 `CurrentUserService.getCurrentUserId()` 并向应用层透传显式 `userId`（`PetController` 移除冗余字段并改调 `PetCompanion`/`PetRewards`；`TodoController`/`CategoryController`/`TagController`/`EventController`/`AuthController`/`SseController` 对齐）；`AuthController.setSseCookie` `maxAge` 对齐 `tokens.expiresIn()`；更新 `PetAssembler` 适配新值对象；`GlobalExceptionHandler` 改 import `domain/exception/*` 并映射 `PetDomainException`
- [x] 5.3 新增零冻结 `ProjectArchitectureTest.java`（校验 `domain` 零框架/上层依赖、`application` 零 `api`/`CurrentUserService`/`io.jsonwebtoken` 依赖、`@Transactional` 禁止直接或经 `@ExternalPort` 调用外部 HTTP，并含负向自测；保持 `@guardrails-managed` `ArchitectureGuardrailTest.java` 零修改）
- [x] 5.4 更新 `GlobalExceptionHandlerTest` 与单上下文 MockMvc 契约切片验证（合并清理冗余脏上下文 mock `*ControllerTest`，保持全部 REST 状态码与 `test-plan.md` 映射全覆盖）

## 6. 契约同步
- [x] 6.1 N/A — 本次变更保持 `specs/openapi.yaml`（v3.5.1）100% 向后兼容，无需修改契约、CHANGELOG、版本号或重新生成前后端 SDK

## 7. 前端 (frontend/src/)
- [x] 7.1 N/A — 本次为纯后端架构升级，未触及 `frontend/src/`、`apps/miniprogram/` 与 `packages/shared/`

## 8. 文档同步
- [x] 8.1 `docs/frontend/component-catalog.md` + `docs/miniprogram/overview.md` — 未触及 Web 前端与微信小程序，现有描述已核对仍准确
- [x] 8.2 `docs/database/schema.md` + `docs/uml/README.md` — 核对表结构无变化；若 `docs/uml/README.md` 提及已删除的 `PetDomainService`/`TaskDomainService`/`EventDomainService` 或异常/通道名称，按实际同步更新，否则写明核对结论
- [x] 8.3 `docs/api/overview.md` — 未变更 OpenAPI 端点与契约，现有描述已核对仍准确
- [x] 8.4 `docs/architecture.md` + `AGENTS.md` — 更新 `docs/architecture.md` 中宠物/提醒/认证/测试规模描述与 `domain-files` / `backend-test-classes` DOCS-CHECK 计数；核对 `AGENTS.md` 仍准确；更新 `docs/ai-context/engineering-index.md` 核对 Golden Paths；更新 `docs/planning/tech-debt-backlog.md` 收窄 `O5`/`O7` 并移除已解决项（`O6`/`O11`/`O13`、`domain/category`+`domain/tag` 测试盲区）
- [x] 8.5 `README.md` + `docs/README.md` — 未增删 `docs/` 文件与对外功能清单，现有描述已核对仍准确
- [x] 8.6 运行 `pnpm run docs:check` — 文档一致性检查通过（退出码 0）

## 9. 全量验证
- [x] 9.1 `cd backend; mvn -q -B test`（如本机需自定义 Maven 配置则附 `-s D:\self_maven_conf\settings.xml "-Dmaven.compiler.source=21" "-Dmaven.compiler.target=21"`）— 后端全部单元测试、垂直切片集成测试与 `ProjectArchitectureTest` / `ArchitectureGuardrailTest` 全部通过
- [x] 9.2 运行 `pnpm run guardrails:check; if ($LASTEXITCODE -eq 0) { pnpm run docs:check }; if ($LASTEXITCODE -eq 0) { pnpm run openspec:check }` — 全量门禁退出码 0
- [x] 9.3 逐行核对 `test-plan.md` 全部场景均已由 `🔴` 翻转为 `🟢`
- [x] 9.4 Smoke test — N/A（纯后端重构，无前端 UI / 浏览器变更）

## Workflow follow-up
- `/openspec-verify-change` — 真实后端代码变更，归档前执行并确认 0 CRITICAL
- `/openspec-archive-change` — 归档 `backend-deep-modules-v1` 并同步 6 个主 specs
- 归档后复跑门禁：`pnpm run openspec:check` + `pnpm exec openspec validate --archived --no-interactive` + `pnpm run docs:check` + `pnpm run guardrails:check`
