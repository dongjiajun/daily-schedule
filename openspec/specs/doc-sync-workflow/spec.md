# Doc Sync Workflow

## Purpose

确保代码变更后文档同步不遗漏：通过 OpenSpec tasks 模板、config rules、AGENTS.md 检查清单三层机制约束文档更新，并规范 docs/ 目录生命周期（当前真值 vs 归档）与规划文档组织。

## Requirements

### Requirement: Tasks 模板强制包含文档同步阶段
三档工作流 schema（`custom`、`standard`、`lite`）的 `tasks.md` 模板 SHALL 包含独立的"文档同步"阶段，位于实施/契约同步之后、全量验证之前。该阶段条目 SHALL 逐项评估全部文档类别并写明更新或核对结论，阶段末 SHALL 包含运行 `node scripts/docs-check.mjs` 且通过的验证条目。

#### Scenario: 新变更生成 tasks 时自动包含文档检查
- **WHEN** 开发者通过 `/openspec-propose` 或 `/openspec-ff-change` 创建新变更
- **THEN** 生成的 `tasks.md` 包含"文档同步"阶段，覆盖 `docs/frontend/component-catalog.md`、`docs/miniprogram/overview.md`、`docs/database/schema.md` + `docs/uml/README.md`、`docs/api/overview.md`、`docs/architecture.md` + `AGENTS.md`、`README.md`、`docs/README.md` 索引检查与 `node scripts/docs-check.mjs`

#### Scenario: 修改类变更不能以"无新增"跳过文档核对
- **GIVEN** 变更仅修改现有组件行为（如宠物游走机制），无新增组件/实体/端点
- **WHEN** 开发者填写文档同步阶段条目
- **THEN** 每类文档条目要求写明"现有描述已核对仍准确"或列出具体更新，仅"无新增"不构成完成依据

### Requirement: AGENTS.md 提交前验证包含文档检查
AGENTS.md 的"提交前验证"章节 SHALL 要求提交前检查 `docs/` 下文档是否需要同步更新，并引用 `node scripts/docs-check.mjs` 作为自动化验证手段。

#### Scenario: 开发者提交前执行完整验证
- **WHEN** 开发者在提交前阅读 AGENTS.md 验证清单
- **THEN** 清单明确提示"检查 docs/ 目录文档是否需要同步"并包含运行 docs-check 的验证步骤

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

### Requirement: uml 领域模型图方法签名降级声明
`docs/uml/README.md` SHALL 在头部声明：领域模型图用于表达实体关系与字段，方法签名以代码为准；仅修改方法签名而不改实体关系时 SHALL 不必更新该图。

#### Scenario: 方法签名变更不强制触发 uml 更新
- **GIVEN** 开发者修改 `Pet` 领域类的某个方法实现或签名（不改变实体关系与字段）
- **WHEN** 判断是否需更新 `docs/uml/README.md`
- **THEN** 依据头部声明，方法级变更不强制更新本图，关系与字段级变更仍必须更新

### Requirement: AGENTS.md 检查清单覆盖架构与规模声明
`AGENTS.md` 的文档指针清单 SHALL 覆盖：`docs/architecture.md`、`docs/api/overview.md`、`docs/database/schema.md`、`docs/uml/README.md`、`docs/frontend/component-catalog.md`、`docs/miniprogram/overview.md`、`docs/README.md`、`docs/planning/execution-plan.md` 与 `docs/ai-context/engineering-index.md`；测试基线规模由 `docs/architecture.md` 单源维护，测试规模变动时同步更新 `docs/architecture.md`（及对应专篇文档）。

#### Scenario: 测试规模变动触发文档任务
- **GIVEN** 变更新增或删除前端/后端/E2E/小程序/共享包测试文件或用例
- **WHEN** 生成 tasks 的文档同步阶段
- **THEN** 更新 `docs/architecture.md`（及涉及的 `docs/miniprogram/overview.md`）中的测试基线与 `DOCS-CHECK` marker，`AGENTS.md` 不再重复维护测试数量

### Requirement: docs/ 目录只保留"当前真值"
`docs/` 目录 SHALL 仅包含反映当前代码状态的参考文档；历史决议、一次性验收报告、已完成变更的中间产物 SHALL 归档至 `openspec/changes/archive/<date>-<name>/`，而非保留在 docs/ 中。

#### Scenario: 一次性验收报告归入归档
- **GIVEN** 已完成的 `docs/phase1-verification-report.md`（结论已沉淀在 OpenSpec 归档 `2026-07-27-phase1-stability-verification`）
- **WHEN** 执行文档组织清理
- **THEN** 报告文件移至归档目录，docs/ 中不再保留

#### Scenario: 新增一次性文档时遵循生命周期
- **WHEN** 未来产生验收报告、评审纪要等一次性文档
- **THEN** 直接写入对应 OpenSpec 变更目录或归档，不进入 docs/

