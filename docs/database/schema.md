# 数据库设计

> 当前状态: v3.5.1，对应 Flyway 迁移 V1–V10（<!-- DOCS-CHECK: flyway-migrations=10 -->）  
> 迁移脚本：`backend/src/main/resources/db/migration/` · 领域模型见 [../uml/README.md](../uml/README.md)

## ER 图

```mermaid
erDiagram
  user {
    BIGINT id PK
    VARCHAR openid UK
    VARCHAR username UK
    VARCHAR email UK
    VARCHAR status
  }
  category {
    BIGINT id PK
    VARCHAR name
    BIGINT user_id
  }
  event {
    BIGINT id PK
    VARCHAR title
    DATETIME start_time
    DATETIME end_time
    VARCHAR status
    BIGINT category_id FK
    BIGINT user_id
    DATETIME last_reminded_at
  }
  tag {
    BIGINT id PK
    VARCHAR name
    BIGINT user_id
  }
  event_tag {
    BIGINT event_id PK,FK
    BIGINT tag_id PK,FK
  }
  pets {
    BIGINT id PK
    BIGINT user_id UK
    VARCHAR species
    INT coins
    BIGINT current_accessory FK
  }
  pet_accessories {
    BIGINT id PK
    VARCHAR name
    VARCHAR type
    INT price
  }
  pet_interactions {
    BIGINT id PK
    BIGINT pet_id FK
    VARCHAR type
    INT quantity
  }
  pet_rewards {
    BIGINT id PK
    BIGINT pet_id FK
    VARCHAR source
    VARCHAR ref_id
  }
  tasks {
    BIGINT id PK
    BIGINT user_id
    VARCHAR title
    VARCHAR status
    VARCHAR priority
    INT sort_order
  }
  task_tags {
    BIGINT task_id PK,FK
    BIGINT tag_id PK,FK
  }

  user ||--o{ category : "user_id (索引隔离)"
  user ||--o{ event : "user_id (索引隔离)"
  user ||--o{ tag : "user_id (索引隔离)"
  user ||--o| pets : "user_id (UNIQUE)"
  user ||--o{ tasks : "user_id (索引隔离)"
  category o|--o{ event : "ON DELETE SET NULL"
  event ||--o{ event_tag : "ON DELETE CASCADE"
  tag ||--o{ event_tag : "ON DELETE CASCADE"
  tasks ||--o{ task_tags : "ON DELETE CASCADE"
  tag ||--o{ task_tags : "ON DELETE CASCADE"
  pets ||--o{ pet_interactions : "ON DELETE CASCADE"
  pets ||--o{ pet_rewards : "ON DELETE CASCADE"
  pet_accessories o|--o{ pets : "current_accessory SET NULL"
```

- 所有业务表均以 `user_id` 索引关联 `user`（无跨表外键约束），查询层强制按当前登录用户过滤。
- `category.name` 与 `tag.name` 在用户维度唯一（`UNIQUE(user_id, name)`）。

## 表结构

### 核心与日程域

#### `user`（用户）

