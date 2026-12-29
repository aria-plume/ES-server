# CORE_9后八种道具接口交接

2026-12-13公共表现增量，本地未部署：只有实际普通/望远镜预留购买发布独立SHOP_ITEM_PURCHASED；原货架/预留身份与获得实例在补位前保存。故事书等无公开骰窗的合法改点/重投，只发技能必要事实，不扩展为整个道具广播。见[字段与边界](公共操作同步_技能接取购买_接口交接.md)、[服务级样例（非HTTP）](公共操作同步_技能接取购买_隔离样例.md)。道具玩法和费用不变。

2026-12-07。本地后端实现与本轮隔离验收完成，尚未部署。Godot未修改、未接入；不把本文件当作公网能力说明。上一批八种及旧五种保持，只有新建局追加本批八种：21种、每种2张，共42张实卡；公共货架仍最多3件。没有旧局补卡、重洗或回填逻辑。实际已跑和未跑范围见验收记录，不代表每张卡都做过HTTP或MySQL全量通过。

## 卡池与规则

| itemId | 名称 | 类型 | 买/卖金币 | 本批规则 |
|---|---|---|---|---|
| 1012 | 话筒 | CONSUMABLE | 1/0 | 每次真实使用，本个人回合剩余免费刷新额度+2；END清零 |
| 1030 | 宝石 | CONSUMABLE | 3/0 | 仅真实出售，按牌序抽最多2件，逐件确认；不能USE/PLAY |
| 1025 | 眼镜 | EQUIPMENT | 3/2 | 每副魅力+1；最终团队魅力≥5时每副使成功难度-1 |
| 1007 | 宠物 | EQUIPMENT | 3/1 | 每只同时占1装备栏、1伙伴栏；没有ACTIVE或PENDING_ACTIVE真实伙伴时每只六维+1 |
| 1031 | 望远镜 | CONSUMABLE | 1/0 | MIDDLE使用后消耗实卡，再选一件公共货架实卡锁定；可取消但不退卡 |
| 1011 | 法杖 | EQUIPMENT | 3/2 | START可选用当前团队魔法发放本回合行动点；选用且仍装备的来源法杖可花4点跨缝 |
| 1015 | 拖车 | EQUIPMENT | 3/2 | 自带负重+2；无真实伙伴时START可选择逐实例的速度面板↔负重转换 |
| 1010 | 故事书 | EQUIPMENT | 3/2 | 成功SUBMIT_QUEST时锁定装备实例；原任务奖励全部结案后逐本可选免费魔法判定，成功翻任务，需再次主动接受 |

仍为EVENT_V2/CORE_9_PUBLIC_SHOP，不批量启用enabled模板。宝藏、调查、Boss、偷窃、伙伴替代招募、未准入卡和新主动技能继续关闭。故事书、滑板入道具池不开放相应伙伴替代招募。

## 共用请求与重试

Bearer认证及Result包装不变。仍用POST `/api/v1/games/{gameId}/actions`，每次新点击新requestId；结果未知重试必须保持原路径、requestId及完整请求体（包括旧stateVersion）。重放不再扣卡、扣费、抽牌、洗牌或生成待办；同ID异内容仍REQUEST_ID_CONFLICT。

```json
{"requestId":"new-use-click","playerId":11,"stateVersion":20,"actionType":"USE_ITEM","payload":{"playerItemId":81}}
```

示意ID不指向运行库。本文件示意JSON不是HTTP取样，真实原始包装见配套样例。普通装备继续EQUIP_ITEM/PLAY_ITEM、UNEQUIP_ITEM、DISCARD_ITEM和满栏时replacePlayerItemId；没有新增URL。

`data.playerViewState.engineState.itemState`及player-view同路径：

```json
{"freeShopRefreshes":1,"loadCapacity":4,"partnerSlotsUsed":2,"staffGapEnabled":false,"trailers":[{"playerItemId":91,"state":1,"speedDelta":-1,"loadDelta":1}]}
```

