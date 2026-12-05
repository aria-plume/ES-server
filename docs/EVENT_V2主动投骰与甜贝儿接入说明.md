# EVENT_V2 主动投骰与甜贝儿

2026-10-24。本批范围：已开放的主动任务判定、打工、招募候选判定及甜贝儿重投链。没有开放其他卡牌、调查、Boss、偷窃或旧运行链，没有修改 Godot 源码。

## 2026-11-27 HTTP样例勘误（不改业务）

[修正样例](服务端权威投骰_隔离HTTP样例.md)保留四业务actions完整请求/统一响应。首次出点读取`data.pendingCheck.currentRoll.effectiveDice`；reroll/draw的data直接是PendingCheckVO，授权WAITING_DRAW时currentRoll省略，draw之后才有新点；confirm是最终结算结构。红方技能后读取`data.playerViewState.engineState.pendingCheck`或刷新GET /checks/pending的data。旧workPrepared/questPrepared不是完整actions，旧forestAfterReroll实际为draw后，不能按旧键名猜层级。

仅新增隔离HTTP取样、断言及交接，原发布JAR无需重打，历史证据不覆盖，未部署或线上验收。

## 2026-11-27 服务端权威投骰候选（尚未部署）

先读 [服务端权威投骰接口交接](服务端权威投骰_接口交接.md)。本轮只改后端、隔离测试和交接，不改Godot。新鲜 engineState.serverDiceVersion=1 是独立能力；新UI在原actions.payload增加 diceProtocol=SERVER_DICE_V1，WORK、QUEST、FOREST_MOVE、PARTNER_RECRUIT统一由服务端出点，前端仅播放动画。GET /checks/preview只读；POST /checks/{checkId}/draw出点、/confirm确认，两者仅requestId/stateVersion/authorizationRound，不接收dice。重投先reroll授权作废旧点，再draw；技能后刷新版本与点数，原请求重试保持原体。

旧未决判定及未指定新模式的旧客户端继续CLIENT_DICE_V1和原/roll，不能混用。以下客户端上传点数说明仅适用旧模式；森林仍无属性/难度，铁路不投骰。甜贝儿链、固定6、伙伴候选选择及任务主动提交原规则保留。无新增结构迁移，安全回退边界及真实隔离JSON见专项；本节不证明公网已升级。

## 需要用户决策的点

本轮未发现未决规则。用户已确认：**每次成功授权重投后重新给予120秒；到期后不再授权重投延期，但尚未结算时允许玩家最终确认与系统代掷竞争同一把对局锁，先完成者生效。**损坏取消沿用原规则：不补造判定、不自动退款、不取消任务、不清已有进度；已消耗重投费用不会自动补偿。

## 源码审计与批次

审计 `EngineChecks.automatic`：仅有 `EngineMovementActions.doWork` 和 `EnginePartnerActions.draw` 两个调用方。新批次改为准备并等待确认，旧批次仍经这两个调用方按原时机自动投骰；二者共用 `EngineBusinessChecks` 的唯一收入/候选结算。系统超时和离线兜底保留 `SecureRandom.nextInt(6)+1`，不自动申请可选重投。角色技能、已准入道具及铁路没有其他可达的主动骰子入口；未准入系统没有借此开放。

| 本局批次 | 任务 | 打工/招募候选 | 甜贝儿 |
|---|---|---|---|
| CORE_1 | 原待投骰方式，最终提交可不传授权轮次 | 原自动方式 | 不补卡、不授予重投 |
| CORE_2_QUEST_052 | 同上，含052 | 原自动方式 | 同上 |
| CORE_3_ITEM_1017 | 同上，含药剂 | 原自动方式 | 同上 |
| CORE_4_ACTIVE_DICE_SWEETIE | 统一最终确认 | 同样先准备，再由客户端最终确认 | 本批新增 |
| 未知批次 | GAME_ENGINE_INCOMPATIBLE | 不猜测兼容 | 不运行 |

