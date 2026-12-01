# AGENTS.md

日程管理系统 — Spring Boot 3.4 + React 19 + MySQL 8.0 + Taro 4.2 微信小程序 + `@daily-schedule/shared`。

## OpenSpec 工作流（强制）

使用 **OpenSpec CLI 1.15.0**（版本单源：根 `package.json` 精确锁定）进行 artifact-driven 开发；所有变更均走此流程，按影响选取三档 schema 并在 `proposal.md` 注明理由：

```
/opsx:new <name> → proposal → specs → design → test-plan → tasks → /opsx:apply → /opsx:verify → /opsx:archive
```

- **Schema 选型**：默认 `spec-driven-custom-standard`（proposal → specs → design → tasks）；纯单模块小改/工具链/文档用 `--schema spec-driven-custom-lite`（proposal → specs → tasks）；跨模块/新架构/迁移/安全性能/需红绿测试账本用 `--schema spec-driven-custom`（含 `test-plan.md`）。无行为变化变更（工具链/文档/纯重构）在 `.openspec.yaml` 设 `skip_specs: true`。
- **指令层权威**：撰写工件、执行 apply 与 archive 前，以 `openspec instructions <artifact|apply|archive> --change <name>` 的动态输出与 `openspec/config.yaml` 的 `operations.*.guidance` 为唯一指引；机制层位于入库目录 `.agents/skills/`（CLI 升级经 `pnpm exec openspec update` 重生成后提交，`.dsh/` 仅留存本机个人技能）。
- **归档与提交门禁**：
  - 触碰 `backend/`、`frontend/src/`、`apps/miniprogram/`、`packages/` 源码的变更，归档前执行 `/opsx:verify` 并确认 0 CRITICAL；纯工具链/文档/元数据变更以第 3 组全量验证 + `openspec:check` 等效替代并在归档条目注明依据。
  - 多人/PR 流在 PR 合并回 `main` 后归档；单人 `main` 流先提交功能变更，再用独立 commit（`chore(openspec): archive <name>`）归档，归档后复跑 `pnpm run openspec:check` 与 `pnpm run docs:check`（仅在用户明确要求时 `git push`）。

## 编排与协作纪律（软引导）

主会话定位为**项目经理（Orchestrator）**：专注与用户对齐需求、定稿 OpenSpec 工件、拆派任务与最终验收；过程性委派按实际体量弹性判断，质量红线交由下方机械门禁兜底。

- **日常单变更（默认主会话 + Subagent）**：
  - **调研**：跨 `>5` 个文件的代码库检索委托 `research` subagent，主会话只收结构化摘要。
  - **实施**：小改（`lite` / ≤5 文件）主会话直接落地；中大型变更（`standard` / `custom` / >5 文件）在 `tasks.md` 定稿后，由主会话拉起全新上下文的写权限 Subagent（Implementer）按 `openspec/changes/<name>/` 实施，主会话只收变更清单与阻塞项。
  - **验证**：全量验证（`pnpm run verify`、`mvn test`、Playwright E2E）、失败归因与 `/opsx:verify` 委托独立 Verifier（+ `browser`）subagent，只回传「通过数 + 失败用例 + 根因栈 / verify 结论」。
- **多 Agent 显式协同（仅当用户触发 `/swarm` 或 `/teamwork` 时生效）**：
  - **`/swarm`（并行交付）**：先单点定稿 OpenSpec 工件（涉接口则先落盘 `specs/openapi.yaml`），再按 `tasks.md` 拆不重叠目录给 `share` 工作区 Worker 并行编码；公共文件（`tasks.md`、`specs/openapi.yaml`、`docs/`、`AGENTS.md`）由单点维护，全部分支合并回主工作区后统一勾选 `tasks.md`、同步文档并执行 `/opsx:verify` 与全量门禁。
  - **`/teamwork`（多里程碑长周期）**：Phase 1 约定 **「1 个 Milestone = 1 个独立 OpenSpec change」**，每个里程碑闭环走完 `new change → apply → /opsx:verify → archive`，并将 `pnpm run openspec:check` 与 `pnpm run docs:check` 纳入里程碑 Auditor 签收项。
- **会话边界**：单个变更默认在同一主会话一气呵成；仅在每次 `/opsx:archive` 完成后提示用户可开启新会话启动下一任务（长对话排错超过 250K–300K 时提示可原地 `/compact`）。

## 分级验证与环境约定

本地提交前按变更影响面选跑静默命令（CI `.github/workflows/ci.yml` 负责全量五道阻断门禁兜底）：

| 变更影响面 | 本地必跑验证 |
|---|---|
| 仅 `frontend/` | `pnpm run ui:check` → `pnpm run verify:frontend`（涉及 Web 流程时加 `pnpm run test:e2e`，聚焦前端验证） |
| `backend/` 或 `specs/openapi.yaml` | `cd backend; mvn -s D:\self_maven_conf\settings.xml "-Dmaven.compiler.source=21" "-Dmaven.compiler.target=21" -q -B test`（单类加 `-Dtest=ClassName`）；改 OpenAPI 时复核 `frontend` SDK freshness（`pnpm --filter frontend run generate:api`） |
| `packages/shared/` 或 `apps/miniprogram/` | `pnpm run verify:miniprogram` 或全量 `pnpm run verify` |
| 文档 / OpenSpec / 工具链配置 | `pnpm run docs:check` + `pnpm run openspec:check` |

