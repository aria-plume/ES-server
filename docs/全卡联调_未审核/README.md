# 全卡联调：当前可调用契约

状态：`UNREVIEWED_LOCAL`。本页为客户端对齐清单，不是规则审核或发布批准。本轮仅按追加授权窄改EngineHttpBoundary的/bosses旧封锁、BossReviewService的本人和煦资格及反派判定/冥影最新对抗回执投影，并补相关最小测试；不改支付、玩法、表结构、控制器或客户端。真实HTTP样例另列，不把下面参数说明当原包。

## 当前版本与证据边界

先前[伙伴交接](../伙伴全卡未审核_集成交接.md)是第一批范围，那里“074不开放”“仅1036调查道具”已被[调查与任务后续交接](../调查与任务全卡未审核_集成交接.md)扩展；当前为68任务（60公共、8宝藏）、21调查实卡、39伙伴及7反派。废弃031～036不恢复。开发1号正在调整普通调查翻3选1、铁路低保，本轮样例必须写清取样哈希，不能冒充这些改动的最终验收。

本页包含现行源码契约及代表HTTP取样，结果见[检测记录](检测记录.md)；缺项如实保留。旧专项的服务级/H2通过与当前真实HTTP是不同证据。不得从旧target/classes直接启动充当当前版本。

## 读取入口及字段层级

统一包装沿原`code/msg/data/errorCode`，成功业务码为1。Authorization使用当前登录Bearer；样例不保存令牌、密码或注册用户名。业务拒绝读取`errorCode/msg`，HTTP状态以实际回执为准，不能一律推断为4xx。

下表`G`表示`/api/v1/games/{gameId}`，`P`是本人游戏玩家ID，不是userId。

| HTTP | 数据位置与用途 | 权限/注意 |
| --- | --- | --- |
| GET G/player-view | `data.stateVersion/players/engineState` | 登录同局；engineState是本人视角，不能当公开DTO广播 |
| GET G/players/{targetPlayerId}/public-detail | `data.quests/items/partners/stateVersion` | 同局可查任一目标，独立白名单；无私人支付/操作资格/冻结奖励 |
| GET G/partners?playerId=P | `data.partners/team/dismissal/stateVersion` | 仅本人；伙伴实例、skills、identity和动态栏位 |
| GET G/items?playerId=P | `data`现有背包DTO | 仅本人；行动的playerItemId从实例取，不用模板itemId代替 |
| GET G/quests?playerId=P | `data`现有任务DTO及目标/条件 | 仅本人；playerQuestId与questId不同 |
| GET G/quest-offers?playerId=P | 当前公共板及本人资格 | 候选不等于已接取，公共板仍3格 |
| GET G/shop/current?playerId=P | 货架/原价/资格 | shelfSlotId不同于实卡gameItemCardId |
| GET G/available-actions?playerId=P | `data[]:actionType/available/reason` | 动作总门禁，仍须技能/目标/队首的细资格 |
| GET G/checks/pending | `data`为本人待骰或null | 不代操作他人；恢复时重读版本/授权轮 |
| GET G/checks/preview | query含actionType，按需questId/playerQuestId/targetCellId/attributeType | 预览不消费，也不保证提交时仍可执行 |
| GET G/bosses | `data`与`engineState.partnerReview.boss`同形 | 原遗留拦截已窄修，修复后HTTP结果见检测记录；仍需登录同局，不是旧GameBossListResponse |
| GET G/public-operations[?cursor=&limit=]，/snapshot | 原公共流程流与快照 | `publicOperationVersion=2`、POLLING；不承诺每个新模块都有独立演出 |
| GET G/action-logs、G/check-logs | 原行动/判定日志 | 辅助恢复，不能从日志文本反推授权 |

直接player-view：`data.engineState`。行动回执：`data.playerViewState.engineState`。判定确认回执也从其`playerViewState`恢复最新状态。常用字段：`phase/phaseCursor/currentPlayerId/personalTurnNo/pausedReason/pendingCheck/pendingReward/availableActions/partnerReview`。

