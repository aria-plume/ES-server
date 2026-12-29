# CORE_9 新偷窃 V1 接口交接

2026-12-14本地增量、未部署：[四张偷窃道具](CORE_9偷窃四道具_接口交接.md)。新局28种56张；STEAL可选disabledTargets、蝴蝶结目标灰态、护身符modifier及失败面具30秒选择。下文“失败立即END”仅适用于无免罚资格或拒绝/超时已处罚，不覆盖WAITING_CHOICE/EXEMPTED；客户端不能仅凭success=false判定已受罚。无新增URL/结构迁移。

2026-12-13公共来源增量，本地未部署：偷窃双方SKILL_USED/REROLL_AUTHORIZED复用原payload.theft，skill增加真实来源卡身份；actor是实际发动方而非flow攻击方。不再重复发技能飞卡，不改对抗权限/流程。其他独立事件flowId=null，详见[专项](公共操作同步_技能接取购买_接口交接.md)及[服务级样例（非HTTP）](公共操作同步_技能接取购买_隔离样例.md)。

终版：2026-12-12。本地实现、单套隔离H2和真实HTTP小专项，尚未部署，Godot未适配。任务证据目录沿用开始日期`target/core9-theft-20261211/`。本页替代旧偷窃参数/即时结算草案，不恢复旧业务。正式角色/伙伴/道具/任务卡池不扩。

## 读取与资格

仍需Bearer认证。复用`GET /api/v1/games/{gameId}/player-view`：

- `data.players[].highestMind/lowestMind`：integer，团队最高/最低有效心灵，均由现行属性计算器计算；effectiveAttributes.mind仍是最高有效心灵。不能在客户端按描述推算最低心灵。
- `data.engineState.theftVersion=1`。
- `data.engineState.theft`：只读资格及当前协调状态。`canExecute:boolean`、`unavailableReasonCode:string|null`、`unavailableReason:string|null`、`socialCost:integer`、`highestMind/lowestMind:integer`、`attributeOptions:[{attributeType,attributeValue}]`、`targets:[]`、`active:Theft|null`。
- `targets[]`：`targetType`、`cellId:long`、`targetPlayerId:long|null`、`canExecute:boolean`、原因码/文本、`baseDifficulty:integer|null`、`difficultyReduction:integer`、`difficulty:integer|null`。目标可用与全局canExecute必须同时满足；它不是其他玩家的写权限。
- `active`对同局可见参与状态；本人窗口从`engineState.pendingCheck`或`GET .../checks/pending`恢复自己判定，不能拿对方checkId操作。旁观只读。

资格页只读、不收社交、不记冷却、不出点、不建立待判定。仍用原available-actions提供STEAL总资格，不新增查询URL；STEAL完整目标列表来自上面的theft，不使用旧checks/preview的任务/打工参数猜偷窃目标。

最低心灵≤1开放所在地WORK/SHOP；≤0增加同格其他玩家PLAYER_COINS/PLAYER_ITEM；≤-1再加PLAYER_PARTNER。每次判定属性从STRENGTH/SPEED/SOCIAL/CHARM/MAGIC/MIND选择，使用该属性**最高有效值**，心灵也不例外。

只有本人正常MIDDLE、对局运行、连接有效、无待骰/FIFO/暂停时能发起。当前个人回合未实际花过社交，才允许发动并扣清当前剩余社交；不是剩余值等于面板。零实际费用不伪造SOCIAL_SPENT。新偷窃仍影响021/022的真实社交支出条件，但不是WORK/SHOP_BUY_ITEM。

地点冷却键为当前cellId，玩家冷却键为被偷者playerId，玩家目标不同类型共用身份冷却。T发动后T+1不可再偷该目标，T+2恢复；换格不能消除玩家身份冷却。用攻击方个人回合编号，不用全局轮数。正式准备事务提交即记冷却，胜败/后续放弃均不撤销；拒绝或事务回滚没有冷却。

## 发动请求

`POST /api/v1/games/{gameId}/actions`，外层仍为`playerId:long,stateVersion:long,requestId:string,actionType:string,payload:object`。

