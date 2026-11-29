## ADDED Requirements

### Requirement: 文档结构索引与 Mermaid 单源图表
`docs/README.md` SHALL 作为 `docs/` 总索引，按现行参考与规划清单分组并以相对链接覆盖 `docs/` 下全部其余 Markdown 文档；`docs/miniprogram/overview.md` SHALL 独立承载微信小程序技术参考；系统架构、ER、领域模型与核心状态机图 SHALL 以 Markdown 内嵌 Mermaid 为唯一真值，仓库 SHALL NOT 入库自包含 HTML 图表包。

#### Scenario: docs/README.md 覆盖全部 docs 文档
- **WHEN** 运行 `node scripts/docs-check.mjs` 校验 `docs/` 目录结构
- **THEN** `docs/README.md` 存在且通过相对链接引用了 `docs/` 下除自身外的全部 `.md` 文件，无孤儿文档

#### Scenario: 新增未索引文档被 docs-check 拦截
- **GIVEN** 在 `docs/` 下新增了 `docs/new-guide.md` 但未在 `docs/README.md` 建立链接
- **WHEN** 运行 `node scripts/docs-check.mjs`
- **THEN** 检查以非零退出码失败并提示未纳入索引的文档路径

## MODIFIED Requirements

### Requirement: Tasks 模板强制包含文档同步阶段
三档工作流 schema（`custom`、`standard`、`lite`）的 `tasks.md` 模板 SHALL 包含独立的"文档同步"阶段，位于实施/契约同步之后、全量验证之前。该阶段条目 SHALL 逐项评估全部文档类别并写明更新或核对结论，阶段末 SHALL 包含运行 `node scripts/docs-check.mjs` 且通过的验证条目。

#### Scenario: 新变更生成 tasks 时自动包含文档检查
- **WHEN** 开发者通过 `/opsx:propose` 或 `/opsx:ff` 创建新变更
- **THEN** 生成的 `tasks.md` 包含"文档同步"阶段，覆盖 `docs/frontend/component-catalog.md`、`docs/miniprogram/overview.md`、`docs/database/schema.md` + `docs/uml/README.md`、`docs/api/overview.md`、`docs/architecture.md` + `AGENTS.md`、`README.md`、`docs/README.md` 索引检查与 `node scripts/docs-check.mjs`

#### Scenario: 修改类变更不能以"无新增"跳过文档核对
- **GIVEN** 变更仅修改现有组件行为（如宠物游走机制），无新增组件/实体/端点
- **WHEN** 开发者填写文档同步阶段条目
- **THEN** 每类文档条目要求写明"现有描述已核对仍准确"或列出具体更新，仅"无新增"不构成完成依据

### Requirement: 文档一致性自动化检查
仓库 SHALL 提供 `scripts/docs-check.mjs`（经 `pnpm run docs:check` 调用），独立校验五类事实：版本声明、端点覆盖、结构计数、`docs/` 相对链接有效性及 `docs/README.md` 索引覆盖；任一失败 SHALL 非零退出。脚本 SHALL 提供 `--self-test` 覆盖核心解析器正负例，CI `version-check` job SHALL 执行该脚本。

#### Scenario: 三类事实的独立重算口径
- **GIVEN** 文档中声明了版本号、端点覆盖、结构计数与相对链接
- **WHEN** 运行 `node scripts/docs-check.mjs`
- **THEN** 版本声明——`specs/openapi.yaml` 的 `version` SHALL 与 `docs/api/overview.md`、`docs/database/schema.md`、`docs/planning/execution-plan.md`、`AGENTS.md` 一致
- **THEN** 端点覆盖——`specs/openapi.yaml` 全部端点路径 SHALL 出现在 `docs/api/overview.md`（剥离 Markdown 链接目标后匹配）
- **THEN** 结构计数——校验 `frontend-test-files`、`backend-test-classes`、`domain-files`、`specs-count`、`e2e-files`、`theme-sets`、`holiday-themes`、`ui-components`、`phase2-changes`、`miniprogram-test-files`、`shared-test-files`、`flyway-migrations`、`holiday-effects`