字段均为服务端当前状态；数字为integer，staffGapEnabled为boolean，trailers非null数组。只有本人状态，不是所有玩家背包。负重沿用角色原基础容量，叠加拖车自带及兑换；其他六维力量加成不因此自动扩容。伙伴栏占用包括宠物，但宠物不是伙伴，不满足“持有伙伴”任务、不发PARTNER_RECRUITED。

道具相关行动可带 `data.itemOperation`：上述状态、socialAfter/coinsAfter余额、pendingRewardsCreated[]。每份摘要为rewardId/kind/sourceType/sourceId/claimCount；claimCount=1是可领取/处理份数，不是候选张数。旧历史回执不补造新字段。

## 话筒与宝石

话筒仅正常MIDDLE可使用，不绕过待骰或FIFO。成功刷新先消耗1额度，不扣再退、不产生SOCIAL_SPENT；失败整体回滚额度。GET shop/current新增freeRefreshes整数及真实refreshSocialCost（有额度0，否则2），只读不续期或补额度。刷新回执shopRefresh.socialCost是真实0/2；itemOperation另有refreshCreditsConsumed=0/1、socialSpent=0/2及最新额度。刷新仍必须在SHOP格。

宝石原SHOP_SELL_ITEM、payload.playerItemId不变，正常扣1社交，售出配置金币仍0。只有本人成功出售真实1030实例触发；弃置、任务/招募支付、刷新、卖其他物品都不触发。最多2张是2份独立ITEM待办，每份1个候选，每份均须主动领取，不能因背包有空位直入。牌序、耗尽洗回、少抽和零张策略沿用；deckDraws说明本次应抽/实抽，不能从下一份的候选数推算总奖励。领取、整理和放弃继续全局FIFO，待领取不等于已到账。

## 眼镜与宠物

眼镜先计每副魅力+1（与耳机的装备正增量规则配合），再按最终团队魅力判断每副-1难度。两副可减2，是难度修正，不是加骰点。WORK、普通任务及故事书的成功难度适用；招募的无成功难度档位与森林方向骰不变。checks/preview可返回baseDifficulty、difficultyReduction、difficulty；正式准备把基础难度及减值保存到preparation，重投/出点/确认不重算普通面板。失败不提前结算，固定骰及重投流程不变。

work/current等地点/卡面配置详情仍说明基础难度，不是新建判定快照；正式检查页必须读取checks/preview的有效difficulty及修正，不能拿基础牌面难度替代。话筒免费费用同时反映在shop/current及本人player-view的engineState.publicShop/shops中。

宠物仅EQUIPPED生效，手牌不占伙伴栏；两只占两个装备栏及两个伙伴栏，无真实伙伴时叠加。PENDING_ACTIVE仍是真实在队伙伴，会占栏并使无伙伴加成失效。招募、旧原子替换、独立遣散与装备共用占用数，超员拒绝，不自动遣散。只改变当前六维和后续刷新，不补发、回收或封顶现有点数。

## 同一FIFO中的新选择

继续 `RESOLVE_TURN_START_EFFECT`，领/执行：payload={rewardId,cardId}；放弃/跳过：payload={rewardId,abandon:true}。每次只处理当前队首。pendingReward保留原hasAuthority/canExecute/canAbandon及原因，candidates[]附可执行资格；其他玩家看不到私有选项。

| kind | cardId的准确含义 | 其他必要字段 |
|---|---|---|
| ITEM | game_item_card真实实卡ID | itemId/configuration |
| TELESCOPE | 待选公共货架的game_item_card ID | shelfSlotId、itemId、configuration |
| STAFF_START | 该选项绑定的playerItemId（选项身份，不是实卡ID） | playerItemId、useMagic、actionPoints |
| TRAILER_START | 本待办内稳定选项编号，不是实卡ID | playerItemId、speedDelta、loadDelta、state |
| STORYBOOK_TRIGGER | 本次故事书机会的选项身份，不是实卡ID | playerItemId、playerQuestId、attributeType、attributeValue、baseDifficulty、difficultyReduction、difficulty、socialCost |
| QUEST | game_quest_deck真实任务实卡ID | questId、configuration |

