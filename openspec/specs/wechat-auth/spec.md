# 微信小程序登录（wechat-auth）

## Purpose
Phase 2 主链（M2.1-2.2）第二个能力：小程序 `wx.login` code → openid → JWT 会话（未注册自动开户），与 Web 用户名密码认证共用同一 `user` 表与 Bearer 鉴权体系，小程序业务 API 自此可用。

## Requirements

### Requirement: 微信登录端点（API 契约）
系统 SHALL 新增 `POST /api/v1/auth/wechat-login`（operationId `wechatLogin`，tags `[Auth]`，`security: []` 免认证），请求体 `WechatLoginRequest { code: string（required） }`，成功响应 `LoginResponse`（`accessToken`/`refreshToken`/`expiresIn`/`user`，与 `/auth/login` 完全同构）。响应错误语义：`code` 无效（微信 errcode 40029）→ 400；微信上游服务错误（其余 errcode）→ 502。小程序走 Bearer 鉴权，不下发 SSE Cookie。

#### Scenario: 有效 code 登录成功
- **WHEN** 客户端携带 `wx.login` 返回的有效 code 调用 `/auth/wechat-login`
- **THEN** 返回 200 与 `LoginResponse`（含 `accessToken`、`refreshToken`、`expiresIn` 秒数、`user` 信息），后续业务请求可携带该 accessToken

#### Scenario: 无效 code 返回 400
- **WHEN** code 已过期或格式错误（微信返回 errcode 40029）
- **THEN** 返回 400 与 `ApiResponse { code, message }`，message 说明登录凭证无效

#### Scenario: 微信上游错误返回 502
- **WHEN** 微信 `jscode2session` 返回 40029 以外的 errcode（如 appid 配置错误）或网络异常
- **THEN** 返回 502 与 `ApiResponse { code, message }`，不泄露微信内部错误详情

### Requirement: user 表 openid 存储（数据库迁移）
Flyway 新迁移 `V9__add_user_openid.sql` SHALL 为 `user` 表新增 `openid VARCHAR(64) NULL` 列与 `UNIQUE KEY uk_user_openid (openid)` 唯一约束（可空列 UNIQUE 允许多个 NULL）。`V10__make_user_email_nullable.sql` SHALL 将 `email` 改为 `NULL` 可空（微信静默注册无邮箱，MySQL NOT NULL 无默认值会拒绝 insert）。H2 测试 schema（`schema-h2.sql`）SHALL 同步补 openid 列。

#### Scenario: openid 可空且唯一
- **WHEN** 迁移执行后查看 `user` 表结构
- **THEN** 存在 `openid` 列（VARCHAR(64)，可空）与 `uk_user_openid` 唯一索引；多个 NULL 值可共存

#### Scenario: Web 老用户 openid 为 NULL
- **WHEN** 迁移前已存在的用户名密码用户
- **THEN** 其 `openid` 列为 NULL，用户名密码登录行为不变

### Requirement: 微信静默注册与再登录
`AuthApplicationService.wechatLogin` SHALL 移除外层 `@Transactional`，严格按「事务外调用 `WechatAuthPort.resolveOpenId(code)` → 短 `TransactionTemplate` 事务内按 `openid` 查找或静默注册并初始化 6 个默认分类 → 进程内签发 JWT」执行；上游微信接口异常时 SHALL NOT 开启数据库写事务。

#### Scenario: 首次登录静默注册
- **WHEN** `openid` 未关联任何用户时调用 `wechatLogin`
- **THEN** 先在无活跃数据库事务下解析 `openid`，再于短写事务内创建 `wx_<openid 前缀>` 用户与 6 个默认分类并返回 200 `LoginResponse`

#### Scenario: 再次登录命中同一用户
- **WHEN** 同一微信账号二次登录（`openid` 已关联用户）
- **THEN** 不创建新用户，直接返回该用户的 `LoginResponse`

#### Scenario: Web 登录不受影响
- **WHEN** 已有 Web 用户使用用户名密码调用 `/auth/login`
- **THEN** 校验、JWT 签发与 SSE Cookie 下发行为均保持不变

