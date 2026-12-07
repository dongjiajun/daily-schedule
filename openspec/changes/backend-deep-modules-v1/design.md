# Design: backend-deep-modules-v1

## Context
后端当前共 108 个主源码文件与 49 个测试类，基于 Spring Boot 3.4 + Java 21 + MyBatis-Plus + MySQL 8.0（H2 `MODE=MySQL` 测试）。三路深度审计发现以下架构接缝泄漏与缺陷：
1. **隐式租户上下文与浅领域拆分**：`PetApplicationService` 与 `TodoApplicationService` 注入线程局部 `CurrentUserService`，导致跨模块调用（`EventApplicationService`）与非 HTTP 定时任务存在隐藏前置条件；`PetDomainService` 泄漏 Spring `@Component/@Autowired/@Value` 进入 `domain/pet`（贡献了 ArchUnit 冻结清单中的 4 条真实违规），并与 `PetApplicationService` 重复校验币额与 `"FOOD"`/`"ACCESSORY"` 字符串。
2. **事务内阻塞外部 HTTPS 调用**：`AuthApplicationService.wechatLogin` 标有 `@Transactional` 却通过接口 `WechatAuthPort` 调用 `WechatClient`（无 connect/read 超时），既存在连接池耗尽风险，又因静态字节码 BFS 不穿透接口分派而逃逸 ArchUnit 规则 3。
3. **提醒通道耦合与漏发隐患**：`NotificationChannel.send(Event)` 绑死 `Event`，`supports(NotificationType)` 零调用且仅 1 个适配器（假想接缝）；`ReminderScheduler` 在通道异常后仍无条件调用 `markReminded`，且 ±30s 对称窗口导致外部失败难以重试。
4. **局部性缺失与死代码**：`TaskDomainService`（含死方法 `assignSortOrderForMove`）与 `EventDomainService` 未通过删除测试；`Event.tagIds` 初始化为非 `null` 空集合导致部分更新静默清空标签；`BusinessException`/`ResourceNotFoundException` 放在 `api/exception` 导致全部应用层反向依赖 `api`；`ArchitectureGuardrailTest` 因冻结了 460 条 JDK 误报而掩盖 7 条真实违规；49 个测试类无一执行真实 H2 SQL。

约束条件：保持 `specs/openapi.yaml`（v3.5.1）与 SSE `"reminder"` 载荷格式 100% 兼容；无 Flyway 新迁移；遵守 `AGENTS.md`（不修改 `@guardrails-managed` 文件）。

## Goals / Non-Goals

**Goals:**
- 以 `codebase-design` 深模块原则重组接缝 A（`PetRewards` + `PetCompanion` + 纯 `Pet` 聚合）与接缝 B（非事务 `ReminderDelivery` + `@ExternalPort` + `WechatClient` 超时与非事务守卫）。
- 清理全部浅透传服务与死代码，修复 `Event.update` 清空标签、`wechatLogin` 事务外呼、`JwtAuthFilter` 双重解析与 SSE Cookie TTL 偏差，统一下沉 SQL 级租户隔离 `findByIdAndUserId`。
- 领域异常归位 `domain/exception`，新增零冻结 `ProjectArchitectureTest` 锁死分层与 `@ExternalPort` 边界；以单共享 Spring Context + H2 `MODE=MySQL` 垂直切片测试替换冗余 mock 测试并补齐 `domain/category`、`domain/tag` 单测。

**Non-Goals:**
- 本轮不改 `specs/openapi.yaml`、`frontend/src/`、`apps/miniprogram/` 与 `packages/shared/`（跨端与前端升级留待 Wave 2/3）。
- 本轮不新增 Flyway 迁移表（如 M2.1 订阅配额表、M2.4 多宠物/衣橱表留待各自 Phase 2 变更）。
- 不修改 `@guardrails-managed` 的 `ArchitectureGuardrailTest.java`（避免破坏 `.guardrails/manifest.json` 校验和）。