新局冻结 `admission_json.activeDice`：version=1、业务 QUEST/WORK/PARTNER_RECRUIT、重投期限120秒、个人回合链语义。缺少或损坏能力配置报 GAME_SNAPSHOT_MISSING。旧批次manifest保持原伙伴/道具/效果清单；旧副本、牌池、效果及历史幂等响应不重建、不补卡。新代码必须先部署结构增量才可运行，不能把旧客户端未适配伪装为服务端自动投骰。

甜贝儿原配置来自 `partner_test_seed.sql`，隔离模板与其一致：力量/速度/社交为“-”，魔法3、魅力5、心灵4；招募为4声望或消耗1个蝴蝶结；羁绊为可爱军团齐备获得8声望。完整复制主表、六维、两条招募条件和两条技能。仅本局副本把原 `SWEETIE_BELLE_FREE_REROLL_ON_FAILED_CHECK` 规范化为 `SWEETIE_BELLE_ACTIVE_REROLL_CHAIN`，同时保留 source_effect_id/source_trigger_timing，**不再限制失败才能重投**。

蝴蝶结1028、小苹花、飞板璐仍未准入，不能抽到或越权获得。蝴蝶结替代条件保留且标明 runtime_enabled=false、unavailable_reason=DEPENDENCY_NOT_ADMITTED，选择它报 GAME_RESOURCE_NOT_ADMITTED。羁绊完整保留 required_partners/8声望及相同关闭原因，但不注册伪处理器、不执行羁绊。本批通过4声望路径正常招募甜贝儿；不是宣布可爱军团及蝴蝶结已可用。候选返回完整技能说明与依赖状态。

## 持久化状态机

1. 原行动准备：验证身份、当前回合、地点、业务对象、属性和资源；支付一次原费用，保存 `pending_game_check`。不生成骰点，不写最终判定日志、不发打工收入、不抽伙伴候选、不推进最终判定目标。
2. 初次授权轮次为0。客户端在本地投骰；未确认前后端不知道中间点数，也不评价它成功还是失败。
3. 如申请重投，服务端按持久化资格授权到轮次1/2。旧本地点数作废，只有收到成功授权后前端才开始新投掷。拒绝时不要重投或丢弃现有本地结果。
4. 最终确认只上传最新骰点和最新授权轮次，服务端计算一次最终结果并唯一结算。结束为 COMPLETED；不可恢复快照损坏按原维护流程转 CANCELLED。
5. 到期或离线等待结束后，系统代掷一次并完成同一业务。不会自动用掉免费/付费重投，也不会为代掷重新收取原费用。到期不是最终确认的硬截止：尚未结算且上下文有效时，玩家确认仍可竞争对局锁；后台已结算则不能再次确认。到期后的重投申请拒绝，不延长等待。

同一 checkId 的业务对象、地点、属性、准备六维/修正/难度、固定骰点和原费用不变。任务来源是真实 playerQuestId/questId；打工来源为本局 work 配置，招募来源为本次招募格。非任务 questId/playerQuestId 为 null，绝不填假主键。准备JSON保存来源、原操作编号、地点及原费用；打工还冻结原规则，招募冻结 <=4/5～6/7～8/>=9 对应1/2/3/4张的分档。

## 甜贝儿重投链

- 只认本人的 ACTIVE 甜贝儿及已到生效个人回合的激活记录，PENDING_ACTIVE不授予资格。
- 创建普通判定、查询按钮都不占次数。首次成功申请免费重投，才把本个人回合的链绑定该 checkId。
- 同一链先免费1次，再可付1社交点重投1次；不能跳过免费阶段。成功也可申请，因为服务端此时没有中间骰点。
- 使用 `game_player_runtime.personal_turn_no`，额外回合单独增加；不按全局round/turnSeq差值计算。跳过的个人回合同样计入。
- 链结束或取消后，同回合不能把未用机会带给别的判定；下一个人回合可开启新链。两次授权只增加 authorizationRound，不伪造两条中间掷骰记录。
- 满社交原费用可能扣到0；此时免费可用、付费因资源不足拒绝，不自动回补。药剂只影响准备时的六维快照，不补现有点数、不允许在待判定期间使用道具修改快照。
- 红方固定6在准备时消耗一次并保存覆盖值，重投不重新消耗；最终 submittedDice 可为1而 effectiveDice为6。没有改变已确认优先级。

