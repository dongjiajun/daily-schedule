# reminder-scheduler Specification

## Purpose

提醒调度器：定时轮询未来 1 小时内的待提醒事件（fixedDelay 30s，注入 Clock），触发通知推送，保证用户不错过日程提醒并可稳定测试。

## Requirements
### Requirement: 定时轮询未来 1 小时内的待提醒事件
`ReminderScheduler.checkReminders()` SHALL 以 `fixedDelay=30s` 的频率执行（上一次执行结束后 30s 启动下一次）。每次执行时 SHALL 查询 `start_time` 在 `[now, now+1h]` 范围内、`reminder_minutes IS NOT NULL`、`status='PLANNED'` 的事件。SHALL 使用注入的 `Clock` 获取当前时间（便于测试）。

#### Scenario: 存在待提醒事件时触发
- **WHEN** 当前时间 09:00，存在一个 09:15 开始、`reminderMinutes=15` 的 PLANNED 事件
- **THEN** `checkReminders()` 查询到该事件，计算 `remindAt=09:00`，触发提醒

#### Scenario: 无待提醒事件时静默
- **WHEN** 1 小时内无 PLANNED 或 reminderMinutes 非空的事件
- **THEN** `checkReminders()` 查询结果为空，不触发任何提醒

#### Scenario: COMPLETED 事件不触发提醒
- **WHEN** 存在一个 `reminderMinutes=15` 但 `status=COMPLETED` 的事件
- **THEN** 该事件不被查询到，不触发提醒

### Requirement: 触发窗口限制（±30s）
`ReminderWindowPolicy` SHALL 使用非对称窗口 `[remindAt - 30s, remindAt + 120s]`（且不超过 `scheduledAt` 上限与 `last_reminded_at < remindAt` 幂等前提）判定是否触发提醒：保留提前 30s 前导容差，并将滞后补发容差扩展至 120s，使全部通道临时失败的提醒可在后续 30s 轮询周期内安全补发。

#### Scenario: remindAt 在窗口内触发
- **WHEN** `now=09:00:00`，`remindAt=09:00:10`（30s 前导窗口内）或 `remindAt=08:58:30`（120s 补发窗口内）
- **THEN** `ReminderWindowPolicy.isDue` 返回 `true`，触发提醒

#### Scenario: remindAt 在窗口前不触发
- **WHEN** `now=09:00:00`，`remindAt=09:00:45`（未到 30s 前导窗口）或 `remindAt=08:57:00`（已超 120s 补发窗口）
- **THEN** 跳过该事件，不触发提醒

#### Scenario: remindAt 恰好在窗口边界
- **WHEN** `now=09:00:00`，`remindAt=09:00:30`（前导边界）或 `remindAt=08:58:00`（补发边界）
- **THEN** `ReminderWindowPolicy.isDue` 按闭区间边界返回 `true`

### Requirement: 幂等跳过已提醒事件
系统 SHALL 使用 `event.last_reminded_at` 字段实现幂等。若 `last_reminded_at >= remindAt`，SHALL 跳过该事件，避免同一次提醒在连续轮询周期中重复触发。

#### Scenario: 未提醒过的事件正常触发
- **WHEN** `last_reminded_at = null`，`remindAt = 09:00`
- **THEN** `alreadyReminded()` 返回 false，触发提醒并写入 `last_reminded_at = now`

#### Scenario: 已提醒过的事件跳过
- **WHEN** `last_reminded_at = 09:00:05`，`remindAt = 09:00:00`
- **THEN** `alreadyReminded()` 返回 true（`last_reminded_at >= remindAt`），跳过

#### Scenario: 旧提醒不阻止新提醒
- **WHEN** 事件 A 昨天已被提醒（`last_reminded_at = 昨天`），今天又有新的 `remindAt = 今天 09:00`
- **THEN** `last_reminded_at < remindAt`，`alreadyReminded()` 返回 false，正常触发

### Requirement: 多通道分发容错
`ReminderDelivery`（非 `@Transactional`）SHALL 在事务外通过 Spring 托管 `AsyncTaskExecutor` 并行调用所有 `ReminderChannel`（删除死方法 `supports(NotificationType)` 与枚举 `EMAIL`/`SMS`），将通道异常与超时归一化为 `ChannelOutcome`；仅当至少一个通道返回 `Delivered` 或全部通道均永久不可重试时才回调标记 `last_reminded_at`。

#### Scenario: 两个通道均成功
- **WHEN** 通道 A 与通道 B 均在事务外正常返回 `Delivered`
- **THEN** 两个通道均被调用，`onDelivered`（`markReminded`）被调用一次

#### Scenario: 一个通道失败不影响其他
- **WHEN** 通道 A 抛出异常或超时，而通道 B 正常返回 `Delivered`
- **THEN** 通道 B 仍被调用并返回 `Delivered`，`onDelivered` 被调用，错误日志记录通道 A 异常

#### Scenario: 多个事件独立处理
- **WHEN** 同时存在 3 个待提醒事件：事件 1 在窗口内、事件 2 在窗口外、事件 3 已提醒过
- **THEN** 仅事件 1 触发提醒分发和 `onDelivered`，事件 2 和事件 3 被跳过

