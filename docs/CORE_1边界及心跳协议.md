# CORE_1 边界与持久化心跳

2026-10-22开始实施，2026-10-23继续最终验证。本批不扩展正式卡牌，不恢复旧运行链。未清理运行数据、执行运行库迁移、部署或推送；测试只使用隔离数据库和随机HTTP端口。

## 根因与修复边界

1. EngineRewards把abandon统一用于所有待办，强制目标因此也能被跳过。现按类型分类，FORCED_TARGET及未知类型默认不可主动放弃。
2. EngineGameFacade和EngineQueries的奖励阻塞名单漏了ABANDON_QUEST，且查询未严格核对队首归属。现共享整理行动集合，并保留任务自身的权威校验。
3. 原连接接口没有持久化心跳，只能依赖显式connected=false，重复通知还会重置disconnected_at。现以每个连接尝试的持久化租约汇总玩家在线状态。
4. 原disconnected_at的秒精度会舍入微秒租约边界，MySQL验证已复现。增量脚本复用并提升该字段至DATETIME(6)，不增加另一套离线时间。
5. 真实上下线会增加局版本，必须避免再次使正常待判定失效。维护取消及连接变化复用EnginePendingVersions的严格条件同步。

## 待办能力字段

原player-view和行动响应中的engineState.pendingReward继续使用原身份和candidates；新增：

| 字段 | 含义 |
|---|---|
| hasAuthority | 当前认证玩家是否为队首所属玩家 |
| canResolve | 旧兼容字段，仍表示所属权限；不要继续用它判断所有按钮 |
| capacitySatisfied | 当前容量是否满足；非所属玩家为null，不据此泄露私有候选 |
| requiresReplacement | 伙伴栏已满，须满足原付费替换规则；不等同于新开放遣散 |
| canExecute | 有权且至少存在一个当前可执行候选；容量、重复伙伴、可支付招募条件及强制目标均只读核验；具体提交时仍重新校验 |
| executeUnavailableReason | 不可执行原因 |
| canAbandon | 可否主动放弃整批队首，与容量满足独立 |
| abandonUnavailableReason | 不可放弃原因，强制待办明确说明禁止 |
| unavailableReason | 兼容的执行禁止原因 |

普通ITEM、PARTNER、TREASURE奖励与OPTIONAL可放弃；FORCED_TARGET不可放弃。其他玩家收到candidates=[]，hasAuthority/canExecute/canAbandon均为false。

强制候选另有eligible，按当前目标是否仍属于该局、现地点是否满足既有requiredTag、ordinaryOnly和实际负资源可支付性核验。客户端提交时再次读取权威状态，不信任候选生成时快照。尚未实现的新效果条件必须在后续准入审计实现，不能仅靠此通用检查宣布开放。

示例（候选内容仅由所属玩家可见）：

```json
{
  "rewardId":9,"playerId":51,"kind":"FORCED_TARGET","sourceType":"EFFECT",
  "hasAuthority":true,"canResolve":true,"capacitySatisfied":true,"requiresReplacement":false,
  "canExecute":true,"executeUnavailableReason":null,"unavailableReason":null,
  "canAbandon":false,"abandonUnavailableReason":"强制待办不能放弃",
  "candidates":[{"cardId":52,"targetPlayerId":52,"eligible":true}]
}
```

available-actions中通用处理行动可用表示“存在合法执行或放弃方式”；负重满时可能canExecute=false、canAbandon=true，不要因此禁用放弃按钮。强制目标全失效时两种按钮均禁止，后台记录REWARD_EXECUTION_SKIPPED/NO_LEGAL_TARGET及SKIPPED终态后继续，不伪造玩家放弃。

所属玩家的每个候选也返回canExecute、executeUnavailableReason、capacitySatisfied。伙伴所有招募选项都不满足时显示资源/条件禁止原因；宝藏道具使用实际道具容量判断，而非按TREASURE类型跳过负重检查。只读展示不支付任何资源、不发奖。

## 奖励期间整理

队首所属玩家在自己回合，可以EQUIP_ITEM、UNEQUIP_ITEM、DISCARD_ITEM、ABANDON_QUEST；START等阶段等待队首时也可执行。不在自己回合只能按队首能力领取/执行或放弃，不能整理。

