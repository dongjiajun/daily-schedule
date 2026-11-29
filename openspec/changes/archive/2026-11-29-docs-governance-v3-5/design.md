# Design: docs-governance-v3-5

## Context

`docs/` 现有 8 份 Markdown 文档（1,811 行）与 `docs/diagrams/`（64 个文件、9.46 MB）。实测审计发现：
1. **结构失衡**：缺乏 `docs/README.md` 总索引；微信小程序参考与坑位备忘嵌在 `docs/frontend/component-catalog.md` 的三级标题中；`docs/database/schema.md` 将 `## 迁移历史` 插在表结构中间；`docs/uml/README.md` 与 `docs/architecture.md` 在时序图与图表索引上重复；`docs/diagrams/` 存在 4.87 MB 无重建流水线的自包含 HTML 与 4.11 MB 本地未跟踪 `.visual-check.*` 文件。
2. **语言冗余与代码失真**：虽 `pnpm run docs:check` 全绿，但实测约 30 处漂移（如 `SecurityConfig` 白名单范围、小程序 TabBar 索引、E2E 用例总数、`EventFilter` 字段、`pet_rewards` 缺失 ER、`execution-plan.md` 停留在 v3.1/Phase 2 规划中等），同时存在多处魔法常量倾倒与跨文档复制粘贴。

约束：`docs/planning/phase2-execution-plan.md` 受 `phase2-execution-planning` spec 约束（16 项任务名与 `phase2-changes=5` marker 在全量完成前不得变更）；本轮不修改业务源码与 `specs/openapi.yaml`。

## Goals / Non-Goals

**Goals:**
- 建立清晰的单源职责边界：`docs/README.md`（总索引）+ `architecture.md`（系统全局）+ `api/overview.md`（API 概览）+ `database/schema.md`（数据库与迁移）+ `uml/README.md`（领域模型与状态机）+ `frontend/component-catalog.md`（Web 前端）+ `miniprogram/overview.md`（微信小程序）+ `planning/`（宏观路线、Phase 2 清单、技术债）。
- 全量消除已核实的约 30 处文档-代码失真，清除 4.87 MB 入库 HTML 图表与 4.11 MB 本地残留。
- 用零依赖升级的 `scripts/docs-check.mjs`（断链检查 + 索引覆盖 + 4 个新计数）防止后续回归。

**Non-Goals:**
- 不修改 `backend/`、`frontend/src/`、`apps/miniprogram/src/`、`packages/shared/src/` 业务代码。
- 不修改 `specs/openapi.yaml` 或 `specs/CHANGELOG.md`（既有 2 处契约-后端实现偏差仅登记至 `docs/planning/tech-debt-backlog.md`）。

## Decisions

### Decision 1: 全面迁移至 Markdown 内嵌 Mermaid，移除 `docs/diagrams/`
- **选择**：删除 `docs/diagrams/` 全部 64 个文件并清理 `.gitignore` 中 Archify 忽略段，全部架构/流程/ER/领域模型/状态机图统一采用 Markdown 内嵌 Mermaid（含特殊字符标签加双引号）。
- **理由**：仓库与本地均无 Archify 重建流水线，4/8 张既有图表已严重漂移；640 KB 单体 HTML 不可 diff、不可检索，Mermaid 原生随代码 PR 评审并受 GitHub/IDE 渲染支持。
- **备选方案**：保留 HTML 并手动修补 `_drafts/*.json` 与 HTML 文案。否决原因：双份维护成本高且无 CI 新鲜度校验手段，极易再次漂移。

### Decision 2: 新增 `docs/README.md` 与 `docs/miniprogram/overview.md`，保留并收口 `docs/uml/README.md`
- **选择**：新增 `docs/README.md` 作为全目录唯一入口；将小程序文档从 `component-catalog.md` 拆出至 `docs/miniprogram/overview.md`；保留 `docs/uml/README.md` 但移除重复时序图与 Archify 表，聚焦领域模型类图与核心状态机。
- **理由**：在最小化外部 spec 破坏半径的前提下解决入口缺失与 Web/小程序混杂问题，同时消除 `uml/` 与 `architecture.md` 之间的时序重复。
- **备选方案**：撤销 `docs/uml/` 并将所有单文件子目录扁平化。否决原因：扰动大量既有相对路径及规划引用，收益不及稳健分责方案。

### Decision 3: 高信号「边界 + 清单」精炼风格
- **选择**：以模块/目录分层表与架构不变量替代易漏列的逐文件目录树，裁剪 `RoamingPet` 内部动画常量墙、10 项 OpenSpec CI 内联背诵与 `v3.x` 流水账标题；同一事实仅在归属文档单源存放，其余文档仅放相对链接。
- **理由**：逐文件树与魔法常量极易在普通开发中过期，单源 + 相对链接配合断链门禁可长期维持准确度。
- **备选方案**：保留逐文件目录树并逐个补齐。否决原因：维护噪声大，且在缺乏 AST 树校验的情况下很快再次漏列。