## Decisions

### Decision 1: 宠物接缝采用 `PetRewards` + `PetCompanion` 双具体模块与纯 `Pet` 聚合
- **选择**：在 `application/pet` 暴露两个显式接收 `Long userId` 的具体 `@Service` 模块——`PetRewards`（面向 `Event`/`Todo`/未来 `Habit`/`Focus`/定时任务的高扇入窄接口：`onEventCompleted`、`onEventCancelled`、`onTaskCompleted`、`grant`）与 `PetCompanion`（面向 `PetController` 与 `PetStatusScheduler`：`adopt`/`getProfile`/`rename`/`play`/`feed`/`listShopItems`/`buy`/`unequipAccessory`/`decayAll`）；删除 `PetDomainService`，所有不变量与状态迁移内聚到纯 Java `Pet` 聚合、`ShopItemType` 枚举与不可变 `DecayPolicy`。
- **理由**：通过 Design It Twice 对比 4 位架构师方案，调用方人群明显分两类——高频跨模块发奖方只需 1 行无异常、无空指针陷阱且自动规范 `refId` 的入口；而主人交互与维护操作需要消除 `itemId`/`quantity` 的 `null` 陷阱并支持非大事务 `decayAll()`。两类均属进程内与本地可替代（H2）依赖，无需制造 1-适配器 Java `interface` 假想接缝。
- **备选方案**：
  1. *极简双入口 GADT 命令（`execute(PetCommand<R>)`）*：虽然入口恒定为 2，但强制 `Event`/`Todo` 为一次发奖引入整套命令记录词汇表，且 Java 21 需在分发层保留 unchecked 强转。
  2. *Spring `UserActivityEvent` 异步/同步桥 + 3 个策略插件（`RewardPolicy` / `ProgressionPolicy` / `ShopItemPolicy`）*：Wave 1 提前引入 3 个仅单实现的假想接缝，且追踪「完成→发奖」需跨 4 层事件桥，局部性下降。
  3. *删除 `domain/pet` 全部 `*Repository` 接口*：与其余 5 个 DDD 模块（`Event`/`Task`/`Category`/`Tag`/`User`）的分层规范不一致。

### Decision 2: 宠物奖励幂等采用 `INSERT IGNORE` 原子抢占
- **选择**：在 `PetRewardRepository` 新增 `boolean tryClaim(PetReward reward)`，底层 `PetRewardMapper.insertIgnore` 执行 `INSERT IGNORE INTO pet_rewards (...)` 命中唯一索引 `uk_reward_pet_source_ref`；`PetRewards` 先执行 `tryClaim` 返回 `true` 后再更新 `pets`，重复键返回 `false` 并直接返回 `RewardOutcome.Skipped(ALREADY_GRANTED)`。
- **理由**：消除原 `existsBySourceAndRefId` + `save` 的并发 TOCTOU 竞态，且不在数据库事务内触发 `DuplicateKeyException`——避免外层 `EventApplicationService.update` / `TodoApplicationService.moveTask` 的 Spring `@Transactional` 因内层异常被标记 `rollback-only`。H2 `MODE=MySQL` 与 MySQL 8.0 均原生支持 `INSERT IGNORE`。
- **备选方案**：
  1. *`PROPAGATION_NESTED` JDBC Savepoint 捕获 `DuplicateKeyException`*：语义正确但引入 MyBatis-Plus 异常转换与 Savepoint 嵌套开销，不如单条 `INSERT IGNORE` 简单且少一次 `SELECT`。
  2. *保留先查后插*：高并发下仍会抛 `DuplicateKeyException` 并污染外层事务。

