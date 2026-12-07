# pet-economy-loop Delta Spec

## MODIFIED Requirements

### Requirement: 幂等奖励发放
`PetRewards` SHALL 替代原 `PetApplicationService.grantReward`，显式接收 `Long userId`（零 `CurrentUserService` 依赖），按 `(pet_id, source, ref_id)` 先通过 `INSERT IGNORE` 原子抢占 `uk_reward_pet_source_ref` 再更新 `pets`：无宠物或重复发放时 SHALL 返回 `RewardOutcome.Skipped`（`granted=false`），不抛异常且不污染外层事务；首次发放 SHALL 经纯 `Pet` 聚合计算数值并写入 `pets`，返回 `RewardOutcome.Granted`。

#### Scenario: pet_rewards 表结构与唯一索引
- **WHEN** 检查现有 Flyway 迁移与 H2 `schema-h2.sql` 中的 `pet_rewards` 表结构
- **THEN** 表包含 `id`、`pet_id`（FK → `pets(id) ON DELETE CASCADE`）、`source`、`ref_id`、`coin_change`、`experience_gain`、`mood_change`、`created_at` 与唯一索引 `uk_reward_pet_source_ref (pet_id, source, ref_id)`

#### Scenario: 首次完成奖励发放
- **WHEN** 拥有宠物的用户首次以显式 `(userId, TASK_COMPLETED, "42")` 调用 `PetRewards.grant`
- **THEN** 宠物专注币 +10、经验 +20，`pet_rewards` 新增一行，返回 `RewardOutcome.Granted`（`granted=true`）

#### Scenario: 重复 refId 幂等跳过
- **WHEN** 已发放过 `(TASK_COMPLETED, "42")`，再次（含并发重试）以相同键调用 `PetRewards.grant`
- **THEN** `INSERT IGNORE` 返回 0 行影响，数值不变且不污染外层 `@Transactional` 事务，返回 `RewardOutcome.Skipped(ALREADY_GRANTED)`（`granted=false`）

#### Scenario: 无宠物静默跳过
- **WHEN** 名下无宠物的 `userId` 请求 `PetRewards.grant`
- **THEN** 返回 `RewardOutcome.Skipped(NO_PET)`（`granted=false`），不抛异常、不阻断调用方主流程

#### Scenario: 心情钳制
- **WHEN** 宠物心情为 95 或 5 时分别发放 `EVENT_CANCELLED`（心情 -10）
- **THEN** 纯领域聚合 `Pet` 将心情钳制在 `[0, 100]`（分别为 85 与 0），并按显式时间戳与 `Pet.calculateLevel` 重算等级

### Requirement: 任务完成挂钩
`TodoApplicationService.moveTask()` SHALL 在任务由非 `DONE` 状态迁入 `DONE` 时显式传入 `task.getUserId()` 调用 `PetRewards.onTaskCompleted(userId, taskId)`。`DONE→DONE`（同列重排）与 `DONE→其他状态` SHALL NOT 触发。奖励与状态更新 SHALL 处于同一事务。

#### Scenario: 任务迁入 DONE 发放奖励
- **WHEN** 用户将 `TODO` 任务拖入 `DONE` 列（含无 `SecurityContext` 的调用场景）
- **THEN** 任务状态更新为 `DONE`，并以显式 `task.getUserId()` 触发 `PetRewards.onTaskCompleted`，宠物获得 +10 专注币 / +20 经验

#### Scenario: DONE 列内重排不重复发放
- **WHEN** 用户将 `DONE` 列中的任务在同列内拖动调整排序（旧状态与目标状态均为 `DONE`）
- **THEN** 不触发 `PetRewards` 奖励发放

#### Scenario: 无宠物用户完成任务不受影响
- **WHEN** 未创建宠物的用户将任务移入 `DONE`
- **THEN** 任务状态正常更新，奖励返回 `Skipped(NO_PET)` 且无异常抛出

### Requirement: 日程完成与取消挂钩
`EventApplicationService.update()` SHALL 在原状态非 `COMPLETED` 且更新后为 `COMPLETED` 时显式传入 `userId` 调用 `PetRewards.onEventCompleted(userId, eventId)`。`EventApplicationService.delete()` SHALL 在删除非 `COMPLETED` 日程时调用 `PetRewards.onEventCancelled(userId, eventId)`；删除 `COMPLETED` 日程 SHALL NOT 惩罚。

