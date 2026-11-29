# Web 前端组件清单（`frontend/`）

> **职责边界**：本文档仅覆盖 Web 前端（`frontend/`）；微信小程序参考见 [../miniprogram/overview.md](../miniprogram/overview.md)，模块通信与懒加载/PWA 打包架构见 [../architecture.md](../architecture.md)。

## 组件挂载树

```mermaid
flowchart TB
  EB["ErrorBoundary (最外层)"] --> QCP["QueryClientProvider (queryClient 单例)"]
  QCP --> MC["MotionConfig"]
  MC --> Effect["EffectLayer (6 种节日特效)"]
  MC --> Router["BrowserRouter (AuthGuard -> LoginPage | AppShell)"]
  MC --> Guide["OnboardingGuide (Radix Dialog)"]
  MC --> Toast["Toaster (sonner)"]

  Router --> Shell["AppShell (useSseNotifications · useGlobalShortcuts)"]
  Shell --> SB["Sidebar (data-pet-avoid)"]
  SB --> Nav["ModuleNav"]
  SB --> ActiveSB["ActiveModuleSidebar (如 CalendarSidebar)"]
  SB --> SBFoot["sidebarFooters (SidebarPet)"]
  Shell --> Outlet["ErrorBoundary + Suspense + Outlet\n(懒加载 HomePage / TodoPage / PetPage)"]
  Shell --> Overlays["globalOverlays (RoamingPet)"]
  Shell --> Keys["ShortcutsDialog (?)"]
```

## 路由

| 路径 | 页面 | 说明 |
|------|------|------|
| `/` | `HomePage`（`calendar` 模块） | 日历主页面（受 `AuthGuard` 保护，未认证内联渲染 `LoginPage`） |
| `/todo` | `TodoPage`（`todo` 模块） | 任务看板页面（看板 + 列表双视图） |
| `/pet` | `PetPage`（`pet` 模块） | 宠物管理页面（头像、状态、喂食、商店、配饰装备与取下） |

## 模块级目录分层（`frontend/src/`）

| 目录 | 职责与核心资产 |
|------|----------------|
| `core/components/ui/` | shadcn/ui 基础件（9 个）+ 设计系统原语（8 个：`Card`、`Badge`、`Segmented`、`EmptyState`、`Skeleton`、`Tooltip`、`Kbd`、`Progress`），共 17 个（<!-- DOCS-CHECK: ui-components=17 -->） |
| `core/components/effects/` | `EffectLayer` + 6 个节日视觉特效组件（<!-- DOCS-CHECK: holiday-effects=6 -->） |
| `core/components/layout/` | 跨模块布局容器（`TabbedDialog`） |
| `core/hooks/` | `useTheme`、`useNotification`、`useSseNotifications`、`useGlobalShortcuts` |
| `core/lib/` | `authInterceptor`、`unwrap`、`eventBus`、`moduleRegistry`、`zoneRegistry`、`queryClient`、`utils` |
| `core/store/` | `authStore`、`settingsStore`、`shellStore` |
| `core/styles/` | `design-tokens.json`（token 与对比度唯一真相源，`ui:check` 校验）、`themes.css`（<!-- DOCS-CHECK: theme-sets=5 -->）、`holiday-themes.css`（<!-- DOCS-CHECK: holiday-themes=18 -->） |
| `modules/calendar/` | `index.ts`、`routes.tsx`、日历组件/Hooks/`calendarStore`、`ics.ts`、`colorLabels.ts` |
| `modules/todo/` | `index.ts`、`routes.tsx`、看板/列表组件/Hooks/`todoStore`、`taskEvents.ts` |
| `modules/pet/` | `index.ts`、`routes.tsx`、宠物与商店组件/Hooks/`petStore`、`accessoryRenderMap.ts`、`petEventBridge.ts`、`statusColor.ts`、`feedback.ts`、`assets/svg/` |
| `components/layout/` | `AppShell`、`Sidebar`、`ShortcutsDialog`、`ErrorBoundary`、`OnboardingGuide` |
| `pages/` & `lib/` & `api/` | `LoginPage`、`colors.ts`（兼容层）、`@hey-api/openapi-ts` 自动生成 SDK |

