# Proposal: 工程护栏 v3 升级与冗余检查瘦身

## Why
当前 daily-schedule 的工程护栏存在跨端重复检查（3 套索引解析器、2 套 Flyway 计数器、2 套版本检查及已被前端/小程序构建与 CI 覆盖的契约检查），以及单体 RepoGuardrailTest.java 与手工基线文件带来的维护成本。本次升级至 engineering-guardrails v3，剔除冗余检查与重复维护触点，提升护栏可维护性与信噪比；选用 spec-driven-custom-lite schema（并在 .openspec.yaml 设 skip_specs: true），因变更仅涉及工程护栏、测试与文档工具链，不改变任何业务行为。

## What Changes
- 运行 engineering-guardrails v3 doctor 与 dopt --mode enforce，将单体 RepoGuardrailTest.java 替换为模块化的 GuardrailSupport.java、ConfigSecretGuardrailTest.java、MigrationGuardrailTest.java 及剔除微服务块的 ArchitectureGuardrailTest.java，并生成 .guardrails/manifest.json（不保留 IndexGuardrailTest.java）。
- 删除冗余的 scripts/guardrails/checks/check-contract-freshness.mjs（并同步清理 manifest owned 声明），改由 sync-version.sh --check、CI generate:api 及前端/小程序构建承担版本与 @daily-schedule/shared 子路径校验。
- 在 .env.example 补齐 VITE_USE_MODULE_CALENDAR= 并删除 scripts/guardrails/baselines/check-env-parity.baseline.txt 及空目录 scripts/guardrails/baselines/。
- 清理 docs/ai-context/engineering-index.md 中的 3 个结构计数器、冗余 Verification Gates 与本机路径，保留 6 个 golden-path 与准确引用；更新 AGENTS.md 第 60 行索引描述（去除计数器字样）；新增 .gitattributes 锁定 ArchUnit store LF 行尾并重冻 guardrails-archunit-store；同步更新 docs/architecture.md 后端测试基线计数。

## Capabilities

### New Capabilities

### Modified Capabilities

## API Contract Impact
无影响：不修改 specs/openapi.yaml 或任何 API 端点/契约，非 BREAKING 变更。

## DDD Layer Impact
无业务层影响：仅调整 ackend/src/test/ 下的护栏测试与 scripts/guardrails/、文档及仓库配置。

## Database Impact
无需：不涉及数据库表结构、字段或 Flyway 迁移变更。

## Impact
- 护栏脚手架与测试：scripts/guardrails/**、.guardrails/manifest.json、ackend/src/test/java/com/dailyschedule/guardrails/**、ackend/src/test/resources/**
- 环境与仓库配置：.env.example、.gitattributes
- 文档：docs/ai-context/engineering-index.md、docs/architecture.md、AGENTS.md
