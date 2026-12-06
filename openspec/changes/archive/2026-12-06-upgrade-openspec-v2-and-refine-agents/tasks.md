# Tasks: upgrade-openspec-v2-and-refine-agents

## 1. 实施
- [x] 1.1 升级 `@fission-ai/openspec` 至 `^2.3.0`（更新 `package.json`、`pnpm-lock.yaml`、本机全局 CLI 至 `2.3.0`，并运行 `pnpm exec openspec update` 刷新 `.agents/skills/`）
- [x] 1.2 更新 `scripts/openspec-check.mjs`：第 4 检改用零依赖 semver 范围校验并移除 `AGENTS.md` 版本要求；第 7 检匹配 `/openspec-new-change <name> → ... → /openspec-apply-change`；第 8 检覆盖 `openspec/SKILL.md` 与 `openspec-*/SKILL.md` 并以 `update --dry-run` 零漂移为主校验；同步扩展 `--self-test`（含 `lifecycle:` 预算隔离测试）
- [x] 1.3 更新 `openspec/config.yaml`：`operations` 迁移至 v2 技能名并统一单人 `main` 独立归档 commit 口径；配置 2.3.0 `lifecycle` 动作（`change.archive.before` 与 `change.archive.completed`）并用 `openspec lifecycle actions --json` 校验
- [x] 1.4 更新三档 schema（`spec-driven-custom`、`spec-driven-custom-standard`、`spec-driven-custom-lite`）的 `schema.yaml` 与 `templates/tasks.md`（去掉 `1.15.0` 字样、迁移 `/opsx:*` → `/openspec-*`、保持内嵌示例与模板逐字一致），运行 `node scripts/sync-schema-templates.mjs --check`
- [x] 1.5 直接更新主规格 `openspec/specs/openspec-conventions/spec.md` 的 `## Purpose` 段（`1.15.0` → `2.x`）
- [x] 1.6 精修 `AGENTS.md`（去除 CLI 版本号与双写测试基线、修复第 3 组悬空引用、统一归档 commit 口径、合并 `guardrails:check` 与 `engineering-index.md`、下沉本机 Maven 路径、补充 `sync-version.sh` 指针、迁移 `/opsx:*` → `/openspec-*`）并同步更新 `.github/workflows/ci.yml` 注释、`docs/ai-context/engineering-index.md`、`docs/planning/tech-debt-backlog.md`

## 2. 文档同步
- [x] 2.1 `docs/frontend/component-catalog.md` + `docs/miniprogram/overview.md` — 未触及前端或小程序组件/页面，现有描述已核对仍准确
- [x] 2.2 `docs/database/schema.md` + `docs/uml/README.md` — 未触及表结构、迁移或领域模型，现有描述已核对仍准确
- [x] 2.3 `docs/api/overview.md` — 未触及 REST/SSE 契约与端点，现有描述已核对仍准确
- [x] 2.4 `docs/architecture.md` + `AGENTS.md` — `docs/architecture.md` 保持测试基线单源，现有描述已核对仍准确；`AGENTS.md` 已完成精修与 2.x 工作流对齐
- [x] 2.5 `README.md` + `docs/README.md` — 未增删 `docs/` 文档且未改动对外功能/启动方式，现有描述已核对仍准确
- [x] 2.6 运行 `node scripts/docs-check.mjs` + `sync-version.sh --check` — 文档与版本一致性检查通过

## 3. 全量验证
- [x] 3.1 `node scripts/openspec-check.mjs --self-test` + `pnpm run openspec:check` + `pnpm exec openspec lifecycle actions --json` — OpenSpec 检查与生命周期配置全绿
- [x] 3.2 `pnpm run guardrails:self-test` + `pnpm run guardrails:check` — Node 护栏全绿
- [x] 3.3 `cd backend; mvn ... -Dtest=RepoGuardrailTest test` — 验证 `docs/ai-context/engineering-index.md` 更新后后端仓库护栏全绿（`MVN_EXIT=0`）
- [x] 3.4 确认 `backend/src/main/**`、`frontend/src/**`、`apps/miniprogram/**`、`packages/**` 零改动；纯工具链/文档/OpenSpec 变更以 3.1–3.3 全量验证套件 + `openspec validate --archived` 作为归档前等效验证依据

## Workflow follow-up
- `/openspec-verify-change` — 纯工具链/文档/OpenSpec 变更按第 3 组等效依据说明
- `/openspec-archive-change` — 归档已完成的变更（确认 delta specs 已同步）
- 归档后复跑门禁：`pnpm run openspec:check` + `pnpm exec openspec validate --archived --no-interactive` + `pnpm run docs:check` + `pnpm run guardrails:check`
