# Proposal: docs-governance-v3-5

## Why

当前 `docs/` 文档体系存在三大问题：结构失衡（缺 `docs/README.md` 总索引、小程序文档混入 Web 组件清单、`docs/diagrams/` 占 9.46 MB 且无重建流水线、`schema.md` 迁移历史插在表结构中间、多处跨文档重复）、语言冗余（组件内部魔法常量与 `v3.x` 流水账混杂），以及事实漂移（虽 `pnpm run docs:check` 全绿但实测约 30 处代码与契约失真）。

## What Changes

- **Workflow Schema 选型**：选用 `spec-driven-custom-standard`（涉及修改 `doc-sync-workflow` 主规格、升级 `scripts/docs-check.mjs` 门禁及同步三档 schema 模板，属于跨规范与工具链的结构性演进，需设计决策记录但无需独立红绿测试账本）。
- 清理 `docs/diagrams/`（移除 8 个入库 HTML、8 个 `_drafts/*.json` 与 48 个本地未跟踪 `.visual-check.*`）并清理 `.gitignore` 对应 Archify 规则，全部架构/ER/领域模型/状态机/时序图迁移至 Markdown 内嵌 Mermaid 单源。
- 新增 `docs/README.md`（总索引）与 `docs/miniprogram/overview.md`（独立小程序参考文档）；保留并收口 `docs/uml/README.md` 为纯领域模型与核心状态机。
- 重构并纠偏 `docs/architecture.md`、`docs/api/overview.md`、`docs/database/schema.md`、`docs/frontend/component-catalog.md` 与 `docs/planning/{execution-plan,phase2-execution-plan,tech-debt-backlog}.md`，统一高信号精炼风格，修复约 30 处实测漂移（2 处 OpenAPI 与后端实现偏差记入 `tech-debt-backlog.md`）。
- 零依赖增强 `scripts/docs-check.mjs`（修复相对链接误报、新增相对链接断链检查、`docs/README.md` 索引覆盖检查与 4 个确定性计数器），并同步 `README.md`、`AGENTS.md` 与三档 schema `tasks.md`/`schema.yaml`。

## Capabilities

### New Capabilities

### Modified Capabilities
- `doc-sync-workflow`: 纳入 `docs/README.md` 与 `docs/miniprogram/overview.md`，确立 Mermaid 单源图表与移除 `docs/diagrams/`，扩充 `docs-check.mjs` 链接/索引/计数守卫，移除过时的 `config.yaml rules.tasks` 条款并同步三档 schema `tasks` 模板。

## API Contract Impact
无影响（不修改 `specs/openapi.yaml`；既有的 `/pets/me/interact` 与 `/auth/refresh` 契约-实现偏差记入 `docs/planning/tech-debt-backlog.md`）。

## DDD Layer Impact
无影响（不修改 `backend/`、`frontend/src/`、`apps/miniprogram/src/`、`packages/shared/src/` 任何业务代码）。

## Database Impact
无需新 Flyway 迁移（仅修复 `docs/database/schema.md` 文档结构与既有表/约束描述纠偏）。

## Impact
- **新增文档**：`docs/README.md`、`docs/miniprogram/overview.md`
- **移除资产**：`docs/diagrams/`（全目录）、`.gitignore` Archify 忽略段
- **更新文档**：`docs/architecture.md`、`docs/api/overview.md`、`docs/database/schema.md`、`docs/frontend/component-catalog.md`、`docs/uml/README.md`、`docs/planning/execution-plan.md`、`docs/planning/phase2-execution-plan.md`、`docs/planning/tech-debt-backlog.md`、`README.md`、`AGENTS.md`
- **脚本与 OpenSpec**：`scripts/docs-check.mjs`、`openspec/specs/doc-sync-workflow/spec.md`（归档时 sync）、`openspec/schemas/{spec-driven-custom,spec-driven-custom-standard,spec-driven-custom-lite}/{schema.yaml,templates/tasks.md}`
