# wechat-auth Delta Spec

## MODIFIED Requirements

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