#### Scenario: 新增端点未更新 overview 导致 CI 失败
- **GIVEN** 开发者新增 `GET /pets/me/stats` 端点并提交（未更新 `docs/api/overview.md`）
- **WHEN** CI 运行 version-check job 中的 docs-check
- **THEN** 检查失败，输出指明 `/pets/me/stats` 未出现在 overview.md，并要求同步文档

#### Scenario: 版本号同步后 docs 声明滞后
- **GIVEN** `specs/openapi.yaml` version 升至 3.4.0，`docs/api/overview.md` 仍声明 3.3.4
- **WHEN** 运行 `node scripts/docs-check.mjs`
- **THEN** 报告版本声明不一致并列出应更新的文件与期望值

#### Scenario: 测试文件数漂移被计数检查拦截
- **GIVEN** 新增前端测试文件后 AGENTS.md 的 `frontend-test-files` marker 未同步
- **WHEN** 运行 `node scripts/docs-check.mjs`
- **THEN** 报告 `frontend-test-files` 实际值 ≠ marker 值，指示更新文档声明

#### Scenario: 语义类描述不受自动化检查约束
- **WHEN** 文档涉及无法机器验证的语义描述（如"SSE 鉴权走 Cookie"）
- **THEN** 此类内容不设 DOCS-CHECK marker，由 tasks 模板的逐项评估与变更评审保证准确性

#### Scenario: 相对链接断链或索引缺失触发检查失败
- **GIVEN** 某文档存在指向不存在目标的相对 Markdown 链接（忽略代码块、行内代码与外链）
- **WHEN** 运行 `node scripts/docs-check.mjs --self-test` 或常规检查
- **THEN** `--self-test` 验证链接提取与孤儿检测正负例均通过，常规检查对断链非零退出并指明来源与目标

### Requirement: AGENTS.md 检查清单覆盖架构与规模声明
`AGENTS.md` 的文档指针与测试基线声明 SHALL 覆盖：`docs/architecture.md`、`docs/api/overview.md`、`docs/database/schema.md`、`docs/uml/README.md`、`docs/frontend/component-catalog.md`、`docs/miniprogram/overview.md`、`docs/README.md` 与 `docs/planning/execution-plan.md`，测试基线规模变动时同步更新 `AGENTS.md` 与 `README.md`。

#### Scenario: 测试规模变动触发文档任务
- **GIVEN** 变更新增或删除前端/小程序/共享包测试文件或用例
- **WHEN** 生成 tasks 的文档同步阶段
- **THEN** 自动包含更新 `AGENTS.md`、`docs/architecture.md` 与 `docs/miniprogram/overview.md` 对应 `DOCS-CHECK` marker 的任务

### Requirement: tasks 模板双源同步维护
`spec-driven-custom` 与 `spec-driven-custom-standard` 各自的 `templates/tasks.md` 与 `schema.yaml` 内嵌 `tasks` 示例模板 SHALL 保持逐字一致，任何模板调整 MUST 同步更新对应两处，避免 `/opsx:ff` 与 `/opsx:continue` 生成结果分叉。

#### Scenario: 修改模板后两处一致
- **GIVEN** 修改 `spec-driven-custom` 或 `spec-driven-custom-standard` 的 `templates/tasks.md`
- **WHEN** 检查同 schema 的 `schema.yaml` 中内嵌的对应段落
- **THEN** 两处文本一致，无遗漏

#### Scenario: 生成 tasks 时应用最新模板
- **WHEN** 开发者通过 `/opsx:propose` 或 `/opsx:ff` 创建新变更
- **THEN** 生成的 `tasks.md` 包含最新的文档同步清单（含 `docs/miniprogram/overview.md` 与 `docs/README.md`）

## REMOVED Requirements

### Requirement: Config rules 声明文档检查规则
**Reason**: `openspec/config.yaml` 已通过 `openspec-check` 指令配置预算守卫精简收敛，`rules.tasks` 已迁入三档 schema 的 `tasks` 指令与模板，继续要求 `openspec/config.yaml` 保留 `rules.tasks` 与现行预算规范冲突。
**Migration**: 文档同步检查清单与触发规则统一在 `openspec/schemas/spec-driven-custom*/{schema.yaml,templates/tasks.md}` 及 `AGENTS.md` 文档指针表维护。
