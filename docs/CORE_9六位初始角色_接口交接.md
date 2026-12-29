# CORE_9 六位初始角色接口交接

2026-12-15内部实现调整：[统一技能分发与奖励调整V1](CORE_9统一技能分发与奖励调整V1_接口及验收.md)。当前10角色均保留现行时机、次数、数值与HTTP契约；本地未部署，未修改客户端。

2026-12-13公共表现增量，本地未部署：主动及条件被动/强制角色效果按实际生效发布，红方/机遇仍唯一SKILL_USED；无骰窗技能用空flowId，不能被本人提前return丢弃。角色资格/数值/回合不变，见[技能与因果字段](公共操作同步_技能接取购买_接口交接.md)、[服务级样例（非HTTP）](公共操作同步_技能接取购买_隔离样例.md)。未改Godot。

新偷窃V1本地扩展，未部署：被偷方仅自己的THEFT待确认点在双方已出点后允许红方/机遇；一方确认后禁止本人再改点。甜贝儿仍必须本人回合；夜灵等无关技能不因偷窃而放行。角色原次数/效果及其他业务不变，见[协调权限专项](CORE_9新偷窃_接口交接.md#技能版本和超时)。

状态：2026-12-11，本地实现、隔离小专项验收，尚未部署或线上验收。Godot源码未修改。本文JSON均为按真实DTO字段编写的**示意投影**，不是HTTP原包；省略项不代表服务端删除原字段。

2026-12-11资料补充：[完整隔离HTTP原包与字段解析](CORE_9六位初始角色_隔离HTTP样例.md)已补齐5条代表链、38条完整记录，含技能资格、甜贝儿空值、机遇普通/森林改点、橙羽实例关联、浊星改类和大布莱恩两种强制队首。只做最小H2取样，不改变本页接口或玩法；本文下方示意JSON仍不是原包。

## 范围与查询

仅EVENT_V2 / CORE_9_PUBLIC_SHOP。初始角色由4位增至10位；伙伴仍6位，道具仍21种42张，普通任务仍24项，公共货架最多3件。新增机遇骰子、大布莱恩、橙羽、循雨、蛋黄、浊星。丹青力量1、拖车固有负重+2保留；夜灵仍是主动额外回合。正负等式开局自动建立三选一FIFO，玩家自行选牌，不自动获得。

不新增URL。Bearer认证和本人权限不变：

- `GET /api/v1/games/{gameId}/player-view`：`data.engineState.characterSkillsVersion=1`、`characterSkills[]`为本人的技能资格；不是用movementRulesVersion推断。当前待骰仍在`data.engineState.pendingCheck`，队首在`pendingReward`。
- `GET /api/v1/games/{gameId}/partners?playerId=...`：原字段保留，每个`partners[].skills[]`提供稳定来源及资格；甜贝儿重投仍是`POST .../checks/{checkId}/reroll`，不改成角色技能动作。
- `GET .../checks/pending`：`data`为本人PendingCheckVO。GET只读，不初始化技能、不续约、不扣次数。
- `GET .../items?playerId=...`中的`items[].itemCategory`为本实例**当前有效第二分类**，手牌与装备均一致；商店未持有实卡仍显示本局模板分类。
- `GET .../players/{playerId}/movable-cells?actionType=USE_RAILWAY`中`costCoins`按蛋黄实际优惠返回，`costSpeed=1`不变。

`characterSkills[]`：`skillEffectId/skillName/sourceType/activationType/actionType`为string（非主动actionType为null），`sourceId`为long，`canExecute`为boolean，`unavailableReasonCode/unavailableReason`为string或null；`maxUses/used/remainingUses`为整数（不限本局次数的强制/开局技能maxUses及remainingUses为null）。`targets`与`categories`始终数组，空时为`[]`。存在本人待判定时有`check:{checkId,authorizationRound,stateVersion}`，无判定则省略check。

`activationType`：ACTIVE / FORCED_START / PASSIVE。被动或强制阶段技能不通过USE_CHARACTER_SKILL，不能把`canExecute=false`误读为被动未生效。大布莱恩操作入口是当前队首。

```json
{
  "characterSkillsVersion": 1,
  "characterSkills": [{
    "skillEffectId": "CHARACTER_CHANCE_DICE_CHECK_RESULT_PLUS_3",
    "skillName": "特权", "sourceType": "CHARACTER", "sourceId": 101,
    "activationType": "ACTIVE", "actionType": "USE_CHARACTER_SKILL",
    "canExecute": true, "unavailableReasonCode": null, "unavailableReason": null,
    "maxUses": 2, "used": 0, "remainingUses": 2,
    "check": {"checkId": 51, "authorizationRound": 0, "stateVersion": 12},
    "targets": [], "categories": []
  }]
}
```

伙伴`skills[]`包含`skillEffectId,skillName,skillText,sourceType=PARTNER,playerPartnerId,activationType,canExecute,unavailableReasonCode,actionType`；甜贝儿额外有`checkId,authorizationRound,nextSocialCost,chain`，无待判定时为null。`chain`复用原PendingCheckVO.rerollChain，表示同check的一条免费→付费链。PENDING_ACTIVE返回PARTNER_PENDING_ACTIVE；未开放羁绊SKILL_NOT_ADMITTED；普通被动PASSIVE_SKILL，不伪造发动按钮。技能名无独立配置字段时可为null，保留原skillText用于展示。

## 主动技能提交

统一`POST /api/v1/games/{gameId}/actions`：`playerId/stateVersion/requestId/actionType/payload`不变。一次新操作用新requestId；网络重试保留完整原请求体及路径，不能修改stateVersion后仍复用同ID。旧响应原样重放；不同内容返回REQUEST_ID_CONFLICT。

### 机遇骰子与保留的红方

```json
{"playerId":7,"stateVersion":12,"requestId":"chance-use-1","actionType":"USE_CHARACTER_SKILL","payload":{"skillEffectId":"CHARACTER_CHANCE_DICE_CHECK_RESULT_PLUS_3"}}
```

`payload={}`也保留；不接收客户端dice、modifier、结果、费用。只有本人当前SERVER_DICE_V1、ROLLED、合法待确认轮可发动。客户端必须等本机动画停稳，服务端不验证动画帧、不添加延时/动画上报。

机遇每局2次，每次最终数值+4，同轮可用两次，成功也可用。稳定effect ID中的PLUS_3仅为历史身份，不表示当前加3。费用为0，不延长期限、不改准备属性/难度、不提前发奖。技能响应新增可省略的`data.characterSkill`，本次技能才有；其`skillEffectId/skillName/used/remainingUses`是实际结果，不是客户端计算。

```json
{
  "characterSkill": {
    "effectCode":"CHARACTER_CHANCE_DICE_CHECK_RESULT_PLUS_3",
    "skillEffectId":"CHARACTER_CHANCE_DICE_CHECK_RESULT_PLUS_3","skillName":"特权",
    "checkId":51,"authorizationRound":0,"amount":4,"skillBonus":8,
    "rawDice":2,"effectiveDice":2,"finalValuePreview":12,"used":2,"remainingUses":0
  },
  "pendingCheck": {
    "checkId":51,"stateVersion":14,"authorizationRound":0,"diceState":"ROLLED",
    "currentRoll":{"authorizationRound":0,"rawDice":2,"effectiveDice":2,
      "skillBonus":8,"skillEffectSource":"CHARACTER_CHANCE_DICE_CHECK_RESULT_PLUS_3","finalValuePreview":12}
  }
}
```

上例假设冻结属性2、原修正0；该currentRoll投影省略原有generatedAt等字段。原随机点及基础有效点仍1～6，`skillBonus`是另加的4/8，不把原骰改成10；最终普通判定的modifier含本轮额外加成，finalValue按原算法唯一计算。WORK、QUEST、PARTNER_RECRUIT、FOREST_MOVE及现行STORYBOOK均可用；不开放新的投骰业务。

森林没有属性/难度/成功失败；机遇后`directionDice=min(6,effectiveDice+skillBonus)`，例如原骰2、加成8，方向采用6，向右偏。森林currentRoll及characterSkill返回directionDice、不返回finalValuePreview；最终`data.effectiveDice=6`和movement为权威采用值，raw/submittedDice仍保留原随机2。

合法甜贝儿重投授权成功才清除本轮加成及有效点，WAITING_DRAW省略currentRoll；已花角色次数不返还。再次draw按原规则自然出点，不继承+4/+8。授权失败保留原点、加成、费用与期限。红方仍是本轮effectiveDice改6（含6→6），不是固定下一投；不改变其他技能时序。初始120秒、重投成功重置120秒、软截止及后台规则不变。

公共轮询仍只覆盖原有投骰流程。机遇`SKILL_USED.payload.skill`取本局角色副本，effect为CURRENT_ROLL；`payload.check.currentRoll`新增白名单skillBonus、skillEffectSource、directionDice、finalValuePreview。不增加一次投骰事件、不扩大故事书或其他UI广播范围；后台确认使用已存的当前加成。

### 橙羽

```json
{"playerId":7,"stateVersion":20,"requestId":"orange-accept-1","actionType":"USE_CHARACTER_SKILL","payload":{"skillEffectId":"CHARACTER_ORANGE_FEATHER_ACCEPT_QUEST_ANYWHERE","questId":138}}
```

`questId`正整数，必须当前公共任务板真实候选。查询targets为`[{offerId,questId}]`，正常ACCEPT_QUEST地点不可用时，此技能可独立可用。只绕过接取地点；MIDDLE、本人回合、无待骰/FIFO、1社交、个人任务上限2及候选检查不变。READY_TO_SUBMIT仍占栏。成功接取才扣1社交并耗一次；失败不耗。响应characterSkill含questId/used/remainingUses，questUpdates为新真实任务实例。不是先占一次技能再打开板。

### 浊星

```json
{"playerId":7,"stateVersion":23,"requestId":"turbid-item-1","actionType":"USE_CHARACTER_SKILL","payload":{"skillEffectId":"CHARACTER_TURBID_STAR_CHANGE_ITEM_CATEGORY","playerItemId":91,"targetCategory":"法器","originalCategory":"书籍"}}
```

playerItemId必须正整数，targetCategory从服务端categories取值；originalCategory可省略，提供时只做与当前有效分类的一致性检查。targets包含`playerItemId,itemId,gameItemCardId,location,effectiveCategory`，仅本人本局真实归属和实例绑定一致的HAND/EQUIPPED。成功一次消耗本局一次，响应characterSkill含原/新分类和expiresPersonalTurn（long）。本个人END到期，只改第二分类，不改EQUIPMENT/CONSUMABLE或装备/药剂效果；不改公共模板、其他同名实卡。

042提交和伙伴杂物支付读取同一有效类别，但不能以改分类绕过HAND限制。已装备道具不能直接交付、不会自动卸装，非法请求不换扣其他卡、不耗技能。到期后读取恢复原副本类别，查询不写失效。

## 大布莱恩强制阶段待办

本人START资源刷新后、原伙伴及法杖→拖车处理前，持久化队首`kind=CHARACTER_START,sourceType=BRIAN_START`，六选一。只能RESOLVE_TURN_START_EFFECT，不可abandon，不可跳到普通行动。cardId是服务端**本次选择编号**（不是角色ID/实卡ID），必须原样提交当前候选。

```json
{"playerId":7,"stateVersion":31,"requestId":"brian-start-1","actionType":"RESOLVE_TURN_START_EFFECT","payload":{"rewardId":82,"cardId":2}}
```

`data.engineState.pendingReward`（或行动回执`data.playerViewState.engineState.pendingReward`）投影：

```json
{"rewardId":82,"playerId":7,"kind":"CHARACTER_START","sourceType":"BRIAN_START",
 "canResolve":true,"hasAuthority":true,"canExecute":true,"canAbandon":false,
 "reasonCode":"BRIAN_ATTRIBUTE_REQUIRED","heldCount":0,"loadCapacity":2,"needsOrganization":false,
 "candidates":[{"cardId":2,"attributeType":"SPEED","ownValueBefore":2,"ownValueAfter":3,"amount":1,"canExecute":true}]}
```

上例仅列六个候选之一。角色自身对应属性+1，再与ACTIVE伙伴取最高，之后沿既有装备/效果层叠；角色魔法2→3、伙伴魔法5时团队仍5。SPEED/SOCIAL特例另给本回合已发余额+1一次；STRENGTH给角色基础负重+1。普通药剂、蛋糕、拖车仍不补余额。

本人END先完成原结束效果，再统一到期移除此临时属性；不追缴已发资源。如容量回落超载，`kind=FORCED_ORGANIZE,sourceType=BRIAN_END,reasonCode=LOAD_CAPACITY_EXCEEDED,needsOrganization=true`，候选含`cardId,playerItemId,itemId,location`，同时返回heldCount和loadCapacity。

只能RESOLVE_TURN_START_EFFECT选本人物品或DISCARD_ITEM+playerItemId逐件免费丢弃；不可abandon，不可移动/交易/遣散等。丢一件后仍超载是合法中间状态，当前队首继续阻塞；达到容量才关闭并继续END、胜利与伙伴最后激活，不另扣社交/普通整理次数。丢弃装备真实移除其效果并重新计算容量（如拖车离队导致进一步降低），不能仅按丢弃件数推测。离线10秒后的原系统规则随机选当前合法项，强制整理持续至合法，不伪造玩家主动放弃。

查询/重连不新建待办。每个人回合（含额外、跳过的回合）独立处理，持久化阶段执行去重，START仍由法杖先于拖车；玩家自己的队首只向本人提供选项。

## 自动被动

- 循雨：实际位置改变并真实到达WEATHER_FACTORY，源XUN_FIRST_WEATHER_FACTORY，COINS_GAINED +4，一局一次；原地、被拒/回滚和再次到达不发，不能手动发动。
- 蛋黄：稳定code INITIAL_EGG_WHITE、effect CHARACTER_EGG_WHITE_FREE_RAILWAY_2，不因显示名重命名。前两次成功USE_RAILWAY免金币，仍每相邻站1行动值。movable-cells费用、执行、`data.movement.costCoins/coinsAfter`一致，0金币可乘；之后正常1金币。免费时不伪造COINS_SPENT，真实优惠次数随原事务提交。
- 丹青仍用原胜利门槛/减值体系；夜灵USE_CHARACTER_SKILL仍主动登记额外回合，不会自动获得。

## 错误、事务和配置

稳定资格原因：PASSIVE_SKILL、SKILL_USES_EXHAUSTED、NOT_YOUR_TURN、GAME_PAUSED、MIDDLE_REQUIRED、REWARD_PENDING、CHECK_PENDING、SERVER_ROLLED_CHECK_REQUIRED、ROLLED_CONFIRMABLE_REQUIRED、SOCIAL_NOT_ENOUGH、QUEST_CAPACITY_FULL、NO_QUEST_OFFER、NO_LEGAL_ITEM、GAME_FINISHED。资格只是展示，提交重查；服务端拒绝用现有ACTION_NOT_AVAILABLE，参数或目标类别不合法PARAM_INVALID，归属不符AUTH_PERMISSION_DENIED，强制放弃GAME_REWARD_ABANDON_FORBIDDEN，版本/请求冲突沿用GAME_STATE_VERSION_EXPIRED/REQUEST_ID_CONFLICT。

仍先锁对局再锁判定，动作、次数、实卡、效果、事件、版本与幂等同事务；后续事件故障整体回滚。技能推动版本时同步合法待判定，原HTTP回执不改写；不重做完整投骰框架。

无需新增表/字段/结构迁移。使用现有game_player_runtime.skill_used（整数次数）、game_runtime_effect JSON、game_phase_execution以及pending_game_check.preparation_json。新局角色副本冻结rules与characterSkillRulesVersion=1，并保留sourceSkillText；不改已有局副本、manifest或历史响应，不新增旧批次兼容。

已有模板需[只读核验](/D:/ES/src/main/resources/db/core9_initial_characters_20261211_preflight.sql)和经另行批准的[精确配置差量](/D:/ES/src/main/resources/db/core9_initial_characters_20261211.sql)：仅101.skill_text、106.name/skill_text，保留updated_at和其他列。不能重导seed。脚本需审核目标库、停写和无未知触发器；异常原值停止，不以SQL强行改任意模板。回退需根据执行前实际核验恢复确实改变的三字段，不批量恢复其他配置；有新角色局时不能直接退回不理解这些角色的旧程序。

客户端适配只交文档：技能列表用服务端资格、选择项和剩余次数；投骰动画结束后才能点改点；展示raw/effective/skillBonus及森林采用值；用原FIFO处理两种强制角色待办，强制整理不可关闭成已完成。心跳和不确定请求的原单重试不变。Godot尚未实现本批UI，未宣称公网支持。

实际验证及未跑范围见[验收记录](CORE_9六位初始角色_验收记录.md)。需要用户决策的点：本轮未发现。