ABANDON_QUEST仍传payload.questId，仅自己的IN_PROGRESS任务、声望至少1，且没有自己的活动判定。扣1声望、释放任务栏、任务永久弃牌。非法归属、终态、声望不足仍拒绝并回滚。当前队首保留，整理触发的新待办只追加队尾。

没有队首时仍只有原MIDDLE行动规则，不因这次改动开放任意阶段。移动、交易、技能、普通互动、结束回合依然阻塞；通用遣散仍关闭。

## 连接计时配置

| 配置键（共同前缀es.engine.connection.） | 默认 | 约束 |
|---|---|---|
| heartbeat-seconds | 5 | 1～300，严格小于超时 |
| timeout-seconds | 15 | 大于心跳间隔且不超过3600 |
| reconnect-wait-seconds | 10 | 1～3600，与心跳超时分开 |
| initial-grace-seconds | 45 | 至少为超时且不超过3600 |

配置错误会拒绝创建配置Bean。player-view.engineState.connectionPolicy返回对应camelCase字段，客户端以服务端返回的策略为准。

新局在副本、牌堆、阶段全部初始化完毕且对局即将可见时，给每名玩家保存一次connection_grace_until。首次尚无连接记录的玩家在此之前视为在线；之后仍未接入才离线，再等待10秒。每次查询或重启均不重置首次宽限。

## HTTP连接契约

不新增接口，仍需Bearer认证：

```http
POST /api/v1/games/{gameId}/players/{playerId}/connection?connected=true
Authorization: Bearer <accessToken>
Content-Type: application/json
```

### 建立连接

```json
{"clientInstanceId":"69f9d379-f5dc-42b8-9aef-5f33802da919"}
```

clientInstanceId是**本次窗口连接尝试**的随机唯一ID（64字以内字母数字、横线或下划线），不是长期设备ID。响应丢失时可原样重试，同一仍有效的尝试返回同一服务端connectionId并实际续约；已过期或关闭的尝试不可重启。

正常周期心跳必须复用本连接身份，不能每次心跳都创建新的clientInstanceId。

沿用Result<PlayerViewResponse>，原视图字段不删改。本次连接请求专属回执位于data.engineState.connection；普通GET/其他玩家视图不返回此私有回执：

```json
{
  "clientInstanceId":"69f9d379-f5dc-42b8-9aef-5f33802da919",
  "connectionId":"dcdd4883-7970-4764-8af3-c2f198b0f00d",
  "serverTime":"2026-10-22T16:00:00.123456",
  "lastHeartbeatAt":"2026-10-22T16:00:00.123456",
  "expiresAt":"2026-10-22T16:00:15.123456",
  "serverTimeZone":"Asia/Shanghai","serverUtcOffset":"+08:00",
  "connectionActive":true,"playerConnected":true,
  "heartbeatSeconds":5,"timeoutSeconds":15,"reconnectWaitSeconds":10,"initialGraceSeconds":45
}
```

此示例是engineState.connection子对象；外层依旧是code/msg/errorCode/data，以及完整PlayerViewResponse。不另造第二种响应包装。

### 定期续约

默认每5秒真实调用同一路径（包含页面空闲/等待他人回合的时间）：

```json
{"clientInstanceId":"69f9d379-f5dc-42b8-9aef-5f33802da919","connectionId":"dcdd4883-7970-4764-8af3-c2f198b0f00d"}
```

以锁内服务端接收处理时间续约，客户端不得提交时间。普通在线续约只改当前连接的last_heartbeat_at/expires_at，不增加stateVersion、不补点、不推进阶段、不发奖。GET、登录成功、普通行动、轮询房间或player-view均不续约。

### 主动关闭与多窗口

改用connected=false，并传同一clientInstanceId、connectionId。只关闭这条连接；其他窗口仍有有效租约时玩家仍在线。回执connectionActive可能为false而playerConnected仍为true，二者不要混同。

重复关闭不重置disconnected_at、不延长等待、不重复事件和版本。关闭旧连接不会关闭新连接或同账号其他窗口。新窗口、重新启动或明确重连使用新的clientInstanceId，取得新的服务端connectionId；旧身份不得当成新连接复用。

### 超时与恢复

