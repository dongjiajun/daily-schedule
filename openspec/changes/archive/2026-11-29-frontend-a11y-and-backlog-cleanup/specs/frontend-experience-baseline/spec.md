# Frontend Experience Baseline（前端体验基线）

## ADDED Requirements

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