## HTTP 契约

所有路径需 `Authorization: Bearer <accessToken>`，继续使用 `{code,msg,errorCode,data}`。下面是已通过隔离HTTP的字段结构，ID/requestId为接入示例；真实完整响应在 `target/verification-active-dice/http-*.json`，不是运行服数据。

### 1. 准备

`POST /api/v1/games/{gameId}/actions`，保留原请求格式：

```json
{"requestId":"prepare-work-1","playerId":1,"stateVersion":48,"actionType":"WORK","payload":{"attributeType":"MAGIC"}}
```

任务换为 `QUEST_SOCIAL_CHECK` 或 `QUEST_FULL_SOCIAL_CHECK`，payload为 `{"questId":146,"attributeType":"CHARM"}`。招募换为 `DRAW_PARTNER_OFFER`，payload为 `{}`。不提交费用、难度、金额、成功或奖励。

新批次这三类准备payload只允许上述键；夹带dice、历史结果或奖励字段返回PARAM_INVALID，不扣费、不创建判定、不变更版本。

准备成功的 data 摘要：

```json
{
  "resultType":"CHECK_ROLL_PENDING",
  "playerFacingMessage":"判定已准备，请投骰并确认最终点数，尚未结算。",
  "work":null,
  "partnerOffer":null,
  "pendingCheck":{
    "checkId":6,"businessType":"WORK","businessSourceId":90000101,
    "questId":null,"status":"WAITING_ROLL","authorizationRound":0,
    "attributeType":"MAGIC","attributeValue":4,"modifier":0,"difficulty":8,
    "socialCost":2,"remainingSocial":1,"personalTurnNo":10,"stateVersion":49,
    "expiresAt":"2026-10-24T15:31:44","canConfirm":true,"canReroll":true,
    "nextRerollSocialCost":0,
    "rerollChain":{"personalTurnNo":10,"claimed":false,"checkId":null,"status":"UNCLAIMED","freeUsed":false,"paidUsed":false}
  }
}
```

`preparation`还返回本次来源快照和原operationId；示例省略其较长规则。`attemptNo=1/rollType=INITIAL`仅为兼容字段，本批不要用它们代替 authorizationRound。`fixedDice`有值时表示服务器已冻结的覆盖效果。

### 2. 可选重投授权

`POST /api/v1/games/{gameId}/checks/{checkId}/reroll`：

```json
{"requestId":"reroll-free-1","stateVersion":49,"authorizationRound":0}
```

data是最新 PendingCheckVO：免费成功轮次1、版本50、nextRerollSocialCost=1；继续使用新requestId、版本50和轮次1，可支付1社交取得轮次2/版本51。每次成功授权将期限从服务端此刻重新设为120秒。网络重试原ID原请求体只重放原结果，**不会再次续期**。

授权请求禁止 dice、历史骰点、success、属性、目标等额外字段；格式错误返回 PARAM_INVALID。轮次必须是JSON整数0～2。原费用已经支付，本请求只可能增加1点可选社交费用。

### 3. 最终确认

保留 `POST /api/v1/games/{gameId}/checks/{checkId}/roll`：

```json
{"requestId":"confirm-latest-1","stateVersion":51,"authorizationRound":2,"dice":6}
```

若从未重投则轮次0；只免费重投则轮次1。dice必须为JSON整数1～6，拒绝小数、数字字符串和布尔值。最终响应继续含 pendingCheck/checkResult/questUpdates/playerViewState/playerFacingMessage，并在打工时补 workResult、招募时补实际 partnerOfferId。没有候选时不虚构offer或FIFO，中文反馈说明没有可抽取伙伴。