`partnerReview`各key：boss、economy、investigation、partnerQuests、performance、steal、team，以及trials、contracts、journey、questDuel、treasureQuests、relics、wish（以实际返回为准）。它们是模块视图，不授予额外操作权限。内部Map的snake_case字段保持实际返回，不自行转换成虚构VO。

缺失/null表示本视角无该状态或字段未投影，不能当0/成功/待办已完成。空列表表示本次无候选；他人队首candidates为空不代表队首不存在。伙伴原始属性`-`/null保留，明确0才按0展示。`PENDING_ACTIVE`占栏而不提供ACTIVE效果；identity还可能禁用技能/羁绊，不能只按status判断。

## 提交、版本、队首和恢复

所有业务写入口为`POST G/actions`：

```json
{"requestId":"唯一操作身份","playerId":1,"stateVersion":20,"actionType":"USE_PARTNER_SKILL","payload":{"playerPartnerId":7,"skillEffectId":"服务端返回的effectId","parameters":{}}}
```

这是结构示意。成功后读`data.newStateVersion/playerViewState/nextAvailableActions/pendingCheck/playerFacingMessage/logs`，以及存在时的`partnerSkill/partnerRecruit/resourceExchange/questSettlement`等已定义回执。招募实际支付在`data.partnerRecruit.payment`；未填充的partnerRecruitment不能当支付回执。模块execute/PendingHandling任意Map不会自动成为新的顶层DTO；例如074没有HTTP顶层continued/paidCoins。

结果未知：原requestId、路径、完整body原样重试；不要为同一笔重新生成ID。明确版本过期后刷新并为新的操作生成新请求；不能修改旧requestId对应body。迟到旧局回执按gameId隔离。

优先恢复本人`pendingCheck`，再处理全局FIFO的`pendingReward`。待骰为`POST G/checks/{checkId}/confirm`；服务端需再次出点时`/draw`，合法甜贝儿重投为`/reroll`。三者body均为`requestId/stateVersion/authorizationRound`，不传骰点/胜败。读取准备/actions的`data.pendingCheck`，draw/reroll的`data.currentRoll`；WAITING_DRAW不能复用旧点。041首骰确认后新第二骰在`data.playerViewState.engineState.pendingCheck`，不得继续用旧checkId。

队首视图包含`rewardId/playerId/kind/sourceType/hasAuthority/canResolve/canExecute/executeUnavailableReason/capacitySatisfied/requiresReplacement/canAbandon/candidates`。仅hasAuthority或canResolve不能当作canExecute。用当前队首的candidate.cardId，不能把它猜成模板ID；先看kind/sourceType再解释候选。

统一选择`RESOLVE_TURN_START_EFFECT`，payload为`rewardId/cardId`，或`rewardId/abandon:true`。满栏按原整理/替换候选，绝不跳队首。免费强制整理仅在`FORCED_ORGANIZE`和其本人权限/允许动作内执行；不开放对手的普通行动。取消/放弃只在canAbandon及对应业务允许时提供。

## 伙伴：动态栏位、招募和主动技能

`GET /partners`的`data.team={capacity,used,partnerCount}`为动态值，不能锁死为3；`partners[].identity`含countsAsPartner、slots、attributes/skills/bonds、families。小蝶/无序、星璇/石蹄、宠物和机器手牌装备都会影响资格或栏位，使用权威team及identity。

招募：`DRAW_PARTNER_OFFER` payload空，原2社交/权威判定；确认后PARTNER队首。候选的`recruitConditions[]`包括`conditionIndex/method/canExecute/unavailableReasonCode/cost/costAdjustments/requirements/eligibleItems/ineligibleItems/coinSubstitutions/minimumPrestigeToCoins/requiresCheck/team`。

