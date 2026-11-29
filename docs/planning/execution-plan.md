# 宏观执行计划（路线图与产品愿景）

> **状态**: Phase 0 / Phase 1 ✅ 已完成 · Phase 2 🟡 执行中（5/16） · Phase 3+ ⏳ 远期规划  
> **版本说明**: `v4.0` / `v4.5` / `v5.0` 为**内部规划代号**，与实际契约版本号（`specs/openapi.yaml` ↔ `backend/pom.xml` ↔ `frontend/package.json` 三处同步的 `v3.x`）独立演进。当前实际版本: **v3.5.1**。  
> **执行级清单**: Phase 2 任务拆解与防呆进度见 [phase2-execution-plan.md](phase2-execution-plan.md)；技术债见 [tech-debt-backlog.md](tech-debt-backlog.md)。

---

## 一、产品定位与愿景

将日程管理系统演进为以**宠物养成为核心差异化**、**插件式模块架构为技术底座**的个人管理中心，覆盖 Web 端与微信小程序。

### 战略方向与当前进度（v3.5.1）

| 方向 | 核心能力 | 当前状态 |
|------|----------|----------|
| 1. 插件式模块化平台 | `core/` + `modules/` 隔离、`ModuleRegistry` + `EventBus`、动态路由、设计系统原语 | ✅ 已上线（Phase 0 + 持续收口） |
| 2. 宠物养成系统 | 游走陪伴、情绪状态机、粒子特效、日程/任务专注币经济闭环、`petStore` 状态持久化、11 款节日配饰装备与 `/pet` 专页 | 🟡 v2 + 经济/装扮闭环已上线；进化、多宠物与深层互动归入 Phase 2（M2.4） |
| 3. 国际节日主题系统 | 四层节日数据（`@daily-schedule/shared/holiday`）、18 套节日主题、6 种视觉特效（雪花/花瓣/落叶/爱心/烟花/灯笼） | ✅ 已上线（Phase 1 + 6 特效齐备） |
| 4. 跨平台微信小程序 | `apps/miniprogram/`（Taro 4.2 + React 18 + NutUI），复用 `@daily-schedule/shared`、微信登录（Flyway V9/V10） | 🟡 执行中（5/7 已交付，待订阅消息与习惯页） |

---

## 二、技术决策与约束

### 已锁定技术选型

| # | 决策域 | 选定方案 | 现状与备注 |
|---|--------|----------|------------|
| D1 | Monorepo 编排 | pnpm workspace + Turborepo | `.npmrc` `engine-strict=true` 强制 `pnpm` |
| D2 | 宠物视觉渲染 | Web：`SvgAvatar` 程序化 SVG + CSS filter 皮肤；小程序：Emoji + 色圆 + CSS 动效 | 各自规避 Rive/Lottie 及微信 SVG 兼容风险 |
| D3 | 模块通信 | 同步 `EventBus` + `SystemEvent` 联合类型 | 契约定义于 `packages/shared/src/eventBus.ts` |
| D4 | 后端架构 | 模块化单体（DDD 四层：`API → 应用 → 领域 ← 基础设施`） | 7 个限界上下文包，所有表含 `user_id` 隔离 |
| D5 | 节日引擎 | `lunar-typescript` + `@daily-schedule/shared/holiday` | 无 React/DOM 依赖，Web 与小程序共享 |
| D6 | Web 离线与分包 | `vite-plugin-pwa` + Rolldown 手动分片 | 粒子特效路由按需懒加载，排除出首装 SW 预缓存 |

### 关键架构决策

1. **宠物与业务模块解耦**：业务模块仅向 `EventBus` 派发领域事件，不感知宠物存在；`petEventBridge` 单向订阅事件驱动缓存刷新与奖励发放。
2. **关键架构决策 2 — 事件总线是模块间唯一通信方式**：`frontend/src/modules/` 间与 `core/` 间零直接 import（由 `moduleBoundary.test.ts` 守卫）；`SystemEvent` 联合类型定义在 `packages/shared/src/eventBus.ts`，Web 单例在 `frontend/src/core/lib/eventBus.ts`。
3. **Monorepo 共享边界**：`packages/shared/` 只承载纯逻辑（类型、事件契约、节日/游走算法）；UI、路由与样式由 Web 与小程序各自实现。
4. **小程序聚焦高频核心场景**：优先覆盖月视图只读日历、三组任务看板、宠物互动与后续习惯打卡，不做桌面端复杂拖拽编排。