#### Scenario: 日程标记完成发放奖励
- **WHEN** 用户将 `PLANNED` 日程标记为 `COMPLETED`
- **THEN** 日程更新成功，显式调用 `PetRewards.onEventCompleted(userId, eventId)` 使宠物获得 +20 专注币 / +30 经验

#### Scenario: 恢复为计划中不重复发放
- **WHEN** 用户将 `COMPLETED` 日程恢复为 `PLANNED`，再重新标记为 `COMPLETED`
- **THEN** 第二次完成命中 `(pet_id, EVENT_COMPLETED, eventId)` 幂等键，返回 `Skipped(ALREADY_GRANTED)` 不重复发放

#### Scenario: 删除未完成日程触发负面奖励
- **WHEN** 用户删除一个 `PLANNED` 日程
- **THEN** 调用 `PetRewards.onEventCancelled(userId, eventId)` 使宠物心情 -10（按 `eventId` 仅一次）

#### Scenario: 删除已完成日程不惩罚
- **WHEN** 用户删除一个 `COMPLETED` 日程
- **THEN** 不触发任何奖励发放

### Requirement: 宠物仓储端口
`PetRewards` 与 `PetCompanion` SHALL 仅通过领域仓储端口 `PetRepository` / `PetAccessoryRepository` / `PetInteractionRepository` / `PetRewardRepository` 访问持久化，SHALL NOT 注入 MyBatis Mapper 或 `CurrentUserService`；`PetRewardRepository` SHALL 提供原子抢占方法 `tryClaim(PetReward)` 取代先查后插模式。

#### Scenario: 三个仓储端口的方法定义
- **WHEN** 持久化层实现宠物领域仓储端口
- **THEN** `PetAccessoryRepository` 提供 `findAllShopItems()`/`findById(id)`、`PetInteractionRepository` 提供 `save(PetInteraction)`、`PetRewardRepository` 提供 `tryClaim(PetReward)`（底层 `INSERT IGNORE INTO pet_rewards`）

#### Scenario: 端口注入
- **WHEN** 构造 `PetRewards` 与 `PetCompanion`
- **THEN** 依赖仅为领域仓储端口、纯 `DecayPolicy`、`Clock` 与 `TransactionTemplate`，不包含 `CurrentUserService` 或任何 MyBatis `*Mapper`

## ADDED Requirements

### Requirement: 纯化宠物领域模型与主人操作模块
`PetCompanion` SHALL 替代原 `PetApplicationService` 承载宠物建档、查询、改名、互动、商店购买、取下配饰（显式 `userId`）及非大事务逐条衰减 `decayAll()`；`PetDomainService` SHALL 删除，所有规则收口至纯 Java `Pet` 聚合、`ShopItemType` 枚举与通过 `PetConfig` 注入的不可变 `DecayPolicy`。

#### Scenario: PetCompanion 显式 userId 执行互动购买与取下配饰
- **WHEN** `PetController` 在 HTTP 边缘提取 `userId` 后调用 `PetCompanion.play` / `feed` / `buy` / `unequipAccessory`
- **THEN** 分别完成喂食/玩耍、按 `ShopItemType` 购买或装备配饰、以及显式 `SET current_accessory = NULL` 卸下，对外 DTO 与状态码完全兼容 v3.5.1

#### Scenario: 非 FOOD 物品喂食或配饰数量非 1 返回 400
- **WHEN** 对 `FEED` 传入 `ShopItemType.ACCESSORY` 物品、购买 `ACCESSORY` 时 `quantity != 1` 或专注币不足
- **THEN** 领域层抛出 `PetDomainException.RuleViolation` 并由 `GlobalExceptionHandler` 映射为 HTTP `400`

#### Scenario: PetStatusScheduler 经 PetCompanion 非大事务逐条衰减
- **WHEN** `PetStatusScheduler.decayPets()` 触发定时任务
- **THEN** 仅委托 `PetCompanion.decayAll()` 按 `DecayPolicy` 与注入 `Clock` 逐只计算并持久化，不在单一大事务中锁表