`RECRUIT_PARTNER_FROM_OFFER`传`rewardId/cardId/conditionIndex`，按所选方法另传`playerItemId`或`playerItemIds`（不能并存、重复），确需替换时传`dismissPlayerPartnerId`，苹果杰克可按服务端coinSubstitutions传`prestigeToCoins`。ITEM_OWNED只核持有不消费，不能强塞支付。支付HAND实例来自eligibleItems；EQUIPPED需先合法卸下。SOCIAL_CHECK方法返回新的pendingCheck，确认后恢复同队首，失败仅禁该方法；不要重复消耗/重抽。

主动：`USE_PARTNER_SKILL`精确传`playerPartnerId/skillEffectId/parameters`。实例来自`partners[]`，effect来自该实例`skills[]`，parameters始终是对象（无参也为{}）。skills包含activationType/actionType/canExecute/unavailableReasonCode/cost/frequency/maxUses/used/parameters，有待骰技能还带check身份。PASSIVE不生成按钮；REROLL走原/reroll。

复杂技能的options不是统一模板：小苹花首次选择的parameters严格仅`sourcePlayerPartnerId/borrowedEffectId`，以后发动学得技能才使用该effect自己的参数；星光反派的借用另走BOSS_BORROW。DJ/奥塔等判定型技能可生成pendingCheck；选择型技能会返回候选或再建FIFO。必须保留完整参数树，按所属effect的选项生成UI，不按卡名猜实例、目标、费用。范围/冻结/禁用变化后重新获取skills并提交重验。实际`data.partnerSkill`是技能回执；服务端判定准备会把其中pendingCheck提到`data.pendingCheck`，并在partnerSkill留checkId/state。

**历史缺口及当前修复**：先前小苹花复制后`/partners`只列原卡技能，已保留真实失败；开发1号现已改为动态投影，本轮最终同版真实HTTP复制→查询→DJ发动/确认已通过，原包见下方样例。本会话未修改该实现。

最新`GET /partners`：小苹花学得技能列在其`data.partners[].skills[]`，附`skillSource={mode:COPIED,actorPlayerId,sourcePlayerPartnerId,sourcePlayerId,sourcePartnerId,sourcePartnerCode,sourcePartnerName}`。反派临时借技仍属于原持有人，单列`data.borrowedSkills[]`，mode=BORROWED，不虚构成自己的伙伴。发动仍用该条playerPartnerId/skillEffectId和parameters，资格/费用同源。空borrowedSkills正常，不表示复制失败。

详见[伙伴索引](../伙伴全卡未审核_索引.md)及分组源码；本轮不逐技能穷举HTTP。

下表是当前注册处理器的参数结构核对，仍须先读取该实例skills；不是给未获得技能的玩家开放调用：

| skillEffectId | parameters与候选来源 |
| --- | --- |
| APPLE_BLOOM_COPY_PARTNER_ACTIVE_SKILL | `{sourcePlayerPartnerId,borrowedEffectId}`，取parameters.choices一条原样提交 |
| STARLIGHT_REWRITE_HISTORY_CHOOSE_BOND_TARGET | `{targetPlayerPartnerId,targetSkillEffectId,asPartnerCode}`，取choices |
| SUNSET_MASTER_SISTER_CHOICE | `{choice:JOIN_M6}`或`{choice:DISMISS_TWILIGHT,targetPlayerPartnerId}`，取choices，不混两分支字段 |
| DJ_BUILDING_CHARM_CHECK_GAIN_COINS / OCTAVIA_BUILDING_MIND_CHECK_GAIN_PRESTIGE / RARITY_FASHION_DESIGN_DRAW_FASHION | `{}`，参数视图提供checkAttributeType/checkDifficulty；成功后可能继续原奖励FIFO |
| RAINBOW_SONIC_RAINBOOM_GAP_JUMP | `{targetCellId}`，取parameters.targetCellIds，速度判定成功才执行位移 |
| COCO_NEXT_CHECK_CHARM_OR_MIND | `{attributeType:CHARM或MIND}`，取attributeTypes，先保留下一次改判资格 |
| BOND_RAINBOW_SCOOTALOO_SPEED_TO_SOCIAL / PINKIE_PARTNER_SLOT_PLUS_3 | `{}`，先看对应羁绊、费用与次数 |
| SPIKE_ACCEPT_QUEST_ANYWHERE_FULL_SOCIAL | `{questId}`，只用其当前任务候选，不任填模板 |
| DERPY_NOT_CONSIDERED_PARTNER_MARKET_SELL_IF_SOLO | `{playerItemId}`，用当前可售实例 |
| TRIXIE_STEAL_FAIL_SPEED_CHECK_CANCEL_PENALTY | 仅由原偷窃处罚队首授权触发；内部绑定theftId/rewardId，不画普通自由发动按钮 |

