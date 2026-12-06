# OpenSpec 工作流约定（openspec-conventions Delta）

## MODIFIED Requirements

### Requirement: 归档前验证门禁
项目 OpenSpec 工作流 SHALL 在归档前执行验证门禁：真实代码变更 SHALL 经 `/openspec-verify-change` 确认无 CRITICAL 后方可归档；纯工具链/文档/元数据变更 SHALL NOT 跳过验证，但可以 `tasks.md` 末尾全量验证组套件加 `validate --archived` 等效替代并在归档条目注明等效依据。

该门禁不改变任务的执行方式——任务勾选仍以实际完成为准；门禁只约束"归档动作"的前置状态。

#### Scenario: 验证门禁的两条适用口径

- **WHEN** 判断某变更归档前应执行哪种验证
- **THEN** 真实代码变更（触碰 `backend/`、`frontend/src/`、`apps/miniprogram/` 或 `packages/` 下源码）在 apply 后归档前 SHALL 运行 `/openspec-verify-change`（输出 Completeness/Correctness/Coherence 三维报告）；报告 SHALL 无 CRITICAL 级别问题方可归档，存在 CRITICAL 时 SHALL 修复后重跑 `/openspec-verify-change` 并确认无 CRITICAL 再归档
- **THEN** 纯工具链/文档/元数据变更（无源码行为变化）SHALL NOT 跳过验证，但可由 `tasks.md` 全量验证组套件（`openspec validate --all --strict`、`pnpm run openspec:check`、`pnpm run docs:check` 及相关测试回归）加 `validate --archived` 等效替代并在归档条目注明等效依据

#### Scenario: 代码变更 verify 通过后归档
- **WHEN** 变更触碰源码，apply 后运行 `/openspec-verify-change` 且报告无 CRITICAL
- **THEN** 允许执行归档，归档条目记录 verify 结论（无 CRITICAL 即通过）

#### Scenario: 存在 CRITICAL 时归档被拦截
- **WHEN** `/openspec-verify-change` 报告存在 CRITICAL 级别问题（如任务未完成、spec 与实现不一致）
- **THEN** 归档 SHALL 中止；修复问题并重跑 `/openspec-verify-change` 至无 CRITICAL 后方可归档，不得以 `validate --archived` 代替 verify 结论

#### Scenario: 工具链变更等效替代验证
- **WHEN** 变更不触碰源码（纯工具链/文档/元数据），归档前未运行 `/openspec-verify-change`
- **THEN** 变更以 `tasks.md` 全量验证组套件 + `validate --archived` 等效验证，归档条目注明等效依据，`openspec validate --archived` 通过

### Requirement: 指令体系分层与机制层归属
项目 OpenSpec 指令体系 SHALL 分三层管理，维护职责不得混淆：机制层为仓库内 `.agents/skills/`（由 CLI 的 `agents` 适配器生成、入库、禁止手改，`.dsh/` 仅存本机个人技能且不入库）；指令层（`openspec instructions`）是工件撰写依据的唯一动态来源；文档层为 `AGENTS.md`，仅承载 CLI 无法表达的约定。

#### Scenario: 三层职责边界

- **WHEN** 维护 OpenSpec 指令体系
- **THEN** 机制层——`.agents/skills/` SHALL 由 `pnpm exec openspec init --tools agents` 生成并提交入库（`.agents/skills/.openspec-target` = `agents`），包含 `/openspec` 统一路由（含 `references/`）与各 `openspec-*` 技能；SHALL NOT 手改，升级经 `pnpm exec openspec update` 重生成后提交；`.dsh/skills/` SHALL NOT 入库（仅存本机个人技能）
- **THEN** 指令层——`openspec instructions <artifact> --change <name>` SHALL 按 schema（工件链/模板/instruction）与 `openspec/config.yaml`（context/rules/lifecycle）动态生成，是每个工件撰写依据的唯一动态来源；代理 SHALL NOT 以机制层技能中的示例工序文字或文档层重复描述替代动态指令
- **THEN** 文档层——`AGENTS.md` 工作流节 SHALL 仅承载 CLI 无法表达的约定（流水线/CI 门禁/验证/文档同步），工件格式与序列 SHALL 指向指令层而不得重复撰写；其声明的工件序列 SHALL 与 schema 实际工件链一致，由 `openspec-check.mjs` 第 7 检自动校验

#### Scenario: 机制层随 CLI 升级重生成
- **WHEN** 升级 OpenSpec CLI（更新根 `package.json` 版本范围与 `pnpm-lock.yaml`）并运行 `pnpm exec openspec update`
- **THEN** `.agents/skills/` 刷新为当前 CLI 生成内容，刷新结果 SHALL 提交入库；`openspec-check` 第 8 检（机制层完整性）保持全绿

