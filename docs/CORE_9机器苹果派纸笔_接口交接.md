# CORE_9 机器、苹果派、纸笔接口交接

2026-12-14本地未部署增量：[偷窃四道具](CORE_9偷窃四道具_接口交接.md)。苹果派/纸笔原范围候选增加canExecute及unavailableReasonCode/unavailableReason，受蝴蝶结保护的对手保留置灰且提交重验；机器HAND装备可在本次偷窃判定中被碎片临时禁用，不改变真实位置/容量。下文24种是前批历史范围，新局当前28种56张。

2026-12-12：正式后端源码本地完成，未部署。1006、1019、1022在完整链验证通过后加入明确准入名单；新局24种道具、各2张共48张，不按enabled批量开放。真实模板价格：机器买3卖2，苹果派买2卖0，纸笔买2卖1。其他卡、角色、任务不扩充。Godot未修改、未适配本批。

复用 `POST /api/v1/games/{gameId}/actions`，完整请求仍为 `requestId/playerId/stateVersion/actionType/payload`，身份由Bearer及本人归属校验。下文payload是契约说明，**实测完整原包见[HTTP索引](CORE_9机器苹果派纸笔_隔离HTTP样例.md)**，不把说明片段冒充原包。库存仍读 `/items?playerId=...`，权威阶段、目标、状态及FIFO读 `/player-view`，任务读 `/quests?playerId=...`。

## 1006 机器

沿用普通 `EQUIP_ITEM {playerItemId}`、`UNEQUIP_ITEM {playerItemId}`。只有机器本身真实EQUIPPED且没有ACTIVE或PENDING_ACTIVE真实伙伴，才使HAND中的已准入装备完整生效。手牌机器不启动机器；多台机器不重复同一实例。统一资格读取复用现有装备效果：六维、耳机正向加成倍增、眼镜难度、拖车负重、宠物伙伴栏、法杖/拖车START以及故事书提交时锁定机会。

生效手牌仍为HAND，实卡状态不伪装为EQUIPPED、不占额外装备栏、不发布伪卸装事实；仍可依法出售、被偷、交任务、支付、弃置或正常装备。消耗品不自动使用，未准入卡不因此开放。属性变化不补发或回收已发的本回合行动/社交。

`items[].equipmentState` 最小扩展：

| 字段 | 含义 |
| --- | --- |
| effectActive | 当前此实卡装备效果是否生效；有真实伙伴时机器自身也为false |
| effectActivationSource | NONE、EQUIPPED或MACHINE |
| machinePlayerItemIds | 通过机器生效时的真实机器实例ID数组；其他情况为空 |

原location、playerItemId、gameItemCardId等身份照旧。拖车原state/speedDelta/loadDelta/baseLoadBonus保留，HAND经机器生效时也返回真实固有负重。真实卸拖车仍按原规则清除转换；若机器资格仍成立，HAND固有加成继续生效。故事书只在正式SUBMIT时有效才锁定机会；锁定后不因后续失效追回。

主动卸机器、出售/支付/弃置有效装备、接取真实伙伴等导致容量不足，整笔请求报GAME_REWARD_CAPACITY并回滚，先整理再重试。被动合法失去（例如被盗手牌拖车）不拒绝对手已合法操作，追加原FORCED_ORGANIZE FIFO，sourceType=MACHINE_PASSIVE_LOSS，归受影响玩家。原队首不覆盖；该队首轮到本人后可免费用RESOLVE_TURN_START_EFFECT选原候选cardId，或DISCARD_ITEM弃本人道具；仅这个来源允许非本人回合整理，不给攻击者权限，不开放其他行动。pendingReward新增organizationSocialCost=0、organizationOutOfTurn=true；其他来源organizationOutOfTurn=false。达到容量后自动恢复原流程，当前玩家不被换成整理者。

## 1019 苹果派

不是1016蛋糕。只在现有本人普通行动窗口USE_ITEM（或原PLAY_ITEM别名），不能插入待骰或FIFO。一次成功只耗一张，二选一且严格参数：

| useMode | payload全部字段 | 结果 |
| --- | --- | --- |
| SELF | playerItemId、useMode=SELF | 本个人回合力量、速度、社交各+2；不补资源 |
| THROW | playerItemId、useMode=THROW、targetPlayerId | 仅目标下一本人回合跳过一次；使用者不同时加成 |

目标须对手，在同格或至多两步合法普通道路路径内。只走NORMAL/EVERFREE普通边并遵守格子封锁、通行与所需道具；不跨缝、不走铁路、不用法杖/传送缩短，不读取剩余行动、不实际移动或掷森林骰。查询与提交复用相同范围逻辑。