不可把不同kind的cardId解释为同一种表主键。server sourceId及候选在持久化队首中恢复，客户端不要自己创建选项或发费用。

## 望远镜

1. 正常MIDDLE在任意地点USE_ITEM，校验通过才消耗该手牌及实卡；不能插入其他待办或待骰。
2. 非空货架生成TELESCOPE选择；选中前可abandon，实卡不退。空货架同样消耗，pendingRewardsCreated=[]，没有空窗口。
3. 选择仅接收队首给出的cardId。服务端重新核对同一shelfSlotId和实卡；过期或他人选择拒绝，不自动换货，不推进队首。
4. 锁定才移出普通货架并按原牌库规则补位。GET shop/current的reservedItems为额外公开列表，每项保留原reservedItemId/itemId等，并有ownerPlayerId、gameItemCardId整数。非本人不能购买。
5. 用原SHOP_BUY_ITEM，payload改为 `{reservedItemId:真实预留ID}`；与shelfSlotId互斥。普通购买请求完全不变。仍本人MIDDLE、位于SHOP、1社交、原价格、真实容量、无待骰/待办阻塞，且不要求仍持有望远镜。
6. 预留购买返回shopBuy.boughtItem，replacementItem=null（不会再补一次普通货架），itemOperation.boughtItem另有reservedItemId/playerItemId/gameItemCardId/itemId/coinsSpent/socialSpent。余额另读coinsAfter/socialAfter。

锁定后不能主动解锁；普通刷新、换回合不移除。多次使用可锁多件。公共三格与预留分开，不能用预留ID假装shelfSlotId。预留购买仍是实际SHOP_BUY，052只按事件发生时本人所在CRYSTAL_MARKET+SHOP累计真实支出，不把预留身份当地点。

## 法杖与拖车的START顺序

保留原其他阶段顺序，资源刷新后的ITEM阶段先逐把STAFF_START，再逐辆TRAILER_START；它们在原持久化阶段执行记录下只生成一次。逐个选择或跳过，查询/刷新/重连不代选，未处理完不进入MIDDLE。

法杖确认后用当前有效团队魔法设置本回合行动点，不改变永久速度面板。该分配标为TURN_REFRESH，不当作主动速度支出污染飞板璐。每把来源独立；选择两把不会把两份魔法相加。跨缝新增同一/actions内 `STAFF_GAP_MOVE`，payload只接收正整数targetCellId；服务端返回staffGapTargets[]及availableActions资格，需4点且是未封锁的真实GAP对岸。返回原movement结构costSpeed=4及实际落点；普通MOVE不因此免费跨缝。

已确认卸装规则：卸装/替换/出售等离开装备区使该法杖跨缝授权失效，已发行动点不变；重新装备不补授权，下一次START重新选择。若另一把仍装备且本回合已选用，它自己的授权仍有效。

拖车的speedDelta为有符号的**兑换后该实例净变化**：正数表示负重换速度，负数表示速度换负重，0撤销旧兑换；loadDelta=-speedDelta，state为0未转换/1已转换。客户端提交选项cardId，不提交任意数量。查询每张拖车的items[].equipmentState可恢复state/speedDelta/loadDelta/baseLoadBonus；HAND时均为0。装备期间跨回合维持，下一次START可调整，跳过保留原值；有真实伙伴时不提供新转换。

第二辆拖车以及合法整理后的当前选项，在前一个行动的写事务中按最新面板/负重刷新；GET不生成或重排选项。stateVersion变化后使用新队首候选，不把旧cardId与新版本拼成请求；原请求网络重试仍完整原样重放。若来源已离开装备区或没有可变更值，原队首仍保留供显式跳过，整理不会自动清除它。

