# 领域模型与核心状态机

> **领域模型图用于表达实体关系与字段，方法签名以代码为准**（仅修改方法签名而不改实体关系时不必更新本图）。  
> **相关文档**：系统架构与 SSE/契约/模块图见 [../architecture.md](../architecture.md)，数据库表结构与 ER 图见 [../database/schema.md](../database/schema.md)。

## 核心与日程域模型

```mermaid
classDiagram
  class User {
    +Long id
    +String openid
    +String username
    +String email
    +String passwordHash
    +String displayName
    +String avatarUrl
    +UserStatus status
    +LocalDateTime lastLoginAt
  }

  class Event {
    +Long id
    +String title
    +String description
    +LocalDateTime startTime
    +LocalDateTime endTime
    +Boolean allDay
    +String location
    +String color
    +Integer reminderMinutes
    +EventStatus status
    +Long categoryId
    +Long userId
    +Set~Long~ tagIds
    +List~Tag~ tags
    +LocalDateTime lastRemindedAt
    +String categoryName
    +String categoryColor
    +isValid() boolean
    +isOverlapping(Event) boolean
    +hasConflictWith(Collection~Event~) boolean
    +update(Event) void
  }

  class EventFilter {
    <<value object>>
    +Long categoryId
    +Long tagId
    +EventStatus status
    +String keyword
  }

  class Category {
    +Long id
    +String name
    +String color
    +String description
    +Long userId
    +isValid() boolean
  }

  class Tag {
    +Long id
    +String name
    +String color
    +Long userId
    +isValid() boolean
  }

  class EventTag {
    +Long eventId
    +Long tagId
  }

  class ReminderChannel {
    <<interface>>
    +id() ChannelId
    +deliver(Reminder) ChannelOutcome
  }

  class SseReminderChannel {
    +id() ChannelId
    +deliver(Reminder) ChannelOutcome
  }

  User "1" --> "*" Event : owns
  User "1" --> "*" Category : owns
  User "1" --> "*" Tag : owns
  Category "0..1" <-- "*" Event : belongs to
  Event "1" --> "*" EventTag : has
  Tag "1" --> "*" EventTag : linked
  Event ..> EventFilter : "queried via\n(startTime/endTime/page/size 为仓储方法参数)"
  ReminderChannel <|.. SseReminderChannel
```

## 宠物域模型

```mermaid
classDiagram
  class Pet {
    +Long id
    +Long userId
    +PetSpecies species
    +String name
    +Integer experience
    +Integer level
    +Integer mood
    +Integer hunger
    +Integer coins
    +Long currentAccessory
    +LocalDateTime lastInteractedAt
    +isValid() boolean
    +play(LocalDateTime) PetDelta
    +feed(ShopItem, LocalDateTime) PetDelta
    +purchase(ShopItem, int, LocalDateTime) PurchaseOutcome
    +applyReward(RewardSource, LocalDateTime) PetDelta
    +applyDecay(DecayPolicy, LocalDateTime) boolean
  }

  class ShopItem {
    +Long id
    +String name
    +ShopItemType itemType
    +Integer price
    +Integer effectMood
    +Integer effectHunger
    +Integer effectExperience
  }

  class PetInteraction {
    +Long id
    +Long petId
    +InteractionType type
    +Integer quantity
    +Integer moodChange
    +Integer hungerChange
    +Integer experienceGain
    +LocalDateTime createdAt
  }

  class PetReward {
    +Long id
    +Long petId
    +RewardSource source
    +String refId
    +Integer coinChange
    +Integer experienceGain
    +Integer moodChange
    +LocalDateTime createdAt
  }

  class RewardSource {
    <<enumeration>>
    TASK_COMPLETED
    EVENT_COMPLETED
    EVENT_CANCELLED
    FOCUS_COMPLETED
    DAILY_CHECKIN
    HABIT_CHECKED
  }

  Pet "1" --> "*" PetInteraction : records
  Pet "1" --> "*" PetReward : grants
  Pet "*" --> "0..1" ShopItem : currentAccessory
  PetReward --> RewardSource : uses
```

- `PetInteraction` 与 `PetReward` 均为真实领域实体，分别通过 `PetInteractionRepository` 与 `PetRewardRepository`（`tryClaim` 原子抢占）持久化；互动、购买、奖惩与时间衰减均收口于纯 Java `Pet` 聚合根内部执行数值钳制（已移除原浅层 `PetDomainService`、`EventDomainService` 与 `TaskDomainService`）。

## 任务域模型

```mermaid
classDiagram
  class Task {
    +Long id
    +Long userId
    +String title
    +String description
    +TaskStatus status
    +TaskPriority priority
    +Integer sortOrder
    +LocalDate dueDate
    +List~Long~ tagIds
    +List~Tag~ tags
    +isValid() boolean
    +applyDefaults(int) void
  }

  class TaskStatus {
    <<enumeration>>
    TODO
    IN_PROGRESS
    DONE
  }

  class TaskPriority {
    <<enumeration>>
    LOW
    MEDIUM
    HIGH
    URGENT
  }

  Task --> TaskStatus : state
  Task --> TaskPriority : priority
```

- `Task` 通过 `task_tags`（`task_id`, `tag_id`）与 `Tag` 建立多对多关联（写路径使用 `tagIds`，读路径投影 `tags`）。

## 日程状态生命周期

```mermaid
stateDiagram-v2
  [*] --> PLANNED : 创建日程
  PLANNED --> COMPLETED : 标记完成 (触发 EVENT_COMPLETED 奖励)
  PLANNED --> CANCELLED : 取消日程
  COMPLETED --> PLANNED : 恢复计划
  CANCELLED --> PLANNED : 恢复计划
  CANCELLED --> COMPLETED : 改标完成 (previousStatus != COMPLETED 同触发奖励)
  COMPLETED --> CANCELLED : 改标取消
```

- 任意从 `previousStatus != COMPLETED` 迁往 `COMPLETED` 的更新均尝试发放 `EVENT_COMPLETED`（受 `pet_rewards` 唯一键幂等约束）；删除未完成日程触发 `EVENT_CANCELLED` 负向心情反馈。

## 宠物情绪生命周期

```mermaid
stateDiagram-v2
  [*] --> idle : 初始/恢复态
  idle --> idle_variant : 空闲小动作或格内慢速完成
  idle --> hungry : 饥饿值低于阈值
  idle --> sleepy : 夜间回窝休息 (rest)
  idle --> excited : 互动/喂食/奖励 (PetMenu/PetPage 3.0s, RoamingPet 4.0s/5.0s)
  idle --> happy : 格内快速完成/换装成功
  idle --> sad : 日程取消或状态低落
  idle --> surprised : 点击突发事件
  excited --> idle : 瞬态定时器到期回退
  happy --> idle : 瞬态定时器到期回退
  sad --> idle : 瞬态定时器到期回退
  surprised --> idle : 瞬态定时器到期回退
```

- Web 端 `petStore` 落盘时仅保留稳定情绪（`idle` / `idle_variant` / `hungry` / `sleepy`），瞬态情绪（`happy` / `sad` / `excited` / `surprised`）写入 `localStorage` 前统一归一为 `idle`。