### 不可违反红线

1. 所有变更遵循 OpenSpec 三档工作流（`lite` / `standard` / `custom`，详见 [../../AGENTS.md](../../AGENTS.md)）。
2. [specs/openapi.yaml](../../specs/openapi.yaml) 为 API 唯一真相源，Controller 必须实现编译期生成接口，前端 SDK 由 `@hey-api/openapi-ts` 全量生成。
3. CI 五道并行阻断门禁（`version-check`、`openspec-validation`、`backend`、`frontend`、`miniprogram`）+ 非阻断 `e2e`（`continue-on-error: true`），架构与文档校验流程见 [../architecture.md](../architecture.md)。

---

## 三、分阶段路线图

| Phase | 代号 | 主题与范围 | 状态 |
|-------|------|------------|------|
| Phase 0 | `v4.0` | 架构重构（Monorepo、ModuleRegistry + EventBus、`core/` 提取、PWA、版本自动化） | ✅ 已完成 |
| Phase 1 | `v4.5` | 情感核心（宠物系统、国际节日引擎、18 主题 + 6 特效、任务看板、经济闭环、装扮与持久化） | ✅ 已完成 |
| Phase 2 | `v5.0` | 多端 + 深度（微信小程序、`habit` 习惯 + `focus` 番茄专注、宠物进化与扩展装扮） | 🟡 执行中（5/16） |
| Phase 3+ | `v5.x+` | 生态扩展（笔记、目标管理、财务、数据看板、宠物社区、i18n） | ⏳ 远期规划 |

### Phase 0 & Phase 1 已交付里程碑摘要

- **Phase 0**：完成 Turborepo + `@daily-schedule/shared`、`ModuleRegistry`/`EventBus` 解耦、`calendar` 模块抽离与 PWA 支持。
- **Phase 1**：完成宠物后端（`pets`/`pet_accessories`/`pet_interactions`/`pet_rewards` 及 `/pets/me`、`/pets/me/interact`、`/pets/me/rewards`、`/pets/me/accessory`、`/shop/items`、`/shop/purchase`）与 Web 端全套交互/游走/配饰系统；完成 18 套节日主题与 6 种特效组件；完成任务看板（`tasks`/`task_tags`）；稳定性验收 GO（归档 `2026-07-27-phase1-stability-verification`）。

### Phase 2（代号 `v5.0`）演进重点

- **M2.1–2.2 微信小程序（主链）**：已完成 `miniprogram-foundation`、`wechat-auth`（Flyway `V9`/`V10`）、`miniprogram-calendar`、`miniprogram-todo`（TabBar 第 3 入口）、`miniprogram-pet`（TabBar 第 4 入口）；待交付订阅消息（`subscribe-message`）与习惯打卡（`miniprogram-habit`）。
- **M2.3 习惯 + 专注（并行支线）**：`habit-crud-backend` → `habit-crud-frontend` → `habit-stats` → `focus-pomodoro` → `habit-pet-bridge`。
- **M2.4 宠物 v2**：基于 M2.3 习惯/专注资源产出，推进 `pet-evolution`、扩展装扮与多宠物（`pet-shop`、`pet-detail-page`）。
- **M2.5 稳定性**：Phase 2 Go/No-Go 全链路回归验收。

---

## 四、待决策事项与常用验证入口

- **待决策**：Web / 小程序多语言 `i18n` 方案（延后至 Phase 3+）；Phase 2 小程序宠物渲染已定案为 Emoji + 色圆 + CSS 动效（已于 `miniprogram-pet` 落地）。
- **验证命令**：统一使用 `pnpm` 执行（`pnpm run docs:check`、`pnpm run verify:frontend`、`pnpm run verify:miniprogram`、`pnpm run test:e2e`、`pnpm run build`），完整环境与命令矩阵见 [../../AGENTS.md](../../AGENTS.md)。