### Requirement: 规划文档统一收纳于 docs/planning/ 并带状态标记
规划类文档（路线图、执行计划）SHALL 集中存放于 `docs/planning/` 目录，文件头部 SHALL 标注状态与版本说明，避免与常驻技术参考混放、避免过时不可辨。

#### Scenario: 规划文档状态标记可识别时效
- **WHEN** 读者浏览 `docs/planning/` 下文档
- **THEN** 通过头部状态标记立即判断哪些章节已完成、哪些仍在规划，且版本号标注为内部代号

### Requirement: AGENTS.md 文档检查覆盖不走 OpenSpec 流程的小改动
AGENTS.md 的"文档检查"章节 SHALL 明确：不走 OpenSpec 流程的小改动（热修、文档勘误）同样适用文档同步检查清单，提交前逐项核对。

#### Scenario: 小改动提交前执行文档核对
- **GIVEN** 开发者直接修改代码未创建 OpenSpec 变更（如紧急热修）
- **WHEN** 提交前阅读 AGENTS.md 验证清单
- **THEN** 清单提示检查 docs/、specs/ 是否需同步更新，弥补流程外变更的文档盲区

### Requirement: 规划版本号声明为内部代号
规划文档中的版本号（v4.0/v4.5/v5.0）SHALL 明确标注为"内部规划代号"，与实际契约版本号（specs/openapi.yaml ↔ backend/pom.xml ↔ frontend/package.json 三处同步的 v3.x）独立演进，消除"两个官方版本"歧义。

#### Scenario: 规划文档与契约版本并存不冲突
- **GIVEN** 规划文档头部声明"v4.0/v4.5/v5.0 为内部规划代号"
- **WHEN** 读者对比规划版本与代码中实际版本（v3.3.0）
- **THEN** 能立即理解二者关系，不产生"版本不一致"的困惑

### Requirement: 冗余文档移除
- `frontend/README.md` SHALL 被删除（描述废弃目录结构，内容与根 README + AGENTS.md 重复）
- `memory/` 目录 SHALL 被删除（`feedback-process.md` 约束已并入 AGENTS.md 文档检查段落，`v1.1-improvements.md` 为历史记录已被 CHANGELOG 覆盖；项目 memory/ 不被会话自动加载，无约束力）
- `README.md` 文档索引表 SHALL 同步移除被删文档条目

#### Scenario: 删除后无引用残留
- **GIVEN** 删除 `frontend/README.md`、`memory/` 目录
- **WHEN** 全仓库搜索 `frontend/README.md` 与 `memory/` 路径引用
- **THEN** 仅剩 README.md 文档索引表条目（已同步移除），无其他断链

### Requirement: 主 specs 结构有效性
所有主 spec（`openspec/specs/<capability>/spec.md`）SHALL 通过 `openspec validate --specs`：每个 spec SHALL 包含 `## Purpose` 与 `## Requirements` 两个必选段，每个需求 SHALL 包含至少一个 `#### Scenario:` 块。归档 sync 之后 SHALL 运行 `openspec validate --specs` 确认全绿。

#### Scenario: 归档后主 specs 全绿
- **GIVEN** 变更归档且 delta specs 已同步至 `openspec/specs/` 主目录
- **WHEN** 运行 `openspec validate --specs`
- **THEN** 全部主 spec 通过（无缺失 Purpose / Requirements / Scenario 错误）

#### Scenario: 新 spec 结构不完整时校验失败
- **WHEN** 某主 spec 缺少 `## Purpose` 段或某需求缺少 Scenario 块
- **THEN** `openspec validate --specs` 报告该 spec 无效，直至修复结构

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

### Requirement: 文档结构索引与 Mermaid 单源图表
`docs/README.md` SHALL 作为 `docs/` 总索引，按现行参考与规划清单分组并以相对链接覆盖 `docs/` 下全部其余 Markdown 文档；`docs/miniprogram/overview.md` SHALL 独立承载微信小程序技术参考；系统架构、ER、领域模型与核心状态机图 SHALL 以 Markdown 内嵌 Mermaid 为唯一真值，仓库 SHALL NOT 入库自包含 HTML 图表包。

#### Scenario: docs/README.md 覆盖全部 docs 文档
- **WHEN** 运行 `node scripts/docs-check.mjs` 校验 `docs/` 目录结构
- **THEN** `docs/README.md` 存在且通过相对链接引用了 `docs/` 下除自身外的全部 `.md` 文件，无孤儿文档

#### Scenario: 新增未索引文档被 docs-check 拦截
- **GIVEN** 在 `docs/` 下新增了 `docs/new-guide.md` 但未在 `docs/README.md` 建立链接
- **WHEN** 运行 `node scripts/docs-check.mjs`
- **THEN** 检查以非零退出码失败并提示未纳入索引的文档路径
