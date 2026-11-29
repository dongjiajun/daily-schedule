# 微信小程序技术概览（`apps/miniprogram`）

> 归属：`apps/miniprogram`（Taro 4.2.1 微信小程序）与 `@daily-schedule/shared` 跨端复用约定。Web 前端见 [../frontend/component-catalog.md](../frontend/component-catalog.md)，宏观进度见 [../planning/phase2-execution-plan.md](../planning/phase2-execution-plan.md)。

## 技术栈与跨端共享

| 维度 | 选型与约束 |
|------|------------|
| 框架与 UI | Taro 4.2.1 + React 18.3.1（Taro/NutUI 共同 peer）+ NutUI React Taro `4.0.0-beta.5` |
| 样式与编译 | Webpack 5 + Sass（`designWidth: 750`，输出目录 `dist/`） |
| 跨端共享包 | 直接子路径导入 `@daily-schedule/shared/holiday`（节日引擎）与 `@daily-schedule/shared/pet`（游走引擎） |
| 测试与校验 | Vitest 4.1（纯逻辑单测）+ ESLint 10 + `tsc --noEmit` |

## TabBar 与页面入口

`apps/miniprogram/src/app.config.ts` 定义 5 个 TabBar 入口（按序号）：

| 序号 | 页面路径 | 名称 | 能力与状态 |
|------|----------|------|------------|
| 1 | `pages/index/index` | 首页 | 登录态骨架（用户名/重试）+ NutUI 按需引入与 `@daily-schedule/shared` 复用验证 |
| 2 | `pages/calendar/index` | 日历 | 月视图只读（42 格网格、切月导航、选中日事件列表，复用 `GET /events`） |
| 3 | `pages/todo/index` | 任务 | 三组分组（待办/进行中/已完成，组内 `sortOrder` 升序）+ ActionSheet 移列 + 新建弹层 + 删除确认 |
| 4 | `pages/pet/index` | 宠物 | 游走动效 + 状态面板 + 喂食/玩耍 + 无宠物创建引导（404 视为业务态） |
| 5 | `pages/profile/index` | 我的 | 占位页（待后续变更交付） |

## 模块级目录分层

| 路径 | 职责 |
|------|------|
| `config/` | Taro 编译配置（`index.ts`、`prod.ts`） |
| `src/app.ts` / `src/app.config.ts` | 应用入口（`useLaunch`）与路由 / TabBar 配置 |
| `src/lib/` | `config.ts`（`API_BASE_URL` 单源）、`auth.ts`（`Taro.login` → `POST /auth/wechat-login`）、`api.ts`（Bearer 注入与 401 清态）、`events.ts`、`tasks.ts`、`pet.ts`、`calendar-date.ts` |
| `src/components/` | 按业务域分包：`calendar/`（`MonthGrid`、`EventDayList`）、`todo/`（`TaskList`、`TaskItem`、`TaskFormPopup`）、`pet/`（`PetAvatar`、`PetStatus`、`PetInteractBar`、`PetCreateForm`） |
| `src/pages/` | 5 个 TabBar 页面（均须各自导入 `./index.scss`） |
| `src/__tests__/` | Vitest 纯逻辑测试 |

## 微信登录与本地调试

- **登录流程**：页面优先恢复本地 Storage 会话，缺失或 401 时触发 `Taro.login` 获取 `code` 并调用 `POST /auth/wechat-login` 换取 JWT；日历/任务/宠物页均支持 401 静默重登与请求重放（当前无主动预续签）。
- **AppID 与域名**：`apps/miniprogram/project.config.json` 已配置真实 AppID（`wx5e08cd97d50b9d56`）及 `miniprogramRoot: "dist/"`。本地调试时后端需注入 `WECHAT_APP_ID` / `WECHAT_APP_SECRET` 环境变量，微信开发者工具勾选「不校验合法域名」（默认指向 `http://localhost:8080`）。

## 实现细节与工程坑位备忘

| 主题 | 约束 / 已知坑位（必须遵守） |
|------|------------------------------|
| **NutUI wxss `var()` 红错** | NutUI 部分组件预编译 CSS 含 `calc(...*var(--nut-scale-f, 1))`，微信 WXSS 不支持 `var()`。仅按需导入（如 Button）并引入编译后 `style/css`；**禁止引入 NutUI Popup/Input/Textarea/ActionSheet/DatePicker**（`TaskFormPopup` 与 `PetCreateForm` 均采用 Taro 原生控件自绘）。引入任何新 NutUI 组件后必须检查产物中无 `var(` |
| **页面样式不可缺省** | 无 `import './index.scss'` 的页面 Webpack 不产出页面 `.wxss`，微信 WebView 会报 404「WXSS 文件加载失败」。每个页面必须保留独立 `.scss` 并显式导入 |
| **Taro 组件导出名大小写** | 以 `@tarojs/components` 类型为准（如 `Textarea` 而非 `TextArea`），写错时 `tsc` 与 `build` 均可能放行但运行时崩溃；改写表单组件后须验证渲染路径 |
| **SVG 与坐标系差异** | 微信 `<Image>` 不支持内联 SVG，宠物形象采用 Emoji（🐱/🐕）+ 色圆底 + CSS 弹跳（不复用 Web 端 `SvgAvatar`）；游走区复用 `@daily-schedule/shared/pet`，交互坐标全程使用 `px`（静态样式用 `rpx`），并在页面隐藏/卸载时双路清理定时器 |
| **日期字符串与状态同步** | `calendar-date.ts` 与任务 `dueDate` 严格采用 `YYYY-MM-DD` 字符串切片/比较（不直接 `new Date` 后端字符串）；任务与宠物写操作采用服务端确认值回填 + `refetch` 对账 |

## 构建、验证与测试基线

```powershell
pnpm --filter @daily-schedule/miniprogram run dev      # 监听编译 → dist/
pnpm --filter @daily-schedule/miniprogram run verify   # lint + typecheck + test + build
```

- **小程序测试**：8 个测试文件，86 条 Vitest 用例（<!-- DOCS-CHECK: miniprogram-test-files=8 -->）
- **跨端共享包（`@daily-schedule/shared`）**：8 个测试文件，117 条 Vitest 用例（<!-- DOCS-CHECK: shared-test-files=8 -->）
