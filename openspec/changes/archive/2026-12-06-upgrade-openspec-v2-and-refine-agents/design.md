# Design: 升级 OpenSpec 至 2.3.0 并精修 AGENTS.md 与护栏指引

## Context
- 仓库此前将 `@fission-ai/openspec` 精确锁定为 `1.15.0`，并在 `AGENTS.md`、`openspec/specs/openspec-conventions/spec.md` 与 `scripts/openspec-check.mjs` 三处校验版本字面值相等。
- 实测 `@fission-ai/openspec@2.3.0`（跨越 2.0–2.3.0）带来四项直接变化：
  1. 彻底移除旧 `/opsx:*` 命令，统一为 `.agents/skills/` 下 `/openspec` 路由技能（含 `references/`）及 12 个 `openspec-*` 技能；
  2. 新生成的 `.agents/skills/*/SKILL.md` 已移除 `generatedBy` frontmatter 字段，改由 `openspec update --dry-run --json` 直接检测内容漂移；
  3. 新增 `lifecycle` 配置节（`openspec/config.yaml` 中 `lifecycle.actions.<id>` + `lifecycle.triggers[]`）；
  4. `engines.node` 要求 `>=22.20.0`（仓库 `.npmrc` 启用 `engine-strict=true`，当前本机 Node `v24.14.0`、CI `node-version: 22` 均满足）。
- 同时，`AGENTS.md` 存在"第 3 组"悬空引用、单人 `main` 归档 commit 规则冲突、`guardrails:check` 未进验证表、测试基线与 `docs/architecture.md` 双写及本机 Maven 路径硬编码等 6 项问题。

## Goals / Non-Goals
- **Goals**:
  - 平滑升级工作区与本机全局 `@fission-ai/openspec` 至 `2.3.0`，采用方案 A（`package.json` `^2.3.0` + `pnpm-lock.yaml` 稳定解析、`AGENTS.md` 零版本号）。
  - 适配 `scripts/openspec-check.mjs`、`openspec/schemas/*`、`openspec/config.yaml` 及主 specs 至 OpenSpec 2.3.0 契约，并启用 `lifecycle` 归档钩子。
  - 落实 `AGENTS.md` 6 项精修，修复跨文档矛盾与本地护栏漏检。
- **Non-Goals**:
  - 不修改任何业务源码（`backend/src/main/**`、`frontend/src/**`、`apps/miniprogram/**`、`packages/**`）。
  - 不引入自定义 `custom.*` lifecycle hook（仅使用内置 `change.archive.before` 与 `change.archive.completed`）。

## Decisions

### Decision 1: 采用方案 A 版本策略并重构 `openspec-check.mjs` 第 4 / 8 检
- **选择**：根 `package.json` 使用 `"@fission-ai/openspec": "^2.3.0"`（由 `pnpm-lock.yaml` 锁死解析版本），彻底移除 `AGENTS.md` 中的 OpenSpec CLI 版本声明；`scripts/openspec-check.mjs` 第 4 检改为零依赖 semver 范围校验（`satisfiesRange(installed, declaredRange)`），第 8 检改为覆盖 `.agents/skills/openspec/SKILL.md` 与 `openspec-*/SKILL.md`（若某文件带 `generatedBy` 则校对等于 `installed`，否则以 `openspec update --dry-run --json` 零项目内漂移作为权威依据）。
- **理由**：既保证 CI `--frozen-lockfile` 可复现、不因上游发版意外炸红，又消除升级 CLI 时必须改文档的无意义耦合，且兼容 2.3.0 移除 `generatedBy` 的事实。
- **备选方案**：完全移出 `package.json` 改用 `pnpm dlx`（拒绝：上游修改 strict 规则会导致 CI 无预警失败）；保留精确锁定（拒绝：每次小升级仍要改 `package.json` + 同步声明，体验僵硬）。

### Decision 2: 统一将 `/opsx:*` 迁移至 v2 技能命名并更新第 7 检
- **选择**：将 `AGENTS.md`、`openspec/config.yaml`、三档 `schema.yaml` 与 `templates/tasks.md`、主 specs 及 `docs/planning/tech-debt-backlog.md` 中的 `/opsx:*` 统一迁移为 `/openspec-new-change`、`/openspec-apply-change`、`/openspec-verify-change`、`/openspec-archive-change`、`/openspec-propose`、`/openspec-ff-change`、`/openspec-continue-change`；`openspec-check.mjs` 第 7 检 `parseDocSequence` 同步匹配 `/openspec-new-change <name> → ... → /openspec-apply-change`。
- **理由**：v2.0.0 已彻底删除 `/opsx:*` 斜杠命令体系，保持文档、模板与实际安装技能一致可避免 Agent 按已废弃命令提示用户。
- **备选方案**：仅改脚本保留文档里的 `/opsx:*`（拒绝：与 `.agents/skills/` 脱节，产生认知割裂）。