|actionType|payload（本批精确字段）|
|---|---|
|STEAL|targetType:string、attributeType:string必填；玩家目标另必填正整数targetPlayerId|
|RESOLVE_TURN_START_EFFECT|偷窃相关队首必须显式带rewardId；cardId选择，或abandon=true放弃|
|USE_CHARACTER_SKILL|沿用现行payload={}或skillEffectId；只影响本人当前合法投掷|
|DISMISS_PARTNER/DISCARD_ITEM等|按原合法整理请求和实际费用，不是偷窃专用免费入口|

targetType仅为WORK、SHOP、PLAYER_COINS、PLAYER_ITEM、PLAYER_PARTNER。WORK/SHOP不接收targetCellId，位置来自当前状态；不接收shelfSlotId或预先指定要偷的物品/伙伴。玩家目标不能自己、跨局、跨格或非法归属。attributeType必须服务端列出的**大写**六维编号，不接收dice/费用/成败/收益。

首次/actions统一Result.data是完整GameActionResponse，`resultType=CHECK_ROLL_PENDING`、`pendingCheck`、`theft`、`playerViewState`和原字段均保留。单方已含首次服务端出点，不再自动draw一次；双人只是创建双方判定，不提前产生任一方点数。

## 判定与双方状态

仍用`POST .../checks/{checkId}/draw|confirm|reroll`，请求为`requestId,stateVersion,authorizationRound`；无客户端骰点。新实例不能通过旧/roll客户端dice契约结算，返回CHECK_PROTOCOL_MISMATCH。尚未出点不提前发收入、翻候选或执行失败END。

Theft字段：

|字段|类型/含义|
|---|---|
|theftId / flowId|long业务身份 / string公共流程UUID，不互相代替|
|attackerPlayerId / defenderPlayerId|long / long或null（单方无防守者）|
|targetType / cellId / attributeType / socialCost|冻结业务类型、发动格、属性、原费用|
|status|string：CHECKING、SELECTING、REWARD_PENDING、COMPLETED、FAILED、CANCELLED|
|stage|string：DEFENDER_DRAW、ATTACKER_DRAW、CONFIRMING、SELECT_CARD、CLAIM_REWARD、TERMINAL|
|waitingForPlayerIds|long[]：当前需操作的玩家；允许同时等待双方确认|
|attacker / defender|双方Side；单方省略defender|
|result|object或null，仅最终结算或领取摘要，不表示阶段中间成功|
|selectionRewardId / receivedRewardId|long或null；两阶段不同FIFO身份|
|selectionCandidates|只在SELECTING出现的已翻合法选择，含真实实例/实卡身份和本局face|

Side包含`playerId,checkId,authorizationRound,stateVersion,attributeValue,modifier,difficulty,expiresAt,confirmed,diceState`；有有效点才出现currentRoll（授权后省略），公开点为effectiveDice、轮次、来源及实际存在的skillBonus等白名单，**不生成未来骰点**。私人PendingCheckVO保留原rawDice等字段及新增theft。对抗的difficulty为null，不是“难度0即成功”；内部通用日志的0仅表示无固定难度，胜负一律比较双方总值。

顺序：

1. 被偷方自己的draw；攻击方提前draw被拒。
2. 攻击方自己的draw。
3. 双方均有当前有效点，才开放各自合法改点技能/确认。
4. 一方confirm只锁本人当前结果，`confirmed=true`；pending.status可能仍为WAITING_ROLL，不代表能再次修改。另一方的技能、版本前进、重投不撤销这个确认。
5. 双方都确认才唯一结算。攻击总值严格大于防守总值才成功，平局攻击失败。单方则本人confirm直接按冻结难度结算。

首次确认等待另一方时，CheckRollResponse.data.checkResult与最终effectiveDice可能为null；看theft的阶段和confirmed，不伪造已结束结果。普通currentRoll不保证有finalValuePreview，不能将缺失补0；最终权威总值看result.attackerResult/defenderResult.finalValue。

## 技能、版本和超时

红方和机遇可用于本人的本次有效投掷，被偷方即使非本人回合也能用；仍查每局次数、已出点、双方准备完毕及本人未确认。红方当前改6、机遇每次最终+4保留，服务端不验证动画帧；Godot必须在本地动画停稳后开放按钮。不能借该权限发动夜灵额外回合、改类、接任务、移动或普通道具。

