# refine-agents-orchestration-guide

结合 `/writing-for-agents` 原则迭代重构 `AGENTS.md`：以「编排与协作纪律（软引导）」确立主会话项目经理（Orchestrator）角色与过程委派弹性（日常 `research` / Implementer / Verifier Subagent 分流、`/swarm` 并行交付公共文件单点维护规则、`/teamwork`「1 Milestone = 1 OpenSpec change」+ Auditor 纳入两项 check 规则），移除 `tasks.md` 后催切窗口提示（改为仅在 `/opsx:archive` 后提醒开新会话）；剪除与 `openspec instructions specs` 重复的 delta 规范、合并文档指针与同步标准表、去除配置缓存与能力覆盖冗余句、正向化核心硬约束表达，将 `AGENTS.md` 稳定在 `7,895` bytes（`69` 行）并完整保留全部守卫锚点。

## 归档记录（2026-11-29）

- **verify 等效结论**：`spec-driven-custom-lite`（`skip_specs: true`）纯文档重构变更（零源码/API/DB 改动），`tasks.md` `10/10` 全部勾选；按 `openspec-conventions` 以第 3 组验证 + `pnpm run openspec:check`（含 `validate --archived`）等效替代 `/opsx:verify`（对应提交 `a909294`）。
- **门禁结果**：`pnpm run docs:check`（`0` 失败/`0` 警告）与归档后复跑的 `pnpm run openspec:check`（十项检查全绿，含 86 份归档变更校验）全部通过。
- **delta 同步**：`skip_specs: true`（无主 spec 变更，主 spec 保持 `72` 份）。
