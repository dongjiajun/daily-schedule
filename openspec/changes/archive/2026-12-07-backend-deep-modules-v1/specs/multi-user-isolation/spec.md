# multi-user-isolation Delta Spec

## MODIFIED Requirements

### Requirement: 事件归属校验返回 404 而非 403
`EventApplicationService.getById(id, userId)` SHALL 直接调用 `EventRepository.findByIdAndUserId(id, userId)` 执行数据库层租户过滤；记录不存在或 `user_id` 不匹配时 SHALL 统一抛出 `ResourceNotFoundException`（HTTP 404），不向攻击者泄露其他用户数据的存在性。

#### Scenario: 访问自己的事件成功
- **WHEN** 用户 1 请求 `GET /api/v1/events/42`，事件 42 的 `user_id=1`
- **THEN** `findByIdAndUserId(42, 1)` 命中并返回事件详情

#### Scenario: 访问他人事件返回 404
- **WHEN** 用户 2 请求 `GET /api/v1/events/42`，事件 42 的 `user_id=1`
- **THEN** `findByIdAndUserId(42, 2)` 返回空，抛出 `ResourceNotFoundException`（HTTP 404）

#### Scenario: 事件不存在也返回 404
- **WHEN** 用户 1 请求 `GET /api/v1/events/99999`，该 ID 不存在
- **THEN** 返回 404（与归属不匹配的响应相同，不泄露信息）

#### Scenario: update/delete 同样执行归属校验
- **WHEN** 用户 1 尝试 `PUT`/`DELETE /api/v1/events/42` 操作用户 2 的事件
- **THEN** 经 `findByIdAndUserId` 统一返回 404

### Requirement: 无全局 MyBatis-Plus 拦截器——隔离在应用层显式控制
系统 SHALL NOT 使用全局 MyBatis-Plus SQL 自动注入拦截器；业务资源仓储（`EventRepository`、`TaskRepository`、`CategoryRepository`、`TagRepository`）SHALL 统一提供显式 `findByIdAndUserId(id, userId)` 将隔离下沉至 SQL `WHERE` 子句，而系统级调度查询 `selectUpcoming` 保持显式不过滤 `user_id`。

#### Scenario: 直接调用 findById 返回任意用户事件
- **WHEN** 直接调用基础 `EventRepository.findById(42)`（未走业务查询方法 `findByIdAndUserId`）
- **THEN** 保持无全局 SQL 拦截器行为，仅系统级或显式方法负责过滤边界

#### Scenario: 所有正常业务路径均经过 ApplicationService 校验
- **WHEN** 经 Controller → ApplicationService 访问或变更 `Event`/`Task`/`Category`/`Tag`
- **THEN** 应用层显式传入 `userId` 调用仓储 `findByIdAndUserId(id, userId)`（SQL 执行 `WHERE id = #{id} AND user_id = #{userId}`），跨用户数据不进入应用层内存

## ADDED Requirements

### Requirement: 应用层统一显式 userId 接缝
全部应用层模块（`Auth`、`Event`、`Todo`、`Category`、`Tag`、`PetRewards`、`PetCompanion`）SHALL 显式接收 `Long userId` 参数且不得注入 `CurrentUserService`；`CurrentUserService` SHALL 收口于 API Controller 层；`JwtAuthFilter` SHALL 单次解析 JWT，且 `AuthController` SSE Cookie TTL SHALL 与 `accessTtl` 对齐。

#### Scenario: 全部应用层模块显式接收 userId 且零 CurrentUserService 依赖
- **WHEN** Controller 接收请求或非 HTTP 定时任务调用应用层模块
- **THEN** 调用方显式传入 `userId`（Controller 从 `CurrentUserService` 获取），应用层零 `SecurityContextHolder` 隐式读取

#### Scenario: JwtAuthFilter 单次解析令牌且 AuthController Cookie TTL 对齐 accessTtl
- **WHEN** 请求携带 Bearer/Cookie JWT 经过 `JwtAuthFilter` 或通过 `/auth/login`、`register`、`refresh` 签发 SSE Cookie
- **THEN** `JwtAuthFilter` 仅调用一次 JWT 解析获取 `userId`，且 `dsa_sse_session` Cookie `maxAge` 等于 `tokens.expiresIn()`（而非硬编码 3600s）