甜贝儿仍必须本人回合；被偷方无重投资格（就绪时rerollUnavailableReason=THEFT_DEFENDER_CANNOT_REROLL）。攻击方保留本个人回合一条同check链、免费一次后付1社交一次；先核验真实ACTIVE、次数和余额。基础满社交费不会再扣，付款不足不消耗机会、不作废旧点。确认后禁止本人的重投/改点。

成功授权使该方旧点作废、WAITING_DRAW省略currentRoll，另方已确认结果原样保留。新draw才生成本轮一次点；同轮换ID再draw也不重新随机。授权轮次不是global stateVersion。

所有控制请求先锁对局再锁判定，协调双方版本；写事务使用锁内当前读。对方操作、真实上下线变化会推进stateVersion，客户端新操作先刷新本人pending；历史请求重试必须保留原requestId、路径及完整请求体，不能改版本后仍复用原ID。同ID异内容冲突；首次成功响应丢失仍重放原件，哪怕其中是旧CHECKING状态，也不能据此覆盖最新GET/公共游标。

初始120秒，成功重投授权再120秒；查询、动画、技能不延期。到期不再授权重投，未结算合法确认仍可竞争锁。超时扫描和离线10秒兜底都按顺序协调：优先使用已存有效点；缺点只由原随机源生成一次，不自动用角色技能或甜贝儿机会。已确认的一方不再变点。准备损坏/真实上下文失效复用安全取消，不补造失败或退费；数据库/锁技术异常保留记录抛出重试，不当作损坏。

## 收益与正常END

WORK基础7、成功正常生成2金币；SHOP基础8。**已由用户确认沿用眼镜减难度**，只在准备时按实际有效装备计算一次并冻结；双人对抗没有固定难度，不套眼镜。不是打工/购买，不产生WORK_RESOLVED、购买支出、出售或招募专属奖励，不推进052购买消费。

PLAYER_COINS成功转移min(3,被偷者结算时实际金币)，双方同事务扣增，不补足。`result.actualGains.coins`明确是攻击方本次到账，coinsAfter是攻击方该次结算余额；被偷方损失为这次实际转移量，不是其收入，不能从余额差推奖励。

攻击失败立即进入原正常END，不写skip_turns、不移动到监狱、不绕过效果、014任务、强制整理、胜利及伙伴最后激活。END有待办时继续等待，不保证马上轮到下一人。防守者不会因此被替代执行其未来回合。

## 成功选卡与正式领取

成功后建立`kind/sourceType=THEFT_SELECTION`队首；此时卡仍在原处，没有预转移所有候选。道具仅HAND，伙伴ACTIVE/PENDING_ACTIVE，商店仅普通货架，不含望远镜预留品。

选择阶段candidate.cardId：商店为shelfSlotId，道具为原playerItemId，伙伴为原playerPartnerId；另有对应gameItemCardId/gamePartnerCardId与配置ID。**必须原样提交本队首编号，不把它当实卡ID。**使用RESOLVE_TURN_START_EFFECT+rewardId+cardId，或abandon=true。无关字段/缺rewardId拒绝，不用当前头自动替代旧阶段。

选择事务重新校验，解除原归属/货架并转移同一实卡为攻击方PENDING；旧实例保留STOLEN历史，未选卡不动。商店在同事务补普通三格，按原抽牌/洗回/不足策略，费用不额外扣；不是购买。

然后建立新的ITEM/PARTNER队首，sourceType=THEFT_TRANSFER、sourceId=theftId，只有**选定的一张卡**。新rewardId和candidate.cardId（此时为真实gameItemCardId/gamePartnerCardId）必须重新读取，不能重用选择阶段编号。遵守全局FIFO，不跳过更早队首。

第二次玩家主动领取后：道具新本人实例入HAND，伙伴新实例PENDING_ACTIVE、本人END最后激活，不是招募，回执不伪造partnerRecruit或招募付款。失去伙伴后当前团队属性/被动按真实持有重新算，但不追缴/重发已下发资源，不改已冻结判定或奖励。

满栏保留整理窗口，不自动弃牌。独立遣散仍2社交，无免费替换；刚扣满社交后可能付不起，必须按服务端资格选择合法整理或主动放弃。无法收取时不能以旧原子招募替换参数绕过。

选择前放弃：所有原卡留原处。选择后放弃：只将选中的一张实卡入弃牌，不退原主、不把所有候选丢掉。成功偷伙伴的本局一次计数在胜负确定时占用，后续放弃不返还。