已验证的打工结算字段摘要：

```json
{
  "submittedDice":6,"effectiveDice":6,
  "checkResult":{"dice":6,"attributeType":"MAGIC","attributeValue":4,"modifier":0,"difficulty":8,"finalValue":10,"success":true},
  "workResult":{"socialCost":2,"remainingSocial":0,"rewardCoins":2,"coinsAfter":2,"forceEndTurn":false},
  "questUpdates":[],
  "playerFacingMessage":"打工判定成功，收入已结算。"
}
```

`workResult.checkLog`与checkResult一致，示例省略。任务最终结果由既有事件目标消费，含最终objectives和真实奖励；招募最终响应中的 playerViewState.engineState.pendingReward 提供FIFO及本人候选。原先准备响应的work/partnerOffer为空表示尚未结算，不能显示成“成功但奖励为0”。原始任务成功奖励、失败规则、打工收入及苹果家族加成未改。

语言无关算法：effectiveDice=fixedDice（若准备快照存在覆盖）否则submittedDice；finalValue=effectiveDice+attributeValue+modifier；finalValue>=difficulty则成功。招募按最终值<=4、5～6、7～8、>=9分别请求1、2、3、4张真实卡，实际不足只展示抽到的卡。客户端不能替服务端计算权威成败或领奖。

### 4. 查询、重连与旧客户端

`GET /api/v1/games/{gameId}/checks/pending`只返回当前认证玩家的活动判定；无活动判定返回data=null。`player-view.engineState.pendingCheck`同步提供同一视图，其他人的私有准备和候选不返回。GET只读，不续心跳、不扣费、不推进或取消。

客户端重连后先恢复认证和有效连接，按原协议每5秒心跳；读取 player-view 和 pending-check，用服务端version、期限和authorizationRound恢复骰子窗口。服务端重启后从数据库恢复，不重收原费用、不重抽候选。不要用登录或普通GET冒充心跳。初次45秒接入宽限、15秒租约超时及之后10秒重连等待均未改变。

`canConfirm`和`confirmUnavailableReason`说明是否可最终提交；`canReroll`/`nextRerollSocialCost`/`rerollUnavailableReason`说明重投资格与下一费用，不能用“有特殊技能”代替它们。判定到期但尚未结算、上下文有效时，canConfirm仍为true，canReroll为false且原因DEADLINE_EXPIRED；这不是保证后台尚未抢先结算，客户端仍需处理并发状态变化。rerollChain含当前个人回合、已绑定checkId、UNCLAIMED/OPEN/CLOSED/INVALID及实际免费/付费使用状态。所有普通available-actions在待判定期间继续阻塞；骰子窗口只调用上述专用确认/授权路径，不把它们伪装为移动或结束回合。

新批次最终确认必须传authorizationRound，旧客户端缺少时明确拒绝，不退回自动判定；旧CORE_1/2/3原确认请求仍兼容，不新增免费重投。历史请求若不含该字段，序列化指纹不会因新增null字段变化，历史响应不会额外注入本批字段。旧客户端仍应升级才能游玩新局。

禁止原因是稳定机器码：NO_ACTIVE_SWEETIE_BELLE（无已生效甜贝儿）、CHAIN_OWNED_BY_OTHER_CHECK（本回合链已绑定别的判定）、CHAIN_EXHAUSTED（两次已用完）、SOCIAL_NOT_ENOUGH（社交不足）、DEADLINE_EXPIRED（等待超时兜底）、CHECK_FINALIZED（已经终结）、CONTEXT_CHANGED/PERSONAL_TURN_CHANGED（上下文变化）、PREPARATION_DAMAGED/CHAIN_STATE_INVALID（损坏待维护）、BATCH_NOT_SUPPORTED（旧批次不支持本期重投）。客户端可据此显示中文禁用原因，不把机器码直接当提示。

### 重试和错误

