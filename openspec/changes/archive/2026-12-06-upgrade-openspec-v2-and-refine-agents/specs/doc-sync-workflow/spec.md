# Doc Sync Workflow (Delta)

## RENAMED Requirements
- FROM: `### Requirement: AGENTS.md 保持精简（100-200 行）`
- TO: `### Requirement: AGENTS.md 保持精简（≤120 行）`

## MODIFIED Requirements

### Requirement: Tasks 模板强制包含文档同步阶段
三档工作流 schema（`custom`、`standard`、`lite`）的 `tasks.md` 模板 SHALL 包含独立的"文档同步"阶段，位于实施/契约同步之后、全量验证之前。该阶段条目 SHALL 逐项评估全部文档类别并写明更新或核对结论，阶段末 SHALL 包含运行 `node scripts/docs-check.mjs` 且通过的验证条目。

#### Scenario: 新变更生成 tasks 时自动包含文档检查
- **WHEN** 开发者通过 `/openspec-propose` 或 `/openspec-ff-change` 创建新变更
- **THEN** 生成的 `tasks.md` 包含"文档同步"阶段，覆盖 `docs/frontend/component-catalog.md`、`docs/miniprogram/overview.md`、`docs/database/schema.md` + `docs/uml/README.md`、`docs/api/overview.md`、`docs/architecture.md` + `AGENTS.md`、`README.md`、`docs/README.md` 索引检查与 `node scripts/docs-check.mjs`

#### Scenario: 修改类变更不能以"无新增"跳过文档核对
- **GIVEN** 变更仅修改现有组件行为（如宠物游走机制），无新增组件/实体/端点
- **WHEN** 开发者填写文档同步阶段条目
- **THEN** 每类文档条目要求写明"现有描述已核对仍准确"或列出具体更新，仅"无新增"不构成完成依据

### Requirement: AGENTS.md 检查清单覆盖架构与规模声明
`AGENTS.md` 的文档指针清单 SHALL 覆盖：`docs/architecture.md`、`docs/api/overview.md`、`docs/database/schema.md`、`docs/uml/README.md`、`docs/frontend/component-catalog.md`、`docs/miniprogram/overview.md`、`docs/README.md`、`docs/planning/execution-plan.md` 与 `docs/ai-context/engineering-index.md`；测试基线规模由 `docs/architecture.md` 单源维护，测试规模变动时同步更新 `docs/architecture.md`（及对应专篇文档）。

#### Scenario: 测试规模变动触发文档任务
- **GIVEN** 变更新增或删除前端/后端/E2E/小程序/共享包测试文件或用例
- **WHEN** 生成 tasks 的文档同步阶段
- **THEN** 更新 `docs/architecture.md`（及涉及的 `docs/miniprogram/overview.md`）中的测试基线与 `DOCS-CHECK` marker，`AGENTS.md` 不再重复维护测试数量

### Requirement: tasks 模板双源同步维护
`spec-driven-custom` 与 `spec-driven-custom-standard` 各自的 `templates/tasks.md` 与 `schema.yaml` 内嵌 `tasks` 示例模板 SHALL 保持逐字一致，任何模板调整 MUST 同步更新对应两处，避免 `/openspec-ff-change` 与 `/openspec-continue-change` 生成结果分叉。

#### Scenario: 修改模板后两处一致
- **GIVEN** 修改 `spec-driven-custom` 或 `spec-driven-custom-standard` 的 `templates/tasks.md`
- **WHEN** 检查同 schema 的 `schema.yaml` 中内嵌的对应段落
- **THEN** 两处文本一致，无遗漏

#### Scenario: 生成 tasks 时应用最新模板
- **WHEN** 开发者通过 `/openspec-propose` 或 `/openspec-ff-change` 创建新变更
- **THEN** 生成的 `tasks.md` 包含最新的文档同步清单（含 `docs/miniprogram/overview.md` 与 `docs/README.md`）

### Requirement: AGENTS.md 保持精简（≤120 行）
`AGENTS.md` 篇幅 SHALL 保持在 `≤ 120` 行的精简范围内，仅保留高频约束、分级验证表与按需查阅指针，详细参考与历史数据外移至 `docs/`。

#### Scenario: AGENTS.md 行数检查
- **GIVEN** `AGENTS.md` 经过精修移除双写测试基线与冗余尾部定界块
- **WHEN** 检查 `AGENTS.md` 行数
- **THEN** 篇幅控制在 `≤ 120` 行，高频规则清晰且无重复缓存