`engineState.applePieTargets[]`：持有HAND苹果派时给出targetPlayerId/userId/cellId，否则空数组。目标列表只表示范围候选，不取代全局行动资格。`engineState.applePieStates[]` 是状态展示，不伪装成两回合数值药剂，字段为effectId、itemId、sourcePlayerId、playerItemId、gameItemCardId、operationId、affectedPlayerId、pendingSkipTurns、effectiveAt、clearAt、status，消费后另有appliedPersonalTurn。

命中后status=PENDING_NEXT_TURN，pendingSkipTurns=1，effectiveAt=NEXT_PERSONAL_START，clearAt=CONSUMED_AT_NEXT_PERSONAL_START。重复命中不累加、不替换待跳过状态来源或推迟消费；每次合法新使用仍消耗所用那张牌。目标START消费一次，若原流程中尚可观察到跳回合阶段，则status=SKIPPING_THIS_TURN、pendingSkipTurns=0、clearAt=OWN_END。正常跳回合END后不再返回该状态；可能在同一个END请求内完成，客户端不能要求一定看到中间态。必要END照旧，既有额外回合与skip_turns时序不改，轮询不延期。

## 1022 纸笔

本人普通窗口使用，不付偷窃费用、不对抗投骰、不设偷窃冷却/失败处罚。UI先选同格对手，再选其普通任务实例。持有HAND纸笔时，`engineState.paperPenTargets[]` 每项有targetPlayerId及quests[]；任务字段为playerQuestId、questId、gameQuestCardId、progress、status、configuration。仅仍真实持有的PUBLIC任务IN_PROGRESS/READY_TO_SUBMIT可选，不含已提交完成任务。必须使用服务端实例身份；提交重新核验归属、同格及状态，不能按名字猜。

`USE_ITEM` payload严格为 `{playerItemId,targetPlayerId,playerQuestId}`，ID均正整数。选UI目标本身不耗卡；成功请求一次耗纸笔，旧任务实例标TRANSFERRED，原主人立即不能提交。同一张game_quest_deck实卡从HELD转PENDING，归接收方QUEST FIFO，sourceType=PAPER_PEN、sourceId=旧playerQuestId。候选cardId是任务实卡ID，另有questId/fromPlayerId/fromPlayerQuestId，不能用模板ID替代。

接收方处理原FIFO：`RESOLVE_TURN_START_EFFECT {rewardId,cardId}` 确认，或 `{rewardId,abandon:true}` 放弃。rewardId必填，未知字段拒绝。确认复用原奖励接取初始化，创建独立playerQuestId，progress从0开始，旧判定成功记录/累计资源/目标进度/停留/达标锁定/冻结奖励均不继承。旧运行历史留存，不复制实卡；无普通任务板地点/接取费用。

个人任务栏满（含READY占位）时，只能放弃这张待领取任务，不允许借本队首先放弃原个人任务腾位，不自动替换、不退原主人。放弃将该实卡进入正常弃牌循环，无未接取任务的个人放弃费用/惩罚。读取原pendingReward的rewardId、候选canExecute/canAbandon、不可用原因；不要绕过权威队首。

## 拒绝、结果未知及恢复

仍使用PARAM_INVALID、AUTH_PERMISSION_DENIED、ACTION_NOT_AVAILABLE、GAME_PHASE_BLOCKED、CHECK_ROLL_PENDING、GAME_REWARD_CAPACITY、GAME_REWARD_NOT_HEAD、GAME_STATE_VERSION_EXPIRED、REQUEST_ID_CONFLICT等现有错误。业务拒绝在实测中HTTP为200且code=0/errorCode，成功code=1；不要把HTTP200视作业务成功。

结果未知时原requestId、路径、完整请求体原样重试；成功回执按原幂等记录重放，不二次耗卡、移卡或叠状态。纸笔不要为恢复UI再次转移；GET当前player-view/quests，按当前版本和FIFO恢复领取。迟到的历史成功回执不能覆盖更新版本状态。尚未发出使用请求时只保留本地选择，目标变化重新查询。本批复用原轮询/FIFO，不增加新URL或Godot流程。

无本批新增结构迁移，复用现有运行效果、FIFO、任务实例及实卡生命周期；新偷窃的game_theft迁移仍是此前功能的先决条件。本批只交付只读模板预检SQL，未操作运行库。验证边界与复现命令见[验收记录](CORE_9机器苹果派纸笔_验收记录.md)。
