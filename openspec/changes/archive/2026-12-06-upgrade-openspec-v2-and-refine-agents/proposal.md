# Proposal: 升级 OpenSpec 至 2.3.0 并精修 AGENTS.md 与护栏指引

## Why
项目当前将 `@fission-ai/openspec` 精确锁定在 `1.15.0` 并于 `AGENTS.md` 双写版本号，升级摩擦高；同时 OpenSpec 2.0–2.3.0 已移除 `/opsx:*` 命令与 `SKILL.md` 的 `generatedBy` 字段、引入 `/openspec` 路由技能与 `lifecycle` 钩子，且 `AGENTS.md` 存在悬空引用、归档时机口径冲突、测试基线双写与本机路径硬编码等问题，需一并升级适配并精修。

## What Changes
- **选型理由**：本变更涉及多份 OpenSpec 主规格（`openspec-conventions`、`doc-sync-workflow`）、CI 门禁脚本（`scripts/openspec-check.mjs`）、三档工作流 schema/模板及 `openspec/config.yaml` 配置设计，无需生产源码与场景级红绿账本，故选用默认 `spec-driven-custom-standard`。
- **方案 A 依赖升级**：根 `package.json` 改为 `"@fission-ai/openspec": "^2.3.0"`（由 `pnpm-lock.yaml` 稳定锁定版本），同步升级本机全局 CLI 至 `2.3.0` 并经 `pnpm exec openspec update` 刷新 `.agents/skills/`（12 个技能更新 + 新增 `/openspec` 路由技能及 `references/`）。
- **门禁与工作流适配**：更新 `scripts/openspec-check.mjs`（第 4 检改用 semver 范围校验并移除 `AGENTS.md` 版本耦合；第 7 检适配 v2 技能序列；第 8 检覆盖 `.agents/skills/openspec/SKILL.md` 与 `openspec-*/SKILL.md` 并以 `openspec update --dry-run --json` 零漂移校验替代已移除的 `generatedBy` 硬校验；第 10 检兼容顶层 `lifecycle:` 块）。
- **启用 v2.3.0 Lifecycle Actions**：在 `openspec/config.yaml` 配置 `change.archive.before` 与 `change.archive.completed` 自动动作，收口归档前验证与归档后门禁复跑。
- **v2 技能迁移与 `AGENTS.md` 精修**：三档 schema/模板、主规格与文档统一从 `/opsx:*` 迁至 `/openspec-*`；修复 `AGENTS.md` 悬空引用与归档 commit 冲突、整合 `guardrails:check` 与 `engineering-index.md`、将测试基线收归 `docs/architecture.md` 单源、将本机 Maven settings 路径下沉为环境备注并补全 `sync-version.sh` 指针。

## Capabilities

### New Capabilities
- 无新增能力。

### Modified Capabilities
- `openspec-conventions`: 迁移 `/opsx:*` 至 v2 技能命令、改用方案 A semver 范围 + lockfile（移除 `AGENTS.md` CLI 版本强绑）、适配 2.x 机制层（`/openspec` 路由与内容漂移检查）、统一单人 `main` 流独立归档 commit 口径，并修复"第 3 组"悬空表述。
- `doc-sync-workflow`: 将文档中 `/opsx:propose` / `/opsx:ff` / `/opsx:continue` 迁移至 v2 技能名，并将测试基线规模收归 `docs/architecture.md` 单源、`AGENTS.md` 篇幅目标收敛为 `≤ 120` 行。

## API Contract Impact
- 无影响：`specs/openapi.yaml` 零改动，非 BREAKING。

## DDD Layer Impact
- 无影响：不触碰 `backend/src/main/**` 四层业务代码。

## Database Impact
- 无需：不涉及表结构与 Flyway 迁移脚本。

## Impact
- **工具链与门禁**：`package.json`、`pnpm-lock.yaml`、`.agents/skills/**`、`scripts/openspec-check.mjs`、`.github/workflows/ci.yml`
- **工作流与规范**：`openspec/config.yaml`、`openspec/schemas/spec-driven-custom{,-standard,-lite}/`、`openspec/specs/{openspec-conventions,doc-sync-workflow}/spec.md`
- **协作与索引文档**：`AGENTS.md`、`docs/ai-context/engineering-index.md`、`docs/planning/tech-debt-backlog.md`
