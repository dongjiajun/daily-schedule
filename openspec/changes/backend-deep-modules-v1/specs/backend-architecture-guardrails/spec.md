# Backend Architecture Guardrails（后端深模块与零冻结架构守卫）

## Purpose
确保后端 `domain` 层完全脱离 Spring/MyBatis/API 框架依赖，将业务异常与外部端口下沉到纯领域层，并以零冻结 `ProjectArchitectureTest` 和单上下文 H2 垂直切片测试持续锁死 DDD 分层与事务外 I/O 边界。

## ADDED Requirements

### Requirement: 纯领域核心与领域异常归位
`com.dailyschedule.domain` 包下所有类与接口 SHALL NOT 依赖 Spring 框架注解、`com.baomidou`、`io.jsonwebtoken` 或上层 `api`/`application`/`infrastructure`。`BusinessException`、`ResourceNotFoundException` 与认证领域异常 SHALL 归位 `domain.exception` 并由 `GlobalExceptionHandler` 统一映射 HTTP 状态码；浅透传 `TaskDomainService` 与 `EventDomainService` SHALL 删除并内聚至实体。

#### Scenario: domain 包零框架与上层依赖
- **WHEN** 检查 `com.dailyschedule.domain..` 下任意类（含 `Pet`、`DecayPolicy`、`Reminder`、`WechatAuthPort`、`domain.exception`）的字节码依赖
- **THEN** 不存在 `org.springframework..`、`com.baomidou..`、`io.jsonwebtoken..`、`api..`、`application..` 或 `infrastructure..` 引用

#### Scenario: 删除未通过删除测试的浅领域服务
- **WHEN** `EventApplicationService.create` 检测日程时间重叠或 `TodoApplicationService.createTask` 初始化默认排序
- **THEN** 分别调用纯实体方法 `Event.hasConflictWith` 与 `Task.applyDefaults`，`EventDomainService` 与 `TaskDomainService` 不再存在

#### Scenario: 领域异常经 GlobalExceptionHandler 精确映射 HTTP 状态码
- **WHEN** 应用层或领域层抛出 `ResourceNotFoundException`、`BusinessException`、`DuplicateAccountException`、`InvalidCredentialsException` 或 `PetDomainException`
- **THEN** `GlobalExceptionHandler` 分别精确映射为 HTTP `404`、`409`、`409`、`401` 与对应宠物业务状态码（`400/404/409`），对外响应格式保持不变

### Requirement: 零冻结项目级架构守卫
系统 SHALL 在保留 `@guardrails-managed` `ArchitectureGuardrailTest` 兼容性的同时新增零冻结 `ProjectArchitectureTest`，静态强制校验 `domain` 纯洁性、`application` 不得回指 `api` 或注入 `CurrentUserService`/`io.jsonwebtoken`，以及 `@Transactional` 方法不得直接或经 `@ExternalPort` 接口间接调用外部 HTTP 客户端。

#### Scenario: ProjectArchitectureTest 全规则零冻结通过
- **WHEN** 运行 `ProjectArchitectureTest` 全量 ArchUnit 规则（不使用 `FreezingArchRule`）
- **THEN** 全部规则以零违规通过，无任何冻结豁免清单

#### Scenario: 事务内调用 ExternalPort 被架构测试拦截
- **WHEN** 任意标注 `@Transactional` 的方法（直接或沿静态调用图）触及标注 `@ExternalPort` 的接口（如 `WechatAuthPort`）
- **THEN** `ProjectArchitectureTest` 规则明确失败并指出违规方法与目标端口

### Requirement: 单上下文 H2 垂直切片测试面
后端集成测试 SHALL 建立单一共享 `@SpringBootTest` 测试基类连接 H2 `MODE=MySQL` 数据库并启用真实 `JwtAuthFilter` 与 MyBatis Mapper，仅对标注 `@ExternalPort` 的真实外部微信端口使用测试替身，取代对 Mapper 与 Repository 逐层 mock 的浅测试，并覆盖 `domain.category` 与 `domain.tag` 单元测试。

#### Scenario: 垂直切片测试在 H2 执行真实 SQL 与约束校验
- **WHEN** 在 H2 垂直切片测试基类下执行业务用例（如 `Event` 标签更新、`Pet` 奖励抢占、`ReminderDelivery` 扫描标记、`Auth` 静默注册）
- **THEN** 请求穿过真实应用层与 MyBatis Mapper 执行 H2 SQL，命中真实唯一索引与外键级联语义

#### Scenario: 仅外部微信端口使用测试替身
- **WHEN** 检查共享集成测试基类配置与领域测试覆盖
- **THEN** 基类仅对 `@ExternalPort`（`WechatAuthPort`）声明 `@MockitoBean`（或测试假实现），且 `domain.category` 与 `domain.tag` 均具备直接单元测试