| 字段 | 类型 | 约束 | 默认值 | 说明 |
|------|------|------|--------|------|
| `id` | `BIGINT` | `PK, AUTO` | — | 主键 |
| `openid` | `VARCHAR(64)` | `UNIQUE` | `NULL` | 微信 `openid`（Web 用户为 `NULL`） |
| `username` | `VARCHAR(50)` | `NOT NULL, UNIQUE` | — | 字母/数字/下划线（微信静默用户为 `wx_` 前缀） |
| `email` | `VARCHAR(120)` | `UNIQUE` | `NULL` | V10 起可空 |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` | — | BCrypt 哈希 |
| `display_name` | `VARCHAR(50)` | — | `NULL` | 显示名 |
| `avatar_url` | `VARCHAR(255)` | — | `NULL` | 头像地址 |
| `status` | `VARCHAR(20)` | `NOT NULL` | `'ACTIVE'` | `ACTIVE` / `DISABLED` / `DELETED` / `SYSTEM` |
| `last_login_at` | `DATETIME` | — | `NULL` | 最近登录时间 |
| `created_at` | `DATETIME` | `NOT NULL` | `NOW()` | — |
| `updated_at` | `DATETIME` | `NOT NULL` | `NOW() ON UPDATE` | — |

索引：`uk_user_email`（`email`）、`uk_user_openid`（`openid`）。

#### `category`（分类）

| 字段 | 类型 | 约束 | 默认值 | 说明 |
|------|------|------|--------|------|
| `id` | `BIGINT` | `PK, AUTO` | — | 主键 |
| `name` | `VARCHAR(50)` | `NOT NULL` | — | 分类名称 |
| `color` | `VARCHAR(50)` | — | `'#1890ff'` | 颜色 |
| `description` | `VARCHAR(200)` | — | `NULL` | 描述 |
| `user_id` | `BIGINT` | `NOT NULL` | — | 数据隔离索引 |
| `created_at` | `DATETIME` | `NOT NULL` | `NOW()` | — |
| `updated_at` | `DATETIME` | `NOT NULL` | `NOW() ON UPDATE` | — |

索引：`(user_id)`、`uk_category_user_name (user_id, name)`。

#### `tag`（标签）

| 字段 | 类型 | 约束 | 默认值 | 说明 |
|------|------|------|--------|------|
| `id` | `BIGINT` | `PK, AUTO` | — | 主键 |
| `name` | `VARCHAR(30)` | `NOT NULL` | — | 标签名称 |
| `color` | `VARCHAR(50)` | — | `'#1890ff'` | 颜色 |
| `user_id` | `BIGINT` | `NOT NULL` | — | 数据隔离索引 |
| `created_at` | `DATETIME` | `NOT NULL` | `NOW()` | — |
| `updated_at` | `DATETIME` | `NOT NULL` | `NOW() ON UPDATE` | — |

索引：`(user_id)`、`uk_tag_user_name (user_id, name)`。

#### `event`（日程）

| 字段 | 类型 | 约束 | 默认值 | 说明 |
|------|------|------|--------|------|
| `id` | `BIGINT` | `PK, AUTO` | — | 主键 |
| `title` | `VARCHAR(200)` | `NOT NULL` | — | 标题 |
| `description` | `TEXT` | — | `NULL` | 描述 |
| `start_time` | `DATETIME` | `NOT NULL` | — | 开始时间 |
| `end_time` | `DATETIME` | `NOT NULL` | — | 结束时间 |
| `all_day` | `TINYINT(1)` | `NOT NULL` | `0` | 全天标记 |
| `location` | `VARCHAR(255)` | — | `NULL` | 地点 |
| `color` | `VARCHAR(50)` | — | `'#1890ff'` | 颜色 |
| `reminder_minutes` | `INT` | — | `NULL` | 提前提醒分钟数 |
| `status` | `VARCHAR(20)` | `NOT NULL` | `'PLANNED'` | `PLANNED` / `COMPLETED` / `CANCELLED` |
| `category_id` | `BIGINT` | `FK -> category ON DELETE SET NULL` | `NULL` | 所属分类 |
| `user_id` | `BIGINT` | `NOT NULL` | — | 数据隔离索引 |
| `last_reminded_at` | `DATETIME` | — | `NULL` | 提醒幂等标记 |
| `created_at` | `DATETIME` | `NOT NULL` | `NOW()` | — |
| `updated_at` | `DATETIME` | `NOT NULL` | `NOW() ON UPDATE` | — |

索引：`(start_time, end_time)`、`(category_id)`、`(user_id)`、`idx_event_user_time (user_id, start_time, end_time)`。

#### `event_tag`（日程-标签关联）

| 字段 | 类型 | 约束 |
|------|------|------|
| `event_id` | `BIGINT` | `PK, FK -> event ON DELETE CASCADE` |
| `tag_id` | `BIGINT` | `PK, FK -> tag ON DELETE CASCADE` |

### 宠物域

#### `pets`（宠物）

| 字段 | 类型 | 约束 | 默认值 | 说明 |
|------|------|------|--------|------|
| `id` | `BIGINT` | `PK, AUTO` | — | 主键 |
| `user_id` | `BIGINT` | `NOT NULL, UNIQUE` | — | 每用户限一只 |
| `species` | `VARCHAR(20)` | `NOT NULL` | — | `ORANGE_CAT` / `SHIBA_INU` |
| `name` | `VARCHAR(30)` | `NOT NULL` | — | 宠物昵称 |
| `experience` | `INT` | `NOT NULL` | `0` | 经验值 |
| `level` | `INT` | `NOT NULL` | `1` | 等级（1–50） |
| `mood` | `INT` | `NOT NULL` | `100` | 心情（0–100） |
| `hunger` | `INT` | `NOT NULL` | `100` | 饱腹（0–100） |
| `coins` | `INT` | `NOT NULL` | `100` | 专注币 |
| `current_accessory` | `BIGINT` | `FK -> pet_accessories ON DELETE SET NULL` | `NULL` | 当前装备配饰 |
| `last_interacted_at` | `DATETIME` | `NOT NULL` | `NOW()` | 最近互动时间 |
| `created_at` | `DATETIME` | `NOT NULL` | `NOW()` | — |
| `updated_at` | `DATETIME` | `NOT NULL` | `NOW() ON UPDATE` | — |

索引：`idx_pet_user (user_id)` UNIQUE。

#### `pet_accessories`（商店物品目录）

| 字段 | 类型 | 约束 | 默认值 | 说明 |
|------|------|------|--------|------|
| `id` | `BIGINT` | `PK, AUTO` | — | 主键 |
| `name` | `VARCHAR(50)` | `NOT NULL` | — | 物品名称 |
| `type` | `VARCHAR(20)` | `NOT NULL` | — | `FOOD` / `ACCESSORY` |
| `price` | `INT` | `NOT NULL` | — | 价格（专注币） |
| `effect_mood` | `INT` | `NOT NULL` | `0` | 心情加成 |
| `effect_hunger` | `INT` | `NOT NULL` | `0` | 饱腹加成 |
| `effect_experience` | `INT` | `NOT NULL` | `0` | 经验加成 |
| `created_at` | `DATETIME` | `NOT NULL` | `NOW()` | — |

种子数据：6 种 `FOOD`（V5）+ 11 种 `ACCESSORY` 节日配饰（V8，名称与 `@daily-schedule/shared/holiday` 对齐）。

#### `pet_interactions`（互动记录）

| 字段 | 类型 | 约束 | 默认值 | 说明 |
|------|------|------|--------|------|
| `id` | `BIGINT` | `PK, AUTO` | — | 主键 |
| `pet_id` | `BIGINT` | `NOT NULL, FK -> pets ON DELETE CASCADE` | — | 所属宠物 |
| `type` | `VARCHAR(20)` | `NOT NULL` | — | `FEED` / `PLAY` |
| `quantity` | `INT` | `NOT NULL` | `1` | 数量 |
| `mood_change` | `INT` | `NOT NULL` | `0` | 心情变化 |
| `hunger_change` | `INT` | `NOT NULL` | `0` | 饱腹变化 |
| `experience_gain` | `INT` | `NOT NULL` | `0` | 经验变化 |
| `created_at` | `DATETIME` | `NOT NULL` | `NOW()` | — |

索引：`idx_interaction_pet (pet_id)`、`idx_interaction_time (pet_id, created_at)`。

#### `pet_rewards`（奖励发放记录）

| 字段 | 类型 | 约束 | 默认值 | 说明 |
|------|------|------|--------|------|
| `id` | `BIGINT` | `PK, AUTO` | — | 主键 |
| `pet_id` | `BIGINT` | `NOT NULL, FK -> pets ON DELETE CASCADE` | — | 所属宠物 |
| `source` | `VARCHAR(32)` | `NOT NULL` | — | `TASK_COMPLETED` / `EVENT_COMPLETED` / `EVENT_CANCELLED` / `FOCUS_COMPLETED` / `DAILY_CHECKIN` / `HABIT_CHECKED` |
| `ref_id` | `VARCHAR(64)` | `NOT NULL` | — | 业务引用 ID |
| `coin_change` | `INT` | `NOT NULL` | `0` | 专注币变化 |
| `experience_gain` | `INT` | `NOT NULL` | `0` | 经验变化 |
| `mood_change` | `INT` | `NOT NULL` | `0` | 心情变化 |
| `created_at` | `DATETIME` | `NOT NULL` | `NOW()` | — |

索引：`uk_reward_pet_source_ref (pet_id, source, ref_id)` UNIQUE（幂等硬约束）。

### 任务域

#### `tasks`（任务）

| 字段 | 类型 | 约束 | 默认值 | 说明 |
|------|------|------|--------|------|
| `id` | `BIGINT` | `PK, AUTO` | — | 主键 |
| `user_id` | `BIGINT` | `NOT NULL` | — | 数据隔离索引 |
| `title` | `VARCHAR(200)` | `NOT NULL` | — | 任务标题 |
| `description` | `TEXT` | — | `NULL` | 任务描述 |
| `status` | `VARCHAR(20)` | `NOT NULL` | `'TODO'` | `TODO` / `IN_PROGRESS` / `DONE` |
| `priority` | `VARCHAR(10)` | `NOT NULL` | `'MEDIUM'` | `LOW` / `MEDIUM` / `HIGH` / `URGENT` |
| `sort_order` | `INT` | `NOT NULL` | `0` | 同列排序 |
| `due_date` | `DATE` | — | `NULL` | 截止日期 |
| `created_at` | `DATETIME` | `NOT NULL` | `NOW()` | — |
| `updated_at` | `DATETIME` | `NOT NULL` | `NOW() ON UPDATE` | — |

索引：`idx_tasks_user_status (user_id, status)`、`idx_tasks_user_priority (user_id, priority)`。
约束：`status IN ('TODO', 'IN_PROGRESS', 'DONE')`、`priority IN ('LOW', 'MEDIUM', 'HIGH', 'URGENT')`。

#### `task_tags`（任务-标签关联）

| 字段 | 类型 | 约束 |
|------|------|------|
| `task_id` | `BIGINT` | `PK, FK -> tasks ON DELETE CASCADE` |
| `tag_id` | `BIGINT` | `PK, FK -> tag ON DELETE CASCADE` |

索引：`idx_task_tags_tag (tag_id)`。

## 迁移历史

| 版本 | 文件 | 说明 |
|------|------|------|
| V1 | `V1__init_schema.sql` | 初始结构：`event` / `category` / `tag` / `event_tag` |
| V2 | `V2__add_user_support.sql` | 新增 `user` 表，业务表补 `user_id`，`event` 补 `last_reminded_at` |
| V3 | `V3__multi_user.sql` | 扩展 `user` 属性；`category`/`tag` 加用户内唯一索引；`event` 加复合时间索引 |
| V4 | `V4__event_status.sql` | `event.status`（`PLANNED` / `COMPLETED` / `CANCELLED`） |
| V5 | `V5__create_pet_tables.sql` | `pets` / `pet_accessories` / `pet_interactions` + 6 种食物种子 |
| V6 | `V6__create_task_tables.sql` | `tasks` / `task_tags` |
| V7 | `V7__create_pet_rewards.sql` | `pet_rewards` 奖励幂等记录表 |
| V8 | `V8__seed_pet_accessories.sql` | 11 款节日配饰种子 |
| V9 | `V9__add_user_openid.sql` | `user.openid` 与唯一索引 `uk_user_openid` |
| V10 | `V10__make_user_email_nullable.sql` | `user.email` 改为可空 |
