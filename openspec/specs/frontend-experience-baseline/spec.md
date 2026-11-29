# Frontend Experience Baseline（前端体验基线）

## Purpose
定义全站前端体验的基线规范——弹层过渡动画、主题 token 使用、文档语言声明与减弱动态偏好，保证视觉一致性与可访问性。

## Requirements

### Requirement: 弹层过渡动画
Dialog / Popover / Select 等弹层组件 SHALL 提供入场/离场过渡动画，且在全站实际生效。

- 依赖 `tw-animate-css` 提供 `animate-in`/`zoom-in-95`/`slide-in-from-*` 等动画工具类
- 组件已书写的动画类（如 `data-[state=open]:animate-in`）MUST 在编译产物中有对应 CSS 命中，不得因依赖缺失而静默失效

#### Scenario: 打开事件编辑弹窗
- **WHEN** 用户打开任意 Dialog（如事件编辑、新建任务）
- **THEN** 弹窗带缩放/淡入过渡动画出现（非瞬时弹出）

#### Scenario: 下拉与气泡层
- **WHEN** 用户展开 Popover 或 Select 下拉
- **THEN** 层带淡入/滑动过渡出现

### Requirement: 宠物模块主题一致性
宠物模块 UI SHALL 仅使用主题系统中已定义的 CSS 变量与工具类，不得使用未定义的 Tailwind 类导致样式静默缺失。

- 现状问题类:`bg-muted`/`text-muted-foreground`（全项目未定义 `--color-muted`）→ 替换为既有 token `bg-hover`/`text-foreground-muted`
- 涉及组件:PetMenu、PetStatus、SidebarPet、PetPage、PetSelection

#### Scenario: 宠物状态面板渲染
- **WHEN** 用户查看宠物状态面板（进度条轨道、信息卡标签）
- **THEN** 背景色与文字色按主题正确渲染（非透明/非默认色）

### Requirement: 文档语言声明
应用入口 HTML SHALL 以 `lang="zh-CN"` 声明文档语言，与全站中文内容一致。

#### Scenario: 屏幕阅读器访问
- **WHEN** 屏幕阅读器用户访问页面
- **THEN** 以中文发音规则朗读内容（而非按英文规则）

### Requirement: 减弱动态偏好
全局动效 SHALL 尊重系统"减弱动态效果"偏好（prefers-reduced-motion），双层覆盖：

- framer-motion 层：App 根节点 SHALL 包裹 `<MotionConfig reducedMotion="user">`
- CSS 层：全局媒体查询 SHALL 将动画/过渡时长压缩至 0.01ms（覆盖弹层动画、宠物动作动画等）

#### Scenario: 系统开启减弱动态
- **WHEN** 用户系统设置开启"减少动态效果"
- **THEN** framer-motion 动画自动降级为最小化位移/透明度变化
- **THEN** CSS 动画与过渡近乎瞬时完成（弹窗出现无缩放过程、宠物小动作无播放）

### Requirement: 组件配色使用语义 Token

前端组件 SHALL 通过语义 token utility 表达颜色，SHALL NOT 直接使用 Tailwind 调色板类（如 `text-red-500`）或十六进制色值。成功/错误/警告语义 SHALL 使用 `success`/`error`/`warning` 系列 utility。白名单仅限引导插画、宠物 SVG、特效粒子与登录页装饰光斑。

#### Scenario: 删除操作的错误态配色

- **WHEN** 用户将鼠标悬停在分类删除按钮上
- **THEN** 文字/背景呈现 error 语义色，且在 default 与 dark 主题下均保持可读

#### Scenario: 完成状态的成功色

- **WHEN** 用户在日历事件上标记完成
- **THEN** 勾选圆点使用 success 语义色，而不是写死 `bg-emerald-500`

### Requirement: 样式声明不得静默失效

新增或修改的样式声明 SHALL 在目标浏览器实际生效：对未 `@property` 注册的自定义属性 SHALL NOT 声明过渡；动态生成颜色透明度 SHALL 使用 `color-mix()` 等合法语法；不得保留已知无效的声明。

#### Scenario: 主题切换过渡

- **WHEN** 用户切换主题
- **THEN** 切换瞬时完成且无控制台样式报错；不保留对自定义属性无效的 `transition` 声明

#### Scenario: 事件卡片底色

- **WHEN** 事件没有分类/自定义颜色，走默认色分支渲染
- **THEN** 卡片底色由合法颜色值渲染（非 `var(...)` 拼接十六进制透明度产生的空值）

### Requirement: 首屏主题与自动节日一致

应用入口的首帧主题脚本 SHALL 与 `useTheme` 的判定一致：`themeMode=auto` 且已缓存活跃节日时，首帧 SHALL 直接应用 `holiday-<id>`；不得出现先基础主题、挂载后跳到节日主题的可见闪烁。

#### Scenario: 春节自动主题下刷新页面

- **WHEN** 用户在 `themeMode=auto` 且已检测到春节的次日刷新页面
- **THEN** 首帧即为春节主题，无基础主题闪烁