### Decision 3: 提醒投递采用非事务 `ReminderDelivery` + 高阶 Lambda + 非对称补发窗
- **选择**：新增具体 `@Service ReminderDelivery`（显式无 `@Transactional`），提供 `deliverDue(fetcher, mapper, onDelivered)` 与 `deliverNow(Reminder)` 两入口；内部通过真实多适配器接缝 `ReminderChannel`（Wave 1 为 `SseReminderChannel`，M2.1 直接挂载 `WechatSubscribeChannel`，测试注入可控假通道；删除无用 `supports(NotificationType)` 与 `EMAIL`/`SMS`）在 Spring 托管 `AsyncTaskExecutor`（默认 `SimpleAsyncTaskExecutor` 虚拟线程/有界并发，测试注入 `@Primary ConcurrentTaskExecutor(Runnable::run)`）上带超时并行投递；引入非对称窗口 `ReminderWindowPolicy(lookahead=1h, lead=30s, catchUpGrace=120s)`，仅当至少一个通道返回 `Delivered` 或全部通道均永久不可重试时才回调 `onDelivered`。
- **理由**：用高阶参数 `(fetcher, mapper, onDelivered)` 在零额外 1-适配器 `ReminderSource` 接口的前提下解耦 `Event` 与未来 `Habit` 调度源；`SseEmitterManager.sendToUser` 改为返回送达计数 `int`，彻底消除「全通道失败或无人在线却盲写 `last_reminded_at`」的漏发问题；120s 补发窗保证 5s 通道超时或临时离线可在下个 30s 周期成功补推。
- **备选方案**：
  1. *固定耦合 `EventRepository` 的 `sweepDue()`*：M2.3 接入 `Habit` 时必须改写核心调度实现。
  2. *提前引入 `ReminderSource` + `DeliveryPolicy` 多插件接口*：Wave 1 仅有一个生产来源和一种广播策略，属于过早抽象；待 M2.1/M2.3 第二个真实适配器落地时再自然提取。

### Decision 4: `@ExternalPort` 外部端口隔离与 `wechatLogin` 分段事务
- **选择**：在 `domain/port/ExternalPort.java` 定义纯领域标记注解 `@ExternalPort`；将 `WechatAuthPort` 从 `infrastructure/wechat` 迁入 `domain/user`；移除 `AuthApplicationService.wechatLogin` 的 `@Transactional`，改为「① 事务外调用 `WechatAuthPort.resolveOpenId` → ② 短 `TransactionTemplate` 事务内查找/静默注册 + 6 默认分类 + 更新登录时间 → ③ 进程内签发 JWT」；`WechatClient` 配置显式 `2s` connect / `3s` read 超时，并在发请求前断言 `!TransactionSynchronizationManager.isActualTransactionActive()`。
- **理由**：同时从结构（拆分事务）与机械（`ProjectArchitectureTest` 拦截 `@Transactional` 调用 `@ExternalPort` + 运行时断言）两层封死「持有数据库连接等待第三方 HTTPS」的连接池耗尽风险。
- **备选方案**：仅靠注释或 code review 约定不在事务内调外部接口——已被现有代码穿透 `ArchitectureGuardrailTest` 的事实证明不可靠。

### Decision 5: 删除浅领域服务、修复 `Event.update` 清空标签、统一 SQL 级租户隔离与异常归位
- **选择**：
  - 删除 `EventDomainService`（迁为 `Event.hasConflictWith`）与 `TaskDomainService`（迁为 `Task.applyDefaults`）；
  - 将 `Event.tagIds` 初始默认值从 `new HashSet<>()` 改为 `null`，仅在 `EventUpdateRequest.getTagIds() != null` 时设置非 `null` 集合，修复未传 `tagIds` 时静默清空标签 Bug（在 `EventApplicationService` 与 `EventRepositoryImpl` 同步对齐）；
  - `EventRepository` / `TaskRepository` / `CategoryRepository` / `TagRepository` 统一提供 `findByIdAndUserId(id, userId)`，应用层全部方法显式传 `userId`，`CurrentUserService` 收口至 7 个 Controller 边缘；
  - 将 `BusinessException`、`ResourceNotFoundException`、`DuplicateAccountException`、`InvalidCredentialsException` 迁入纯 `domain/exception/`，清理 `JwtUtil.generateToken`、`PetController.currentUserService`、`EventRepositoryImpl.tagMapper`、`EventTagMapper.selectByEventIds`、`TagRepository.findByEventId` 等死代码；`JwtAuthFilter` 改为单次解析 JWT，`AuthController` SSE Cookie TTL 对齐 `tokens.expiresIn()`。