以上参数无客户端骰点、费用或奖励数量。options有时只给难度/属性，有时给choices/targetCellIds；不可强制用同一层choices解析全部技能。

## 调查、宝藏、任务和道具

`INVESTIGATE`传`attributeType`（六维枚举），可传`diceProtocol:SERVER_DICE_V1`；省略仍由服务端出点。资格/难度来自`partnerReview.investigation`和当前检查预览；实际结束后才关闭本局调查格及建立选择。普通翻牌数量正在开发1号修改，不能客户端固定旧数量；以队首candidates实际长度为准。

OPTIONAL来源包括INVESTIGATION、CADANCE_TREASURE、THORAX_REPLACE、ROCKHOOF_SWAP、PARTNER_QUEST_CHOICE、TREASURE_CONTINUE、RELIC_BADGE、QUEST_DUEL_ATTRIBUTE、REVIEW_BOSS_DEFEAT；按sourceType分别处理。星璇可另传starswirlReward，石蹄支付另传payPlayerItemId，均从本次业务候选读取。不把OPTIONAL都画成“领物品”。二次ITEM/PARTNER/QUEST队首才是相应实卡入包/入栏，首次选调查卡不等于已领取。

宝藏067～074来自SPECIAL实卡，不进公共板/纸笔/普通偷任务；071/072免栏。069三次成功调查不抽牌、仍关格；070持10币锁达标，提交后金币换声望每组2币，反向3币，社交及婆婆费用保留；兑换用RESOURCE_EXCHANGE `{direction,groups}`，读`data.resourceExchange`实际变化。当前HTTP金币报价实际在`data.engineState.partnerReview.treasureQuests.coinsPerPrestige`，社交报价在同级`economy.exchangeSocialPerGroup`（行动内经playerViewState）；EngineResourceExchange.quote是内部方法，未确认独立HTTP映射，不能编造`data.exchangeQuote`。072第4次普通提交也抑制奖励但保留完成事实。074持续判定确认后才FIFO选择奖励/续留，失败不足2币终止不罚，不自动SUBMIT/放弃。

普通任务：ACCEPT_QUEST `{questId}`；判定QUEST_SOCIAL_CHECK/QUEST_FULL_SOCIAL_CHECK `{questId,playerQuestId,attributeType,diceProtocol:SERVER_DICE_V1}`；交物SUBMIT_QUEST_ITEM `{questId,playerItemId}`；支付PAY_QUEST_RESOURCE `{questId}`；达标SUBMIT_QUEST `{playerQuestId}`。READY不等于奖励已领。特殊041用QUEST_041_ROLL_ATTRIBUTE `{playerQuestId,diceProtocol}`；062用QUEST_DUEL `{questInstanceId,targetPlayerId,attributeType}`（字段名不同）。对决双方处理自己的checkId，通过partnerReview.questDuel.duel的stage/outcome恢复。

道具资格/目标来自`engineState.itemUses/itemState`、背包和专项候选；真实location保持HAND/EQUIPPED。机器生效手牌的equipmentState另示effectActive/effectActivationSource/machinePlayerItemIds，不伪装已装备。SHOP_BUY_ITEM `{shelfSlotId}`或合法预留`{reservedItemId}`；装备/卸下/弃置用playerItemId。1035 USE_SOUND_SYSTEM `{playerItemId}`；1039 SELL_RELIC `{playerItemId,reward:COINS|PRESTIGE}`；1033 START是OPTIONAL/RELIC_BADGE。1037额外偷窃次数不改变原基础次数。详细特殊payload以[任务道具交接](../调查与任务全卡未审核_集成交接.md)和当前资格为准。

