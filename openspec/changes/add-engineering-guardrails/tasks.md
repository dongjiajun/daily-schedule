# Tasks: add-engineering-guardrails

## 1. 实施
- [x] 1.1 创建受检工程索引 `docs/ai-context/engineering-index.md`（含 3 条 Golden Path 与实时计数器）并登记至 `docs/README.md`
- [x] 1.2 创建根部 Node 护栏 `scripts/guardrails/check-runner.mjs` 及单元 `check-index-sync.mjs`、`check-env-parity.mjs`、`check-contract-freshness.mjs`，并初始化脱敏基线 `baselines/check-env-parity.baseline.txt`
- [x] 1.3 创建后端 Flyway V1–V10 LF 归一化校验清单 `guardrails-migration-checksums.txt`、配置白名单 `guardrails-config-allowlist.txt` 与原生测试 `RepoGuardrailTest.java`
- [x] 1.4 在 `backend/pom.xml` 引入 `test` 作用域 `archunit-junit5:1.4.1`，创建 `ArchitectureGuardrailTest.java` 与只读棘轮配置 `archunit.properties`，初始化 `guardrails-archunit-store` 并锁回双 `false`
- [x] 1.5 在 `frontend/eslint.config.js`、根 `package.json` 与 `.github/workflows/ci.yml` 完成带 `[engineering-guardrails]` 标记的最小增量挂载

## 2. 文档同步
- [x] 2.1 `docs/frontend/component-catalog.md` + `docs/miniprogram/overview.md` — 未触及前端组件/小程序页面，现有描述已核对仍准确
- [x] 2.2 `docs/database/schema.md` + `docs/uml/README.md` — 未触及表结构/领域模型（仅新增测试期校验清单），现有描述已核对仍准确
- [x] 2.3 `docs/api/overview.md` — 未触及 REST/SSE 契约与端点，现有描述已核对仍准确
- [x] 2.4 `docs/architecture.md` + `AGENTS.md` — 同步后端测试基线数量、`version-check` CI 门禁说明，并在 `AGENTS.md` 末尾追加 `≤ 30` 行定界块
- [x] 2.5 `README.md` + `docs/README.md` — `README.md` 未触及功能/启动说明（现有描述已核对仍准确）；`docs/README.md` 已登记 `ai-context/engineering-index.md`
- [x] 2.6 运行 `node scripts/docs-check.mjs` + `./scripts/sync-version.sh --check` — 文档与版本一致性检查通过
- [x] 2.7 运行 `pnpm run openspec:check` — OpenSpec 一致性检查通过

## 3. 全量验证
- [x] 3.1 运行 Node 护栏自证与 live 校验（`pnpm run guardrails:self-test`、`pnpm run guardrails:check`、`--prune-resolved` 及 `--only __nonexistent__` 退出码 2 负例）
- [x] 3.2 运行后端全量测试（含在线与 `-o` 离线复测 `mvn test`，确认 0 失败 0 错误）
- [x] 3.3 运行前端门禁（`pnpm run ui:check` 与 `pnpm run verify:frontend`）
- [x] 3.4 核验业务/生产代码 `git diff` 为零；E2E — 无 Web UI 与业务流程变更，跳过 Playwright E2E，由 `verify:frontend` 与 `guardrails:check` 覆盖（纯工具链/文档/测试元数据变更，以第 3 组全量验证 + `openspec:check` 作为归档前等效验证依据）

## Workflow follow-up
- `/opsx:verify` — 纯工具链/测试/文档索引变更，按第 3 组全量验证套件 + `openspec:check` + `openspec validate --archived` 等效替代并留痕
- `/opsx:archive` — 用户确认工作区变更并提交功能变更后独立归档
- 归档后复跑门禁：`pnpm run openspec:check` + `openspec validate --archived` + `pnpm run docs:check`