### Decision 4: 契约-实现偏差按当前运行代码如实记录并入债单
- **选择**：`docs/api/overview.md` 如实描述后端当前运行行为（`POST /pets/me/interact` 默认取 `id=1` 小鱼干且固定 `quantity=1`；`POST /auth/refresh` 同步签发 `dsa_sse_session` Cookie），并将两处与 `specs/openapi.yaml` 的偏差登记到 `docs/planning/tech-debt-backlog.md`。
- **理由**：遵守「本轮不动业务代码与 OpenAPI」边界，同时避免 API 文档误导调用方。
- **备选方案**：在 `overview.md` 中照搬 OpenAPI 字面描述而掩盖后端实际行为。否决原因：会让阅读文档的前端/小程序开发者踩坑。

### Decision 5: 重写 `docs/planning/execution-plan.md` 为精炼当前真值版
- **选择**：保留 `当前实际版本: **v3.5.1**`、`v4.0/v4.5/v5.0` 内部规划代号声明及 `关键架构决策 2` 锚点，将已完成 Phase 0/1 压缩为里程碑摘要，更新定位表与架构决策至 `v3.5.1` 现状，Phase 2 标记为执行中并链向 `phase2-execution-plan.md`。
- **理由**：既有文本停留在 v3.1 且混杂虚构端点与错误 Flyway 版本号，局部修补不如重写清晰可信。
- **备选方案**：保留原 Phase 0/1 冗长逐项列表仅改数字。否决原因：大量已完成细节与现行 `architecture.md` 重复。

### Decision 6: 零依赖增强 `scripts/docs-check.mjs`
- **选择**：在 `docs-check.mjs` 中剥离 Markdown 链接目标后再执行反向端点检查，新增 `checkLinks()`（相对链接断链检测，忽略代码块/行内代码/外链/纯锚点）、`checkDocsIndex()`（`docs/README.md` 索引覆盖检测）与 4 个计数器（`miniprogram-test-files`、`shared-test-files`、`flyway-migrations`、`holiday-effects`），并扩展 `--self-test`。
- **理由**：单源 + 相对链接治理模式的核心退化风险是断链与孤儿文档，纯 Node.js 零依赖静态检查可在毫秒级阻断退化。
- **备选方案**：引入第三方 Markdown linter 或 Mermaid CLI。否决原因：增加仓库依赖与 CI 复杂度，当前范围无需引入。

## DDD Layer Design

### 领域层 (domain/)
不适用（纯文档与校验脚本变更，不涉及后端领域层代码）。

### 基础设施层 (infrastructure/)
不适用（不涉及后端基础设施层代码）。

### 应用层 (application/)
不适用（不涉及后端应用层代码）。

### API 层 (api/)
不适用（不涉及后端 Controller/Assembler 代码）。

### 前端 (frontend/src/)
不适用（不涉及前端或小程序业务源码）。

## API Design
不适用（不修改 `specs/openapi.yaml`；仅修正 `docs/api/overview.md` 描述）。

## Database Design
不适用（不新增 Flyway 迁移；仅修复 `docs/database/schema.md` 结构与表说明）。

## Risks / Trade-offs
- **相对链接改造触发 `docs/api/overview.md` 反向端点误报** → 在 `scripts/docs-check.mjs` 的 `checkEndpoints()` 中先剥离 Markdown 链接目标再做路径扫描，确保 0 WARNING。
- **新增计数 marker 重复出现触发 WARNING** → 每个文件内每个 `DOCS-CHECK` key 只放置一次，并通过 `pnpm run docs:check` 全量验证。
- **`doc-sync-workflow` delta spec 超过 500 字符限制** → 将计数器与文件名枚举放入 Scenario，需求正文控制在 350 字符以内，并通过 `openspec validate --strict` 校验。

## Review Checklist
- [x] 失败路径是否覆盖？（`docs-check.mjs` 对断链、孤儿文档、计数偏差均非零退出并由 `--self-test` 覆盖正负例）
- [x] 回滚/降级方案是什么？（纯文档与单脚本变更，可通过 `git revert` 整体安全回退，无数据库或线上状态副作用）
- [x] 契约/DB 兼容性影响？（零 OpenAPI 契约与 DB schema 变更；既有的 2 处契约-后端偏差已在 backlog 留痕）

## Migration Plan
1. 先清理 `docs/diagrams/` 与 `.gitignore`，落地全部 `docs/` 文档与外围指针（`README.md`、`AGENTS.md`、三档 schema 模板）。
2. 同步升级 `scripts/docs-check.mjs` 并运行 `--self-test`、`pnpm run docs:check` 与 `pnpm run openspec:check`。
3. 归档时由 `/opsx:archive` 自动同步 `doc-sync-workflow` 主 spec。

## Open Questions
无（Q1–Q8 均已通过 `/grill-me` 访谈与用户对齐确认）。
