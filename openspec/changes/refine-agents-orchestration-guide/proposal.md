# Proposal: refine-agents-orchestration-guide

## Why
[AGENTS.md](file:///d:/Project/daily-schedule/AGENTS.md) 此前要求中大型变更在 `tasks.md` 定稿后提醒用户手工新建会话窗口，打断单任务连续心流；同时未明确“主会话项目经理（Orchestrator）+ 按体量自动派发 Subagent + 显式 `/swarm` / `/teamwork` 与 OpenSpec 衔接”的分层协作规范，且仍残留部分与 `openspec instructions` / 环境配置 / `README.md` 重复的内容与否定句式。

## What Changes
- **重写「编排与协作纪律（软引导）」**：确立主会话作为项目经理（Orchestrator），明确过程编排为软引导、质量门禁由下方机械校验兜底；补充 `standard`/`custom`（>5 文件）中大型变更的 Implementer / Verifier Subagent 委派规则，以及 `/swarm`（公共文件单点维护、合并后统一验证）与 `/teamwork`（`1 Milestone = 1 OpenSpec change` + Auditor 纳入 `openspec:check` / `docs:check`）衔接约定；移除 `tasks.md` 定稿后催切窗口规则，改为仅在 `/opsx:archive` 后提醒可开新会话（长对话 >250K–300K 时原地 `/compact`）。
- **按 `/writing-for-agents` 剪枝与正向化重构**：
  - 删除 `AGENTS.md` 与 `openspec instructions specs` 重复的 `- **delta 规范**` 副本（单源化）；
  - 将「文档指针」与「同步完成检查」共置合并为单张映射表 + 二进制完成标准；
  - 精简与 `package.json`/`vitest`/`playwright` 重复的环境缓存及与 `README.md` 重复的能力覆盖长句；
  - 将核心约束改写为正向目标表达，同时保留全部 `openspec-check` 与 `docs-check` 守卫锚点（`OpenSpec CLI 1.15.0`、Artifact 序列、`当前版本：v3.5.1` 及前端 `325` 用例等 `DOCS-CHECK` marker）。
- **Schema 选择**：选用 `spec-driven-custom-lite` 并设 `skip_specs: true`。本变更为纯 `AGENTS.md` 协作规范文档重构，不改变任何业务代码、API 契约或数据库结构。

## Capabilities

### New Capabilities
<!-- skip_specs: true — 纯工作流文档优化，无新增产品能力 -->

### Modified Capabilities
<!-- skip_specs: true — 无现有产品规格行为变更 -->

## API Contract Impact
无影响：不修改 `specs/openapi.yaml` 及前后端生成代码。

## DDD Layer Impact
无影响：不修改 `backend/` 任何源码。

## Database Impact
无需：不涉及数据库表结构或 Flyway 迁移。

## Impact
- **文档**：`AGENTS.md`
- **门禁兼容**：保持 `pnpm run docs:check` 与 `pnpm run openspec:check`（十项检查）全绿。
