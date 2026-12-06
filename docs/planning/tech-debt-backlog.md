# 技术债与延后清单（Backlog）

> **创建**: 2026-08-15  
> **最近核对**: 2026-11-29（完成 `docs/` 全量治理与契约-代码对账）  
> **用途**: 登记待处理技术债与已知偏差。开工时从表内选题转为 OpenSpec 变更（`/openspec-new-change`），完成后删除对应条目。  
> **优先级约定**: `P1` 高危/高感知，`P2` 常规债，`P3` 低垂果实或可选优化

---

## 后端模块组织

| # | 优先级 | 问题 | 位置 |
|---|--------|------|------|
| O5 | P2 | 抽 `JwtPort` / `CurrentUserPort`——应用层直接依赖 `infrastructure.security` | `AuthApplicationService.java:9,39`、`PetApplicationService.java:6,20`、`TodoApplicationService.java:7,19` |
| O6 | P2 | 授权模式统一——Controller 传 `userId` 与 Service 内取 `CurrentUser` 两套并存 | `EventController` vs `PetController` / `TodoController` |
| O7 | P2 | partial update 样板 4 处重复 | `Event.java:57-69`、`TodoApplicationService.java:58-82`、`CategoryApplicationService.java:51-62`、`TagApplicationService.java:51-61` |
| — | P2 | 测试盲区：`domain/category` + `domain/tag` 零单元测试 | `backend/src/test/java/.../domain/` |
| O11 | P3 | `TaskDomainService.assignSortOrderForMove` 死代码与排序双轨 | `TaskDomainService.java:25-29` |
| O13 | P3 | `PetDomainService` 使用 `@Component` + `@Value` 注入配置，偏离纯 POJO 约定 | `PetDomainService.java:12-28` |
| P14-P19 | P3 | 内嵌 record/异常、魔法数组、跨包常量与方言 SQL 零星清理 | 后端各模块 |

## 契约与实现偏差（2026-11-29 对账发现）

| # | 优先级 | 偏差描述 | 位置 |
|---|--------|----------|------|
| C1 | P2 | `POST /pets/me/interact`：OpenAPI 声明缺省 `itemId` 选最便宜食物并接收 `quantity`；后端实际按 `id ASC` 取首个 `FOOD`（10 币 `小鱼干` 而非 5 币 `玩具球`）且 `PetController` 未透传 `quantity`（固定 `1`） | `specs/openapi.yaml:1180`、`PetApplicationService.java:86-94`、`PetController.java:59-64` |
| C2 | P2 | `POST /auth/refresh`：后端 `AuthController` 已签发 `dsa_sse_session` Cookie，但 OpenAPI `/auth/refresh` 响应尚未声明 `Set-Cookie` header | `AuthController.java:82`、`specs/openapi.yaml:141` |

## 可观测性

| # | 优先级 | 问题 | 备注 |
|---|--------|------|------|
| D | P3 | Prometheus + Grafana 指标可视化 | 单机阶段暂不上，多实例或需大盘时引入 |

## Web 前端 UX

| # | 优先级 | 问题 | 位置 |
|---|--------|------|------|
| P13 | P2 | 事件编辑居中 Modal 打断上下文 → 右侧 Sheet 抽屉（需补 shadcn `sheet` 组件） | `EventModal.tsx` |
| P14 | P2 | 日历拖拽改期 / 拉伸时长无撤销 → sonner action undo（对齐任务删除撤销） | `CalendarView.tsx:175-194` |
| P16 | P3 | `core/components/ui/` 缺 `dropdown-menu` / `sheet` / `alert-dialog` | `core/components/ui/` |
| 美化 | P3 | 任务移列 `popLayout` 动画、日历拖拽 ghost 定制（`.rbc-addons-dnd-*`）、事件完成微反馈、主题切换平滑过渡、宠物 emoji→lucide | `RoamingPet.tsx`、`PetMenu.tsx`、`PetPage.tsx`、`FoodActionList.tsx` |

## 宠物系统

| # | 优先级 | 问题 | 备注 |
|---|--------|------|------|
| #10 | P1 | 多宠物同屏——`pets.user_id UNIQUE` 需改为一对多迁移 | 并入 Phase 2 M2.4 |
| #9 | P2 | 互动深度扩展 | — |
| #4 | P2 | 随机个性参数 | — |
| #7 | P2 | 移动端适配优化 | — |
| #8 | P2 | 音效系统 | — |
| #12 | P3 | 进化阶段状态机 | 并入 Phase 2 M2.4（前置分层已完成） |
| #5 | P3 | 情绪与数值脱节（`hungry` 表情无触发源） | 暂观察 |
| #6 | P3 | 格内 rAF 每帧 `setPosition` 触发 React 渲染 → `useMotionValue` 直写 | `RoamingPet.tsx:421-422` |

## 历史变更遗留

| 来源变更 | 遗留 |
|---------|------|
| `fix-todo-tags` | ① `TaskForm` 缺标签选择 UI（待 `task-tag-picker`）；② 更新接口 `tagIds=[]` 无法表达清空全部标签（DTO 限制） |
| `pet-economy-loop` | ① 逾期惩罚未做（需 sweep 调度器）；② 删除 `DONE` 任务后撤销生成新 `taskId` 可再领奖（M2.4 调参处理） |
| `backend-observability` | `docker-compose.yml` healthcheck 与 `backend/Dockerfile` `curl` 已就位，待真机部署实测 |

## 微信小程序（Phase 2）

| # | 优先级 | 问题 | 备注 |
|---|--------|------|------|
| MP1 | P3 | 小程序首页 bundle 339 KiB（>244 KiB webpack 建议线，Taro+React 固有开销，NutUI 已按需） | 页面增多后考虑分包 |
| MP2 | P3 | 缺 Taro 组件渲染级测试（当前仅 Vitest 纯逻辑） | 评估 `@tarojs/test-utils-react` |
| MP3 | P3 | 宠物移动手感：游走视觉体验调优（2026-08-24 smoke 反馈） | 排查节奏常量与 `transition` 匹配及真机 `setData` 节流 |

## 已知未修复 Bug

暂无（原镜像气泡问题已在 `RoamingPet.tsx` 修复并由 `RoamingPet.test.tsx` 守护）。

---

## 消费方式

1. 选题后执行 `/openspec-new-change <kebab-case-name>` 走标准 OpenSpec 流程。
2. 完成后从本文件移除对应条目。
3. 本文件不参与 `docs-check` 计数，仅作为任务源而非进度看板（进度跟踪见 [phase2-execution-plan.md](phase2-execution-plan.md)）。