15秒没有有效心跳，服务器按持久化expires_at将玩家标为离线，disconnected_at取实际截止时间，不取扫描时刻。之后再等10秒。默认总计约25秒；扫描延迟或应用重启不会重新给一整段等待。

在等待期收到有效新连接后恢复在线，旧超时任务在同一对局锁内重读最新状态，不能继续按旧快照放弃奖励。ALL_OFFLINE暂停在真实重连事务内解除，阶段由后续维护扫描从原游标恢复；普通心跳不执行完整阶段。

租约到期身份返回CONNECTION_EXPIRED；已关闭身份返回CONNECTION_CLOSED。二者都需用新的clientInstanceId重连，不能用旧身份续活或延迟关闭新身份。令牌过期或他人玩家请求不续约；先按现有认证流程恢复令牌。

客户端显示倒计时可用expiresAt-serverTime，避免信任本机时钟。时间字段沿用项目LocalDateTime语义，回执提供时区和偏移；部署须保持所有JVM和MySQL会话时间语义一致。不得只给某实例单独更改系统时区；检查前置SQL的NOW/UTC_TIMESTAMP与程序时区。

## 版本与幂等

- 玩家实际1→0或0→1才增加stateVersion；每个真实转换与状态、事件、必要的有效判定版本同步同事务提交。
- 两个窗口变动但玩家仍在线时不增加版本。关闭旧窗口或重复通知也不增加。
- 连接续约不使用actions的requestId账本，不重放缓存的成功回执来冒充续约。连接每次成功都重新保存服务端时间；建连重试由clientInstanceId定位。
- 游戏行动/掷骰仍保留原requestId、原版本、原请求体进行网络重试，首次完成则原样重放，不因连接变化重写历史响应。
- 新操作用新requestId和新版本。若实际上下线使待判定版本同步，刷新pending-check和player-view后用新ID提交；不得删除版本校验或修改旧ID的请求体。

同步判定的条件：旧版本一致、WAITING_ROLL、当前回合玩家及turnSeq、同局玩家/用户、当前位置一致、完整属性/修正/难度/截止时间、V2_QUEST来源且真实任务实例仍IN_PROGRESS。已经到期不等于上下文失效。损坏或旧回合记录不被救活，属性/费用/次数/倒计时不重算。

## 系统离线策略

- 普通奖励系统放弃；OPTIONAL视为不发动；强制目标按执行时的合法候选随机选择，无合法目标则明确记录SKIPPED后继续。
- 必须判定在原对局→判定锁顺序内代掷一次，保留fallback标志；不因为其他队首玩家离线就替仍在线的当前判定者掷骰。
- 后续产生的队首由下一次有界维护继续处理，不越过队首，也不清空整条队列。
- 正常完成结束效果及胜利判断；全部离线时完成已开始回合后在交接处暂停，不无限轮转。暂停仍会核验所有玩家租约，不能挡住重连。
- 调度按gameId稳定有界分页，包含暂停局；每局核验所有玩家，而非只看当前玩家。单局技术异常回滚并限频记录，其他局继续。

## 事件与事务

PLAYER_CONNECTED、PLAYER_DISCONNECTED为SYSTEM来源审计事实，保留受影响玩家、原对局、真实版本和原因，不发布私有连接身份。此两类事件明确不分发任务/效果，不能靠“目前无配置”防止心跳误发奖。

强制无目标用REWARD_EXECUTION_SKIPPED/NO_LEGAL_TARGET；正常领取/放弃及任务PRESTIGE_SPENT、QUEST_ABANDONED沿用原唯一入口。系统放弃由SYSTEM操作上下文发布，不伪装玩家操作。

所有入口先锁game_session，判定随后加锁。连接行、玩家在线状态、版本同步及事件一起提交；后续事件失败整笔回滚。领取、放弃与后台超时争用同一对局锁，锁内重新判断，不使用早先快照兜底。

## 错误码与客户端步骤