#### Scenario: 新环境克隆即可加载机制层
- **WHEN** 新环境克隆仓库并执行 `pnpm install`
- **THEN** `.agents/skills/` 含 `openspec/SKILL.md`（及 `references/`）、全部 `openspec-*/SKILL.md` 与 `.openspec-target` 标记，直接可用，无需再执行 `openspec init`；`.dsh/` 不存在也不影响加载

#### Scenario: 机制层禁漂移
- **WHEN** 有人手改 `.agents/skills/openspec*/SKILL.md`，或升级 CLI 后未提交重生成结果，或 `.dsh/` 被误提交
- **THEN** CI 第 8 检的 `openspec update --dry-run --json` 项目内待变更检测 / `.dsh` 跟踪检测失败，提示运行 `pnpm exec openspec update` 并提交（或移除 `.dsh` 跟踪）后通过

#### Scenario: schema 变更不触发机制层重生成
- **WHEN** 修改自定义 schema（如新增 test-plan 工件）但 CLI 版本不变
- **THEN** `openspec update` 判定工具已最新，机制层内容保持不变；工件链变化仅经指令层透传，无需手改任何技能文件

#### Scenario: 指令层透传自定义工件链
- **WHEN** 对自定义 schema 变更运行 `openspec instructions <artifact> --change <name>`
- **THEN** 输出包含 schema 定义的工件链/模板与 `config.yaml` 注入的 context/rules，不与 CLI 内建 spec-driven 工序示例混淆

#### Scenario: 文档层不重复指令层
- **WHEN** 代理撰写某个工件的具体内容
- **THEN** 依据 `openspec instructions <artifact>` 的动态输出（模板 + instruction + rules），`AGENTS.md` 中无对应工件格式的重复副本

### Requirement: CI 门禁执行 OpenSpec 一致性、机制层与模板单源校验
项目 OpenSpec 一致性 SHALL 由 CI 自动把关：根 `package.json` 的 `devDependencies` SHALL 声明 `@fission-ai/openspec` semver 范围并由 `pnpm-lock.yaml` 锁定解析版本，CI SHALL 以 `pnpm install --frozen-lockfile` 安装后运行 `pnpm run openspec:check` 依次执行十项校验，任一失败 SHALL 非零退出；`AGENTS.md` 不再重复声明 CLI 版本号。

`version-check` job 的 `docs-check` 门禁与 OpenSpec 门禁相互独立：任一门的检查失败 SHALL 各自以非零退出码阻断 CI。

#### Scenario: openspec-check 检查口径

- **WHEN** CI 的 `openspec-validation` job 运行 `pnpm run openspec:check`
- **THEN** 第 1 项：`openspec validate --all --strict --no-interactive`——主 specs 与活动变更全部按 strict 校验
- **THEN** 第 2 项：`openspec doctor`——根与引用关系健康
- **THEN** 第 3 项：主 spec delta 头守卫——`openspec/specs/` 下所有 spec.md SHALL NOT 包含 delta 专用标记行
- **THEN** 第 4 项：CLI 版本守卫——实际安装的 `openspec --version` SHALL 满足根 `package.json` 声明的 `@fission-ai/openspec` semver 范围
- **THEN** 第 5 项：`openspec validate --archived --no-interactive`——归档变更的 tasks SHALL 全部勾选完成（`- [x]`）
- **THEN** 第 6 项：test-plan 内容门禁——活动变更存在 test-plan.md 时逐条映射 delta 场景；归档变更含 test-plan.md 时无残留 `🔴`
- **THEN** 第 7 项：AGENTS.md 序列一致性守卫——`AGENTS.md` 声明的 `/openspec-new-change <name> → ... → /openspec-apply-change` 工件序列 SHALL 与 schema 实际工件链一致
- **THEN** 第 8 项：机制层完整性守卫——`.agents/skills/.openspec-target` SHALL 为 `agents`；`openspec/SKILL.md` 与各 `openspec-*/SKILL.md` 存在（若含 `generatedBy` 则须等于已安装 CLI 版本）；`openspec update --dry-run --json` 的项目内 `changes` 为空；`.dsh/` 不在 git 索引
- **THEN** 第 9 项：模板单源同步守卫——`node scripts/sync-schema-templates.mjs --check` SHALL 通过
- **THEN** 第 10 项：指令配置预算守卫——`openspec/config.yaml` 的 `context` ≤20 行且 ≤1200 字符，`rules` ≤8 条，`operations.apply/archive.guidance` 非空

#### Scenario: 主 spec strict 漂移被拦截
- **WHEN** 主 spec 违反 strict 规则（如新能力主 spec 的 Purpose 过短、格式错误）
- **THEN** `openspec-check.mjs` 非零退出，CI 的 openspec-validation job 失败并输出违规条目

