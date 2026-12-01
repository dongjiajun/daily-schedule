# Proposal: 增量补齐工程级架构与一致性护栏（add-engineering-guardrails）

## Why
在现有 `docs-check.mjs`、`openspec-check.mjs`、`ui-check.mjs` 与 `moduleBoundary.test.ts` 门禁基础上，补齐 Java 后端 DDD 分层/迁移/配置凭据静态护栏、Monorepo 根部统一可执行校验器（含 `--self-test`、机械脱敏与棘轮基线）、前端 ESLint 模块隔离规则以及受检工程索引与标杆链路，在不触碰业务与生产运行期的条件下形成跨人工与 AI 的结构安全网。

## What Changes
- **选型理由**：本变更仅新增工具链脚本、测试类护栏、受检索引文档及既有配置/CI 的增量挂载，不改动任何业务行为、REST 接口或数据库结构，故采用 `--schema spec-driven-custom-lite` 并设置 `skip_specs: true`。
- **受检工程索引**：新增 `docs/ai-context/engineering-index.md`（含 3 条标杆链路 Golden Path 与结构计数器）并登记至 `docs/README.md`。
- **Monorepo 根部护栏**：新增 `scripts/guardrails/check-runner.mjs`、`checks/check-index-sync.mjs`、`checks/check-env-parity.mjs`、`checks/check-contract-freshness.mjs` 与 `baselines/check-env-parity.baseline.txt`。
- **Java 原生护栏**：在 `backend/pom.xml` `test` 作用域引入 `archunit-junit5:1.4.1`，新增 `RepoGuardrailTest.java`、`ArchitectureGuardrailTest.java` 及测试资源（`archunit.properties`、`guardrails-archunit-store/`、`guardrails-migration-checksums.txt`、`guardrails-config-allowlist.txt`）。
- **最小增量挂载**：`frontend/eslint.config.js`（模块隔离 `no-restricted-imports`）、根 `package.json`（`guardrails:check` / `guardrails:self-test`）、`.github/workflows/ci.yml`（`version-check` job 增量步骤）、`AGENTS.md`（同步测试基线并末尾追加 `≤ 30` 行定界块）与 `docs/architecture.md`（同步后端测试基线与 CI 说明）。

## Capabilities

### New Capabilities
- 无行为变化（已设 `skip_specs: true`）

### Modified Capabilities
- 无行为变化（已设 `skip_specs: true`）

## API Contract Impact
- 无影响：`specs/openapi.yaml` 零改动，非 BREAKING。

## DDD Layer Impact
- 仅新增测试包 `backend/src/test/java/com/dailyschedule/guardrails/` 与 `backend/src/test/resources/` 下护栏资源；API / 应用 / 领域 / 基础设施四层生产源码零改动。

## Database Impact
- 无需新 Flyway 迁移；仅将现有 `V1`–`V10` SQL 文件的 LF 归一化 SHA-256 校验和冻结至 `backend/src/test/resources/guardrails-migration-checksums.txt`。

## Impact
- **新增文件**：`docs/ai-context/engineering-index.md`、`scripts/guardrails/**`、`backend/src/test/java/com/dailyschedule/guardrails/**`、`backend/src/test/resources/archunit.properties`、`backend/src/test/resources/guardrails-*`
- **增量挂载**：`docs/README.md`、`docs/architecture.md`、`AGENTS.md`、`package.json`、`frontend/eslint.config.js`、`backend/pom.xml`、`.github/workflows/ci.yml`
- **零改动范围**：`backend/src/main/**`、`frontend/src/**`、`apps/miniprogram/src/**`、`packages/shared/src/**`、生产依赖及容器配置
