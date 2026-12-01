# 文档中心（Documentation Index）

`docs/` 仅保存反映当前代码状态的参考文档与活跃规划清单；一次性验收报告、历史评审与已完成变更产物统一归档于 [openspec/changes/archive](../openspec/changes/archive)。

## 现行技术参考

| 文档 | 唯一职责边界 |
|------|--------------|
| [architecture.md](architecture.md) | 系统全局分层、鉴权/SSE/缓存/宠物架构、Monorepo 结构、测试规模与 CI 门禁（含 Mermaid 架构与时序图） |
| [api/overview.md](api/overview.md) | REST/SSE 端点概览、鉴权/Cookie 约定、错误码与请求示例（契约真相源见 [specs/openapi.yaml](../specs/openapi.yaml)） |
| [database/schema.md](database/schema.md) | 11 张业务表结构、约束/索引、Mermaid ER 图与 Flyway V1–V10 迁移历史 |
| [uml/README.md](uml/README.md) | 后端领域模型类图与日程/宠物核心状态机（Mermaid） |
| [frontend/component-catalog.md](frontend/component-catalog.md) | Web 前端组件挂载树、模块目录分层、Zustand/React Query 状态、Hooks、主题与 SDK 生成 |
| [miniprogram/overview.md](miniprogram/overview.md) | 微信小程序架构、TabBar 5 入口、微信登录、页面特性、跨端共享与工程坑位备忘 |

## 规划与技术债

| 文档 | 用途与生命周期 |
|------|----------------|
| [planning/execution-plan.md](planning/execution-plan.md) | 宏观产品路线图与关键架构决策（Phase 0/1 摘要 + Phase 2/3+ 演进方向） |
| [planning/phase2-execution-plan.md](planning/phase2-execution-plan.md) | Phase 2 执行级 16 项里程碑任务清单（与 `docs-check` 联动防呆，全部完成后移除） |
| [planning/tech-debt-backlog.md](planning/tech-debt-backlog.md) | 跨端待处理技术债与已知契约-实现偏差清单（按需转为 OpenSpec 变更消费） |

## 仓库入口与契约真相源

- [项目首页 README](../README.md) — 本地启动、环境前提、快速开始
- [AI 协作约定 AGENTS.md](../AGENTS.md) — OpenSpec 工作流、编排纪律与硬约束
- [OpenAPI 契约](../specs/openapi.yaml) & [契约变更日志](../specs/CHANGELOG.md) — 接口定义唯一真相源
- [受检工程索引与标杆链路 engineering-index.md](ai-context/engineering-index.md) — 机器校验的架构索引、Golden Path 与跨端护栏入口 <!-- [engineering-guardrails] -->

## 维护与校验规范

- **单源与链接**：同一事实仅在归属文档单源存放，其余文档使用相对 Markdown 链接引用；所有系统/ER/领域/状态机图使用 Markdown 内嵌 Mermaid。
- **自动校验**：修改文档或完成变更后运行 `pnpm run docs:check`（校验版本、端点覆盖、结构计数、`docs/` 相对链接有效性及本索引覆盖率）。