- **理由**：消除全部未过删除测试的浅封装、局部性错位与上行依赖倒挂。
- **备选方案**：保留 `Event.tagIds = new HashSet<>()` 并在 `Event.update` 模仿 `TodoApplicationService` 忽略空列表——会导致 `tagIds = []` 无法清空全部标签（已记录在技术债里），不如 `null` 表示「未触及」、`[]` 表示「显式清空」语义精准。

### Decision 6: 零冻结 `ProjectArchitectureTest` 与单上下文 H2 垂直切片测试替换
- **选择**：保留 `@guardrails-managed` `ArchitectureGuardrailTest.java` 不改，在 `backend/src/test/java/com/dailyschedule/` 新增零冻结 `ProjectArchitectureTest.java`；新建单共享 `@SpringBootTest` 测试基类 `BackendIntegrationTestSupport`（连接 H2 `MODE=MySQL`，真实 `JwtAuthFilter` 与 MyBatis Mapper，仅 `@MockitoBean WechatAuthPort`），建立 5 个垂直切片集成测试覆盖真实 SQL/事务/约束/安全隔离，并补齐 `domain/category`、`domain/tag` 单测；按 `DEEPENING.md` **Replace, Don't Layer** 原则移除已被垂直切片完整覆盖的冗余 mock-mapper `*RepositoryImplTest` 与全 mock `*ApplicationServiceTest` / 多脏上下文 `*ControllerTest`。
- **理由**：在不触发 `.guardrails/manifest.json` 托管校验冲突的前提下，实现零冻结机械守卫；将 49 个全 mock 测试转化为真 H2 SQL 覆盖且减少 Spring Context 重复冷启动。
- **备选方案**：仅在原有 49 个 mock 测试之上叠加 H2 测试——会保留大量过时 mock 样板并在每个类更改时产生双重维护税。

## DDD Layer Design

### 领域层 (`domain/`)
- `domain/port/ExternalPort.java`：新增纯注解 `@ExternalPort`。
- `domain/exception/`：新增 `BusinessException`、`ResourceNotFoundException`、`DuplicateAccountException`、`InvalidCredentialsException`（均纯 `RuntimeException`）。
- `domain/user/WechatAuthPort.java`：从 `infrastructure/wechat` 迁入并标注 `@ExternalPort`。
- `domain/pet/`：删除 `PetDomainService`；新增 `ShopItemType`、`DecayPolicy`、`PetDelta`、`PurchaseOutcome`、`RewardOutcome`、`PetDomainException`；`Pet` 收口 `adopt`、`rename`、`feed`、`play`、`purchase`、`unequip`、`applyReward`、`applyDecay`、`calculateLevel`（全部显式接收 `LocalDateTime at`，零默认系统时钟）；`PetRewardRepository` 增 `boolean tryClaim(PetReward)`。
- `domain/notification/`：删除旧 `NotificationChannel`、`NotificationType`；新增 `Reminder`、`ReminderPayload`（`EventReminderPayload`）、`ReminderWindowPolicy`、`ChannelId`、`ChannelOutcome`、`DeliveryReport`、`ReminderChannel`。
- `domain/event/`：删除 `EventDomainService`；`Event` 新增 `hasConflictWith(Collection<Event>)`，将 `tagIds` 默认设为 `null`；`EventRepository` 新增 `Optional<Event> findByIdAndUserId(Long id, Long userId)`。
- `domain/task/`：删除 `TaskDomainService`；`Task` 新增 `applyDefaults(int nextSortOrder)`；`TaskRepository` 新增 `Optional<Task> findByIdAndUserId(Long id, Long userId)`。
- `domain/category/CategoryRepository` & `domain/tag/TagRepository`：均新增 `findByIdAndUserId(Long id, Long userId)`；删除死方法 `TagRepository.findByEventId`。

