# 技术债与延后清单（Backlog）

> **创建**: 2026-08-15（打磨期收官后，从已删除的 TEMP-phase2-polish-plan.md 落盘）
> **最近核对**: 2026-11-29（结合 11 月打磨/清理变更与 `frontend-a11y-and-backlog-cleanup` 全面对账）
> **来源**: 2026-08-13 四线深度调查（backend-structure / backend-observability / frontend-ux / pet-deep-dive）+ 打磨期 8 变更归档时的遗留记录
> **用途**: 防丢失。未来开工时从这里取任务 → 转成 OpenSpec 变更（`/opsx:new`）。已处理的条目删除，新发现的追加。
> **优先级约定**: P1 高危/高感知，P2 常规债，P3 低垂果实或可选优化

---

## 线1 后端模块组织

| # | 优先级 | 问题 | 位置 |
|---|--------|------|------|
| O5 | P2 | 抽 JwtPort/CurrentUserPort——应用层注入 infrastructure.security 依赖 | `AuthApplicationService.java:9,39`、`PetApplicationService.java:6,20`、`TodoApplicationService.java:7,19` |
| O6 | P2 | 授权模式统一——controller 传 userId 与 service 内取 CurrentUser 两套并存 | `EventController` vs `PetController` / `TodoController` 风格差异 |
| O7 | P2 | partial update 样板 4 处重复 | `Event.java:57-69`、`TodoApplicationService.java:58-82`、`CategoryApplicationService.java:51-62`、`TagApplicationService.java:51-61` |
| O11 | P3 | `TaskDomainService.assignSortOrderForMove` 死代码；moveTask 排序双轨 | `TaskDomainService.java:25-29` |
| O13 | P3 | `PetDomainService` @Component + @Value 注入衰减配置，违背纯 POJO 声明 | `PetDomainService.java:12-28` |
| P14-P19 | P3 | misc：内嵌 record、异常内嵌类、魔法数组、跨包常量、方言 SQL | 详见线1调查报告 |
| — | P2 | 测试盲区：domain/category + domain/tag 零测试 | `src/test/java/.../domain/` |

## 线2 可观测性

| # | 优先级 | 问题 |
|---|--------|------|
| D | P3（按需） | Prometheus + Grafana 指标可视化——单机够用不上，多实例或需指标大盘时再上 |

## 线3 前端 UX

| # | 优先级 | 问题 | 位置 |
|---|--------|------|------|
| P13 | P2 | 事件编辑居中 modal 打断上下文 → 右侧 Sheet 抽屉（需新 shadcn sheet 组件） | `EventModal.tsx` |
| P14 | P2 | 日历拖拽改期 / 调整时长无撤销 → sonner action undo（任务删除撤销已实现） | `CalendarView.tsx:175-194` |
| P16 | P3 | `core/components/ui/` 缺 `dropdown-menu` / `sheet` / `alert-dialog` 组件（`tooltip`/`badge`/`card`/`skeleton` 已补齐） | `core/components/ui/` |
| 美化 | P3 | 任务移列 popLayout 动画、日历拖拽 ghost 定制（`.rbc-addons-dnd-*`）、事件完成微反馈、主题切换平滑过渡、宠物 emoji→lucide（统一骨架屏已完成） | `RoamingPet.tsx:860,869`、`PetMenu.tsx:50,55`、`PetPage.tsx`、`FoodActionList.tsx` |

## 线4 宠物系统

| # | 优先级 | 问题 | 备注 |
|---|--------|------|------|
| #10 | 高 | 多宠物同屏——`pets.user_id UNIQUE` 需改一对多迁移 | **并入 M2.4** |
| #12 | M2.4 | 进化阶段 | 并入 M2.4，依赖 #2 分层（已完成 ✓） |
| #9 | 中高 | 互动深度 | |
| #4 | 中 | 随机个性参数 | |
| #7 | 中 | 移动端适配 | |
| #8 | 中 | 音效系统 | |
| #5 | 记录 | 情绪与数值脱节（hungry 表情无触发源，死代码入口） | 暂不修 |
| #6 | 低 | 格内 rAF 每帧 setPosition 触发 React 渲染 → useMotionValue 直写 | `RoamingPet.tsx:420-422` |

## 变更遗留（打磨期归档时记录）

| 来源变更 | 遗留 |
|---------|------|
| fix-todo-tags | ① TaskForm 无标签选择 UI → 未来 `task-tag-picker` 变更；② 更新接口 tagIds=[] 无法表达"清空全部标签"（DTO 限制，需 openapi-generator `containerDefaultToNull` 或专用清空语义） |
| pet-economy-loop | ① 逾期惩罚未做（需 sweep 调度器）；② 删除 DONE 任务后撤销（新 taskId）可再领奖——已知局限，M2.4 调参时处理 |
| backend-observability | `docker-compose.yml` healthcheck 已配置且 `backend/Dockerfile` 已安装 `curl`，仅待首次部署时实测真机 Docker |

## 小程序（Phase 2 起步，2026-08-16 miniprogram-foundation 交付）

| # | 优先级 | 问题 | 备注 |
|---|--------|------|------|
| MP1 | P3 | miniprogram bundle 体积：首页 339 KiB（>244 KiB 警告线，React 18 + Taro runtime 固有开销，NutUI 已组件级按需引入） | 页面增多后考虑分包；244 KiB 为 webpack 建议线，小程序真机上传另有压缩 |
| MP2 | P3 | 小程序渲染级测试缺失（vitest 纯逻辑测试已就位，Taro 组件渲染测试无） | 评估 `@tarojs/test-utils-react` |
| MP3 | P3 | miniprogram-pet 宠物移动手感：游走视觉体验「有点问题」（用户 2026-08-24 smoke 反馈，未定具体根因）——候选：① `randomMoveDuration`/`randomWanderInterval` 节奏常量与 `transition: left/top 0.8s` 时长匹配不佳（早期版本曾因签名误用传入 config 对象致 NaN 狂转，已修复）；② wandering 目标跳迁的 discrete 移动感 vs Web 端连续动画；③ 真机 setData 节流 | 排查方向：真机/工具对照 + 节奏常量调优（MP 下个变更或独立 polish） |

## 已知 Bug（待修复）

暂无已知未修复 Bug（原「镜像气泡 bug」已在 `RoamingPet.tsx` 中将 `<PetBubble />` 置于翻转容器外并由 `RoamingPet.test.tsx` 守护）。

---

## 消费方式

1. 从表里选一项 → `/opsx:new <kebab-case-name>` 走标准 OpenSpec 流程
2. 完成后从本文件删除对应行，并视需要在归档时更新本文件
3. 本文件不参与 docs-check 计数器；是任务源而非进度跟踪（进度跟踪用 phase2-execution-plan.md）