- **视觉基线**：`pnpm run test:visual` 仅在 UI/主题视觉改动时于本地执行，快照全量刷新用 `pnpm exec playwright test --grep '@visual' --update-snapshots=all`。
- **Windows PowerShell 5.1 & 本地环境**：用 `; if ($LASTEXITCODE -eq 0) { ... }` 串联命令；`"-D..."` 参数加双引号，`'@visual'` 加单引号；后端 dev 启动需本地 MySQL 8.0（服务 `MySQL80`，`root/123456`，库 `daily_schedule_dev` / `daily_schedule_test`；单元测试使用 H2 内存库 `application-test.yml`）；JDK 21 / Node 22。

## 架构硬约束（代码不可直接看出的约定）

- **API 契约单源**：修改端点优先改 `specs/openapi.yaml` → 同步 `specs/CHANGELOG.md`、`backend/pom.xml`、`frontend/package.json` 版本号；后端 Controller 必须实现生成的接口，`frontend/src/api/` 由 `@hey-api/openapi-ts` 全量覆写（自定义拦截与解包只放 `frontend/src/core/lib/`）。
- **前端边界**：所有 SDK 请求通过 `core/lib/unwrap.ts` 抛出后端错误；`core/lib/authInterceptor.ts` 负责 Bearer 注入、30s 预续签单飞锁与 401 登出；跨模块唯一通信通道为 `core/lib/eventBus.ts`（`modules/` 间保持零直接 import）；消费共享包用子路径 `@daily-schedule/shared/holiday` 与 `@daily-schedule/shared/pet`。
- **后端安全与隔离**：所有业务表包含 `user_id`，查询强制通过 `CurrentUserService` 过滤；SSE 鉴权唯一通道为 `dsa_sse_session` HttpOnly Cookie；微信小程序登录走 `POST /auth/wechat-login`，凭证经 `WECHAT_APP_ID` / `WECHAT_APP_SECRET` 环境变量注入。

## 文档指针与同步标准

按当前任务命中的分支按需查阅对应文档，并在每次变更交付前对涉及类别完成更新、对未触及类别明确给出「现有描述已核对仍准确」结论：

| 命中分支 / 变更类别 | 目标文档 |
|---|---|
| 文档总览与索引维护（增删 `docs/` 文档必更） | `docs/README.md` |
| 系统分层、模块通信、缓存/日志/PWA、测试规模 | `docs/architecture.md`（同步本文件测试基线） |
| **微信小程序页面实现**、TabBar、工程坑位 | `docs/miniprogram/overview.md` |
| API 端点、响应/错误契约、版本变更记录 | `docs/api/overview.md`、`specs/CHANGELOG.md` |
| 表结构、Flyway 迁移（V1–V10）、领域模型与状态机 | `docs/database/schema.md`、`docs/uml/README.md` |
| Web 前端组件/目录、23 套主题设计 token | `docs/frontend/component-catalog.md`、`frontend/src/core/styles/design-tokens.json`（+ `pnpm run ui:check`） |
| OpenSpec 三层职责、十项 CI 门禁、CLI 升级 SOP | `openspec/specs/openspec-conventions/spec.md` |
| 版本/功能对外说明、快速开始、阶段规划 | `README.md`、`docs/planning/execution-plan.md` |

完成标准：`pnpm run docs:check` 与 `pnpm run openspec:check` 均以退出码 `0` 通过。

## 当前版本：v3.5.1（2026-08-17）

测试基线：后端 47 类 361 用例（`<!-- DOCS-CHECK: backend-test-classes=47 -->`）+ 前端 59 文件 325 用例（`<!-- DOCS-CHECK: frontend-test-files=59 -->`）+ Playwright E2E 16 文件 76 用例（`<!-- DOCS-CHECK: e2e-files=16 -->`）+ 小程序 8 文件 86 用例（`<!-- DOCS-CHECK: miniprogram-test-files=8 -->`）+ 共享包 8 文件 117 用例（`<!-- DOCS-CHECK: shared-test-files=8 -->`）。

<!-- BEGIN engineering-guardrails -->
- Architecture & consistency index: [engineering-index.md](docs/ai-context/engineering-index.md)
- Run guardrails: `pnpm run guardrails:check` (Node/Monorepo) & `cd backend; mvn -s D:\self_maven_conf\settings.xml "-Dmaven.compiler.source=21" "-Dmaven.compiler.target=21" -q -B test` (Java ArchUnit/Repo); Self-test: `pnpm run guardrails:self-test`
- Boundaries: never disable checks, leak secrets, or widen CI permissions.
<!-- END engineering-guardrails -->
