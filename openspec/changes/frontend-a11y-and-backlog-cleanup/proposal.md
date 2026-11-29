# Proposal: frontend-a11y-and-backlog-cleanup

## Why
当前前端存在 3 项残留 P2 无障碍与错误恢复缺口（`TodoPage` 加载失败缺重试按钮、`AppShell` 移动端抽屉缺 `dialog` 语义与焦点/Esc 管理、`EventForm`/`ManagePanel` 色板按钮缺无障碍属性与键盘焦点环），且 [tech-debt-backlog.md](file:///d:/Project/daily-schedule/docs/planning/tech-debt-backlog.md) 自 2026-08-25 未同步清理（含已修复的宠物镜像气泡、O10、P7、P15、#11 等条目）；本次轻量收尾一次性补齐交互缺口并完成技术债台账对账。

## What Changes
- **待办错误态可恢复重试（P8 收口）**：在 [TodoPage.tsx](file:///d:/Project/daily-schedule/frontend/src/modules/todo/components/TodoPage.tsx) 错误态 `<EmptyState>` 接入 `useTasks().refetch()` 重试按钮与 `isFetching` 禁用防重复提交态，并在 [TodoPage.test.tsx](file:///d:/Project/daily-schedule/frontend/src/modules/todo/components/__tests__/TodoPage.test.tsx) 补充失败重试单测。
- **移动端抽屉无障碍与焦点管理（P9 收口）**：在 [AppShell.tsx](file:///d:/Project/daily-schedule/frontend/src/components/layout/AppShell.tsx) 与 [Sidebar.tsx](file:///d:/Project/daily-schedule/frontend/src/components/layout/Sidebar.tsx) 为移动端抽屉补齐 `role="dialog"`、`aria-modal="true"`、`aria-label="导航菜单"`、`Escape` 关闭、Tab 首尾焦点循环与关闭后焦点还原，并为触发/关闭按钮补齐 `aria-expanded`/`aria-controls`/`focus-visible` 焦点环，扩充 [AppShell.test.tsx](file:///d:/Project/daily-schedule/frontend/src/components/layout/__tests__/AppShell.test.tsx)。
- **色板按钮无障碍属性与键盘焦点环（P10 收口）**：新增 [colorLabels.ts](file:///d:/Project/daily-schedule/frontend/src/modules/calendar/lib/colorLabels.ts) 映射预设色板中文标签，在 [EventForm.tsx](file:///d:/Project/daily-schedule/frontend/src/modules/calendar/components/EventForm.tsx) 与 [ManagePanel.tsx](file:///d:/Project/daily-schedule/frontend/src/modules/calendar/components/ManagePanel.tsx) 为色板容器与按钮补齐 `role="group"`、`aria-label`、`aria-pressed` 与 `focus-visible:ring-focus`，扩充 [EventForm.test.tsx](file:///d:/Project/daily-schedule/frontend/src/modules/calendar/components/__tests__/EventForm.test.tsx) 与 [ManagePanel.test.tsx](file:///d:/Project/daily-schedule/frontend/src/modules/calendar/components/__tests__/ManagePanel.test.tsx)。
- **技术债台账对账与文档同步**：全面核对 [tech-debt-backlog.md](file:///d:/Project/daily-schedule/docs/planning/tech-debt-backlog.md)，移除已完成的「镜像气泡 bug」、O10、P7–P10、P15、#11，收窄 P14、P16、美化、backend-observability 描述，并同步更新 [component-catalog.md](file:///d:/Project/daily-schedule/docs/frontend/component-catalog.md)、[architecture.md](file:///d:/Project/daily-schedule/docs/architecture.md) 与 [AGENTS.md](file:///d:/Project/daily-schedule/AGENTS.md)。
- **Workflow Schema 选择**：选用 `spec-driven-custom-lite`（proposal → specs → tasks）。理由：本变更为纯前端既有组件无障碍与错误态小规模加固及文档台账同步，不涉及 API 契约、数据库、后端服务或跨端新架构决策，无需 `design.md` 与 `test-plan.md`。
- **无 BREAKING 变更**。

## Capabilities

### New Capabilities

### Modified Capabilities
- `frontend-experience-baseline`: 新增移动端抽屉与色板无障碍交互及待办错误态可重试恢复需求

## API Contract Impact
无影响（`specs/openapi.yaml` 零变更，版本保持 `3.5.1`，无新增/修改端点，非 BREAKING）。

## DDD Layer Impact
无（不修改 `backend/` API / 应用 / 领域 / 基础设施层任何代码）。

## Database Impact
无需新增 Flyway 迁移（表结构维持 V1–V10 不变）。

## Impact
- **前端组件与工具**：`frontend/src/modules/todo/components/TodoPage.tsx`、`frontend/src/components/layout/{AppShell,Sidebar}.tsx`、`frontend/src/modules/calendar/lib/colorLabels.ts`、`frontend/src/modules/calendar/components/{EventForm,ManagePanel}.tsx`
- **前端单测**：扩充 `TodoPage.test.tsx`、`AppShell.test.tsx`、`EventForm.test.tsx`、`ManagePanel.test.tsx`（保持测试文件总数 59 不变）
- **文档与台账**：`docs/planning/tech-debt-backlog.md`、`docs/frontend/component-catalog.md`、`docs/architecture.md`、`AGENTS.md`
