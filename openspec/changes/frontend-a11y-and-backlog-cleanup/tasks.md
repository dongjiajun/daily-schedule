# Tasks: frontend-a11y-and-backlog-cleanup

## 1. 实施
- [x] 1.1 更新 `frontend/src/modules/todo/components/TodoPage.tsx`：错误态 `<EmptyState>` 接入 `useTasks().refetch()` 重试按钮与 `isFetching` 禁用态；同步扩充 `TodoPage.test.tsx` 覆盖错误重试与进行中禁用用例
- [x] 1.2 更新 `frontend/src/components/layout/AppShell.tsx` 与 `Sidebar.tsx`：为移动端侧栏抽屉补齐 `role="dialog"`、`aria-modal="true"`、`aria-label="导航菜单"`、`Escape` 关闭、Tab 首尾焦点循环、关闭后焦点还原及触发/关闭按钮无障碍属性与 `focus-visible` 焦点环；同步扩充 `AppShell.test.tsx`
- [x] 1.3 新增 `frontend/src/modules/calendar/lib/colorLabels.ts` 并在 `EventForm.tsx`、`ManagePanel.tsx` 补齐色板 `role="group"`、`aria-label`、`aria-pressed` 与 `focus-visible:ring-focus` 焦点环；同步扩充 `EventForm.test.tsx` 与 `ManagePanel.test.tsx`
- [x] 1.4 全面核对并更新 `docs/planning/tech-debt-backlog.md`：移除已完成的「镜像气泡 bug」、O10、P7–P10、P15、#11，收窄 P14、P16、美化、backend-observability 描述并记录核对日期

## 2. 文档同步
- [x] 2.1 `docs/frontend/component-catalog.md` — 更新 `AppShell` 移动端抽屉无障碍说明并在 `modules/calendar/lib/` 补充 `colorLabels.ts`
- [x] 2.2 `docs/database/schema.md` + `docs/uml/README.md` — 未触及数据库表或后端领域模型，现有描述已核对仍准确
- [x] 2.3 `docs/api/overview.md` — 未触及 API 端点与 OpenAPI 契约，现有描述已核对仍准确
- [x] 2.4 `docs/architecture.md` + `AGENTS.md` — 同步更新前端单测总用例数（文件数保持 59）；其余架构与流程描述已核对仍准确
- [x] 2.5 `README.md` — 未触及版本号（维持 v3.5.1）或功能矩阵，现有描述已核对仍准确
- [x] 2.6 运行 `node scripts/docs-check.mjs` + `./scripts/sync-version.sh --check` — 文档与版本一致性检查通过（`docs-check` 全绿；三处版本号均核对为 `3.5.1`）
- [x] 2.7 运行 `node scripts/openspec-check.mjs` — OpenSpec 十项一致性检查通过

## 3. 全量验证
- [x] 3.1 运行 `node scripts/ui-check.mjs` — 设计 token、对比度与裸色值检查全部通过
- [x] 3.2 运行前端全量验证（`eslint` + `tsc -b && vite build` + `vitest run`）— 0 错误，59 文件全部通过
- [x] 3.3 E2E — 本次仅补齐抽屉/色板无障碍属性、待办错误重试与技术债台账同步，不改变主业务流程与 30 张 `@visual` 默认截图基线，经评估跳过 Playwright E2E 与视觉基线刷新

## Workflow follow-up
- `/opsx:verify` — 核对代码实现、单测与 `specs/frontend-experience-baseline/spec.md` 一致性且无 CRITICAL
- `/opsx:archive` — 归档已完成的变更并同步 delta spec 至 `openspec/specs/frontend-experience-baseline/spec.md`
- 归档后复跑门禁：`node scripts/docs-check.mjs` + `node scripts/openspec-check.mjs` + `openspec validate --archived`
