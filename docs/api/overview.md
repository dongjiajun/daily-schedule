# API 概览

> **唯一真相源**: [OpenAPI 契约](../../specs/openapi.yaml)  
> **当前 API 版本**: 3.5.1  
> **变更历史**: [契约变更日志](../../specs/CHANGELOG.md)  
> 本文档提供端点概览、鉴权边界与调用示例；字段校验细节以 OpenAPI 契约为准，架构与链路设计见 [系统架构文档](../architecture.md)。

Base URL: `/api/v1`

## 认证

- **公开端点**：`/auth/register`、`/auth/login`、`/auth/refresh`、`/auth/wechat-login`（无需凭据）。
- **JWT Bearer 端点**：除上述公开端点外，其余 REST 端点（含 `/auth/logout` 与 `/auth/me`）均须携带请求头 `Authorization: Bearer <accessToken>`。
- **SSE 端点**：`/sse/notifications` **同样需要认证**，但因浏览器 `EventSource` 不支持自定义请求头，通过 `dsa_sse_session` HttpOnly Cookie 鉴权（而非 Bearer 头）。
- **令牌有效期**：access token 15 分钟，refresh token 7 天。Web 端 `authInterceptor.ts` 自动注入 Bearer、于过期前 30s 单飞静默续签并在 REST 返回 `401` 时强制登出。

### 认证端点

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/auth/register` | 注册（需 `username` + `email` + `password`，可选 `displayName`），返回 `LoginResponse` 并签发 `dsa_sse_session` Cookie |
| POST | `/auth/login` | 登录（`usernameOrEmail` + `password`），返回 `LoginResponse` 并签发 `dsa_sse_session` Cookie |
| POST | `/auth/refresh` | 使用 refresh token 续签，返回新的 `LoginResponse` 并同步刷新 `dsa_sse_session` Cookie（契约补标见技术债） |
| POST | `/auth/wechat-login` | 微信小程序登录（`{ "code": "..." }`），按 `openid` 静默登录或开户；`code` 无效返回 `400`，微信上游错误返回 `502` |
| POST | `/auth/logout` | 需认证；注销并清除 `dsa_sse_session` Cookie，返回 `204` |
| GET | `/auth/me` | 需认证；返回当前用户信息 `UserResponse` |

**`LoginResponse` 示例**：

```json
{
  "accessToken": "eyJhbG...",
  "refreshToken": "eyJhbG...",
  "expiresIn": 900,
  "user": { "id": 1, "username": "admin", "email": "admin@local", "displayName": "管理员" }
}
```

**注册与登录请求示例**：

```json
{
  "username": "zhangsan",
  "email": "zhangsan@example.com",
  "password": "password123",
  "displayName": "张三"
}
```

```json
{
  "usernameOrEmail": "admin",
  "password": "admin123"
}
```

```json
{
  "code": "0b1xK4testlogin-code"
}
```

## 响应与错误码约定

成功响应直接返回业务对象或数组（不包外层壳），HTTP 状态码承载语义：

| 场景 | 状态码 | 响应体 |
|------|--------|--------|
| 查询单条 / 更新 | 200 | 业务对象（如 `EventResponse`、`PetProfile`） |
| 查询列表 | 200 | 数组 `T[]` |
| 创建成功 | 201 | 创建后的业务对象 |
| 删除 / 幂等清除 | 204 | 无响应体 |
| 参数校验或余额不足 | 400 | `ApiResponse { code, message }` |
| 未认证 / 凭据无效 | 401 | 过滤器拦截返回 Servlet 401；`InvalidCredentialsException` 返回 `ApiResponse` |
| 资源不存在 | 404 | `ApiResponse` |
| 资源冲突（重名/重复创建） | 409 | `ApiResponse` |
| 服务端内部错误 | 500 | `ApiResponse` |
| 外部上游异常（微信接口） | 502 | `ApiResponse` |

错误响应示例（`message` 末尾附带 `（requestId: xxx）` 链路追踪后缀）：

```json
{ "code": 409, "message": "分类名称已存在: 工作 （requestId: a1b2c3d4）" }
```

## 日程 Event

### 查询 `GET /events`

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `start` | datetime | **是** | 查询起始时间 |
| `end` | datetime | **是** | 查询结束时间 |
| `categoryId` | int | 否 | 按分类过滤 |
| `tagId` | int | 否 | 按标签过滤 |
| `status` | string | 否 | `PLANNED` / `COMPLETED` / `CANCELLED` |
| `keyword` | string | 否 | 模糊匹配标题、描述、地点 |
| `page` | int | 否 | 页码，默认 `1` |
| `size` | int | 否 | 每页条数，默认 `50` |

返回 `EventResponse[]`，每条均包含完整 `tags`（`name` + `color`）、`categoryName`、`categoryColor`。

### 创建与变更

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/events` | 创建日程（返回 `201`）；自动检测同用户时间重叠的 `PLANNED` 日程（`COMPLETED`/`CANCELLED` 不参与冲突检测与提醒） |
| GET | `/events/{id}` | 查询单个日程 |
| PUT | `/events/{id}` | 全字段更新（支持日历拖拽改期/拉伸时长及状态切换） |
| DELETE | `/events/{id}` | 删除日程（返回 `204`） |

`POST /events` 请求示例：

```json
{
  "title": "团队周会",
  "startTime": "2026-07-02T09:00:00",
  "endTime": "2026-07-02T10:00:00",
  "allDay": false,
  "location": "3F 会议室",
  "color": "#1890ff",
  "reminderMinutes": 15,
  "status": "PLANNED",
  "categoryId": 1,
  "tagIds": [1, 2]
}
```

## 分类 Category 与标签 Tag

