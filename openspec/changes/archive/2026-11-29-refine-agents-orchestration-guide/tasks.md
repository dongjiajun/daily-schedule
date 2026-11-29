# Tasks: refine-agents-orchestration-guide

## 1. 实施
- [x] 1.1 按 `/writing-for-agents` 重构 `AGENTS.md`：以「编排与协作纪律（软引导）」替换原「上下文与会话纪律」，明确主会话 PM 编排、Subagent 分流及 `/swarm` / `/teamwork` 与 OpenSpec 衔接，取消 `tasks.md` 后切会话提示
- [x] 1.2 删除重复的 delta 规范行、合并文档指针与同步检查表、精简环境配置缓存与能力覆盖冗余句、正向化核心硬约束措辞，并保留全部 `openspec-check` / `docs-check` 守卫锚点

## 2. 文档同步
- [x] 2.1 `docs/frontend/component-catalog.md` — 未触及前端 UI 组件，现有描述已核对仍准确
- [x] 2.2 `docs/database/schema.md` + `docs/uml/README.md` — 未触及表结构与领域模型，现有描述已核对仍准确
- [x] 2.3 `docs/api/overview.md` — 未触及 API 端点与契约，现有描述已核对仍准确
- [x] 2.4 `docs/architecture.md` + `AGENTS.md` — `AGENTS.md` 已在 1.1–1.2 完成迭代；`docs/architecture.md` 现有描述已核对仍准确
- [x] 2.5 `README.md` — 未变更版本与对外功能清单，现有描述已核对仍准确
- [x] 2.6 运行 `pnpm run docs:check` — 文档与版本一致性检查通过
- [x] 2.7 运行 `pnpm run openspec:check` — OpenSpec 十项一致性检查通过

## 3. 全量验证
- [x] 3.1 核对重构后 `AGENTS.md` 字节数与行数，确认 `pnpm run docs:check` 与 `pnpm run openspec:check` 均以退出码 0 通过（纯文档变更，未触碰 `backend/`、`frontend/src/`、`apps/miniprogram/`、`packages/` 源码，跳过代码构建与 E2E）

## Workflow follow-up
- 纯文档优化变更（零源码修改），按 `openspec-conventions` 以第 3 组验证 + `pnpm run openspec:check`（含 `validate --archived`）等效替代 `/opsx:verify`
- 经用户确认后执行 `/opsx:archive` 归档变更并独立 commit
- 归档后复跑 `pnpm run openspec:check` 与 `pnpm run docs:check`
