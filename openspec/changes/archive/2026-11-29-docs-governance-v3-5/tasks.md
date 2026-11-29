# Tasks: docs-governance-v3-5

## 1. 实施
- [x] 1.1 清理 `docs/diagrams/` 目录（移除 8 个入库 HTML、8 个 `_drafts/*.json` 与 48 个本地未跟踪 `.visual-check.*`）及 `.gitignore` Archify 忽略段
- [x] 1.2 新建 `docs/README.md` 总索引与 `docs/miniprogram/overview.md` 独立微信小程序文档（含 `miniprogram-test-files` 与 `shared-test-files` 计数标记及 TabBar/verify 纠偏）
- [x] 1.3 重构并纠偏 `docs/architecture.md`（迁移 5 张 Mermaid 图、修复 Security 白名单/E2E 76 用例/树结构/CI 并行门禁/宠物统一章节与精简冗余）
- [x] 1.4 纠偏并精简 `docs/api/overview.md`（SSE Cookie 签发/502 错误码/移除 403/`DELETE /pets/me/accessory` 归组/购买示例 ID/`/pets/me/interact` 实际行为/合法 JSON）
- [x] 1.5 修复并纠偏 `docs/database/schema.md`（Mermaid ER 补齐 `pet_rewards`、`## 迁移历史` 移至末尾、修 `默认值` 与 `ON DELETE SET NULL`、`flyway-migrations` 标记）
- [x] 1.6 精简并纠偏 `docs/frontend/component-catalog.md`（拆出小程序、修组件挂载树、模块级分层表、补全 stores/hooks 与 `holiday-effects` 标记、精简 `RoamingPet` 与移除过时 SDK 警告）
- [x] 1.7 收口并纠偏 `docs/uml/README.md`（保留降级声明、删重复时序与 Archify 表、3 组 Mermaid 类图 + 2 组状态机、修 `EventFilter`/删 `PetInteraction` 矛盾注记）
- [x] 1.8 重写与校准 `docs/planning/{execution-plan,phase2-execution-plan,tech-debt-backlog}.md`（重写 v3.5.1 宏观路线图、校准 Phase 2 TabBar 序号与增量边界、统一技术债优先级与登记 2 处契约偏差）
- [x] 1.9 零依赖升级 `scripts/docs-check.mjs`（修复相对链接端点误报、新增 4 项计数、`checkLinks()`、`checkDocsIndex()` 及 `--self-test` 断言）

## 2. 文档同步
- [x] 2.1 `docs/frontend/component-catalog.md` + `docs/miniprogram/overview.md` — 已完成本轮重构与分责拆分，核对准确
- [x] 2.2 `docs/database/schema.md` + `docs/uml/README.md` — 已完成 Mermaid 迁移、结构修复与实体关系核对
- [x] 2.3 `docs/api/overview.md` — 已完成端点核对与运行行为偏差标注
- [x] 2.4 `docs/architecture.md` + `AGENTS.md` + `docs/README.md` — 已更新架构、文档指针与测试基线（同步 `AGENTS.md`）
- [x] 2.5 `README.md` + 三档 OpenSpec schema 模板（`templates/tasks.md` 与 `schema.yaml`）— 已同步新文档指针与 `pnpm` 命令
- [x] 2.6 运行 `node scripts/docs-check.mjs --self-test` 与 `pnpm run docs:check` — 文档一致性检查通过（0 failure / 0 warning）

## 3. 全量验证
- [x] 3.1 `cd backend && mvn test` — 不适用（零后端源码修改；以第 3 组文档与 OpenSpec 全量门禁等效验证）
- [x] 3.2 `cd frontend && pnpm run verify` — 不适用（零前端/小程序/共享包源码修改；以第 3 组文档与 OpenSpec 全量门禁等效验证）
- [x] 3.3 `pnpm run test:e2e` — 不适用（零 UI 与行为变化，跳过 E2E）
- [x] 3.4 Smoke test — 不适用（纯文档、OpenSpec 规范与校验脚本变更，无 UI 影响）
- [x] 3.5 `pnpm run openspec:check` + `node scripts/sync-schema-templates.mjs --check` — OpenSpec 10 项全量门禁与模板单源同步全部通过

## Workflow follow-up
- `/opsx:verify` — 纯工具链/文档变更按第 3 组等效依据说明（全部文档门禁 + `openspec:check` + `validate --strict` 全绿）
- `/opsx:archive` — 用户验收确认后再执行归档并同步 `doc-sync-workflow` 主 spec
- 归档后复跑门禁：`pnpm run openspec:check` + `openspec validate --archived` + `pnpm run docs:check`