| errorCode | 处理 |
|---|---|
| CHECK_REROLL_UNAVAILABLE | 无有效甜贝儿、链已归其他判定或机会耗尽等；保留当前本地点数，刷新资格 |
| RESOURCE_NOT_ENOUGH | 付费重投社交不足；没有扣费或授权，仍可确认当前轮次 |
| CHECK_AUTHORIZATION_EXPIRED | 授权轮次过时/遗漏；刷新pending，不能继续提交旧骰点 |
| GAME_STATE_VERSION_EXPIRED | 刷新pending和player-view，使用最新版本发起新的操作 |
| CHECK_DEADLINE_EXPIRED | 仅重投授权：已到期，不扣费、不占机会、不延期；最终确认仍可在未结算且上下文有效时竞争对局锁 |
| CHECK_ALREADY_COMPLETED / CHECK_CANCELLED | 不再确认或申请重投；刷新权威状态 |
| REQUEST_ID_CONFLICT | 同ID用于不同内容、checkId或操作；不能修改旧请求体重试 |
| PARAM_INVALID | 类型/点数范围错误，或授权上传了骰点/其他业务字段 |
| AUTH_PERMISSION_DENIED / CHECK_NOT_FOUND | 不属于本人/本局或不存在 |
| GAME_ENGINE_SCHEMA_REQUIRED / GAME_SNAPSHOT_MISSING | 运维核对结构或副本；不能让前端猜测补数据 |

同一次网络重试保留requestId及**整个原请求体**；成功但丢响应时先重放账本，不因当前版本变化再次结算。改变stateVersion、授权轮次或骰点就是新内容，不能复用旧ID。刷新后以最新版本重新发起操作用新ID。每次重投授权是新操作、新ID；最终确认另用新ID。CORE_4行动及最终确认缺requestId返回PARAM_INVALID；重投授权始终必填。旧批次保留缺ID仅本次生成legacy-ID的原兼容模式，但该模式不保证跨请求原响应重放。已COMPLETED的check即使换新ID也不能再次领奖。连接续约仍独立使用连接身份，不复用游戏请求的历史成功响应。

历史重放可能仍显示旧WAITING_ROLL或旧版本，这不代表当前判定仍未完成；不要用低版本历史响应覆盖已经获知的新状态。重放后有疑问应重新GET，不修改旧请求体假装是同一次重试。

## 事务、事件与维护

所有写入沿用原事务，统一先锁game_session，再锁pending_game_check，必要上下文以锁内当前读核验。确认/授权/超时/上下线争用同一对局锁；后台定位查询不用于最终结算。授权后等待锁的扫描读取新expiresAt，不提前兜底。连接变化及取消旧异常记录仍只同步严格有效判定的版本：任务核对真实实例，打工核对本局规则与地点，招募核对地点标签、费用及分档；不重算快照、不中断新类型判定。

| 事实 | 唯一发布位置/时机 |
|---|---|
| 原SOCIAL_SPENT | 原行动准备事务，只支付一次；source为QUEST_CHECK_COST/WORK_COST/PARTNER_OFFER |
| 可选SOCIAL_SPENT | EngineRerolls付费授权，source=SWEETIE_REROLL，真实-1 |
| CHECK_REROLL_AUTHORIZED | EngineRerolls，每次成功授权一条，含checkId/轮次/费用/个人回合/新期限，无骰点 |
| CHECK_ROLLED / CHECK_RESOLVED | EngineChecks最终确认或明确系统代掷，仅一组最终事实；含日志ID、checkId、最新授权及准备来源 |
| COINS_GAINED / WORK_RESOLVED | EngineBusinessChecks最终打工，零收入无GAINED；失败仍有真实FAILURE结果 |
| PARTNER_OFFER_REVEALED | EngineBusinessChecks最终抽出真实卡后，含offer与实卡身份；空牌堆不伪造 |
| 任务进度、完成、奖励 | 既有EngineQuests事件消费入口，响应合并，不二次结算 |
| CHECK_CANCELLED | 原安全维护取消入口；损坏记录和活动名额、版本同步、系统事件同事务 |