## 七反派：动作、目标与恢复

所有动作仍/actions，`available-actions`判全局窗口，`GET /bosses`返回initialized/hasVillain/cozyFreeAvailable/entryReason及存在时active/offer/convertedDiscord/crystalHeart/borrowablePartners。`cozyFreeAvailable:boolean`只表示本人持有生效和煦且本局次数未用；免费入口按钮还须结合BOSS_OPEN总资格（地点、最低折合声望/全场门槛、场上反派等）。它不公开他人的持有/使用明细，不影响KEY/QUEST061支付。未翻配置/牌序不公开；hideCell、infiltration/infiltrationPrestige、未公开heartCard仅过滤后可见；客户端不能从公共查询补秘密。

| actionType | payload及目标来源 |
| --- | --- |
| BOSS_OPEN | paymentSource=KEY/QUEST061/COZY；KEY带真实playerItemId；地点/最低折合声望/全场门槛/免费资格重验 |
| BOSS_RECRUIT | bossCode取本轮offer候选；不是全7卡任挑 |
| BOSS_CANCEL | {}；放弃本次候选不退款 |
| BOSS_CHECK | attributeType；梦魇/星光主线依现有地点与身份；永夜只看权威骰面 |
| BOSS_SUBMIT_ITEM | playerItemId；提雷克谐律之树实际交卡 |
| BOSS_DUEL | attributeType；同格冥影，双方独立pendingCheck |
| BOSS_STORM / BOSS_HIDE | cellId；黑晶王封格/无序密藏，各自资格重验 |
| BOSS_CHAOS_MOVE | targetPlayerId/destinationPlayerId；仅当前无序骰5效果 |
| BOSS_INFILTRATE | partnerCodes及可选prestigeCodes子集；己方密选，不公开 |
| BOSS_BORROW | playerPartnerIds两不同实例，从borrowablePartners取 |
| BOSS_EXCHANGE | playerPartnerId/targetPlayerPartnerId；同格皇家交换，归属最终稳定后结算 |
| BOSS_TAKE_HEART | {}；真实货架出现后领取，crystalHeart提供shelfSlotId/gameItemCardId/socialCost |
| BOSS_USE_HEART / BOSS_USE_HARMONY | playerItemId，重验实卡/范围/归属 |

7代码：NIGHTMARE_MOON、DISCORD、KING_SOMBRA、QUEEN_CHRYSALIS、LORD_TIREK、SHADOW_LOCK、STARLIGHT_GLIMMER_BOSS。冥影调查来源，不由地狱翻；和煦是伙伴。地狱开启后从offer恢复，完成/取消前不发普通行动；击败奖励通过OPTIONAL/REVIEW_BOSS_DEFEAT，不能自行BOSS_REWARD。START恐惧、无序、冥影双人待骰都恢复原pending身份，不创建第二套骰。

### 冥影/反派判定恢复增量（UNREVIEWED_LOCAL）

该补丁晚于下方01/02原包。入口不变：直接`GET /bosses`在`data`，player-view在`data.engineState.partnerReview.boss`，行动/判定回执经`data.playerViewState.engineState.partnerReview.boss`。不新增独立shadowDuel响应DTO。