### 基础设施层 (`infrastructure/`)
- `infrastructure/config/`：新增 `PetConfig`（`@ConfigurationProperties("pet.decay")` 构造不可变 `DecayPolicy`，并确保 `Clock` Bean 在统一配置或保留 `ScheduleConfig`）；`ScheduleConfig` 新增 Spring 托管 `AsyncTaskExecutor reminderDispatchExecutor`（虚拟线程/有界并发，非测试环境）。
- `infrastructure/persistence/`：
  - `PetRewardMapper` 新增 `int insertIgnore(PetRewardPO po)`（`@Insert("INSERT IGNORE INTO ...")`）；`PetRewardRepositoryImpl` 实现 `tryClaim`。
  - `EventRepositoryImpl` / `TaskRepositoryImpl` / `CategoryRepositoryImpl` / `TagRepositoryImpl` 实现 `findByIdAndUserId`。
  - 清理 `EventRepositoryImpl` 未使用的 `TagMapper` 注入并补齐 `save()` 标签列表回填；删除 `EventTagMapper.selectByEventIds`；`TaskRepositoryImpl` 标签插入改为批量或统一辅助。
- `infrastructure/notification/`：`SseEmitterManager.sendToUser` 改返回 `int`（实际送达 emitter 数）；以 `SseReminderChannel` 替换 `BrowserNotificationService`（兼容 v3.5.1 `"reminder"` JSON 载荷）。
- `infrastructure/scheduled/`：`ReminderScheduler` 瘦身为 1 句委托 `reminderDelivery.deliverDue(...)`；`PetStatusScheduler` 瘦身为 1 句委托 `petCompanion.decayAll()`。
- `infrastructure/wechat/`：`WechatClient` 实现 `domain/user/WechatAuthPort`，由 `WechatConfig` 通过 `RestClientCustomizer` 装配 `JdkClientHttpRequestFactory`（显式 `2s` connect / `3s` read 超时，兼顾 `@RestClientTest` mock 测试），发请求前校验 `!TransactionSynchronizationManager.isActualTransactionActive()`。
- `infrastructure/security/`：`JwtUtil` 删除死方法 `generateToken` 并新增单次解析方法（如 `Optional<Long> extractUserId(String token)`）；`JwtAuthFilter` 改为单次解析。

### 应用层 (`application/`)
- `application/pet/`：以 `PetRewards`（`onEventCompleted` / `onEventCancelled` / `onTaskCompleted` / `grant`）和 `PetCompanion`（`adopt`/`getProfile`/`rename`/`play`/`feed`/`listShopItems`/`buy`/`unequipAccessory`/`decayAll`）替换原 `PetApplicationService`；均显式接收 `Long userId`，零 `CurrentUserService` 注入；`decayAll()` 逐条短事务或独立持久调用。
- `application/notification/ReminderDelivery`：新增非事务 `@Service`，实现 `deliverDue(fetcher, mapper, onDelivered)` 与 `deliverNow(Reminder)`，封装 `ReminderWindowPolicy`、Spring 托管异步超时隔离与安全 `onDelivered` 门控。
- `application/auth/AuthApplicationService`：移除 `wechatLogin` 上 `@Transactional`，改为外呼 `WechatAuthPort` 后经 `TransactionTemplate` 执行短事务落库；内部异常迁移使用 `domain/exception/*`。
- `application/event/EventApplicationService`、`application/todo/TodoApplicationService`、`application/category/CategoryApplicationService`、`application/tag/TagApplicationService`：全部显式接收 `Long userId`（零 `CurrentUserService`）、调用 `findByIdAndUserId`、发奖改用 `PetRewards`；`TodoApplicationService.createTask` 调用 `Task.applyDefaults`、`EventApplicationService.create` 调用 `Event.hasConflictWith`。