正式领取/弃置后`result.rewardOutcomes[]`记录rewardId、kind、received/abandoned、card和actualGains（items/partners含新实例、配置、实卡ID；放弃为空）。初次结算的actualGains不冒充选卡所得；未领取不能显示到账。中止沿用原结束入口取消协调及未决判定，不补跑END、追溯恢复归属或改写原终局实卡历史。

## 公共轮询

仍使用/public-operations、/snapshot及原关闭入口，无新实时通道。新actionType=STEAL使用同一个flowId，参与双方独立checkId；公共flow.theft和`payload.theft`保存已公开协调状态，不用内部日志做观战源。公共待操作者读waitingForPlayerIds，按operationSeq顺序，不用createdAt合并。

事件：THEFT_PREPARED、THEFT_DICE_GENERATED、THEFT_SIDE_CONFIRMED、THEFT_RESOLVED、THEFT_CANDIDATES_REVEALED、THEFT_CARD_SELECTED、THEFT_SELECTION_ABANDONED、THEFT_REWARD_CLAIMED/ABANDONED、THEFT_CANCELLED，以及沿用SKILL_USED/REROLL_AUTHORIZED。技能的skill来源仍为本次真实角色/授权来源，WAITING_DRAW无旧点。

公共流程所有者是攻击方；被偷方从同局公共snapshot及自己的pending恢复窗口，不取得替攻击方关闭/操作权限。CLOSE仍仅隐藏对应当前公共流程，不取消业务、不退款；不等于本人confirm，也不放弃奖励。被偷方关本地窗口后，重开仍能恢复本人未决判定。轮询不等待动画/旁观确认。

判定结果先公布，随后成功候选；卡面在THEFT_CANDIDATES_REVEALED的selectionCandidates中，选择后通过receivedRewardId关联新的待领奖，正式领取才有rewardOutcomes实际所得。Selector可能有多张候选，但可取得份数只有1；不是多份奖励。已关闭/终结流程不被旧补读重新打开。

只用白名单：无原请求/哈希/凭据/未来点/隐藏牌序/未翻卡；公开卡面不授予代操作权限。状态、事件、实卡、费用、队首、确认、版本、幂等及公共序号同事务回滚。

## 错误和接入

资格码包括MIND_TOO_HIGH、SOCIAL_ALREADY_SPENT、TARGET_COOLDOWN、TARGET_CHECK_PENDING、PARTNER_THEFT_SUCCESS_LIMIT、NO_ELIGIBLE_CARD、NO_LEGAL_TARGET、THEFT_PENDING及原阶段/连接码。控制码包括DEFENDER_DRAW_FIRST、WAIT_BOTH_ROLLS、SIDE_CONFIRMED、THEFT_FINALIZED；甜贝儿非本人回合用THEFT_DEFENDER_CANNOT_REROLL。

写请求沿用统一错误码：PARAM_INVALID、ACTION_NOT_AVAILABLE、AUTH_PERMISSION_DENIED、GAME_REWARD_NOT_HEAD、GAME_REWARD_CAPACITY、GAME_STATE_VERSION_EXPIRED、REQUEST_ID_CONFLICT、CHECK_AUTHORIZATION_EXPIRED、CHECK_ALREADY_COMPLETED、CHECK_CANCELLED、CHECK_PROTOCOL_MISMATCH。schema缺失为GAME_ENGINE_SCHEMA_REQUIRED。客户端不解析中文msg推规则；失败后刷新本人pending/资格/队首，原请求结果未知才原样重试。

前端需新增：主动偷窃页（目标类型/具体玩家/六维）；被偷方窗口与等待提示；draw/confirm/改点/重投按本人资格；选卡与领卡两个FIFO页面及满栏整理；公共STEAL流程展示；最高/最低心灵双字段。不能复用旧偷窃即时结算DTO。本轮只交文档，未改Godot。

真实18条完整HTTP原包、空值/省略及重试例见[HTTP索引](CORE_9新偷窃_隔离HTTP样例.md)。实现/迁移/实际测试和未跑范围见[验收](CORE_9新偷窃_验收记录.md)。需要用户决策的点：无未决项；眼镜已确认基础7/8沿用减难度。