#### Scenario: 无节日时的首帧

- **WHEN** `themeMode=auto` 且当日无节日
- **THEN** 首帧直接应用用户手动选择的基础主题

### Requirement: 中文排版与密度基线

前端排版 SHALL 使用 `--font-sans` 显式 CJK 字体栈与契约字阶，数值类文本 SHALL 使用 `tabular-nums`；中文标签 SHALL NOT 依赖 `uppercase` 或过度字距制造层级；密度模式 SHALL 通过 `data-density` 与密度 token 驱动，组件内 SHALL NOT 写死尺寸。

#### Scenario: 中文分组标签排版

- **WHEN** 用户查看侧栏分组标题（如「分类」「标签」）
- **THEN** 标签使用契约字阶与显式 CJK 字体栈，不依赖 `uppercase` 与宽字距区分层级

#### Scenario: 切换紧凑密度

- **WHEN** 用户在偏好设置中把密度从 comfortable 改为 compact 并刷新
- **THEN** 控件高度、卡片内边距与日历行高按密度 token 收窄，且设置被持久化

### Requirement: 日历网格层次与模块顶栏材质一致性

日历星期表头 SHALL 遵循中文自然字距与字重，SHALL NOT 对中文标签使用 `uppercase` 与宽字距；月视图当月日期格 SHALL 具备细边微框架，非当月格视觉退后；日程条 SHALL 具备同色系微描边与 `tabular-nums` 等宽时间前缀；待办模块工具栏 SHALL 与日历顶栏保持一致的高度、半透明背景与底部细分隔线。

#### Scenario: 中文星期表头与月视图网格层次渲染

- **WHEN** 用户访问日历月视图（含浅色与深色主题）
- **THEN** 星期表头无 `uppercase` 变形与过宽字距，当月与非当月日期格边界清晰区分，非全天日程前缀时间对齐显示

#### Scenario: 空日程浮层不遮蔽日历网格辨识

- **WHEN** 当前日历视图范围无日程而显示空态引导提示
- **THEN** 引导提示呈现为轻量居中的卡片浮层，不影响底层日历星期表头与日期网格的轮廓可读性

### Requirement: 移动端抽屉与色板无障碍交互
`AppShell` 移动端侧栏抽屉 SHALL 具备 `role="dialog"`、`aria-modal="true"`、`aria-label="导航菜单"`，支持 `Escape` 关闭、焦点进入及抽屉内 Tab 循环，并在关闭时还原焦点至触发按钮（具备 `aria-expanded` 与 `aria-controls`）；`EventForm` 与 `ManagePanel` 色板容器 SHALL 具备 `role="group"` 与 `aria-label`，色板按钮具备中文 `aria-label`、`aria-pressed` 与 `focus-visible` 焦点环。

#### Scenario: 移动端抽屉打开、Esc 关闭与焦点还原
- **WHEN** 用户点击「打开侧边栏」按钮展开移动端抽屉，随后按 `Tab`/`Shift+Tab` 导航或按 `Escape` 关闭
- **THEN** 抽屉呈现 `role="dialog"` 与 `aria-modal="true"`，触发按钮 `aria-expanded="true"` 且焦点移入抽屉并在内部首尾循环；按 `Escape` 后抽屉关闭，`aria-expanded` 恢复为 `"false"` 且焦点还原至触发按钮（首次挂载未打开时不主动聚焦）

#### Scenario: 色板按钮可读标签、选中态与键盘聚焦环
- **WHEN** 用户打开 `EventForm` 或 `ManagePanel` 的颜色选择区，通过键盘或点击切换颜色（含 `EventForm` 继承分类颜色而禁用色板的场景）
- **THEN** 色板容器具备 `role="group"` 与 `aria-label`，每个色板按钮具备中文语义 `aria-label`、`aria-pressed`（当前选中项为 `"true"`）与 `focus-visible:ring-focus` 样式；继承分类禁用态下按钮为 `disabled` 且仍保留完整无障碍标签

### Requirement: 任务看板错误态可恢复重试
`TodoPage` 在任务列表加载失败时 SHALL 通过 `<EmptyState>` 展示错误说明并提供「重试」操作按钮触发 `useTasks().refetch()`；当重试请求正在进行中（`isFetching === true`）时，按钮 SHALL 处于禁用态并提示加载中状态以防止重复触发。

#### Scenario: 任务加载失败后点击重试触发重新拉取
- **WHEN** `TodoPage` 的 `useTasks()` 返回 `isError: true` 且用户点击错误态中的「重试」按钮
- **THEN** 页面展示「加载失败」提示与「重试」按钮，点击后调用 `refetch()` 重新请求任务列表

#### Scenario: 重试请求进行中按钮禁用防重复提交
- **WHEN** `TodoPage` 处于 `isError: true` 且 `isFetching: true` 状态
- **THEN** 重试按钮处于 `disabled` 状态并显示「重试中…」，防止用户连续点击重复发起请求