### API 层 (`api/`)
- 7 个 Controller 统一在 HTTP 入口通过 `CurrentUserService.getCurrentUserId()` 解析 `userId` 并传入应用层（`PetController` 移除死注入冗余并用 `PetCompanion`/`PetRewards`；`TodoController`、`CategoryController`、`TagController`、`EventController`、`AuthController`、`SseController` 均对齐）。
- `AuthController.setSseCookie(String accessToken, long maxAgeSeconds)` 使用 `tokens.expiresIn()` 替代硬编码 `3600` 秒。
- `PetAssembler` 适配 `PetDelta`、`PurchaseOutcome`、`RewardOutcome` 到 OpenAPI 生成 DTO；`EventAssembler.toDomain(EventUpdateRequest)` 验证生成 DTO 的 `tagIds` 为 `null`（缺省）还是空集合并在缺省时保持 `null`（注：需在 apply 第一步核实 `target/generated-sources` 中 `EventUpdateRequest.getTagIds()` 的初始化行为）。
- `GlobalExceptionHandler` 改 import `domain/exception/*` 并增加 `PetDomainException` 精确映射（400/404/409）。

### 前端 (`frontend/src/`)
无变更（保持 OpenAPI v3.5.1 与 SSE 协议 100% 兼容）。

## API Design
- `specs/openapi.yaml` 无任何改动，零 BREAKING 变更。
- `GlobalExceptionHandler` 对所有现有路径保留完全一致的 HTTP 状态码与 `ModelApiResponse { code, message }`（带 `requestId` 后缀）响应结构。
- `SseReminderChannel` 保留事件名 `"reminder"` 与字段 `{ id, title, startTime, reminderMinutes }`，确保 Web 端 `useSseNotifications` 零感知平滑运行。
- `AuthController` 对 `/auth/login`、`/auth/register`、`/auth/refresh` 下发的 `dsa_sse_session` Cookie `Max-Age` 由硬编码 `3600` 调整为与 `tokens.expiresIn()` 一致（默认 `900s`），`/auth/wechat-login` 仍不下发 Cookie。

## Database Design
- **Flyway 迁移**：无新增迁移（维持 V1–V10）。
- **新增/更新持久层 SQL 语义（H2 `MODE=MySQL` 与 MySQL 8.0 双兼容）**：
  1. `PetRewardMapper.insertIgnore`：`INSERT IGNORE INTO pet_rewards (pet_id, source, ref_id, coin_change, experience_gain, mood_change, created_at) VALUES (...)`，利用 `uk_reward_pet_source_ref (pet_id, source, ref_id)` 实现无异常原子幂等。
  2. `findByIdAndUserId`：`WHERE id = #{id} AND user_id = #{userId}`（`event` / `tasks` / `category` / `tag` 四表均含 `user_id` 列）。
  3. `EventMapper.markReminded`：保留 `UPDATE event SET last_reminded_at = #{now} WHERE id = #{id}`（仅在 `ReminderDelivery` 确认投递成功或永久不可重试后回调执行）。

## 安全考量
- **显式多租户隔离**：消除应用层隐式 `SecurityContextHolder` 读取，所有单条读取/修改/删除均由 SQL `WHERE id = #{id} AND user_id = #{userId}` 过滤，跨租户访问统一返回 HTTP `404`（不暴露资源存在性）。
- **外部 I/O 事务隔离**：`WechatAuthPort` 从事务中剥离并增加 `2s/3s` 超时与运行时 `!isActualTransactionActive()` 守卫，防止微信上游超时拖垮数据库 Hikari 连接池。
- **令牌与 Cookie 一致性**：`JwtAuthFilter` 单次解析验证 JWT（减少重复签名校验开销），`dsa_sse_session` HttpOnly Cookie 生命周期与 access JWT `expiresIn` 对齐，降低过期 Cookie 滞留窗口。