#### Scenario: 全部通道可重试失败时不标记已提醒并在补发窗重试
- **WHEN** 所有 `ReminderChannel` 均返回可重试 `Failed`（无任何 `Delivered`）
- **THEN** `ReminderDelivery` 不调用 `onDelivered`，`event.last_reminded_at` 保持 `null`；下一周期 `Clock` 前进 30s 且仍在 120s 补发窗内时自动重试投递

#### Scenario: 仅离线跳过时不写库且窗内重连可补收
- **WHEN** 用户无活跃 SSE 连接且无其他可投递通道（全部通道返回 `Skipped(NO_ACTIVE_SESSION)`）
- **THEN** 不写入 `last_reminded_at`，用户在补发窗口内重连后可在下一次调度周期收到提醒，过窗后自动淘汰

### Requirement: SSE 推送 JSON 格式提醒
`SseReminderChannel` SHALL 替代 `BrowserNotificationService` 实现 `ReminderChannel`：对 `EventReminderPayload` 序列化兼容 v3.5.1 的 JSON `{"id":<id>,"title":"<title>","startTime":"<ISO>","reminderMinutes":<minutes>}` 并经 `SseEmitterManager.sendToUser` 推送，按实际送达数返回 `Delivered`、`Skipped(NO_ACTIVE_SESSION)` 或 `Failed`。

#### Scenario: 正常推送提醒 JSON
- **WHEN** 事件 `id=42`、`title="团队周会"`、`startTime="2026-05-10T09:00:00"`、`reminderMinutes=15` 且用户有活跃连接
- **THEN** SSE 事件名 `"reminder"`，payload 为 `{"id":42,"title":"团队周会","startTime":"2026-05-10T09:00:00","reminderMinutes":15}`，返回 `Delivered`

#### Scenario: 特殊字符正确 JSON 转义
- **WHEN** 事件标题含引号、反斜杠、换行符
- **THEN** JSON payload 中特殊字符被正确转义

#### Scenario: reminderMinutes 为 null 时正常序列化
- **WHEN** 测试或调用方传入 `reminderMinutes=null` 的事件载荷进行 JSON 序列化
- **THEN** JSON payload 中 `"reminderMinutes":null` 正常输出（零异常）

#### Scenario: 无活跃 SSE 连接返回 Skipped
- **WHEN** `SseEmitterManager.sendToUser` 返回 `0`（用户无活跃连接）
- **THEN** `SseReminderChannel` 返回 `ChannelOutcome.Skipped(SSE, NO_ACTIVE_SESSION)`

### Requirement: SseEmitterManager 按 userId 路由与失败自动清理
`SseEmitterManager` SHALL 维护按 `userId` 隔离的 `SseEmitter` 列表；`sendToUser(userId, event)` SHALL 返回实际成功送达的 emitter 数量（`int`），在发送发生 `IOException` 时移除失效连接但不影响同用户其余健康连接。

#### Scenario: 注册增加活跃连接数
- **WHEN** 调用 `register(userId=1L)`
- **THEN** `getActiveCount()` 从 0 变为 1

#### Scenario: 多 emitter 按用户隔离
- **WHEN** 用户 1 注册 2 个 emitter，用户 2 注册 1 个 emitter
- **THEN** `sendToUser(1L, payload)` 仅推送给用户 1 的 2 个 emitter 并返回 `2`，用户 2 不收

#### Scenario: IOException 自动移除失败 emitter
- **WHEN** 用户 1 有 2 个 emitter，其中 1 个在 send 时抛 `IOException`
- **THEN** 失败 emitter 被移除，`activeCount` 减 1，另一个 emitter 正常收到推送，`sendToUser` 返回 `1`

#### Scenario: 用户无 emitter 时不抛异常
- **WHEN** 调用 `sendToUser(userId=99L, payload)` 但该用户未注册任何 emitter
- **THEN** 静默返回 `0`，不抛异常

### Requirement: SSE 连接握手与定时心跳
`SseEmitterManager.register(userId)` 在连接注册成功后 SHALL 立即发送事件名为 `connect`、数据为 `"connected"` 的握手事件；系统 SHALL 按 `sse.heartbeat.intervalMs`（默认 `30000` ms）定时向所有活跃连接发送事件名为 `heartbeat`、数据为 `"ping"` 的心跳事件，并在发送 `IOException` 时移除失效连接与空用户条目；`ScheduleConfig.taskScheduler()` 池大小 SHALL ≥ 3 以容纳提醒、衰减与心跳三类定时任务。

#### Scenario: 注册连接立即发送握手事件
- **WHEN** 客户端订阅 `GET /api/v1/sse/notifications` 调用 `SseEmitterManager.register(userId)`
- **THEN** 连接立刻收到事件名为 `connect`、data 为 `"connected"` 的 SSE 事件

#### Scenario: 定时心跳向所有活跃连接推送保活事件
- **WHEN** `SseEmitterManager.sendHeartbeat()` 触发且多个用户存在活跃 SSE 连接
- **THEN** 所有健康连接均收到事件名为 `heartbeat`、data 为 `"ping"` 的 SSE 事件

#### Scenario: 心跳或推送遇 IOException 时清理失效连接
- **WHEN** 某连接的 `send()` 抛出 `IOException`（客户端已断开）
- **THEN** 该失效 emitter 从注册表中移除，若该用户无剩余连接则移除用户条目并减少 `getActiveCount()`，其他连接不受影响