沿用原operationId与FIFO事件序列。准备快照另保存最初操作，最终确认和每次授权各有自己的操作编号，事件中有checkId串联，不能随意重新执行原行动。资源/实卡/候选/链/判定/任务/事件/版本/幂等账本任一步失败整体回滚。普通声望胜利仍等END待办完成后检查，未恢复即时普通胜利。

重投授权事实的result_type为AUTHORIZED而不是SUCCESS，既有普通目标只消费SUCCESS结果；新批次生成目标也不映射授权类型。因此授权本身不冒充最终判定或任务成功。真实付费另记SOCIAL_SPENT，不用净值掩盖费用。

到期扫描保留原有界分页及单项隔离。新增业务缺少来源JSON/个人回合也进入明确损坏扫描；其他损坏在到期复核时取消。技术异常不当作损坏，不新加退款、处罚或宽限规则。全员离线暂停及恢复机制原样保留。

新结构允许非任务的quest主键为空，但QUEST业务缺失questId/playerQuestId是明确损坏，也进入有界扫描；安全取消只释放本次判定，不改任务、资源或弃牌，避免空指针长期阻塞。

120秒判定期限和“15秒心跳超时→10秒重连等待”是独立计时。重投不改disconnected_at，不延长离线宽限；未恢复有效心跳时，离线兜底可以早于判定expiresAt执行。游戏行动和GET都不能替代建立连接及真实心跳。

## 数据库与部署前提

本批**需要结构迁移**，已经只在隔离夹具应用。运行库未执行。

1. 保留此前事件框架、074两列、EVENT_V2和心跳迁移要求；先核对实际结构/备份，在停写窗口迁移。
2. 运行只读 `event_v2_active_dice_preflight.sql`：核对实例身份、旧批次、活动判定唯一索引、既有两列和甜贝儿完整配置。新列已存在时先核对是否部分执行，不盲目重复ALTER。
3. `event_v2_active_dice.sql`：原表player_quest_id/quest_id可空；追加business_type/business_source_id/preparation_json/personal_turn_no/authorization_round/free_reroll_used/paid_reroll_used；个人运行表追加sweetie_chain_check_id/sweetie_chain_personal_turn。无新表，不删除或回填旧对局。
4. 初始化新增只读结构探测；未迁移则GAME_ENGINE_SCHEMA_REQUIRED，不先创建一个不可用的新批次对局。原活动判定唯一生成列及索引保留。
5. 公共甜贝儿模板不改名、不删替代条件；只在新局规范化副本并校验完整条件、技能、六维和关闭依赖。没有新增正式地图配置。
6. 首选保留兼容增量列回退程序；有CORE_4对局时旧程序拒绝该批次，不能直接降级或改批次骗过校验。`event_v2_active_dice_rollback.sql`对新批次/通用判定/链历史明确拒绝，只在无相关历史且停写备份后允许结构回退；MySQL DDL不具备整段事务回滚保证，失败须按备份与实际结构人工处理。

本次没有在运行库做任何删除/清理/迁移，没有部署或推送。

所有批次共用更新后的Mapper，旧局继续运行也需要先完成结构增量再启用新程序；health成功不能代替表列、可空约束和唯一索引核验。Mapper接口复用原insert/selectForUpdate/complete，XML补映射；授权条件写入经既有EngineStore/JDBC执行，与MyBatis使用同一数据源和事务。

## 验证记录

修改前基线重新执行：496项，491通过、1失败、4个MySQL专用跳过、0错误。失败为 ItemSpecialEffectCoverageTest，缺少SOMBRA_CRYSTAL_HEART、STORYBOOK_AFTER_QUEST_MAGIC_REVEAL、WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE；未删除断言或加空处理器。

以下全部为2026-10-24、按用户确认的软截止规则重新执行的最终证据，不引用历史1017/052报告替代本批验证。

