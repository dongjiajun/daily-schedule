# event-lifecycle Delta Spec

## MODIFIED Requirements

### Requirement: 创建事件时检测时间冲突
`EventApplicationService.create()` SHALL 查询同时段（`[startTime-1min, endTime+1min]`）的已有事件，调用纯领域方法 `Event.hasConflictWith(Collection<Event>)` 检测半开区间时间重叠（排除自身与非活跃事件），存在冲突时 SHALL 抛出 `IllegalArgumentException("该时段已有其他日程，请调整时间")`。

#### Scenario: 时间段重叠报告冲突
- **WHEN** 创建 `09:00-11:00` 事件时，已存在 `10:00-12:00` 的 `PLANNED` 事件
- **THEN** `Event.hasConflictWith` 返回 `true`，抛出 `IllegalArgumentException`

#### Scenario: 时间段相邻不报告冲突
- **WHEN** 创建 `10:00-11:00` 事件时，已存在 `09:00-10:00` 的 `PLANNED` 事件
- **THEN** `Event.hasConflictWith` 返回 `false`，无冲突正常创建

#### Scenario: 完全包含报告冲突
- **WHEN** 创建 `09:00-12:00` 事件时，已存在 `10:00-11:00` 的 `PLANNED` 事件
- **THEN** `Event.hasConflictWith` 返回 `true`，抛出 `IllegalArgumentException`

#### Scenario: 编辑自身不报告冲突
- **WHEN** 调用 `Event.hasConflictWith` 对比包含自身同 ID 的事件列表
- **THEN** 冲突检测排除自身，不因自身而报告冲突

#### Scenario: 覆盖 COMPLETED 事件不冲突
- **WHEN** 创建 `PLANNED` 事件 `09:00-10:00`，已存在同时间段 `COMPLETED` 事件
- **THEN** `Event.hasConflictWith` 忽略非活跃事件，无冲突正常创建

#### Scenario: 无已有事件不冲突
- **WHEN** 创建事件时，时段内无任何已有事件
- **THEN** `Event.hasConflictWith` 返回 `false`，正常创建

### Requirement: 事件更新不重新检测冲突
`EventApplicationService.update()` SHALL 先通过 SQL 级 `findByIdAndUserId` 校验归属，再调用 `existing.update(data)` 进行部分更新（`data.tagIds == null` 保留既有标签、`data.tagIds != null` 替换为新标签集合）并校验 `existing.isValid()`，SHALL NOT 重新执行冲突检测；状态非 `COMPLETED → COMPLETED` 时触发幂等宠物奖励。

#### Scenario: 更新时间不触发冲突检测
- **WHEN** 更新事件 A 的时间，使其与事件 B 重叠
- **THEN** 更新成功，不抛出冲突异常

#### Scenario: 部分更新保留未修改字段
- **WHEN** 更新事件仅修改 `title`，未修改 `startTime`/`endTime`
- **THEN** 其他未传入字段保持不变

#### Scenario: 部分更新缺省 tagIds 时保留既有标签
- **WHEN** 已关联标签 `[1, 2]` 的日程收到未传入 `tagIds`（`tagIds == null`）的 `PUT /api/v1/events/{id}` 请求
- **THEN** `Event.tagIds` 默认保持 `null`，`existing.update(data)` 保留既有标签 `[1, 2]` 不被静默清空

#### Scenario: 部分更新显式传空或新 tagIds 按语义更新
- **WHEN** 收到 `tagIds = []` 或 `tagIds = [3]` 的更新请求
- **THEN** `Event` 标签集合按显式传入值更新为 `[]`（清空）或 `[3]`（替换），且保存后返回完整关联标签信息

#### Scenario: PLANNED 更新为 COMPLETED 触发奖励
- **WHEN** 将 `status=PLANNED` 的事件更新为 `status=COMPLETED`
- **THEN** 事件更新成功，显式调用 `PetRewards.onEventCompleted` 使宠物获得 +20 专注币 / +30 经验

#### Scenario: 再次更新已完成事件不重复发放
- **WHEN** 对已 `COMPLETED` 的事件再次更新（原状态已为 `COMPLETED`）
- **THEN** 不触发奖励发放