## 状态管理

| 工具 | 标识 / 作用域 | 存储内容与职责 |
|------|---------------|----------------|
| Zustand `authStore` | `auth.v3`（`localStorage`） | `accessToken`、`refreshToken`、`expiresAt`、`user`；`logout` 调用 `/auth/logout` |
| Zustand `settingsStore` | `settings.v1`（`localStorage`） | 默认视图、默认提醒、快速新建时长、是否显示已完成、`theme`（5 套）、`themeMode`、`effectIntensity`、`density`、`locale`、`holidayCheckDate`、`activeHolidayId` |
| Zustand `shellStore` | 内存 | 新手引导开关、快捷键帮助弹窗、移动端侧栏抽屉 |
| Zustand `calendarStore` | 内存 | 当前日期、日历视图、编辑弹窗状态、分类/标签筛选、搜索词、管理弹窗 |
| Zustand `todoStore` | 内存 | 任务视图模式（看板/列表）、排序字段、编辑弹窗状态 |
| Zustand `petStore` | `pet-roaming-state`（`localStorage` v1） | 持久化白名单 `{ position, facing, isResting, emotionState }`（瞬态情绪归一 `idle`，rehydrate 按视口夹紧）；内存承载动作维、气泡、粒子与浮动数值触发器 |
| TanStack React Query | 服务端缓存（`queryClient` 单例） | 日程（按范围+筛选）、分类、标签、任务（`useTasks`）、宠物档案与商店物品（`useMyPet` / `useShopItems`） |

## 自定义 Hooks

| Hook | 位置 | 说明 |
|------|------|------|
| `useEvents` | `modules/calendar/hooks/` | 事件范围查询、CRUD 与 `useToggleEventStatus` 一键完成 |
| `useCategories` / `useTags` | `modules/calendar/hooks/` | 分类与标签 CRUD（React Query） |
| `useKeyboardShortcuts` | `modules/calendar/hooks/` | 日历快捷键 `N/T/←→/1-4//`（复用 `isShortcutBlocked`） |
| `useTasks` | `modules/todo/hooks/` | 任务查询、创建、更新、移列与删除（React Query） |
| `useTodoKeyboardShortcuts` | `modules/todo/hooks/` | 任务看板快捷键：`N` 新建、`1`/`2` 切换看板/列表 |
| `usePet` | `modules/pet/hooks/` | 导出 `useMyPet`、`useCreatePet`、`useUpdatePet`、`useInteract`、`useShopItems`、`useEquippedAccessoryName`、`usePurchase`、`useUnequip` |
| `useGlobalShortcuts` | `core/hooks/` | 全局 `?` 快捷键帮助唤起 + 输入/弹窗守卫 |
| `useNotification` | `core/hooks/` | 浏览器 Notification API 封装 |
| `useSseNotifications` | `core/hooks/` | `AppShell` 全站订阅 `/api/v1/sse/notifications`（指数退避重连，无 `EventSource` 环境跳过） |
| `useTheme` | `core/hooks/` | 响应 `settingsStore.theme` / `themeMode`（`auto` 时经 `@daily-schedule/shared/holiday` 匹配节日主题），同步 `dataset.theme` 与 `<meta name="theme-color">` |

## 组件清单

### 核心容器、布局与特效

- **`ErrorBoundary`** (`components/layout/ErrorBoundary.tsx`) — React 错误边界，支持静默模式与重载恢复。
- **`AppShell` / `Sidebar`** (`components/layout/`) — 侧栏（`data-pet-avoid="sidebar"`）+ `<Outlet>`（`ErrorBoundary` + `Suspense` 骨架占位）+ 移动端抽屉（`data-pet-avoid="mobile-menu"`）+ `OnboardingGuide` + `ShortcutsDialog` + `TabbedDialog`。
- **`EffectLayer`** (`core/components/effects/EffectLayer.tsx`) — 根据共享包 `getThemeForHoliday()` 解析的 `effectType` 渲染 6 种特效（纯 CSS：`SnowfallEffect`、`PetalFallEffect`、`LeafFallEffect`、`HeartFallEffect`；`React.lazy()` 按需加载 `tsparticles`：`FireworkEffect`、`LanternFallEffect`），自动响应移动端降级与 `prefers-reduced-motion`。
- **UI 原语（`core/components/ui/`）** — 仅使用设计 token（由 `pnpm run ui:check` 拦截几何与动效裸值），支持 `<html data-density="comfortable|compact">` 密度切换；视觉基线 `pnpm run test:visual`（5 主题 × 6 截面，本地执行）。