## Risks / Trade-offs
- `[风险] OpenAPI 生成的 EventUpdateRequest.getTagIds()` 默认初始化行为可能为 `null` 或空集合 `new ArrayList<>()` → `[缓解]` 在 apply 实施阶段首先检查 `backend/target/generated-sources/.../EventUpdateRequest.java` 的生成代码：若生成 DTO 缺省即为 `null` 则直接保留；若生成代码将数组字段初始化为 `new ArrayList<>()`（非 `null`），则在 OpenAPI/Jackson 层面或自定义反序列化注解处区分「字段未出现（null）」与「显式 `[]`」，并在 H2 垂直切片测试中用真实 MockMvc `PUT` JSON 验证这两种场景。
- `[风险] H2 MODE=MySQL 对 INSERT IGNORE 与部分 MySQL 语法存在细微差异` → `[缓解]` 在单上下文 H2 垂直切片测试中实测 `PetRewardMapper.insertIgnore` 首次返回 1、重复返回 0 且外层 `@Transactional` 正常提交；避免使用非标准方言语法。
- `[风险] 替换冗余 mock 测试时误删了仍有独特覆盖价值的边缘断言（如特定 HttpStatus / 参数校验）` → `[缓解]` 建立 `test-plan.md` 逐场景映射账本，确保替换后所有场景在 H2 垂直切片测试、纯领域单测与 `GlobalExceptionHandlerTest` / MockMvc 测试中均有 `🟢` 覆盖，并使总用例维持充分覆盖且无测试盲区。
- `[风险] 误改 @guardrails-managed 文件导致 guardrails:check 失败` → `[缓解]` 严格保持 `ArchitectureGuardrailTest.java` 等托管文件零改动，新规则全部写入独立 `ProjectArchitectureTest.java`。

## Review Checklist
- [x] **失败路径是否覆盖？（异常/边界/权限/超时/并发）**：已覆盖——`WechatClient` `2s/3s` 超时与事务内误调抛 `IllegalStateException`、并发/重复 `tryClaim` `INSERT IGNORE` 不污染外层事务、跨租户 `findByIdAndUserId` 统一 404、`ReminderDelivery` 通道异常/超时隔离与 120s 补发窗、宠物余额不足/非食物喂食/配饰非 1 映射 400。
- [x] **回滚/降级方案是什么？（失败时如何安全回退）**：本变更不改 OpenAPI 契约且不新增 Flyway DDL，全部为应用内重构；如上线后发现问题，可直接回滚后端代码提交，零数据库迁移或前端回退成本。
- [x] **契约/DB 兼容性影响？（OpenAPI 字段、数据库迁移、客户端兼容）**：`specs/openapi.yaml` 零修改、无 Flyway 新迁移、SSE `"reminder"` JSON 载荷及错误 HTTP 状态码与 v3.5.1 100% 兼容，Web 前端与微信小程序零改动。

## Migration Plan
1. 按 `tasks.md` 分层顺序（领域层 → 基础设施层 → 应用层 → API 层 → 测试替换与文档同步）在主工作区实施并运行 H2 垂直切片 + `ProjectArchitectureTest`。
2. 全量执行 `mvn -q -B test`、`pnpm run guardrails:check`、`pnpm run docs:check` 与 `pnpm run openspec:check`。
3. 如本地有 MySQL 8.0 服务，可额外启动验证真实 MySQL 下 `INSERT IGNORE` 与全链路烟雾回归（非必须迁移，因无 DDL 变更）。

## Open Questions
- 实施前需立即查看 `backend/target/generated-sources/openapi/src/main/java/com/dailyschedule/api/generated/dto/EventUpdateRequest.java`，确认 `openapi-generator` 对 `tagIds` 字段在 JSON 省略时的反序列化默认值是否为 `null`（若为非 `null` 空列表，需在 `EventUpdateRequest` 映射/反序列化层做精确区分）。