#### Scenario: 微信上游失败时直接上抛且不开启写事务
- **WHEN** `WechatAuthPort.resolveOpenId` 抛出 `WechatApiException`（40029 或上游网络错误）
- **THEN** 异常直接由 API 层映射为 400 或 502，不触发数据库写入也不持有事务连接

### Requirement: 微信 jscode2session 客户端
`WechatAuthPort` SHALL 标注 `@ExternalPort` 并迁入领域层 `domain.user`；基础设施层 `WechatClient` SHALL 实现该端口、为 `RestClient` 配置显式连接（2s）与读取（3s）超时，并在发起外部 HTTP 请求前执行运行时非事务断言（禁止处于活跃数据库事务中）。

#### Scenario: 配置注入
- **WHEN** 应用启动并装配 `WechatClient`
- **THEN** `WechatClient` 实现 `domain.user.WechatAuthPort`，`wechat.app-id`/`wechat.app-secret` 占位符正常注入，且配置了 `2s/3s` 连接与读取超时

#### Scenario: 成功解析 openid
- **WHEN** 微信返回 `text/plain` JSON `{ openid, session_key, errcode: 0 }`（或 `40029`/5xx 错误码）
- **THEN** `WechatClient` 正常返回 `openid` 或映射对应 `WechatApiException`（日志脱敏不打印凭据）

#### Scenario: 事务内误调 WechatClient 触发运行时非事务断言拦截
- **WHEN** 在活跃数据库事务（`TransactionSynchronizationManager.isActualTransactionActive() == true`）内误调 `WechatClient.resolveOpenId`
- **THEN** 客户端在发起外部 HTTP 前直接抛出 `IllegalStateException`，阻断事务内阻塞外呼

### Requirement: 小程序端登录接入（骨架级）
小程序 SHALL 在首页接入登录链路：调用 `Taro.login()` 获取 code → 请求 `/auth/wechat-login` → 成功后 token 持久化到本地存储（`Taro.setStorageSync`），页面展示登录态（用户名/登录状态）；失败时展示错误提示。完整业务页面（日历/任务/宠物）在后续变更接入，本变更仅验证 code→JWT 链路。

#### Scenario: 登录态展示
- **WHEN** 小程序首页加载且用户已登录（本地有 token 且有效）
- **THEN** 页面展示当前用户名与"已登录"状态

#### Scenario: 登录失败提示
- **WHEN** wechat-login 请求失败（code 无效或网络错误）
- **THEN** 页面展示失败提示（如"登录失败，请重试"），不进入已登录状态

## Test Coverage

| Scenario | 测试类 | 测试方法 | 状态 |
|----------|--------|----------|------|
| 有效 code 登录成功（端点 200） | AuthControllerTest | wechatLogin_shouldReturn200 | ✅ |
| 无效 code 返回 400 | GlobalExceptionHandlerTest | wechatInvalidCode_maps400 | ✅ |
| 微信上游错误返回 502 | GlobalExceptionHandlerTest | wechatUpstreamError_maps502 / wechatNetworkError_maps502 | ✅ |
| 首次登录静默注册 | AuthApplicationServiceTest | wechatLogin_firstLogin_createsWechatUser | ✅ |
| 再次登录命中同一用户 | AuthApplicationServiceTest | wechatLogin_existingOpenid_returnsSameUser | ✅ |
| code 空校验 → 400 | AuthApplicationServiceTest | wechatLogin_blankCode_throwsIllegalArgument | ✅ |
| 微信 API 成功解析 openid / 40029 / 其他 errcode / 网络异常 | WechatClientTest | resolveOpenId_*（7 用例，text/plain 真实行为） | ✅ |
| 登录态展示 / 失败提示（小程序） | miniprogram auth.test.ts | parseLoginResponse 6 用例 + smoke test（真实 appid 导入验证） | ✅ |
| 微信异常上抛不落库 | AuthApplicationServiceTest | wechatLogin_wechatError_propagates | ✅ |
