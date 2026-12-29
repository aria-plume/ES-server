# CORE_9 偷窃四道具接口交接

2026-12-14，本地后端完成、尚未部署，Godot未适配本批。仅新增1001、1002、1021、1028；不恢复旧偷窃，不新增监狱格或关闭内容。现有CORE_9角色/伙伴/任务、权威投骰、费用、FIFO、公共轮询及正常END继续沿用。

## 范围和配置

新局明确准入28种普通商店道具、每种2张，共56张；公共货架仍最多3件。旧局不补卡、不改manifest或副本。四张公共模板已存在且数值符合本批规则，不需要配置增量或结构迁移；只读核对见`src/main/resources/db/core9_theft_items_preflight.sql`，不是安装/清理脚本。此前`game_theft`及完整CORE_9既有结构仍是前提，不能据此跳过旧功能必需结构。

|配置ID|名称|类型/价格买卖|本批效果|
|---|---|---|---|
|1001|天角兽护身符|EQUIPMENT，3/2|每件生效心灵-1；仅发起方偷窃最终总值+2，不改骰面|
|1002|黑色玄石王座碎片|EQUIPMENT，3/2|每件生效心灵-1；偷玩家时可在准备前禁用对手一个不同的生效实例|
|1021|面具|CONSUMABLE，1/0|偷窃失败后可消耗指定手牌免罚；不是普通USE_ITEM|
|1028|蝴蝶结|EQUIPMENT，3/2|每件心灵+1；最终最高有效心灵≥5时，不可被对手主动选中|

六维仍由现有属性算法分层计算；耳机只翻倍装备正六维，不翻倍负心灵或护身符判定+2。机器使手牌装备生效时，装备仍为HAND。未开放反派伙伴不引入保护例外，蝴蝶结替代招募方式仍关闭。

## 资格、目标和准备

读取仍是认证`GET /api/v1/games/{gameId}/player-view`。打开页面不写入；完整基础协议见[新偷窃V1](CORE_9新偷窃_接口交接.md)。

`data.engineState.theft.targets[]`保留原字段，增量：

|字段|类型|意义|
|---|---|---|
|theftModifier|integer|当前发起方护身符总加值；与所选最高属性值、骰面分别计算|
|disableLimit|integer|当前可选禁用的最大实例数；地点目标为0|
|disableCandidates|array|仅合法玩家目标且有碎片时列出的当前可选实例；其他情况[]|

每个禁用候选含`instanceType: ITEM/PARTNER`、`instanceId:long`。ITEM另含`playerItemId/gameItemCardId/itemId:long, location: HAND/EQUIPPED`；PARTNER另含`playerPartnerId/gamePartnerCardId/partnerId:long`。两类实例ID不是同一命名空间，不能单独按数值去重。卡图按配置itemId/partnerId映射。

只列ACTIVE伙伴和实际有效装备；PENDING_ACTIVE伙伴及因真实伙伴存在而失效的机器不列。机器使之生效的HAND装备可列。选择后，双方属性在准备事务中冻结；禁用唯一有效机器会失去其提供的手牌效果，另有未禁用机器则保留。禁用伙伴不等于离队，不触发“无伙伴”。所有权、容量、剩余资源和全局面板不因临时禁用改变；重投不扩大范围，结束/取消后不存在持续禁用。

蝴蝶结先于禁用选择校验，不能先禁用保护来源再选择对手。保护目标保留灰态：偷窃targets、applePieTargets及paperPenTargets按各自原范围保留候选，并给出`canExecute=false, unavailableReasonCode=TARGET_BOW_PROTECTED, unavailableReason:string`。没有保护时原因字段为null；原全局行动/范围条件仍需满足。写入再次同源校验，不能绕过、扣费或替换目标。此保护不影响查看、自用、偷地点或非指向性效果；现有通用FORCED_TARGET执行也复用同一资格校验。

仍为`POST /api/v1/games/{gameId}/actions`，外层`requestId/playerId/stateVersion/actionType/payload`不变。`STEAL.payload`保留`targetType/attributeType`及玩家目标的`targetPlayerId`，可选新增：

```json
{"targetType":"PLAYER_ITEM","targetPlayerId":202,"attributeType":"MIND","disabledTargets":[{"instanceType":"ITEM","instanceId":901},{"instanceType":"PARTNER","instanceId":902}]}
```

上段仅字段示意，非HTTP原包。`disabledTargets`可不传，表示不用；传入时必须为数组，单项仅允许instanceType/instanceId，ID为正整数，数量不能超过实际生效碎片，不能重复或选失效实例。地点偷窃不提交该字段。所有选择在同一次STEAL内确认，不新建选择接口。

本人`pendingCheck.preparation.disabledTargets/theftModifier/modifierSources`是冻结证据。公开`theft.attacker/defender`亦含`disabledTargets/modifierSources`白名单：双方都显示同一禁用清单，但实际只剔除防守方；护身符仅攻击方modifier有加值，defender.modifier不加。modifierSources逐实例含playerItemId/gameItemCardId/itemId/amount。所有最终数值以服务端为准，重投不再次累加护身符。