2026-12-10数值勘误：每辆已装备拖车固有负重改为+2，HAND为0，items[].equipmentState.baseLoadBonus同步为2/0；含PLUS_1的历史special_effect_id保持不变，不按标识文字解析数值。详见[丹青与拖车数值勘误](CORE_9丹青拖车数值勘误.md)，本地实现、未部署。

已确认耳机规则：兑换始终1↔1，不受耳机翻倍；自带负重+2也不翻倍。转换/切换/卸装不改变当前剩余行动或社交点。面板3→5时原有3点仍3；走2步后卸装仍剩1。下次普通刷新才使用当时面板。离开装备区移除自带+2并将该实例兑换置0，不改变另一辆拖车。按操作最终持有量验负重，超载整次拒绝，不代弃、不消耗卸装次数，不因余额不足拒卸。

## 故事书

达标READY_TO_SUBMIT不触发。本人真正SUBMIT_QUEST成功时锁定当时装备的每本书；之后临时穿上不补机会，已锁来源不因之后卸装而丢失。只等待这次playerQuestId的原奖励全部真实结案；领取、放弃、系统按原规则放弃算结案，关闭UI、GET和无关奖励不算。若只有固定直接到账奖励，提交结算后即可询问。

每本一个STORYBOOK_TRIGGER、可放弃；两本逐本处理。选择发动才创建businessType=STORYBOOK、sourceType=V2_STORYBOOK的免费MAGIC待判定，基础难度7、socialCost=0，自动服务端首次出点；0社交也可开始。仍通过现有checks/pending、/reroll、/draw、/confirm恢复和唯一结算，120秒、红方、眼镜与甜贝儿已开放规则复用；不是QUEST_SOCIAL_CHECK，不伪造playerQuestId或费用。

成功后按本局普通任务牌堆真实翻1张，生成QUEST待办；无牌按deckDraws提示且无空窗口。玩家必须再确认接受，原地免接取费，独立新实例。2026-12-08本地修正后个人任务栏为2格（含READY占位），与普通接取共用；可按原整理规则放弃已有任务，或免费abandon未接新卡。未接新卡归还洗牌，不等于放弃已接任务；第一本失败/不发动不吞第二本。见[本轮容量修正](CORE_9初始资源任务栏与交换处_接口交接.md)，未部署，客户端文档未同步本轮。

本批不扩大公共观战协议；这些新增道具控制待办不冒充公开“已获奖励”，也不新增望远镜、法杖、拖车或故事书判定的公共流程。原四业务、已接入奖励及轮询仍保留。

## 错误、数据库与验收边界

继续使用原错误码：PARAM_INVALID（参数类型/互斥错误）、GAME_PHASE_BLOCKED、CHECK_ROLL_PENDING、GAME_REWARD_NOT_HEAD、ACTION_NOT_AVAILABLE（失效候选、错误归属/地点、未授权跨缝）、RESOURCE_NOT_ENOUGH、GAME_REWARD_CAPACITY（超载/超员）、GAME_STATE_VERSION_EXPIRED、REQUEST_ID_CONFLICT、GAME_RULE_DEPENDENCY_MISSING或GAME_SNAPSHOT_MISSING（配置/实物损坏）。多个限制并存沿用现有优先级，不让前端仅靠文字猜资格。

运行状态复用game_runtime_effect JSON、game_pending_reward FIFO、player_reserved_shop_item、现有pending_game_check及实卡表，无新增表/列/索引；此结论只适用于已有CORE_9累计结构。只读前置脚本为 `src/main/resources/db/core9_next_items_preflight.sql`；不提供补旧局或写公共配置SQL，缺结构或模板即停止。原模板价格和数量未改。现有旧对局/历史回执不重建。

验收日志、真实HTTP包装、服务级分支和未跑范围以[验收记录](CORE_9后八种道具_验收记录.md)及[HTTP样例](CORE_9后八种道具_隔离HTTP样例.md)为准。当前需要用户决策的点：两个已发现问题均已确认；暂无新增。
