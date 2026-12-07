# Test Plan: backend-deep-modules-v1

| Requirement | Scenario | Test File / 验证项 | Test Name / 验证命令 | Initial State | Coverage Notes |
|---|---|---|---|---|---|
| 纯领域核心与领域异常归位 | domain 包零框架与上层依赖 | `backend/src/test/java/com/dailyschedule/ProjectArchitectureTest.java` | `domainMustHaveZeroFrameworkAndUpperLayerDependencies` | 🟢 | 模式 A：ArchUnit 字节码验证 |
| 纯领域核心与领域异常归位 | 删除未通过删除测试的浅领域服务 | `backend/src/test/java/com/dailyschedule/domain/event/EventTest.java` / `domain/task/TaskTest.java` | `EventTest.hasConflictWith_*`, `TaskTest.applyDefaults_*` | 🟢 | 模式 A：纯领域单测 + 编译校验已删服务不存在 |
| 纯领域核心与领域异常归位 | 领域异常经 GlobalExceptionHandler 精确映射 HTTP 状态码 | `backend/src/test/java/com/dailyschedule/api/exception/GlobalExceptionHandlerTest.java` | `domainExceptions_mapToExpectedHttpStatus` | 🟢 | 模式 A：400/401/404/409 映射 |
| 零冻结项目级架构守卫 | ProjectArchitectureTest 全规则零冻结通过 | `backend/src/test/java/com/dailyschedule/ProjectArchitectureTest.java` | `ProjectArchitectureTest` 全类全部 `@ArchTest` | 🟢 | 模式 A：零冻结 ArchUnit |
| 零冻结项目级架构守卫 | 事务内调用 ExternalPort 被架构测试拦截 | `backend/src/test/java/com/dailyschedule/ProjectArchitectureTest.java` | `transactionalMustNotInvokeExternalPort` + `selfTest_detectsViolation` | 🟢 | 模式 A：ArchUnit 规则与负向校验 |
| 单上下文 H2 垂直切片测试面 | 垂直切片测试在 H2 执行真实 SQL 与约束校验 | `backend/src/test/java/com/dailyschedule/integration/BackendIntegrationTestSupport.java` | 各 `*IntegrationTest`（H2 `MODE=MySQL` 真实 SQL） | 🟢 | 模式 A：单共享 Spring Context 垂直切片 |
| 单上下文 H2 垂直切片测试面 | 仅外部微信端口使用测试替身 | `backend/src/test/java/com/dailyschedule/domain/category/CategoryTagDomainTest.java` | `CategoryTagDomainTest.*` + `BackendIntegrationTestSupport` | 🟢 | 模式 A：补齐 `domain/category`、`domain/tag` 单测 |
| 幂等奖励发放 | pet_rewards 表结构与唯一索引 | `backend/src/test/java/com/dailyschedule/integration/PetEconomyIntegrationTest.java` | `tryClaim_enforcesUniqueIndexInH2` | 🟢 | 模式 A：H2 真实 DDL 与唯一约束 |
| 幂等奖励发放 | 首次完成奖励发放 | `backend/src/test/java/com/dailyschedule/integration/PetEconomyIntegrationTest.java` | `grantReward_firstTime_insertsAndUpdatesPet` | 🟢 | 模式 A：H2 真实 SQL + 固定 Clock |
| 幂等奖励发放 | 重复 refId 幂等跳过 | `backend/src/test/java/com/dailyschedule/integration/PetEconomyIntegrationTest.java` | `grantReward_duplicateRefId_skipsWithoutRollbackOnly` | 🟢 | 模式 A：验证 `INSERT IGNORE` 不污染外层事务 |
| 幂等奖励发放 | 无宠物静默跳过 | `backend/src/test/java/com/dailyschedule/integration/PetEconomyIntegrationTest.java` | `grantReward_noPet_returnsSkipped` | 🟢 | 模式 A：无宠物边界 |
| 幂等奖励发放 | 心情钳制 | `backend/src/test/java/com/dailyschedule/domain/pet/PetTest.java` | `applyReward_clampsMoodBetween0And100` | 🟢 | 模式 A：纯领域数值边界 |
| 任务完成挂钩 | 任务迁入 DONE 发放奖励 | `backend/src/test/java/com/dailyschedule/integration/PetEconomyIntegrationTest.java` | `moveTask_intoDone_withoutSecurityContext_grantsReward` | 🟢 | 模式 A：显式 `userId` 无 HTTP 上下文跨模块事务 |
| 任务完成挂钩 | DONE 列内重排不重复发放 | `backend/src/test/java/com/dailyschedule/integration/PetEconomyIntegrationTest.java` | `moveTask_doneToDone_skipsReward` | 🟢 | 模式 A：同列重排边界 |
| 任务完成挂钩 | 无宠物用户完成任务不受影响 | `backend/src/test/java/com/dailyschedule/integration/PetEconomyIntegrationTest.java` | `moveTask_noPetUser_commitsTaskNormally` | 🟢 | 模式 A：非阻断保证 |
| 日程完成与取消挂钩 | 日程标记完成发放奖励 | `backend/src/test/java/com/dailyschedule/integration/EventLifecycleIntegrationTest.java` | `update_plannedToCompleted_grantsReward` | 🟢 | 模式 A：H2 真实事务闭环 |
| 日程完成与取消挂钩 | 恢复为计划中不重复发放 | `backend/src/test/java/com/dailyschedule/integration/EventLifecycleIntegrationTest.java` | `update_recompleted_skipsDuplicateReward` | 🟢 | 模式 A：幂等键命中 |
| 日程完成与取消挂钩 | 删除未完成日程触发负面奖励 | `backend/src/test/java/com/dailyschedule/integration/EventLifecycleIntegrationTest.java` | `delete_planned_grantsCancellationPenalty` | 🟢 | 模式 A：取消惩罚 |
| 日程完成与取消挂钩 | 删除已完成日程不惩罚 | `backend/src/test/java/com/dailyschedule/integration/EventLifecycleIntegrationTest.java` | `delete_completed_noPenalty` | 🟢 | 模式 A：已完成日程豁免 |
| 宠物仓储端口 | 三个仓储端口的方法定义 | `backend/src/test/java/com/dailyschedule/integration/PetEconomyIntegrationTest.java` | `tryClaim_firstReturnsTrue_secondReturnsFalse` | 🟢 | 模式 A：H2 原子抢占与仓储契约 |
| 宠物仓储端口 | 端口注入 | `backend/src/test/java/com/dailyschedule/ProjectArchitectureTest.java` | `applicationMustNotDependOnCurrentUserOrMappers` | 🟢 | 模式 A：ArchUnit 零 `CurrentUserService`/Mapper 守卫 |
| 纯化宠物领域模型与主人操作模块 | PetCompanion 显式 userId 执行互动购买与取下配饰 | `backend/src/test/java/com/dailyschedule/integration/PetEconomyIntegrationTest.java` | `companion_interactPurchaseAndUnequip_setsAccessoryNull` | 🟢 | 模式 A：验证 H2 `SET current_accessory = NULL` |
| 纯化宠物领域模型与主人操作模块 | 非 FOOD 物品喂食或配饰数量非 1 返回 400 | `backend/src/test/java/com/dailyschedule/integration/PetEconomyIntegrationTest.java` | `companion_invalidFeedOrAccessoryQty_returns400` | 🟢 | 模式 A：异常与 HTTP 映射 |
| 纯化宠物领域模型与主人操作模块 | PetStatusScheduler 经 PetCompanion 非大事务逐条衰减 | `backend/src/test/java/com/dailyschedule/integration/PetEconomyIntegrationTest.java` | `decayAll_updatesPetsOutsideSingleGlobalTx` | 🟢 | 模式 A：非大事务逐条衰减 |
| 触发窗口限制（±30s） | remindAt 在窗口内触发 | `backend/src/test/java/com/dailyschedule/domain/notification/ReminderWindowPolicyTest.java` | `isDue_insideLeadAndCatchUpGrace_returnsTrue`, `isDue_zeroReminderMinutesInsideGrace_returnsTrue` | 🟢 | 模式 A：前导 30s + 补发 120s 时间窗 |
| 触发窗口限制（±30s） | remindAt 在窗口前不触发 | `backend/src/test/java/com/dailyschedule/domain/notification/ReminderWindowPolicyTest.java` | `isDue_outsideWindow_returnsFalse`, `isDue_pastScheduledAtWhenRemindBeforeStart_returnsFalse` | 🟢 | 模式 A：前导前/补发后与 scheduledAt 上限 |
| 触发窗口限制（±30s） | remindAt 恰好在窗口边界 | `backend/src/test/java/com/dailyschedule/domain/notification/ReminderWindowPolicyTest.java` | `isDue_exactLeadAndGraceBoundaries_returnsTrue` | 🟢 | 模式 A：闭区间边界 |
| 多通道分发容错 | 两个通道均成功 | `backend/src/test/java/com/dailyschedule/integration/ReminderDeliveryIntegrationTest.java` | `deliverDue_allChannelsDelivered_marksRemindedOnce` | 🟢 | 模式 A：双通道均成功且事务外执行 |
| 多通道分发容错 | 一个通道失败不影响其他 | `backend/src/test/java/com/dailyschedule/integration/ReminderDeliveryIntegrationTest.java` / `ReminderDeliveryTest.java` | `deliverDue_partialFailure_marksRemindedAndHasNoActiveTx`, `deliverNow_channelTimeout_isolatedAndOtherChannelDelivers`, `deliverDue_allPermanentFailure_marksReminded` | 🟢 | 模式 A：部分失败/超时隔离/全永久失败标记 |
| 多通道分发容错 | 多个事件独立处理 | `backend/src/test/java/com/dailyschedule/integration/ReminderDeliveryIntegrationTest.java` | `deliverDue_multipleEvents_filtersAndDispatchesIndependently` | 🟢 | 模式 A：多事件独立过滤 |
| 多通道分发容错 | 全部通道可重试失败时不标记已提醒并在补发窗重试 | `backend/src/test/java/com/dailyschedule/integration/ReminderDeliveryIntegrationTest.java` | `deliverDue_allRetryableFailed_defersAndRetriesNextTick` | 🟢 | 模式 A：H2 验证不写库且 30s 后重试成功 |
| 多通道分发容错 | 仅离线跳过时不写库且窗内重连可补收 | `backend/src/test/java/com/dailyschedule/integration/ReminderDeliveryIntegrationTest.java` | `deliverDue_offlineSkippedThenReconnected_deliversInGraceWindow` | 🟢 | 模式 A：离线重连补发 |
| SSE 推送 JSON 格式提醒 | 正常推送提醒 JSON | `backend/src/test/java/com/dailyschedule/infrastructure/notification/SseReminderChannelTest.java` | `send_eventPayload_emitsV351JsonAndDelivered` | 🟢 | 模式 A：JSON 契约兼容 |
| SSE 推送 JSON 格式提醒 | 特殊字符正确 JSON 转义 | `backend/src/test/java/com/dailyschedule/infrastructure/notification/SseReminderChannelTest.java` | `send_specialChars_escapesJsonSafely` | 🟢 | 模式 A：特殊字符转义 |
| SSE 推送 JSON 格式提醒 | reminderMinutes 为 null 时正常序列化 | `backend/src/test/java/com/dailyschedule/infrastructure/notification/SseReminderChannelTest.java` | `send_nullReminderMinutes_serializesSafely` | 🟢 | 模式 A：null 字段序列化 |
| SSE 推送 JSON 格式提醒 | 无活跃 SSE 连接返回 Skipped | `backend/src/test/java/com/dailyschedule/infrastructure/notification/SseReminderChannelTest.java` | `send_noActiveSession_returnsSkipped` | 🟢 | 模式 A：零连接返回 Skipped |
| SseEmitterManager 按 userId 路由与失败自动清理 | 注册增加活跃连接数 | `backend/src/test/java/com/dailyschedule/infrastructure/notification/SseEmitterManagerTest.java` | `register_incrementsActiveCount` | 🟢 | 模式 A：连接注册计数 |
| SseEmitterManager 按 userId 路由与失败自动清理 | 多 emitter 按用户隔离 | `backend/src/test/java/com/dailyschedule/infrastructure/notification/SseEmitterManagerTest.java` | `registerAndSend_isolatesUsersAndCountsDelivered` | 🟢 | 模式 A：用户隔离与返回送达数 |
| SseEmitterManager 按 userId 路由与失败自动清理 | IOException 自动移除失败 emitter | `backend/src/test/java/com/dailyschedule/infrastructure/notification/SseEmitterManagerTest.java` | `sendToUser_ioException_removesDeadEmitterAndReturnsSuccessCount` | 🟢 | 模式 A：失效连接清理与计数 |
| SseEmitterManager 按 userId 路由与失败自动清理 | 用户无 emitter 时不抛异常 | `backend/src/test/java/com/dailyschedule/infrastructure/notification/SseEmitterManagerTest.java` | `sendToUser_unknownUser_returnsZero` | 🟢 | 模式 A：空连接返回 0 |
| 微信静默注册与再登录 | 首次登录静默注册 | `backend/src/test/java/com/dailyschedule/integration/AuthWechatIntegrationTest.java` | `wechatLogin_firstLogin_resolvesOutsideTxThenCreatesUserAndCategories` | 🟢 | 模式 A：断言外部端口期间无活跃 DB 事务 |
| 微信静默注册与再登录 | 再次登录命中同一用户 | `backend/src/test/java/com/dailyschedule/integration/AuthWechatIntegrationTest.java` | `wechatLogin_existingOpenid_returnsSameUser` | 🟢 | 模式 A：复用既有微信用户 |
| 微信静默注册与再登录 | Web 登录不受影响 | `backend/src/test/java/com/dailyschedule/integration/AuthWechatIntegrationTest.java` | `webLogin_unaffectedAndSetsSseCookie` | 🟢 | 模式 A：Web 登录回归 |
| 微信静默注册与再登录 | 微信上游失败时直接上抛且不开启写事务 | `backend/src/test/java/com/dailyschedule/integration/AuthWechatIntegrationTest.java` | `wechatLogin_upstreamFails_propagatesWithoutDbWrite` | 🟢 | 模式 A：失败不落库 |
| 微信 jscode2session 客户端 | 配置注入 | `backend/src/test/java/com/dailyschedule/infrastructure/wechat/WechatClientTest.java` | `client_implementsDomainPortWithTimeouts` | 🟢 | 模式 A：验证超时配置与接口归属 |
| 微信 jscode2session 客户端 | 成功解析 openid | `backend/src/test/java/com/dailyschedule/infrastructure/wechat/WechatClientTest.java` | `resolveOpenId_parsesTextPlainAndMapsErrorCodes` | 🟢 | 模式 A：text/plain 与错误码映射 |
| 微信 jscode2session 客户端 | 事务内误调 WechatClient 触发运行时非事务断言拦截 | `backend/src/test/java/com/dailyschedule/infrastructure/wechat/WechatClientTest.java` | `resolveOpenId_insideActiveTransaction_throwsIllegalState` | 🟢 | 模式 A：运行时非事务断言 |
| 创建事件时检测时间冲突 | 时间段重叠报告冲突 | `backend/src/test/java/com/dailyschedule/domain/event/EventTest.java` / `EventLifecycleIntegrationTest.java` | `hasConflictWith_overlappingPlanned_returnsTrue`, `create_overlappingPlanned_returns400` | 🟢 | 模式 A：部分重叠冲突与 HTTP 400 |
| 创建事件时检测时间冲突 | 时间段相邻不报告冲突 | `backend/src/test/java/com/dailyschedule/domain/event/EventTest.java` | `hasConflictWith_adjacentPlanned_returnsFalse` | 🟢 | 模式 A：半开区间相邻 |
| 创建事件时检测时间冲突 | 完全包含报告冲突 | `backend/src/test/java/com/dailyschedule/domain/event/EventTest.java` | `hasConflictWith_containedPlanned_returnsTrue` | 🟢 | 模式 A：包含冲突 |
| 创建事件时检测时间冲突 | 编辑自身不报告冲突 | `backend/src/test/java/com/dailyschedule/domain/event/EventTest.java` | `hasConflictWith_sameIdSelf_returnsFalse` | 🟢 | 模式 A：同 ID 排除 |
| 创建事件时检测时间冲突 | 覆盖 COMPLETED 事件不冲突 | `backend/src/test/java/com/dailyschedule/domain/event/EventTest.java` | `hasConflictWith_completedEvent_returnsFalse` | 🟢 | 模式 A：非活跃过滤 |
| 创建事件时检测时间冲突 | 无已有事件不冲突 | `backend/src/test/java/com/dailyschedule/domain/event/EventTest.java` | `hasConflictWith_emptyList_returnsFalse` | 🟢 | 模式 A：空集合边界 |
| 事件更新不重新检测冲突 | 更新时间不触发冲突检测 | `backend/src/test/java/com/dailyschedule/integration/EventLifecycleIntegrationTest.java` | `putEvent_overlappingTime_updatesWithoutConflictError` | 🟢 | 模式 A：更新不复检冲突 |
| 事件更新不重新检测冲突 | 部分更新保留未修改字段 | `backend/src/test/java/com/dailyschedule/integration/EventLifecycleIntegrationTest.java` | `putEvent_partialUpdate_preservesUntouchedFields` | 🟢 | 模式 A：部分更新保留字段 |
| 事件更新不重新检测冲突 | 部分更新缺省 tagIds 时保留既有标签 | `backend/src/test/java/com/dailyschedule/integration/EventLifecycleIntegrationTest.java` | `putEvent_omittedTagIds_preservesExistingTagsInH2` | 🟢 | 模式 A：真实 MockMvc PUT + H2 |
| 事件更新不重新检测冲突 | 部分更新显式传空或新 tagIds 按语义更新 | `backend/src/test/java/com/dailyschedule/integration/EventLifecycleIntegrationTest.java` | `putEvent_emptyOrNewTagIds_clearsOrReplacesTagsInH2` | 🟢 | 模式 A：显式 `[]` 清空与替换 |
| 事件更新不重新检测冲突 | PLANNED 更新为 COMPLETED 触发奖励 | `backend/src/test/java/com/dailyschedule/integration/EventLifecycleIntegrationTest.java` | `update_plannedToCompleted_grantsReward` | 🟢 | 模式 A：H2 真实事务闭环 |
| 事件更新不重新检测冲突 | 再次更新已完成事件不重复发放 | `backend/src/test/java/com/dailyschedule/integration/EventLifecycleIntegrationTest.java` | `update_recompleted_skipsDuplicateReward` | 🟢 | 模式 A：幂等键命中 |
| 事件归属校验返回 404 而非 403 | 访问自己的事件成功 | `backend/src/test/java/com/dailyschedule/integration/MultiUserIsolationIntegrationTest.java` | `eventAccess_owner_returns200` | 🟢 | 模式 A：真实 JWT + H2 |
| 事件归属校验返回 404 而非 403 | 访问他人事件返回 404 | `backend/src/test/java/com/dailyschedule/integration/MultiUserIsolationIntegrationTest.java` | `eventAccess_otherUser_returns404` | 🟢 | 模式 A：跨租户读 404 |
| 事件归属校验返回 404 而非 403 | 事件不存在也返回 404 | `backend/src/test/java/com/dailyschedule/integration/MultiUserIsolationIntegrationTest.java` | `eventAccess_nonExistentId_returns404` | 🟢 | 模式 A：不存在 404 |
| 事件归属校验返回 404 而非 403 | update/delete 同样执行归属校验 | `backend/src/test/java/com/dailyschedule/integration/MultiUserIsolationIntegrationTest.java` | `eventUpdateAndDelete_otherUser_returns404` | 🟢 | 模式 A：跨租户改/删 404 |
| 无全局 MyBatis-Plus 拦截器——隔离在应用层显式控制 | 直接调用 findById 返回任意用户事件 | `backend/src/test/java/com/dailyschedule/integration/MultiUserIsolationIntegrationTest.java` | `repository_rawFindById_remainsUnfiltered` | 🟢 | 模式 A：确认无全局 SQL 拦截器 |
| 无全局 MyBatis-Plus 拦截器——隔离在应用层显式控制 | 所有正常业务路径均经过 ApplicationService 校验 | `backend/src/test/java/com/dailyschedule/integration/MultiUserIsolationIntegrationTest.java` | `repositories_findByIdAndUserId_enforcesSqlTenantFilter` | 🟢 | 模式 A：Event/Task/Category/Tag 四仓储 SQL 隔离 |
| 应用层统一显式 userId 接缝 | 全部应用层模块显式接收 userId 且零 CurrentUserService 依赖 | `backend/src/test/java/com/dailyschedule/ProjectArchitectureTest.java` | `applicationMustNotDependOnCurrentUserOrMappers` | 🟢 | 模式 A：ArchUnit 机械守卫 |
| 应用层统一显式 userId 接缝 | JwtAuthFilter 单次解析令牌且 AuthController Cookie TTL 对齐 accessTtl | `backend/src/test/java/com/dailyschedule/infrastructure/security/JwtAuthFilterTest.java` / `integration/AuthWechatIntegrationTest.java` | `JwtAuthFilterTest.parsesTokenOnce`, `AuthWechatIntegrationTest.sseCookieMaxAge_matchesAccessTtl` | 🟢 | 模式 A：单次解析 spy + Cookie Max-Age 验证 |