### Decision 3: 在 `openspec/config.yaml` 启用 2.3.0 `lifecycle` 归档钩子并统一归档 commit 口径
- **选择**：经实测 `node_modules/@fission-ai/openspec/dist/core/lifecycle.js`，配置 `lifecycle.actions`（对象映射）与 `lifecycle.triggers`（列表），在 `change.archive.before`（`mode: auto`）绑定归档前验证门禁提醒，在 `change.archive.completed`（`mode: auto`）绑定归档后门禁复跑提醒；同时统一 `AGENTS.md`、`openspec/config.yaml`、`openspec/specs/openspec-conventions/spec.md` 对单人 `main` 流的表述为「先提交功能变更，再用独立 commit（`chore(openspec): archive <name>`）归档」。
- **理由**：将最容易遗漏的"归档前 verify / 归档后复跑 `openspec:check` + `docs:check`"结构化为 `openspec instructions archive --json` 的原生 `lifecycle` 字段，且先于代码层面消除了 `AGENTS.md` 与 `config.yaml` 之间的"独立 commit vs 同提交"冲突。
- **备选方案**：不在 `config.yaml` 配置 `lifecycle`（拒绝：无法发挥 2.3.0 检查点机制的价值）。

### Decision 4: `AGENTS.md` 6 项结构精修
- **选择**：
  1. 修复"第 3 组"悬空引用 → 明确指向 `tasks.md` 末尾全量验证组；
  2. 将 `pnpm run guardrails:check` 整合进分级验证表各行，移除文末割裂的英文 `<!-- BEGIN engineering-guardrails -->` 块与重复的 `mvn` 命令；
  3. 主表使用通用 `cd backend; mvn -q -B test`，将 `D:\self_maven_conf\settings.xml` 与 `Node >=22.20` 下沉至本地环境备注；
  4. 将 `docs/ai-context/engineering-index.md` 并入文档指针表，补全 `./scripts/sync-version.sh` 指针，去除未受 `docs-check` 保护的易漂移数字（`V1–V10`、`23 套`）与孤立加粗；
  5. 删除 `AGENTS.md` 中双写的 5 项测试基线（保留 `docs/architecture.md` 单源）及无校验日期，仅保留 `当前版本：v3.5.1` 供 `docs-check` 校验。
- **理由**：在不丢失任何高杠杆约束的前提下，让每条规则都具备单源性、可执行性与就近聚合性。
- **备选方案**：保留末尾英文块和双写基线（拒绝：继续产生双倍维护成本和本地验证漏检风险）。

## Risks / Trade-offs
- **风险 1**：`openspec/config.yaml` 的 `parseConfigBudget` 解析器只识别顶层 `context:`、`rules:`、`operations:`；新增顶层 `lifecycle:` 块若未在 `^[A-Za-z_][\w-]*:` 处正确重置 `mode` 状态，可能污染 `operations.archive` 计数 → **缓解措施**：已核对 `openspec-check.mjs` L484，顶层键会重置 `mode = null`，并在 `--self-test` 增加含 `lifecycle:` 块的测试用例。
- **风险 2**：`spec-driven-custom` 与 `spec-driven-custom-standard` 要求 `templates/tasks.md` 与 `schema.yaml` 内嵌示例逐字一致 → **缓解措施**：同步修改两处后立即运行 `node scripts/sync-schema-templates.mjs --check` 与 `pnpm run openspec:check`。

## Migration Plan
1. `package.json` 改 `"^2.3.0"` → `pnpm install` → 全局 `npm install -g @fission-ai/openspec@2.3.0` → `pnpm exec openspec update`（已在 Phase 2 完成）。
2. 同步更新 `scripts/openspec-check.mjs`、`openspec/config.yaml`、3 套 schema/模板、主 spec Purpose、`AGENTS.md` 及关联文档。
3. 执行全部门禁与 `RepoGuardrailTest` 验证后提交功能变更并独立归档本变更。

## Open Questions
- 无（全部关键行为已通过 `openspec@2.3.0` 源码及干跑实测确认）。

## Review Checklist
1. **失败路径与边界是否覆盖**：`openspec-check.mjs` 已在 `--self-test` 中覆盖 semver 越界、缺失依赖、序列不匹配、`lifecycle:` 预算隔离等正负例。
2. **回滚策略是否明确**：全为工具链、配置与文档变更，若需回退可通过 `git revert` 还原并恢复 `package.json` / `pnpm-lock.yaml` 后重跑 `pnpm install`。
3. **API 契约与多端影响**：无 OpenAPI 变更，无生产源码及多端运行时影响。