### 日历模块（`modules/calendar/`）

- **`HomePage` / `CalendarView`** — 基于 `react-big-calendar` + `withDragAndDrop` 的月/周/日/议程视图，支持拖拽改期、拉伸时长、悬停一键完成。
- **`EventModal` / `EventForm`** — 创建/编辑弹窗，新建时自动填充下一个整/半点与偏好时长/提醒。
- **`CalendarSidebar` / `ManagePanel`** — 模块专属侧栏（挂载于 `Sidebar` 内 `ActiveModuleSidebar` 槽位）与分类/标签/偏好/主题管理弹窗。

### 任务看板模块（`modules/todo/`）

- **`TodoPage` / `TaskToolbar`** — 看板（`BoardView` + `TaskColumn` + `TaskCard`）与列表（`ListView` + `TaskRow`）双视图，支持 HTML5 跨列拖拽、内联快速创建、排序切换与带撤销 toast 的删除。
- **`TaskForm`** — 基于 shadcn/ui Dialog 与表单原语的创建/编辑弹窗。

### 宠物模块（`modules/pet/`）

- **`RoamingPet`** (`modules/pet/components/RoamingPet.tsx`) — 全局悬浮游走精灵（注册至 `globalOverlays`，`/pet` 路由自动隐藏）：消费 `@daily-schedule/shared/pet` 游走引擎与 `ZoneRegistry` 兴趣/硬避让区；支持昼夜节律、空闲小动作、格内沿边物理绕行、朝向翻转（气泡与浮窗保持正读）与首次引导后的全局领养弹窗编排（具体动画与定时器常量以源码为准）。
- **`PetAvatar` / `SvgAvatar` / `AccessoryOverlay`** — SVG 插画引擎（`OrangeCat` / `ShibaInu` × 8 情绪 × 11 动作），按 `accessoryRenderMap` 区分叠加层 SVG 与皮肤类 CSS filter 渲染。
- **`SidebarPet`** — 侧栏常驻迷你精灵（挂载于 `sidebarFooters`），同时注册 `pet-home-spot` 小窝 Zone；休息态切换为 `💤` 指示避免与游走精灵分身。
- **`PetPage` / `PetMenu` / `FoodActionList` / `PetStatus` / `PetSelection` / `ParticleBurst` / `FloatingText` / `PetBubble`** — 覆盖 `/pet` 专页、悬浮互动 Popover、食物/配饰双列消费与反馈。
- **`petEventBridge`** (`modules/pet/lib/petEventBridge.ts`) — 监听 `EventBus` 事件：日程/任务完成时 invalidate 宠物缓存；`habit:checked` / `focus:completed` / `user:dailyCheckin` 触发幂等奖励 API。

## 认证拦截与自动生成 SDK

- **`authInterceptor` / `unwrap`** (`core/lib/`) — 分别负责 Bearer 注入、30s 预续签单飞锁、401 强制登出与响应错误统一抛出。
- **`api/`（`@hey-api/openapi-ts`）** — 包含 `sdk.gen.ts`、`types.gen.ts`、`client.gen.ts` 与 `api/core/`。在仓库根目录执行 `pnpm --filter frontend run generate:api`（或在 `frontend/` 下执行 `pnpm run generate:api`）从 `specs/openapi.yaml` 全量重新生成；`frontend/openapi-ts.config.ts` 仅写入 `src/api/`，不会覆盖 `src/core/lib/`。