- `bossCheck={checkId,kind,bossCode}`：只给本人当前真实未完成、仍绑定合法的反派待骰。`kind`取现有FEAR/ETERNAL/CHAOS/CHAOS_FRIENDLY/NIGHT_MAIN/STAR_MAIN/DUEL_ATTACK/DUEL_DEFEND；用于区分通用businessType=PARTNER_SKILL。本人确认后该键消失，不把对方待骰填到本人bossCheck。出点/确认仍读取原pendingCheck的stateVersion/authorizationRound，不用此小对象替代授权。
- `shadowDuel={attackerCheckId,defenderCheckId,attackerId,defenderId,bossCode,stage}`：只给本次对抗双方；第三名同局玩家也无此键。ID均为游戏玩家/判定实例，不是userId。PENDING包含已单方确认但未双确认阶段，此时**缺失**attackerFinal/defenderFinal/winnerId/prestigeTransferred，不能补0或从对方结果猜。
- 双方权威确认后stage=RESOLVED，才增加`attackerFinal/defenderFinal/winnerId/prestigeTransferred`。平局仍按原规则反派（防方）胜，prestigeTransferred是实际非负转移，合法值包含0；不是应得固定2，也不是余额。结果来自同一次原结算记录，不从日志或后来余额倒算。
- 保留一条最新对抗结果供重复只读恢复，不因GET消费。下一次真实BOSS_DUEL立即替换为新双方checkId及PENDING，并移除旧结果字段。客户端须按gameId+两个checkId关联，不能把旧RESOLVED套到新待骰；不依赖轮询次数清除。回调/原请求重放不再次转移声望。

结果回执复用既有REVIEW_BOSS JSON，新增本次身份与原结算实际值；不改付费、比较/平局、技能或表结构。补丁定点证据见[检测记录](检测记录.md)，前三批旧原包没有上述字段，不能据此判当前接口仍缺失。

现行反派接口没有统一“每动作候选目标列表”字段：借用、offer、爱心有专门投影；其他cell/player/item/partner目标需由本局地图/公开详情/本人背包选定，执行最终重验。仅有action可用不能宣称每个目标均合法。后端如缺具体目标/范围投影，在检测记录注明，不让客户端猜隐藏状态。

## 客户端当前解析样例

上一批同一源码版本的两类原包（共28个回执，包含原请求重放）；本次恢复补丁的最新原包为03，版本不能混为同一份：

- [小苹花复制→查询→真实DJ发动与确认](样例/01_伙伴复制与DJ_真实HTTP.json)：10包；查询学得技能skillSource/cost/parameters，发动回执partnerSkill与pendingCheck，确认回执checkResult及partnerResult。实有魅力2+权威骰6=8，难度8，成功奖励2金币。
- [/bosses鉴权→开牌→选无序→实际密藏→双方刷新](样例/02_反派边界与密藏_真实HTTP.json)：18包；本人cozyFreeAvailable=false是本次实际返回，未做持有和煦true分支的额外测试。藏匿格本人可恢复，对方缺失；匿名/局外及正号路由权限仍保留。
- [03_冥影双人绑定与确认恢复_真实HTTP.json](样例/03_冥影双人绑定与确认恢复_真实HTTP.json)：当前恢复补丁35包。双人pending绑定、单方确认不泄漏、零实际转移、最新一局替换旧结果、反向确认顺序与实际2转移、原单/回调幂等、第三名同局玩家不可见。只跑这一个新增场景，未重跑上面已绿组。
- [此前调查翻3选1及同回合满社交阻塞](样例/历史_调查翻三选一与074阻塞.json)、[074领奖及旧反派封锁历史](样例/历史_074领奖与旧反派封锁.json)：前次版本样例，只作相应未受修改链和失败对照，不能当最终版/bosses结论。

## 联调顺序及停止边界

先本人/公开读取和权限 → 动态伙伴/支付/一个复杂技能候选 → 一次调查/真实选择/FIFO → 宝藏持续或普通任务提交 → 一次反派开牌/取消或待骰恢复。尽量同局复用，隔离前置位置/资源/供货单独标注，不当作已验收移动/招募。每阶段补最少HTTP原包与错误、原单重放，不跑全排列或全量测试。

本轮不开发客户端、不扩玩法或其他业务接口、不部署。发现缺口直接记录交策划和开发1号，取样后关闭临时进程。版本、命令、原始脱敏回执及进程关闭证据统一见检测记录和独立target清单。
