# Tasks: slim-engineering-guardrails

## 1. 实施
- [x] 1.1 运行 engineering-guardrails v3 doctor 与 dopt --mode enforce，替换单体 RepoGuardrailTest.java 为模块化守卫测试并生成 .guardrails/manifest.json
- [x] 1.2 删除 scripts/guardrails/checks/check-contract-freshness.mjs 并从 .guardrails/manifest.json 的 owned 中移除对应条目
- [x] 1.3 在 .env.example 补充 VITE_USE_MODULE_CALENDAR= 并删除 scripts/guardrails/baselines/check-env-parity.baseline.txt 及空目录 scripts/guardrails/baselines/
- [x] 1.4 精简重写 docs/ai-context/engineering-index.md（移除 3 个结构计数器、冗余 Verification Gates 与本机路径，保留 6 个 golden-path）并更新 AGENTS.md 第 60 行描述
- [x] 1.5 配置 .gitattributes（guardrails-archunit-store/** text eol=lf）并临时开启 store 写入重冻 ArchitectureGuardrailTest，随后恢复 llowStoreCreation=false / llowStoreUpdate=false，并在 guardrails-config-allowlist.txt 增补 pplication-test.yml|spring.datasource.password

## 2. 文档同步
- [x] 2.1 docs/frontend/component-catalog.md + docs/miniprogram/overview.md — 未触及前端/小程序组件与页面，现有描述已核对仍准确
- [x] 2.2 docs/database/schema.md + docs/uml/README.md — 未触及表结构、Flyway 迁移或领域模型，现有描述已核对仍准确
- [x] 2.3 docs/api/overview.md — 未触及 API 端点或契约，现有描述已核对仍准确
- [x] 2.4 docs/architecture.md + AGENTS.md — 依据实测更新 docs/architecture.md 后端测试类与用例基线，更新 AGENTS.md 第 60 行护栏索引说明，其余内容已核对仍准确
- [x] 2.5 README.md + docs/README.md — 未增删 docs/ 文档或变更对外版本功能清单，现有描述已核对仍准确
- [x] 2.6 运行 pnpm run docs:check 与 ./scripts/sync-version.sh --check — 文档一致性与版本同步检查通过
- [x] 2.7 运行 pnpm run openspec:check — OpenSpec 一致性检查通过

## 3. 全量验证
- [x] 3.1 运行 pnpm run guardrails:self-test 与 pnpm run guardrails:check（工具链与护栏自检/检查）
- [x] 3.2 运行 pnpm run verify:frontend 与 pnpm run verify:miniprogram（确认前端/小程序构建及 @daily-schedule/shared 子路径导出）
- [x] 3.3 运行 mvn -q -B test（ackend/ 全部测试类与护栏测试通过）
- [x] 3.4 E2E — 纯工程护栏与文档/测试工具链瘦身，无 Web 用户界面或交互变更，跳过 Playwright E2E（等效依据：全量 guardrails/docs/openspec/verify/mvn 门禁均通过且 openspec validate --archived 通过）

## Workflow follow-up
- /openspec-verify-change — 纯工具链/测试护栏/文档变更，以第 3 组全量门禁 + pnpm run openspec:check + pnpm run docs:check + openspec validate --archived --no-interactive 等效替代
- /openspec-archive-change — 先独立提交功能变更，再归档并提交 chore(openspec): archive slim-engineering-guardrails
- 归档后复跑门禁：pnpm run openspec:check + pnpm exec openspec validate --archived --no-interactive + pnpm run docs:check + pnpm run guardrails:check