| 错误码 | 处理 |
|---|---|
| GAME_REWARD_ABANDON_FORBIDDEN | 强制队首不能放弃，显示执行选择 |
| GAME_REWARD_TARGET_INVALID | 候选已失效，刷新；全失效时等待系统审计跳过 |
| CONNECTION_ID_REQUIRED | 缺少新连接身份；旧客户端须升级 |
| CONNECTION_STATE_CONFLICT | 身份/玩家/尝试不匹配，核对本窗口状态并重新建连 |
| CONNECTION_EXPIRED / CONNECTION_CLOSED | 创建新的clientInstanceId重新连接，不复用旧身份 |
| AUTH_REQUIRED / AUTH_PERMISSION_DENIED等现有认证错误 | 不续约；恢复认证，不能操作其他玩家 |
| ACTION_NOT_AVAILABLE | 已结束的对局不接受心跳，不会重新启动 |
| GAME_STATE_VERSION_EXPIRED | 刷新待判定和视图，新操作用新ID；原网络重试仍保持旧请求原样 |

登录/重启：active-session定位 → IN_GAME取得自己的playerId → 新建连接 → 按策略开启心跳定时器 → 恢复队首/待判定和界面。前端必须实际周期调用，不能把普通轮询当心跳。退出场景时只关闭自己本次连接；进程被杀无需发false，服务器自动识别。

本批没有改Godot项目源码，前端定时器仍需按此接入。不带请求体的旧connection调用明确失败，不提供可能误踢新连接的匿名兼容路径；其他行动HTTP路径、请求字段及统一包装不变。

## 数据库增量与回退

本批需要迁移，但**未对运行库执行**：

1. 停写、备份并核定目标地址/库名和时区；先核对既有CORE_1、事件框架及074两列等累计前提。
2. 只读核验core1_connection_preflight.sql。确认原disconnected_at为可空DATETIME、连接表和宽限列尚不存在；若已有部分结构或原类型不同，停止并审核，不盲目改类型。
3. 审核执行core1_connection_leases.sql：新增game_player_connection，新增game_player_runtime.connection_grace_until，disconnected_at提升到DATETIME(6)。不重建对局副本，不重置账号、任务、奖励或幂等历史。
4. 脚本仅对运行局未设置的宽限字段回填一次数据库当前时间+45秒；已离线玩家不恢复在线，旧disconnected_at不修改。生产宽限配置非45时须同步审核此常量与部署窗口；应用不会在每次重启自动续初始宽限。
5. 发布程序和已适配客户端前核对租约协议。运行库本批没有迁移，不能只替换JAR上线。

MySQL DDL不是整脚本事务；任何一步失败必须停止并人工核对部分结构。以下回退脚本只针对本批结构已完整建立的情况，不能直接用于修补半执行的迁移。

新表唯一键：(game_id,player_id,client_instance_id)、connection_id；同局复合外键到game_player(game_id,id)，RESTRICT保护历史。无新增重复主事件表或任务表。

core1_connection_rollback.sql只允许停写、备份、连接表完全为空且无新连接转换事件时回退；有历史即拒绝，不提供强行删历史。它恢复原DATETIME秒精度并删除本批空表/列，不能在仍运行新代码时执行。若还需回退最初CORE_1结构，必须先审核本批回退；game_engine_v2_rollback.sql新增前置拒绝，避免中途被连接外键阻断而留下部分DDL。

## 修改文件与验证

新增：connection/EngineConnections.java、EngineConnectionPolicy.java、check/EnginePendingVersions.java、dto/PlayerConnectionRequest.java；三份core1_connection SQL；EngineBoundaryIntegrationTest、EngineConnectionPolicyTest、EngineHeartbeatHttpTest。

修改：EngineRewards、EngineQueries、EngineGameFacade、EngineInitializer、EngineMaintenance、EngineCheckFacade、EngineQuestDispatcher；GameController、GameService及GameServiceImpl；ErrorCode；旧空库回退脚本；隔离夹具、核心测试、完整HTTP测试及迁移测试；两份API文档及本组新引擎文档。

本次最终实际测试结果见[进度文档](新引擎五步改造进度.md)的“2026-10-23边界及心跳”章节：纯单元5通过、H2服务级55通过、H2真实HTTP2通过；隔离MySQL组66/66；全量454项，449通过、1个既有失败、4个真实MySQL专用跳过。4项在MySQL已实际通过。没有修改机器系统时间。

保留范围：CORE_1资源清单不扩展；旧运行链不恢复；052、074正式准入、复杂伙伴/Boss/调查等后续另批审计。原有三个道具特殊处理器覆盖缺口继续保留真实失败。