#### Scenario: 活动变更 artifacts 不完整被拦截
- **WHEN** 存在未归档的活动变更且其 artifacts 未生成完整（如仅 proposal 尚无 specs/tasks）
- **THEN** `openspec validate --all --strict` 报告 `change/<name>` 失败，CI 红

#### Scenario: delta 头误入主 spec 被拦截
- **WHEN** 开发者误将 delta 结构（如 `## ADDED Requirements`）提交到 `openspec/specs/<cap>/spec.md`
- **THEN** delta 头守卫输出文件路径与行号并失败，引导将 delta 放回 `openspec/changes/<change>/specs/`

#### Scenario: CLI 版本声明漂移被拦截
- **WHEN** 实际安装的 CLI 版本不满足根 `package.json` 声明的 `@fission-ai/openspec` semver 范围，或 `package.json` 缺失该依赖声明
- **THEN** 第 4 检失败并提示同步范围或运行 `pnpm install`

#### Scenario: 归档变更 tasks 未全勾被拦截
- **WHEN** 存在归档变更且其 tasks.md 含未勾选项
- **THEN** `openspec validate --archived` 报告该变更 "N incomplete tasks" 并失败，CI 红

#### Scenario: 钉版本安装与声明一致时 CI 绿
- **WHEN** 根 `package.json` 声明的 semver 范围与 `pnpm-lock.yaml` 解析安装的 CLI 版本满足一致，且其余九项检查均通过
- **THEN** `openspec-check.mjs` 通过全部十项检查，openspec-validation job 绿色

#### Scenario: test-plan 门禁拦截风险
- **WHEN** 活动变更的 delta 场景与 test-plan 行不一致，或归档变更的 test-plan.md 残留 `🔴`
- **THEN** test-plan 内容门禁输出变更名与问题行并失败，CI 红

#### Scenario: AGENTS.md 序列漂移被第 7 检拦截
- **WHEN** AGENTS.md 声明的工件序列与 schema 实际工件链不一致（如漏写 test-plan）
- **THEN** 第 7 检输出 AGENTS.md 声明与 schema 链的差异并失败，CI 红

#### Scenario: 机制层漂移被第 8 检拦截
- **WHEN** 项目内机制层漂移（升级 CLI 后未重生成并提交 `.agents/skills`、手改 SKILL.md，或 `.dsh/` 被误提交）
- **THEN** 第 8 检输出具体不一致项并失败，CI 红（运行 `pnpm exec openspec update` 并提交，或移除 `.dsh` 跟踪后通过）

#### Scenario: 项目外全局配置初始化不误报
- **WHEN** 全新环境（CI runner / 新机器，无全局 OpenSpec 配置）运行第 8 检
- **THEN** `openspec update --dry-run --json` 的 `~/` 全局配置或全局技能项不计为项目内漂移，仍通过

#### Scenario: 模板单源漂移被第 9 检拦截
- **WHEN** 修改了 custom 的 proposal/spec/design 模板但未同步 standard/lite
- **THEN** 第 9 检输出不一致的模板路径并失败，CI 红（运行 `node scripts/sync-schema-templates.mjs --write` 后提交）

#### Scenario: 本地优先使用仓库内 CLI
- **WHEN** 开发者执行 `pnpm install` 后运行 `pnpm run openspec:check`（本机未全局安装 openspec）
- **THEN** 脚本解析 `node_modules` 内 `@fission-ai/openspec` 的 bin 启动 CLI，十项检查照常执行并通过；若依赖未安装，失败消息指引先运行 `pnpm install`

### Requirement: 多人协作归档时机与分支策略
项目 SHALL 按协作模式执行归档时机：多人/PR 流下，变更 artifacts SHALL 与代码在同一 PR 提交，PR 合并后 SHALL 在 `main` 执行 `/openspec-archive-change`（SHALL NOT 在未合并分支归档）；单人 `main` 流 SHALL 先提交功能变更，再用独立 commit（`chore(openspec): archive <name>`）归档，并在归档后复跑门禁留痕。

#### Scenario: PR 流归档落在合并后
- **WHEN** 多人协作以 PR 方式开发变更
- **THEN** 变更 artifacts 随代码同 PR 提交并通过评审，PR 合并后在 `main` 上执行 `/openspec-archive-change`，delta specs 同步到主 spec 的提交落在主分支

#### Scenario: 单人 main 流归档
- **WHEN** 单人直接在 `main` 开发且功能变更已提交、tasks 全部勾选、门禁全绿
- **THEN** 以独立 commit（`chore(openspec): archive <name>`）执行 `/openspec-archive-change` 落地归档，归档条目注明验证依据

#### Scenario: 归档后门禁复跑
- **WHEN** 完成 `/openspec-archive-change`
- **THEN** 复跑 `pnpm run openspec:check`、`pnpm exec openspec validate --archived --no-interactive` 与 `pnpm run docs:check` 并记录结论，归档 commit 包含同步后的主 spec