## 面具与原地处罚

只有最终偷窃失败才检查实际攻击方的通用免罚资格，不能依据“最后点确认的是谁”决定受罚人。没有资格立即处罚；有资格创建原FIFO的`kind/sourceType=THEFT_PENALTY`队首，不提前END。此时协调记录status为REWARD_PENDING，**stage=PENALTY_CHOICE**，waitingForPlayerIds只含攻击方。

本人从`data.engineState.pendingReward`读取rewardId及candidates；每个candidate.cardId就是可消耗的真实playerItemId，另有itemId/gameItemCardId/effectId/sourceType/expiresAt。只有本人能操作，其他玩家候选数组仍为空；公开结果只含经白名单挑出的免罚来源，不透传内部记录。

确认选择仍用/actions：

```json
{"actionType":"RESOLVE_TURN_START_EFFECT","payload":{"rewardId":301,"cardId":901}}
```

拒绝使用（接受处罚）：

```json
{"actionType":"RESOLVE_TURN_START_EFFECT","payload":{"rewardId":301,"abandon":true}}
```

上两段仅payload示意，必须另带真实playerId/stateVersion/requestId。不是USE_ITEM，也不增加playerItemId请求字段；有多张时只消耗选定一张，不替扣。关闭UI不是拒绝，不能隐藏或跳过队首。

最终判定/免罚行动回执的`data.theft.result.penalty`及公共`payload.theft.result.penalty`：

|字段|类型/语义|
|---|---|
|status|string：WAITING_CHOICE、EXEMPTED、PUNISHED|
|canExempt|boolean，失败时检查所得的资格快照，不是事后再次使用许可|
|sources|array，失败时真实手牌来源，含playerItemId/gameItemCardId/itemId/effectId|
|reasonCode|string：EXEMPTION_CHOICE_REQUIRED、MASK_USED、EXEMPTION_DECLINED、EXEMPTION_TIMEOUT、NO_PENALTY_EXEMPTION|
|punishment|string，HELD_IN_PLACE_END_TURN；处罚类型，不表示WAITING_CHOICE时已执行|
|consumedItems|array，使用成功才有指定实卡身份，否则[]|
|expiresAt|string，本次服务端失败时刻起独立30秒，未提供选择时省略|
|rewardId|long，有选择待办才出现；不是checkId/flowId|
|resolvedAt|string，处理已有选择后出现；立即无资格分支省略|
|endApplied|boolean，是否已请求进入正常END；不代表END中的全部后续待办已结束|

`success=false`只能说明偷窃失败，不能当作已经关押。WAITING_CHOICE禁止继续普通操作、整理或END；EXEMPTED弃一张面具、不关押、不强制结束，回到本回合MIDDLE；PUNISHED原地受罚后且只一次进入正常END。处罚自身不移动、不发布ARRIVE_CELL，不增skip_turns或虚构监狱格；原冷却/已付社交不撤销。失败的actualGains不是成功收入。

30秒不因普通GET、动画、重连或心跳续期，在线/离线均处理。旧掉线10秒兜底不会提前替玩家弃面具。期限到达后即使玩家抢先提交，按超时接受处罚处理，不消耗面具；请求与扫描共用对局锁。系统扫描可能有既有调度延迟，不承诺毫秒级执行。

公开仍用轮询v2，不新增通道/URL：THEFT_RESOLVED公布本次成败和处罚当前状态，新增THEFT_PENALTY_RESOLVED公布免罚或处罚决定，actor为真正的攻击方。有效使用同时写一次ITEM_DISCARDED，不伪装ITEM_USED或再次成功偷窃。内部发布去重标记不外露。END可因原效果/任务/强制整理/FIFO暂停，客户端继续按权威phase/队首处理，不猜测立即轮到下一人。

## 拒绝、重试及验证边界

沿用ACTION_NOT_AVAILABLE、PARAM_INVALID、GAME_REWARD_NOT_HEAD、GAME_PHASE_BLOCKED、GAME_STATE_VERSION_EXPIRED、REQUEST_ID_CONFLICT等原错误；TARGET_BOW_PROTECTED为目标原因码，MASK_NOT_AVAILABLE为选定来源失效原因，THEFT_PENALTY_DEADLINE_EXPIRED为候选过期原因。无权或失效实例不能替扣；不存在新专用HTTP错误包装。

网络结果未知用原requestId、路径、完整请求体原样重放，不改版本或选择；新的选择必须新requestId。状态、判定、实卡、FIFO、处罚、END、事件、公共序号、版本和幂等回执仍在同一事务，后续写入失败整体回滚。查询无副作用。

本批仅做新增分支最小隔离H2服务级专项，不是HTTP/公网/Godot验收。[实际服务级响应及读取路径](CORE_9偷窃四道具_隔离样例.md)、[验收与未覆盖范围](CORE_9偷窃四道具_验收记录.md)。客户端后续需接入目标灰态、按实例选择禁用、面具30秒窗口及三种处罚状态；不能依据success=false提前播放已受罚或自行END。

需要用户决策的点：本轮未发现。