| 资源 | 端点集合 | 说明 |
|------|----------|------|
| 分类 | `GET /categories`、`POST /categories`、`PUT /categories/{id}`、`DELETE /categories/{id}` | 用户内 `UNIQUE(user_id, name)`，重名返回 `409`；列表有 Caffeine 5 分钟缓存，写操作按 `userId` 驱逐 |
| 标签 | `GET /tags`、`POST /tags`、`PUT /tags/{id}`、`DELETE /tags/{id}` | 同上（用户内唯一名称 + Caffeine 缓存与驱逐） |

## 通知 Notification（SSE）

```text
GET /api/v1/sse/notifications
```

- **鉴权与重连**：通过登录/注册/续签下发的 `dsa_sse_session` HttpOnly Cookie 认证；前端 `useSseNotifications` 断线后指数退避重连（上限 30s）。完整调度时序见 [系统架构文档](../architecture.md)。

| 事件名 | `data` 格式 | 说明 |
|--------|-------------|------|
| `connect` | `"connected"` | 连接建立成功 |
| `reminder` | `ReminderEvent` JSON | 提前提醒（仅推送给事件所属用户，依赖 `last_reminded_at` 幂等） |
| `heartbeat` | `"ping"` | 30s 心跳保活 |

`ReminderEvent` 示例：

```json
{
  "id": 1,
  "title": "团队周会",
  "startTime": "2026-07-02T09:00:00",
  "reminderMinutes": 15
}
```

## 宠物 Pet

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/pets/me` | 创建宠物（`species`: `ORANGE_CAT` \| `SHIBA_INU`，每用户限一只，重复返回 `409`） |
| GET | `/pets/me` | 获取当前用户 `PetProfile`；未领养返回 `404` |
| PUT | `/pets/me` | 更新宠物信息（当前仅支持修改名称：`{ "name": "二橘" }`） |
| POST | `/pets/me/interact` | 宠物互动（`FEED` / `PLAY`） |
| POST | `/pets/me/rewards` | 幂等行为奖励发放（`TASK_COMPLETED` \| `EVENT_COMPLETED` \| `EVENT_CANCELLED` \| `FOCUS_COMPLETED` \| `DAILY_CHECKIN` \| `HABIT_CHECKED`） |
| DELETE | `/pets/me/accessory` | 取下当前装备配饰（`current_accessory` 置 `NULL`，幂等返回 `204`；无宠物返回 `404`） |

### 互动 `POST /pets/me/interact`

喂食请求与响应示例：

```json
{ "type": "FEED", "itemId": 1, "quantity": 1 }
```

```json
{ "type": "PLAY", "quantity": 1 }
```

```json
{
  "moodChange": 25,
  "hungerChange": -10,
  "experienceGain": 15,
  "coinChange": 0,
  "newMood": 95,
  "newHunger": 70,
  "newExperience": 15,
  "newCoins": 100
}
```

- **当前后端运行行为注意**：
  1. `FEED` 未传 `itemId` 时，当前后端按 `id ASC` 选取首个 `FOOD` 物品（即 `id=1` 小鱼干，价格 `10`），而非最便宜物品（`id=6` 玩具球，价格 `5`）。
  2. `PetController` 当前未透传请求中的 `quantity`，每次互动固定按 `1` 结算；`PLAY` 免费不消耗专注币。
  3. 上述两点与 `specs/openapi.yaml` 描述的对齐已登记至 [技术债清单](../planning/tech-debt-backlog.md)。

### 行为奖励 `POST /pets/me/rewards`

请求示例（`refId` ≤ 64 字符，`(pet_id, source, ref_id)` 唯一键保证幂等）：

```json
{ "source": "FOCUS_COMPLETED", "refId": "2026-08-17-1" }
```

首次发放返回 `granted: true` 与变动值；重复请求或无宠物时静默返回 `granted: false`（HTTP `200`，不阻断调用方）。任务/日程状态的奖励由后端事务内自动触发，本端点供专注/签到/习惯等前端事件桥接调用。

## 商店 Shop

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/shop/items` | 获取全部食物与配饰目录（`ShopItem[]`） |
| POST | `/shop/purchase` | 购买食物（支持批量，即时消费）或配饰（`quantity` 固定 `1`，购买即装备） |

食物批量购买示例：

```json
{ "itemId": 1, "quantity": 2 }
```

```json
{
  "success": true,
  "itemName": "小鱼干",
  "quantity": 2,
  "totalCost": 20,
  "newCoins": 80,
  "newMood": 90,
  "newHunger": 100,
  "newExperience": 6
}
```

配饰购买即装备示例（V8 种子中 `id=9` 为 `巫师帽`，`id=7` 为 `年兽皮肤`）：

```json
{ "itemId": 9, "quantity": 1 }
```

```json
{
  "success": true,
  "itemName": "巫师帽",
  "quantity": 1,
  "totalCost": 40,
  "newCoins": 60,
  "equippedAccessoryId": 9
}
```

## 任务 Task

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/tasks` | 查询任务列表（可选过滤 `status` / `priority` / `tagId`） |
| POST | `/tasks` | 创建任务（仅 `title` 必填；默认 `status=TODO`、`priority=MEDIUM`） |
| PUT | `/tasks/{id}` | 部分更新（仅更新请求中非空字段） |
| DELETE | `/tasks/{id}` | 删除任务并级联清理 `task_tags`（返回 `204`） |
| PATCH | `/tasks/{id}/move` | 变更任务状态列（`TODO` \| `IN_PROGRESS` \| `DONE`）与 `sortOrder` |

`POST /tasks` 与 `PATCH /tasks/{id}/move` 请求示例：

```json
{ "title": "买水果", "priority": "HIGH", "dueDate": "2026-07-25", "tagIds": [1, 2] }
```

```json
{ "status": "IN_PROGRESS", "sortOrder": 3 }
```