| 范围 | 实际结果 | 证据 |
|---|---|---|
| 新增单元/H2及HTTP | 43/43通过：严格请求契约2、实际数据库服务级40、真实HTTP 1 | full-final-reports内对应三类JUnit XML |
| 隔离MySQL 8.0.46/InnoDB | 153/153通过，0错误、0跳过；其中新增上述43项，迁移实际SQL路径5项 | mysql-regression-final.log、mysql-regression-final-reports（严格归档本次15个测试类） |
| 真实HTTP/H2 | 492次请求、6次心跳；注册、30秒选角、正常任务/打工获资源、招募生效、三类判定、免费/付费及重连恢复 | http-h2.json；重启为同JVM重建Spring上下文 |
| 真实HTTP/MySQL | 481次请求、8次心跳；同上，并在免费授权后关闭原JVM、用另一个JVM恢复并继续付费/确认 | http-mysql_innodb.json、mysql-child-1.log、mysql-child-2.log；independentJvmStarts=2 |
| 本次全量 | 541项：534通过、1失败、6跳过、0错误；Maven退出1，不是全绿 | full-final.log、full-final-reports |

全部证据目录为`target/verification-active-dice/`。本次全量唯一失败仍为修改前同一ItemSpecialEffectCoverageTest，缺少上文三个处理器；没有新增最终失败。6个跳过分别为5个MySQL专用迁移测试和1个MySQL/InnoDB专用并发测试，这些均已在本次153项隔离MySQL运行中实际通过。全部项目测试没有整体切换到MySQL，153项是明确列出的新引擎回归范围，不能称为全项目MySQL验证。

并发与事务证据包括：同ID及不同ID授权竞争、确认/授权争用、到期确认与代掷争用、重连/离线兜底/确认/授权四方争用、等待对局锁期间期限已延长、取消旧损坏记录同步有效新类型判定。后续事件用真实数据库约束注入失败，断言社交、免费/付费链、判定、真实候选及实卡、任务奖励、版本和幂等记录一起回滚。H2与MySQL分别实际执行，不只验证mock抛异常。

软截止关键用例：`deadlineRejectsRerollButStillAllowsUnsettledFinalConfirmation`验证到期后的授权拒绝、无扣费和无链占用，而确认仍可唯一完成；`expiredFinalConfirmationAndSystemFallbackCompeteForOneSettlement`用两个线程争同一对局锁，最终只有一次WORK_RESOLVED和CHECK_RESOLVED；`waitingMaintenanceMustUseExtendedDeadlineAfterAcquiringGameLock`验证后台不能用旧期限提前代掷。

只关闭了本次核验的33317隔离MySQL进程及测试HTTP进程，没有清理其数据，没有停止其他数据库或运行服务。源码编译随上述Maven测试完成，未生成部署包或执行部署。

复现本批测试时使用JDK17，设置JAVA_TOOL_OPTIONS为`-Dfile.encoding=UTF-8 -Djava.net.preferIPv4Stack=true -Djdk.net.unixdomain.tmpdir=D:/ES/target`。MySQL必须是已经核验的隔离实例，测试夹具只接受127.0.0.1:33317及es_engine_isolated_*库名；不得把ES_ENGINE_V2_MYSQL_URL指向运行库。完整命令范围如下：

```powershell
# 已设置隔离MySQL URL时运行；包含真实HTTP及独立JVM重启验证。
.\mvnw.cmd -q '-Dtest=CheckRequestContractTest,EngineActiveDiceIntegrationTest,EngineActiveDiceHttpTest,EngineCoreIntegrationTest,EngineBoundaryIntegrationTest,EnginePotionIntegrationTest,EngineQuest052IntegrationTest,EngineItemRulesTest,EngineConnectionPolicyTest,AttributeCalculatorTest,EngineMigrationMySqlTest,EngineHttpLoopTest,EngineHeartbeatHttpTest,EngineQuest052HttpTest,EnginePotionHttpTest' test
# 清除该命令进程的MySQL测试URL后，完整执行H2和其他单元/历史回归。
$env:ES_ENGINE_V2_MYSQL_URL=''
.\mvnw.cmd -q '-Dspring.sql.init.mode=never' '-Des.engine.initial-delay-ms=3600000' '-Des.room.character-selection.initial-delay-ms=3600000' '-Des.game.pending-check.initial-delay-ms=3600000' test
```

本轮中间执行曾暴露测试夹具问题：随机货架可能已占用药剂实卡、历史请求POJO与测试record的序列化顺序不一致、MySQL故障注入约束误匹配既有免费授权事件。已分别使用真实DECK/SHELF卡、原POJO形状和精确操作ID修正，未复制实卡、删除断言或改变玩法。最终确认硬截止在用户确认软截止后已撤回，新增到期竞争锁回归；最终证据以本次确认后的报告为准。

隔离HTTP从注册、真实30秒选角、任务板接取及正常移动开始，完成013/016挣5声望、正常打工挣4金币、支付4声望招募并等甜贝儿生效、买两张原价药剂，随后覆盖任务/打工/招募授权和最终确认。没有上传中间有效骰点，准备/授权夹带dice仅为必须拒绝的负向测试（证据字段validIntermediateDiceSubmitted=false及invalidDicePayloadRejectionVerified=true）；没有直接修改运行进度、费用、金币或个人回合。

H2重启为同JVM关闭并重建Spring上下文；MySQL已使用两个独立Java进程，免费授权成功后终止第一个进程，再连接原隔离数据库启动第二个进程，恢复同一checkId/授权轮次/期限并继续付费及最终确认。子进程入口严格校验127.0.0.1:33317/es_engine_isolated_*及InnoDB，只复用已有隔离库、不重做配置初始化。没有把这些证据称为生产验证。

## 修改清单与剩余范围

- 运行：EngineAdmission、EngineStore、GameResourceCopies、EngineSweetieRules、EngineInitializer；EngineChecks、EngineCheckContext、EngineBusinessChecks、EngineRerolls、EnginePendingVersions、EngineCheckFacade；EngineGameFacade、EngineMovementActions、EnginePartnerActions；EngineQueries、EngineRewards；GameController、GlobalExceptionHandler、GameEventTypes。
- 契约/持久化：PendingGameCheck、PendingCheckVO、SubmitCheckRollRequest、RequestCheckReroll、CheckIntegerDeserializer、CheckRollResponse、GameActionResponse、PendingGameCheckMapper.xml。
- 脚本：event_v2_active_dice.sql及preflight/rollback。
- 测试：EngineTestDatabase、EngineActiveDiceIntegrationTest、EngineActiveDiceHttpTest、EngineActiveDiceHttpProcess、CheckRequestContractTest、EngineMigrationMySqlTest及原Core/Boundary/PotionHTTP/052HTTP/完整HTTP客户端适配，未放松覆盖缺口。
- 文档：本说明、两份API、新引擎前端迁移、准入矩阵、进度与迁移说明/API清单。

尚未开放：074、其他重掷效果、其他伙伴/道具、可爱军团整套、调查、Boss、偷窃、特殊地图边等原关闭内容。本批完成即停止扩展。

客户端必须增加三类准备态、物理骰窗口、免费/付费重投按钮、授权成功后才能再次投掷、旧本地结果覆盖、最新轮次最终确认、心跳和重连恢复。**客户端自报骰点无法证明随机公平性或中间投掷过程，本方案不具备防作弊保证。Godot源码及真实物理骰客户端尚未改造。**

服务端限制的是授权链、费用和最新授权轮次，不是证明客户端实际投了几次。恶意客户端仍可能伪报最终点数或把旧本地点数冒充新结果；本期不引入新的可信随机协议，也不声称已解决这些作弊问题。

尚未执行：运行库结构核验/迁移、线上部署与公网验证、真实Godot物理骰接入、多实例同时运行验证。没有把隔离测试、H2内存重启或单机并发等同于这些验证。
