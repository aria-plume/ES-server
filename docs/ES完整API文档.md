# ES 后端完整 API 文档

## 2026-12-15 雷雨云、信物（本地未部署）

[逐实例用卡资格/两卡准确契约](CORE_9雷雨云信物_接口交接.md)、[完整服务对象，非HTTP](CORE_9雷雨云信物_隔离样例.md)、[7项最小隔离验收](CORE_9雷雨云信物_验收记录.md)。不新增URL；items[].useEligibility与player-view.itemUses同源，只有信物可回合外；云作用所有玩家并按最终有效骰面解除，信物独占30秒不退卡且不END。新局30种60张、旧局不补卡；无本批迁移/公共配置更新。未改Godot或客户端项目，待接口复核另行通知。

## 2026-12-14 偷窃四道具（本地未部署）

1001/1002/1021/1028正式准入；原STEAL增加可选disabledTargets，目标保护共用灰态/提交校验，护身符攻方modifier冻结，失败面具为原FIFO的THEFT_PENALTY独立30秒窗口。success=false不能代替处罚状态，免罚/原地END取result.penalty；无新增URL/结构迁移。[精确字段及交互](CORE_9偷窃四道具_接口交接.md)、[服务级完整样例（非HTTP）](CORE_9偷窃四道具_隔离样例.md)、[9项最小隔离专项与边界](CORE_9偷窃四道具_验收记录.md)。不改Godot或部署。

## 2026-12-13 当前局内玩家公共详情（本接口未部署）

新增唯一`GET /api/v1/games/{gameId}/players/{playerId}/public-detail`：登录的本局有效成员可只读查看本人或同局目标的当前任务/物品/伙伴白名单；playerId为局内实例ID。原quests/items/partners的本人权限不变，结束解绑后拒绝历史。上方人物/资源仍取player-view，不复制整份engineState；按目标/版本按需读取，不每秒全员拉取。见[准确字段及缓存契约](玩家公共详情_接口交接.md)、[13条完整真实隔离HTTP原包](玩家公共详情_隔离HTTP样例.md)、[单一最小专项验收](玩家公共详情_验收记录.md)。无配置/表/迁移增量，本轮未改Godot、未打包或部署。

## 2026-12-13 公共技能、接取与购买飞卡（本地未部署）

轮询主版本仍2/POLLING，engineState新增可选publicOperationEffectsVersion=1。成功技能、公共板接取、普通/预留商品购买及正负等式开局选牌用原public-operations同步；独立事件flowId=null，不抢骰窗，不改变动作/费用/资格。准确字段、因果分组、本人去重及新局/重连衔接见[专项](公共操作同步_技能接取购买_接口交接.md)、[服务级样例（非HTTP）](公共操作同步_技能接取购买_隔离样例.md)、[21项定向验收](公共操作同步_技能接取购买_验收记录.md)。无本批DDL/配置增量；未改Godot、未部署。

## 2026-12-12 机器、苹果派、纸笔（本地完成，未部署）

本地新局道具明确准入24种48张，公共货架仍3件。本批1006真实装备机器使无真实伙伴时的HAND装备复用完整效果；1019苹果派SELF/THROW互斥且重复命中只跳一次；1022纸笔转移普通任务原实卡到QUEST FIFO、接取新实例清零、满栏只弃待领。复用/actions、/items、/player-view、/quests，无新URL。状态投影、严格payload与FIFO恢复见[准确契约](CORE_9机器苹果派纸笔_接口交接.md)、[19条完整HTTP原包](CORE_9机器苹果派纸笔_隔离HTTP样例.md)、[25项隔离验证及改动清单](CORE_9机器苹果派纸笔_验收记录.md)。无本批结构迁移，未改Godot、未部署；下文旧21/42只指前一批历史范围。

## 新偷窃 V1（本地完成，未部署）

复用/actions的STEAL、checks的draw/confirm/reroll及原FIFO，新增双人独立出点/确认协调。player-view.engineState.theft返回资格、合法目标及阶段，players增加highestMind/lowestMind；不使用历史偷窃即时结算参数。打工点/商店基础难度7/8沿用眼镜减难度；成功选卡与正式领取分两次，不伪装购买/招募。见[准确契约](CORE_9新偷窃_接口交接.md)、[18条完整隔离HTTP原包](CORE_9新偷窃_隔离HTTP样例.md)、[36项小专项及迁移边界](CORE_9新偷窃_验收记录.md)。需要新增game_theft，未执行运行库迁移；Godot未适配，未部署。下文旧“偷窃关闭”及旧参数仅为历史范围，不覆盖本条。

## 2026-12-11 六位初始角色（本地未部署）

正式初始角色10位，伙伴/道具/任务卡池不扩。player-view.engineState新增characterSkillsVersion/characterSkills，本人伙伴列表新增skills资格；仍用USE_CHARACTER_SKILL和原FIFO。机遇本轮最终数值+4（两次，森林采用值封顶6）；大布莱恩强制START角色层选择/END超载逐件整理；橙羽原子地点外接取；循雨首次真实到达；蛋黄前两次铁路免金币；浊星按实例临时分类。准确payload、characterSkill实际回执、原因和示意投影见[专项](CORE_9六位初始角色_接口交接.md)，[最小隔离验收](CORE_9六位初始角色_验收记录.md)。无结构迁移，模板仅三字段受保护差量；未修改Godot、未部署。以下4角色等为历史范围，不能覆盖本条。

## 2026-12-10 红方当前改点（本地未部署）

神之一手仅在本人SERVER_DICE_V1已出点待确认时，经USE_CHARACTER_SKILL把当前effectiveDice改6（6→6也消耗）。不可预挂，WAITING_DRAW不可用；合法重投后的新点不继承。请求仍payload={}，版本及幂等不变，完整资格/读取路径/错误码与动画边界见[现行专项](CORE_9红方当前改点_接口交接.md)。旧“下一投固定6”样例仅为历史，不代表本轮实现；未改客户端、未部署。

## 2026-12-08 CORE_9资源与任务栏（本地未部署）

新局每名玩家3金币；个人任务上限2（READY占位），公共板仍3。主动DISCARD_ITEM不再每个人回合限一次，UNEQUIP_MANUAL保留。正式RESOURCE_EXCHANGE的payload必填direction、groups，两个方向每组均扣2社交；resourceExchange回执返回实际变化和余额。见[完整契约与资格](CORE_9初始资源任务栏与交换处_接口交接.md)、[验收边界](CORE_9初始资源任务栏与交换处_验收记录.md)。未改客户端、未部署或回填。下方历史余额/容量样例不用于推断本轮初值和个人上限。

## 2026-12-07 后八种道具扩展（本地候选，尚未部署）

该历史批次新局道具为21种42张；当前本地24种48张见上方三张道具增量，公共货架仍最多3件。下方13种是更早历史记录。新增话筒、宝石、眼镜、宠物、望远镜、法杖、拖车、故事书，详见[准确动作、FIFO类型、状态及费用](CORE_9后八种道具_接口交接.md)。仍用/actions；预留购买为SHOP_BUY_ITEM+reservedItemId（与shelfSlotId互斥），法杖跨缝为STAFF_GAP_MOVE+targetCellId。新增itemOperation、engineState.itemState、items[].equipmentState及公开reservedItems的归属字段；不改原费用、投骰、主动提交或本人权限。故事书免费判定businessType=STORYBOOK，仍用权威骰路径。Godot未修改，未部署，不代表公网已支持。

## 2026-12-07 CORE_9新增八种道具（本地实现，未部署）

新增1008提琴、1020衣服、1009派对大炮、1014滑板、1004纸杯蛋糕、1016蛋糕、1023奖杯、1027耳机；新局13种26张、公共货架最多3件，旧局不补卡。奖杯仅真实出售额外2声望，`data.itemSell.prestigeGranted`区分本次所得与prestigeAfter余额；耳机仅翻倍装备正增量，“无伙伴”标签不是条件。详见[准确接口与关闭范围](CORE_9八种道具接入_接口交接.md)。无结构或配置写入增量，既有模板需只读核验；Godot未修改，不代表公网或客户端已支持。

## 2026-12-06 CORE_9现有卡勘误（本地实现，未部署）

017七处小马谷建筑标签、018“共度难关／韵律之树（B22）”、021/022本个人回合未实际支出社交且扣清当前剩余值、1018“马蹄铁”，详见[本批专项](CORE_9现有卡勘误_接口交接.md)。1017仍不补当前剩余点。无新HTTP字段、表或扩卡；需要最小配置增量，非整套初始化导入。旧历史回执和局内副本不回填。

## 2026-12-05 正式版仅保留 CORE_9（本地修改，未部署）

当前程序只支持 `EVENT_V2 / CORE_9_PUBLIC_SHOP`；CORE_1～8及未知批次明确返回 `GAME_ENGINE_INCOMPATIBLE`，不迁移、不补卡或静默升级。下文早期批次“仍兼容”的内容仅为历史记录，由本节覆盖。
正式范围固定为4个初始角色、6位伙伴、5种道具/10实卡、24项普通任务；目标、费用、奖励和正式被动不变。保留铁路/森林、心跳、FIFO、任务主动提交、伙伴逐方式招募与遣散、SERVER_DICE_V1及CORE_9的CLIENT_DICE_V1 /roll、公共同步轮询v2和历史响应重放。
本批不改HTTP请求/响应契约，不新增卡牌、羁绊或主动技能；未开放调查/Boss/偷窃/宝藏运行入口不因保留公共模板而可执行。运行库、服务器和Godot均未操作，验收与清除材料见[正式版收敛交接](CORE_9正式版收敛_交接.md)。


## 2026-12-04 公共操作同步：仅轮询（本地实现，未部署）

新预览补丁：[验收与边界](公共操作同步_新预览修复验收.md)、[真实HTTP样例](公共操作同步_新预览修复HTTP样例.md)。没有待判定/关联待奖励时，新OPEN重新生成PREVIEW，不继承旧骰点或结果；结果页重连走snapshot。待判定/待奖励仍按原规则恢复，FIFO、requestId与迟到CLOSE保护不变。无新增迁移或协议，不代表已部署。

定稿见[公共操作同步接口](公共操作同步_接口交接.md)、[完整隔离HTTP样例](公共操作同步_隔离HTTP样例.md)及[本轮验收](公共操作同步_验收记录.md)。本版替代尚未部署的旧草案，不改Godot。

GET /api/v1/games/{gameId}/public-operations 返回 operations/nextCursor/hasMore，不带snapshot；GET .../snapshot 仅用于首次和恢复，返回轻量流程；POST .../preview/open、.../preview/close 只控制展示。无推送接口。player-view 的 engineState.publicOperationVersion=2、publicOperationTransport=POLLING，publicOperation只带gameId/operationSeq/cursor，不重复卡面和流程。

约1秒轮询、一个在途请求，hasMore立即补读；已接收游标与动画进度分开，正常事件全部按序展示，积压加速，只有游标失效才恢复当前状态。原1秒player-view仍负责一般状态。只同步四类投骰及其关联奖励；普通移动、铁路、商店、查询、心跳和无关技能不广播。准备含首点，不播放两次；实际所得、待领份数和余额不可混淆。

原业务请求体、requestId指纹、本人FIFO权限及费用不变。先按累计结构审核本批计数列、事件表和每局一行轻量状态表；不操作运行库，不改变历史响应。独立公开记录不推进任务。需要用户决策的点：本轮未发现。

## 2026-11-27 投骰样例层级修正（接口行为不变）

以[完整HTTP请求与响应样例](服务端权威投骰_隔离HTTP样例.md)为准，不再把旧workPrepared/questPrepared投影当作actions完整响应。首次出点读 `data.pendingCheck.currentRoll.effectiveDice`；reroll/draw的data直接是PendingCheckVO，授权后WAITING_DRAW且`data.currentRoll`字段省略，draw后才出现新点；confirm读最终CheckRollResponse。红方技能后读 `data.playerViewState.engineState.pendingCheck`，或GET /checks/pending的data，不能虚构响应根pendingCheck。样例保留真实null与字段省略，不补造统一层级。

本轮只补隔离HTTP取样、断言和文档，不改Godot或业务，不部署；既有发布JAR无需因此重打，历史验收证据不覆盖。具体差异见专项。

## 2026-11-27 服务端权威投骰候选（尚未部署）

先读 [服务端权威投骰接口交接](服务端权威投骰_接口交接.md)。本轮只改后端、隔离测试和交接，不改Godot。新鲜 engineState.serverDiceVersion=1 是独立能力；新UI在原actions.payload增加 diceProtocol=SERVER_DICE_V1，WORK、QUEST、FOREST_MOVE、PARTNER_RECRUIT统一由服务端出点，前端仅播放动画。GET /checks/preview只读；POST /checks/{checkId}/draw出点、/confirm确认，两者仅requestId/stateVersion/authorizationRound，不接收dice。重投先reroll授权作废旧点，再draw；技能后刷新版本与点数，原请求重试保持原体。

旧未决判定及未指定新模式的旧客户端继续CLIENT_DICE_V1和原/roll，不能混用。以下客户端上传点数说明仅适用旧模式；森林仍无属性/难度，铁路不投骰。甜贝儿链、固定6、伙伴候选选择及任务主动提交原规则保留。无新增结构迁移，安全回退边界及真实隔离JSON见专项；本节不证明公网已升级。

## 2026-11-04 普通任务主动提交（本地完成，尚未部署）

EVENT_V2已开放普通任务改为 `IN_PROGRESS → READY_TO_SUBMIT → COMPLETED`；达标只锁定目标和奖励，仍占栏，不自动发奖或抽奖励卡。
使用 `SUBMIT_QUEST`，payload仅 `{ "playerQuestId": 任务实例ID }`，沿用actions的requestId/playerId/stateVersion。只允许本人MIDDLE且无待骰/奖励阻塞；END达标下一个人回合可提交。
独立能力字段为 `player-view.data.engineState.questSubmissionVersion=1`，不能以移动版本判断。旧对局适用，不改历史回执。
查询与questUpdates新增 `submission`（达成回合、最早提交回合、canSubmit、稳定原因、冻结预览与已付奖励）；提交响应新增 `questSettlement` 实际收益和余额。
结算页确认仅打开已存在的FIFO pendingReward，不再次提交；未领取奖励不能显示为已获得道具。
本节覆盖下文对EVENT_V2普通任务“达标立即/END自动领奖”的旧说明，不改变其他关闭系统。
详细DTO、错误、迁移与结算页流程见[本批正式交接](普通任务主动提交与结算交接.md)。Godot源码未修改。


## 2026-11-03 移动协议v2（本地完成，尚未部署）

完整字段、可空行为及真实隔离HTTP样例见[铁路与森林移动定稿](EVENT_V2铁路与森林移动交付说明.md)。最新查询以 `engineState.movementRulesVersion=2` 识别；适用于已有CORE_9，不改旧manifest或历史requestId响应。

- `GET /games/{gameId}/players/{playerId}/movable-cells?actionType=USE_RAILWAY` 返回直接邻站；省略/普通模式返回非铁路的一步目标。未知模式PARAM_INVALID，data仍为数组。目标增加costSpeed、costCoins、requiresRoll；仅该查询提供费用字段。
- USE_RAILWAY逐站固定1金币+1行动值，免票停用；普通MOVE_ONE_STEP不得走STATION_ROUTE。
- 出发格MAZE时MOVE_ONE_STEP先扣1行动值并返回FOREST_MOVE待骰，不提前位移；`pendingCheck.preparation`保存方向与原目标，属性/难度为null。森林外进入直接移动。
- 复用pending/reroll/roll，重投不上传中间点数。最终2～5直行、1左偏、6右偏；固定6同样右偏。非法偏移原地正常结算，不能伪造属性失败。
- actions/roll的movement增加可选costCoins、coinsAfter、movementOutcome及stayReason；新移动回执前三项必有，历史缺字段保持省略。森林roll的checkResult=null，movement为实际位移；非移动roll省略movement。code=1可能为STAYED。
- 原始请求重试保持ID和完整body（包括旧版本），新操作新ID。前端按实际落点及最新版本更新，不能用旧回执覆盖新状态。

不新增HTTP路径；本批无DDL或配置写入，累计结构仍需核验。以下2026-10-31普通铁路免费/森林免疫内容仅记录旧版本，不能用于本候选。

## 2026-10-31 公共地图契约更新

发布批次仍为 `CORE_9_PUBLIC_SHOP`；取消未验收 CORE_10 地图实验。地图按本局 `map_config_id` 直接读取公共表，不受卡牌准入或地图副本控制，其他资源副本及已有能力保持。`GET /api/v1/maps/main` 公共只读；`GET /api/v1/games/{gameId}/map` 携带 Bearer 并校验成员，`GET /api/v1/games/{gameId}/cells/{cellId}` 保留成员及同图校验。字段/Result 包装不变，数组不为 null，q/r 为整数、格号保留。道路 `admitted` 不再作为权限依据；实际目标由 `GET /api/v1/games/{gameId}/players/{playerId}/movable-cells` 提供。

> 2026-11-16 本地、未部署：CORE_9 在 `engineState.partnerRecruitmentVersion=1` 时提供逐方式 `pendingReward.candidates[].recruitConditions`；`RECRUIT_PARTNER_FROM_OFFER` 的杂物方式才额外接收 `playerItemId`。新增 `DISMISS_PARTNER`，只传 `playerPartnerId`，资格见 `GET /partners`。旧 CORE_9 不补卡，现有投骰、替换、放弃契约保留。详见 [接口、错误和完整请求样例](CORE_9伙伴招募与遣散_接口交接.md)。

原 actions 路径和 `requestId/playerId/stateVersion/actionType/payload` 保留。该次旧候选允许普通铁路免费及免疫门槛，本地移动v2已替代这些行为，详见本文件顶部；两种行动仍使用 `{"targetCellId":...}`，不开放GAP。

运行表新增结构迁移而不改公共配置，未执行运行库 SQL 或部署。恢复调用链、迁移顺序、真实回执及验证边界见[地图恢复说明](EVENT_V2地图恢复旧模式说明.md)。本节优先于下方历史地图白名单/复制限制。需要用户决策的点：本轮未发现。

> 2026-10-30前端联调范围纠正：优先接入普通移动、普通任务、公共商店、背包查看，以及开局/结束回合/奖励/投骰/心跳/重连等闭环支撑。不新增后端封禁，不移除010/018/050，其他已有能力保留原准入边界。CORE_9尚未部署公网，正式地图兼容仍待解决；本文列出的新契约不代表当前公网已可用，也不代表Godot已适配。动作、环境前提和测试顺序以[前端建议接入交接](前端联调_任务道具商店受限开放交接.md)为准；下方历次批次说明保留历史兼容用途。

> CORE_9补充：独立shop/current及publicShop对象新增可选stateVersion，与库存属于同一只读快照；前端可直接判断较旧库存响应。publicShop版本与player-view顶层版本一致。旧批次不补该字段，原requestId重放仍保留历史版本，不能覆盖当前更高版本UI。

> 2026-10-30最新CORE_9_PUBLIC_SHOP：每局一套容量3的公共货架，所有SHOP只作入口，不扩卡。CORE_1～8不合并库存、不改manifest/历史响应。GET shop/current保留实际访问位置cellId/cellName，新增可选inventoryScope=GAME、inventoryGameId、accessAllowed（只代表地点资格）；非SHOP可读商品但不能购买。player-view.engineState新增publicShop唯一库存；shops为一项兼容别名，公共对象cellId=null；shopAccessPoints仅入口元数据。购买、出售、刷新请求不变，提交真实shelfSlotId/playerItemId；shopBuy.newShelfItem来自公共补位。查询/进入/重连不补货，出售不补货；费用及deckDraws不足语义不变。052继续按购买者实际水晶集市地点过滤。需要未执行的public_shop增量，完整契约/样例/前端适配/验收见[公共商店交接](EVENT_V2每局唯一公共商店说明.md)。未改运行库、未部署或修改Godot。需要用户决策的点：本轮未发现。

> 2026-10-29最新：CORE_8_DECK_LIFECYCLE统一任务/道具/宝藏/伙伴实卡生命周期，不扩卡。CORE_1～7保持原manifest、牌池和历史响应。新批次actions及最终roll新增可选data.deckDraws[]（drawBatchId/deckType/source/requestedCount/actualCount/shortage/shortageCode/message），不足含零张是成功提示DECK_INSUFFICIENT，原费用不退、不补发，零张不产生空待办。所属玩家pendingReward.drawResult可重连恢复同批摘要；不泄露他人候选或隐藏牌序。任务可循环接取，按playerQuestId区分历史实例，新任务行动可带payload.playerQuestId防止操作过时实例。原路径、requestId原响应重放、物理投骰及心跳协议不变。需未执行的牌序/活跃唯一约束增量；完整契约、真实样例和迁移边界见[四类牌堆交接](EVENT_V2四类牌堆生命周期统一说明.md)。旧“永久弃牌不循环”等约定只适用原批次。未操作运行库、未部署、未修改Godot。需要用户决策的点：本轮未发现。

> 2026-10-27最新014增量：新局CORE_7_QUEST_014，共24张普通任务，仅新增014「萍琪成灾」；CORE_1～6不补卡、保留原能力。接取回合不算，在本局唯一市政厅完整停留两个个人回合，实际离开立即清零且当回合返回仍不计；额外/跳过回合经过同一核验。END效果、到期反应及FIFO处理完后才计数，再检查胜利。奖励2声望直接入账，大麦整张完成另2金币。无新路径/请求字段；沿用ACCEPT_QUEST、MOVE_ONE_STEP/USE_RAILWAY、END_TURN及任务查询。quests、questUpdates、completedQuests增加可选stayState，objectives单位为“完整个人回合”；客户端不自行累计或清零。需要未执行的stay_state_json结构增量，错误、完整字段、真实1/2/清零/重连及END待办样例见[014交接](EVENT_V2普通任务014完整停留接入说明.md)。运行库未访问、未清理、未迁移、未部署；更早批次说明为历史记录。需要用户决策的点：本轮未发现。

> 049最终判定失败也在data.questUpdates返回本任务完整三项目标快照，保留此前成功项、status仍IN_PROGRESS，本次奖励为零。该展示补齐不再次推进任务，原requestId重放不改写历史响应。

> 2026-10-27最新增量：新局 `CORE_6_QUEST_049` 仅新增普通049“蛋糕谜案”，兼容CORE_1～CORE_5且不补旧局。中心城火车站 `CANTERLOT_TRAIN_STATION` 分别速度/社交/魔法最终成功一次，单次1社交、难度7；三项才发2声望+3金币，有效大麦只在整张完成加2金币。继续使用actions的QUEST_SOCIAL_CHECK、reroll、最终roll；已成功属性的新准备在扣费前拒绝。任务查询、questUpdates、completedQuests统一含三个稳定objectives，并为049新增可选 `checkAttributes[{attributeType,completed,eligible,available,unavailableReason}]`。eligible与当前available分开，不能将总progress平均分配。当前地点条件失效不撤销成功目标。需要未执行的多目标结构迁移，完整流程、0/3～3/3真实回执、错误及前端规则见[049多目标交接](EVENT_V2普通任务049多目标接入说明.md)。心跳、软截止、120秒重投及END胜利不变；未改运行库、未部署。下方更早批次为历史说明。

> 2026-10-27：新局CORE_5_QUESTS_038_042，只增普通任务038/042，兼容CORE_1～CORE_4且旧局不补卡。038在方糖屋每次花1社交、任选六维难度7，最终成功累计3次才发1声望+3金币；042在暮光城堡用SUBMIT_QUEST_ITEM提交真实法器实例，药剂1017可提交但不发动使用效果，奖励2声望+3金币。有效大麦只在整张完成额外2金币。沿用现有actions/roll/reroll及查询路径，objectives分别展示次/件；completedQuests恢复完成状态。无新增表列，既有迁移前提保留；运行库未迁移、未部署。完整请求、真实回执、事件与测试边界见[038/042交接](EVENT_V2普通任务038及042接入说明.md)。

> 已确认的投骰期限：到期后拒绝新的重投授权（CHECK_DEADLINE_EXPIRED），不扣费、不延长；尚未结算且上下文有效时，最终`/roll`仍可与系统代掷竞争对局锁，只能结算一次。客户端不要仅因本地倒计时归零就认定服务端已完成判定。

> 2026-10-24主动投骰增量：新局为`CORE_4_ACTIVE_DICE_SWEETIE`，显式保留CORE_1/2/3原卡池及原投骰时机。新批次任务、WORK、DRAW_PARTNER_OFFER都先返回`resultType=CHECK_ROLL_PENDING`及pendingCheck，不提前发奖或抽卡。新增`POST /api/v1/games/{gameId}/checks/{checkId}/reroll`，仅传requestId/stateVersion/authorizationRound，禁止上传骰点；有效甜贝儿每个个人回合绑定一个check，先免费一次、再可花1社交一次，每次成功重新给予120秒。原`/roll`路径增加必需的当前authorizationRound，只提交最终JSON整数dice(1～6)。查询pending-check和player-view.engineState.pendingCheck提供快照、资格、期限和链状态；最终roll含logs、workResult或partnerOfferId及最新视图。需未执行的结构增量，不修改Godot、不部署。完整三类流程、错误码、重试与旧局约定见[主动投骰与甜贝儿](EVENT_V2主动投骰与甜贝儿接入说明.md)。以下更早批次说明为历史记录。

> 2026-10-23药剂增量：新局批次CORE_3_ITEM_1017，显式兼容CORE_1及CORE_2_QUEST_052且不补卡。1017仍通过USE_ITEM/PLAY_ITEM传playerItemId；团队六维各+1，包含使用当回合的两个个人回合，独立叠加并分别在END待办完成后失效，不补当前行动点。player-view及行动playerViewState.players新增activeItemEffects逐条生效快照；不新增路径或请求字段，心跳不变。完整字段、样例、配置检查及验收见[药剂交接](EVENT_V2_1017药剂接入与验收.md)。未操作运行库或部署。

> 2026-10-23：新局增加`EVENT_V2/CORE_2_QUEST_052`，旧CORE_1原样兼容且不补卡。052沿用ACCEPT_QUEST、SHOP_BUY_ITEM；按水晶集市真实购买支出累计5金币，奖励3声望+1道具待领。请求字段不变，GET任务列表新增只读completedQuests，原quests继续返回进行中。objectives单位为“金币”，满包奖励保留FIFO，普通胜利仍END检查。目标配置缺失返回QUEST_EVENT_CONFIG_MISSING并整体回滚。真实请求/响应样例、过滤及部署前提见[052交接](EVENT_V2_052水晶洗礼接入与验收.md)。心跳契约不变；本批未操作运行库或部署。下方更早日期说明是历史阶段记录。

> 2026-10-22：CORE_1新增持久化心跳租约及连接身份；强制待办不可放弃，奖励期间可合法ABANDON_QUEST。需要本批增量迁移和客户端心跳定时器，未部署。完整契约及错误码见[边界及心跳协议](CORE_1边界及心跳协议.md)。

> 2026-10-21 新引擎：新局仅允许 EVENT_V2/CORE_1，旧局不兼容；下方旧业务章节保留历史契约，不代表当前开放。实际清单见 formal-readiness.runtimeAdmission。阶段、持久化队首、主动掷骰、版本重试及结果扩展详见 [新引擎前端迁移说明](新引擎前端迁移说明.md)；部署前必须核对 [迁移与验收](新引擎迁移与验收说明.md)。本次未操作运行库或服务器。

> 2026-10-10 调查事件增量：HTTP契约不变。INVESTIGATE仍由服务端自动判定；RESOLVE_INVESTIGATION_CARD沿用gameCardId及星璇CARD/PRESTIGE/COINS选择。待处理卡不等于已领奖。响应的questUpdates/objectives、logs、playerViewState和investigation.remainingSocial均采用最终结算状态，原requestId重试重放首次响应。详情与审计边界见 [调查及调查卡接入](调查及调查卡事件接入说明.md)。

> 根据当前源码整理。示例 ID 和业务数据仅用于说明结构；字段为 `null` 表示该动作或状态下没有对应结果。

## 1. 通用约定

- 基础地址：`http://localhost:8080/api/v1`
- 请求和响应编码：UTF-8
- JSON 请求头：`Content-Type: application/json`
- 登录接口返回访问令牌；需要认证的接口使用 `Authorization: Bearer <accessToken>`。
- 时间字段采用 Spring `LocalDateTime` 的 ISO 格式，例如 `2026-09-23T10:30:00`。

成功响应：

```json
{"code":1,"msg":"success","errorCode":null,"data":{}}
```

失败响应：

```json
{"code":0,"msg":"错误说明","errorCode":"BUSINESS_ERROR_CODE","data":null}
```

分页响应的 `data`：

```json
{"records":[],"page":1,"pageSize":20,"total":0}
```

## 2. 接口总览

| 模块 | 方法 | 路径 | 认证 | 返回 data 类型 |
|---|---|---|---|---|
| 健康 | GET | `/health` | 否 | `String` |
| 健康 | GET | `/health/error` | 否 | 始终返回错误 |
| 数据检查 | GET | `/admission/formal-readiness` | 否 | `FormalAdmissionReport` |
| 认证 | POST | `/auth/register` | 否 | `RegisterResponse` |
| 认证 | POST | `/auth/login` | 否 | `LoginResponse` |
| 认证 | POST | `/auth/logout` | 是 | `null` |
| 用户 | GET | `/users/me` | 是 | `CurrentUserResponse` |
| 角色 | GET | `/characters` | 否 | `Character[]` |
| 房间 | POST | `/rooms` | 是 | `CreateRoomResponse` |
| 房间 | GET | `/rooms` | 否 | `Page<RoomListItem>` |
| 房间 | GET | `/rooms/{roomId}` | 否 | `RoomDetailResponse` |
| 房间 | POST | `/rooms/{roomId}/join` | 是 | `JoinRoomResponse` |
| 房间 | POST | `/rooms/{roomId}/leave` | 是 | `LeaveRoomResponse` |
| 房间 | POST | `/rooms/{roomId}/finish-game` | 房主 | `FinishRoomGameResponse` |
| 房间 | POST | `/rooms/{roomId}/ready` | 是 | `ReadyRoomResponse` |
| 房间 | POST | `/rooms/{roomId}/unready` | 是 | `UnreadyRoomResponse` |
| 房间 | POST | `/rooms/{roomId}/start` | 房主 | `StartGameResponse` |
| 地图 | GET | `/maps/main` | 否 | `MapResponse` |
| 地图 | GET | `/games/{gameId}/map` | 否 | `MapResponse` |
| 地图 | GET | `/games/{gameId}/cells/{cellId}` | 是 | `CellDetailResponse` |
| 对局 | GET | `/games/{gameId}/player-view` | 是 | `PlayerViewResponse` |
| 对局 | GET | `/games/{gameId}/action-logs` | 是 | `ActionLog[]` |
| 对局 | GET | `/games/{gameId}/check-logs` | 是 | `CheckLogDetail[]` |
| 对局 | GET | `/games/{gameId}/work/current` | 是 | `CurrentWorkResponse` |
| 对局 | GET | `/games/{gameId}/shop/current` | 是 | `CurrentShopResponse` |
| 对局 | GET | `/games/{gameId}/items` | 是 | `PlayerInventoryResponse` |
| 对局 | GET | `/games/{gameId}/quests` | 是 | `PlayerQuestListResponse` |
| 对局 | GET | `/games/{gameId}/quest-offers` | 是 | `QuestOfferListResponse` |
| 对局 | GET | `/games/{gameId}/partners` | 是 | `PlayerPartnerListResponse` |
| 对局 | GET | `/games/{gameId}/available-actions` | 是 | `AvailableAction[]` |
| 对局 | GET | `/games/{gameId}/players/{playerId}/movable-cells` | 是 | `MapCell[]` |
| 对局 | POST | `/games/{gameId}/players/{playerId}/connection` | 是 | `PlayerViewResponse` |
| 对局 | POST | `/games/{gameId}/actions` | 是 | `GameActionResponse` |
| Boss | GET | `/games/{gameId}/bosses` | 是 | `GameBossListResponse` |

## 3. 健康与数据检查

### 3.1 健康检查

```http
GET /api/v1/health
```

```json
{"code":1,"msg":"success","errorCode":null,"data":"EquestriaStar 后端启动成功"}
```

### 3.2 异常响应测试

```http
GET /api/v1/health/error
```

该接口主动抛出“不是当前行动玩家”的业务异常，用于验证全局异常处理。

```json
{"code":0,"msg":"当前不是你的回合","errorCode":"GAME_NOT_CURRENT_PLAYER","data":null}
```

### 3.3 正式数据完整性检查

```http
GET /api/v1/admission/formal-readiness
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{
    "ready":true,
    "summaries":[{"resourceType":"ITEM","totalCount":20,"readyCount":20,"blockedCount":0,"warningCount":0}],
    "entries":[{
      "resourceType":"ITEM","resourceId":1,"resourceCode":"ITEM_001","resourceName":"示例道具",
      "deckType":"ITEM","status":"READY","ready":true,"blockers":[],"warnings":[]
    }]
  }
}
```

## 4. 认证与用户

### 4.1 注册

```http
POST /api/v1/auth/register
Content-Type: application/json

{"username":"xiaoming","password":"123456","nickname":"小明"}
```

```json
{"code":1,"msg":"success","errorCode":null,"data":{"userId":1,"username":"xiaoming","nickname":"小明"}}
```

### 4.2 登录

```http
POST /api/v1/auth/login
Content-Type: application/json

{"username":"xiaoming","password":"123456"}
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{
    "accessToken":"access-token-value","refreshToken":"refresh-token-value","expiresIn":7200,
    "user":{"userId":1,"username":"xiaoming","nickname":"小明","avatarUrl":null}
  }
}
```

### 4.3 退出登录

```http
POST /api/v1/auth/logout
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":null}
```

### 4.4 当前用户

```http
GET /api/v1/users/me
Authorization: Bearer <accessToken>
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{"userId":1,"username":"xiaoming","nickname":"小明","avatarUrl":null,"createdAt":"2026-09-23T10:00:00"}
}
```

## 5. 角色

### 5.1 查询可用角色

```http
GET /api/v1/characters
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":[{
    "characterId":1,"code":"TWILIGHT","name":"Twilight","characterType":"INITIAL","title":"示例称号",
    "attrStrength":2,"attrSpeed":3,"attrSocial":3,"attrCharm":2,"attrMagic":4,"attrMind":4,
    "description":"角色说明","background":"角色背景","skillName":"技能名","skillText":"技能说明","skillEffectId":"SKILL_EFFECT"
  }]
}
```

## 6. 房间

### 6.1 创建房间

`roomName` 必填且不超过 128 字符；`maxPlayers` 可省略，默认 4，范围 2～6。

```http
POST /api/v1/rooms
Authorization: Bearer <accessToken>
Content-Type: application/json

{"roomName":"测试房间","maxPlayers":4}
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{"roomId":10,"roomName":"测试房间","ownerUserId":1,"status":"WAITING","maxPlayers":4,"currentPlayers":1,"createdAt":"2026-09-23T10:10:00"}
}
```

### 6.2 查询房间列表

```http
GET /api/v1/rooms?status=WAITING&page=1&pageSize=20
```

`status` 可省略；`page` 默认 1；`pageSize` 默认 20、最大 100。

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{"records":[{"roomId":10,"roomName":"测试房间","ownerNickname":"小明","status":"WAITING","currentPlayers":1,"maxPlayers":4}],"page":1,"pageSize":20,"total":1}
}
```

### 6.3 查询房间详情

```http
GET /api/v1/rooms/10
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{
    "roomId":10,"roomName":"测试房间","ownerUserId":1,"ownerNickname":"小明","status":"WAITING",
    "currentPlayers":1,"maxPlayers":4,"currentGameId":null,"createdAt":"2026-09-23T10:10:00",
    "members":[{
      "userId":1,"username":"xiaoming","nickname":"小明","avatarUrl":null,"seatNo":1,"memberRole":"OWNER",
      "readyStatus":"NOT_READY","selectedCharacterId":null,"selectedCharacterCode":null,"selectedCharacterName":null,
      "selectedCharacterTitle":null,"selectedCharacterSkillName":null,"selectedCharacterSkillText":null,
      "selectedCharacterSkillEffectId":null,"joinedAt":"2026-09-23T10:10:00"
    }]
  }
}
```

### 6.4 加入房间

```http
POST /api/v1/rooms/10/join
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":{"playerId":22,"roomId":10,"userId":2,"nickname":"小红","ready":false,"selectedCharacterId":null}}
```

此处 `playerId` 实际表示房间成员记录 ID；开始游戏后会生成新的对局玩家 ID。

### 6.5 离开房间

```http
POST /api/v1/rooms/10/leave
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":{"roomId":10,"userId":2,"roomClosed":false,"newOwnerUserId":null,"status":"WAITING"}}
```

### 6.6 选择角色并准备

```http
POST /api/v1/rooms/10/ready
Authorization: Bearer <accessToken>
Content-Type: application/json

{"selectedCharacterId":1}
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{"roomId":10,"userId":1,"selectedCharacterId":1,"selectedCharacterCode":"TWILIGHT","selectedCharacterName":"Twilight","selectedCharacterTitle":"示例称号","selectedCharacterSkillName":"技能名","selectedCharacterSkillText":"技能说明","selectedCharacterSkillEffectId":"SKILL_EFFECT","ready":true}
}
```

### 6.7 取消准备

```http
POST /api/v1/rooms/10/unready
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":{"roomId":10,"userId":1,"selectedCharacterId":null,"ready":false}}
```

### 6.8 开始游戏

仅房主可调用；至少 2 人且所有成员已准备并选择不同的初始角色。

```http
POST /api/v1/rooms/10/start
Authorization: Bearer <accessToken>
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{
    "gameId":100,"roomId":10,"roomStatus":"IN_GAME","roomStatusText":"游戏中","gameStatus":"RUNNING","gameStatusText":"进行中",
    "currentRound":1,"currentTurnUserId":1,"currentTurnSeq":1,"stateVersion":1,
    "players":[{
      "playerId":1001,"userId":1,"nickname":"玩家A","initialCharacterId":1,"initialCharacterCode":"TWILIGHT","initialCharacterName":"Twilight",
      "initialCharacterTitle":"示例称号","characterSkillName":"技能名","characterSkillText":"技能说明","characterSkillEffectId":"SKILL_EFFECT",
      "turnOrder":1,"currentCellId":1,"currentCellCode":"START","currentCellName":"Start","currentCellNameText":"起点",
      "coins":0,"prestige":0,"currentSpeedPoints":3,"currentSocialPoints":3
    }]
  }
}
```

### 6.9 房主主动结束对局

```http
POST /api/v1/rooms/10/finish-game
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":{"roomId":10,"gameId":100,"operatorUserId":1,"roomStatus":"FINISHED","gameStatus":"FINISHED","playerFacingMessage":"房主已结束本局游戏，所有玩家可以离开房间。"}}
```

## 7. 地图

### 7.1 主地图

```http
GET /api/v1/maps/main
```

### 7.2 对局地图

```http
GET /api/v1/games/100/map
```

以上两个接口使用相同响应结构：

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{
    "mapId":1,"mapName":"正式地图",
    "cells":[{"cellId":100010,"cellCode":"A10","boardCode":"A","cellName":"市政厅","cellNameText":"市政厅","q":1,"r":5,"interactionTags":["START","QUEST_BOARD","QUEST_POINT","CITY_HALL","NORMAL"]}],
    "edges":[{"edgeId":200026,"fromCellId":100010,"toCellId":100011,"edgeType":"NORMAL","edgeTypeText":"普通道路","passable":true,"requiredAbility":null,"requiredAbilityText":null}]
  }
}
```

示例数组已截断。正式地图实际返回 138 个格子、385 条边，其中 98 条 `GAP` 边。`boardCode` 从稳定的 `cellCode` 首字母生成（A-L）；`GAP` 原样返回，不作为普通相邻移动关系。`cells`、`edges`、`interactionTags` 均为数组，不返回 `null`。当前正式地图数据库的 `cell_name` 保存中文名称，因此 `cellName` 与 `cellNameText` 可能相同；客户端可使用 `cellCode` 作为稳定的内部编号。

地图不存在返回 `MAP_NOT_FOUND`；对局不存在返回 `GAME_NOT_FOUND`；对局未绑定地图返回 `MAP_CONFIG_MISSING`；格子、坐标或边数据损坏返回 `MAP_DATA_INVALID`；数据库地图字段与服务端版本不匹配返回 `MAP_SCHEMA_MISMATCH`。

### 7.3 格子详情

```http
GET /api/v1/games/100/cells/100010
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":{"cellId":100010,"cellCode":"A10","cellName":"市政厅","cellNameText":"市政厅","q":1,"r":5,"interactionTags":["START","QUEST_BOARD","QUEST_POINT","CITY_HALL","NORMAL"],"playersOnCell":[1001]}}
```

## 8. 对局读取接口

### 8.1 玩家视图

```http
GET /api/v1/games/100/player-view
Authorization: Bearer <accessToken>
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{
    "gameId":100,"roomId":10,"mapConfigId":1,"gameStatus":"RUNNING","gameStatusText":"进行中","currentRound":1,
    "currentTurnUserId":1,"currentTurnSeq":1,"stateVersion":1,"winnerUserId":null,
    "players":[{
      "playerId":1001,"userId":1,"initialCharacterId":1,"initialCharacterCode":"TWILIGHT","initialCharacterName":"Twilight",
      "initialCharacterTitle":"示例称号","characterSkillName":"技能名","characterSkillText":"技能说明","characterSkillEffectId":"SKILL_EFFECT",
      "turnOrder":1,"currentCellId":1,"currentCellCode":"START","currentCellName":"Start","currentCellNameText":"起点",
      "coins":0,"prestige":0,"equivalentPrestige":0,"currentSpeedPoints":3,"currentSocialPoints":3,"isConnected":1,
      "effectiveAttributes":{"strength":2,"speed":4,"social":3,"charm":2,"magic":5,"mind":4}
    }]
  }
}
```

`players` 会返回对局内所有玩家。`nickname` 用于当前玩家和其他玩家 HUD；`effectiveAttributes` 包含角色、已生效伙伴、羁绊、持续效果、Boss 修正、已装备道具普通六维修正及当前回合六维修正。特定行动才生效的条件修正不计入常驻 HUD。

### 8.2 行动日志

```http
GET /api/v1/games/100/action-logs?limit=20
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":[{"logId":1,"gameId":100,"stateVersion":2,"playerId":1001,"playerName":"小明","actionType":"MOVE_ONE_STEP","actionTypeText":"移动一步","message":"行动完成","rawMessageText":"行动完成","rawMessage":"action completed","createdAt":"2026-09-23T10:30:00"}]}
```

### 8.3 检定日志

```http
GET /api/v1/games/100/check-logs?limit=20
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":[{"checkLogId":1,"gameId":100,"playerId":1001,"stateVersion":2,"sourceType":"WORK","sourceTypeText":"工作","dice":4,"attributeType":"SOCIAL","attributeTypeText":"社交","attributeValue":3,"modifier":0,"finalValue":7,"difficulty":6,"resultType":"CHECK_SUCCESS","resultTypeText":"检定成功","createdAt":"2026-09-23T10:31:00"}]}
```

### 8.4 当前工作

```http
GET /api/v1/games/100/work/current?playerId=1001
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":{"cellId":8,"cellName":"Library","cellNameText":"图书馆","attributeType":"MIND","attributeTypeText":"心智","difficulty":6,"socialCost":1,"rewardCoins":2}}
```

### 8.5 当前商店

```http
GET /api/v1/games/100/shop/current?playerId=1001
Authorization: Bearer <accessToken>
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{"cellId":9,"cellName":"Shop","cellNameText":"商店","refreshSocialCost":1,"shelfSize":3,
    "items":[{"shelfSlotId":11,"itemId":5,"itemName":"示例道具","itemType":"ACTIVE","itemTypeText":"主动道具","itemCategory":"TOOL","buyPrice":3,"sellPrice":1,"description":"说明","itemTag":"TAG"}],
    "reservedItems":[{"reservedItemId":21,"itemId":6,"itemName":"预留道具","itemType":"ACTIVE","itemTypeText":"主动道具","itemCategory":"TOOL","buyPrice":3,"sellPrice":1,"description":"说明","itemTag":"TAG"}]}
}
```

### 8.6 玩家道具

```http
GET /api/v1/games/100/items?playerId=1001
Authorization: Bearer <accessToken>
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{"gameId":100,"playerId":1001,"totalCount":1,
    "items":[{"playerItemId":31,"itemId":5,"itemName":"示例道具","itemType":"ACTIVE","itemTypeText":"主动道具","itemCategory":"TOOL","buyPrice":3,"sellPrice":1,"description":"说明","itemTag":"TAG","location":"HAND","locationText":"手牌","createdAt":"2026-09-23T10:20:00"}],
    "pendingChoices":[]}
}
```

### 8.7 玩家任务

```http
GET /api/v1/games/100/quests?playerId=1001
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":{"gameId":100,"playerId":1001,"quests":[{"playerQuestId":41,"questId":4,"questCode":"QUEST_004","questName":"示例任务","description":"任务说明","status":"ACTIVE","statusText":"进行中","progress":1,"targetCount":3,"rewardCoins":2,"rewardPrestige":1}]}}
```

任务对象会继续携带任务配置中的条件、地点、检定属性、资源消耗和奖励字段；字段是否有值取决于任务类型。

### 8.8 任务候选

```http
GET /api/v1/games/100/quest-offers?playerId=1001
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":{"gameId":100,"playerId":1001,"offers":[{"offerId":51,"questId":4,"slotNo":1,"questCode":"QUEST_004","questName":"示例任务","background":"背景","description":"说明","rewardText":"奖励说明","locationText":"地点","difficultyLevel":2,"checkAttributeTypes":"SOCIAL","checkAttributeTypesText":"社交","triggerType":"MOVE_ONE_STEP","triggerTypeText":"移动","targetCount":3,"rewardCoins":2,"rewardPrestige":1,"rewardItemCount":0}]}}
```

### 8.9 玩家伙伴

EVENT_V2 本地改造（未部署）：招募继续返回 `PENDING_ACTIVE`，已占栏但不影响六维或技能。当前玩家 END 完成效果、任务、待办和胜负结算后才成为 `ACTIVE`，不等下一次 START；胜利后不启动新回合。字段不变，以最新查询为准。详见[伙伴状态交接](EVENT_V2伙伴状态_客户端交接.md)。

```http
GET /api/v1/games/100/partners?playerId=1001
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":{"gameId":100,"playerId":1001,"partners":[{"playerPartnerId":61,"partnerId":3,"partnerCode":"PARTNER_003","partnerName":"示例伙伴","partnerType":"NORMAL","partnerTypeText":"普通伙伴","description":"说明","attrStrength":"+1","attrSpeed":null,"attrMagic":null,"attrCharm":null,"attrMind":null,"attrSocial":null,"recruitCondition":"招募条件","skillOne":"技能一","skillTwo":"技能二","bondSkill":"羁绊技能","status":"ACTIVE","statusText":"已激活"}]}}
```

### 8.10 可用行动

```http
GET /api/v1/games/100/available-actions?playerId=1001
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":[{"actionType":"MOVE_ONE_STEP","actionTypeText":"移动一步","available":true,"reason":null,"reasonText":null},{"actionType":"WORK","actionTypeText":"工作","available":false,"reason":"no work at current cell","reasonText":"当前位置没有工作"}]}
```

### 8.11 可移动格子

```http
GET /api/v1/games/100/players/1001/movable-cells
Authorization: Bearer <accessToken>
```

```json
{"code":1,"msg":"success","errorCode":null,"data":[{"cellId":2,"cellCode":"CELL_002","cellName":"Ponyville","cellNameText":"小马谷","q":1,"r":0,"interactionTags":["SHOP"]}]}
```

### 8.12 连接及认证心跳

```http
POST /api/v1/games/100/players/1001/connection?connected=true
Authorization: Bearer <accessToken>
Content-Type: application/json
```

建连请求：`{"clientInstanceId":"本次连接尝试的唯一UUID"}`；续约/关闭请求：`{"clientInstanceId":"原UUID","connectionId":"服务端返回的连接ID"}`。关闭使用connected=false，只关闭该连接。新窗口/重连使用新的clientInstanceId；旧连接关闭不能影响新窗口。

返回仍为 `Result<PlayerViewResponse>`，本次回执在 `data.engineState.connection`：clientInstanceId、connectionId、serverTime、lastHeartbeatAt、expiresAt、serverTimeZone、serverUtcOffset、connectionActive、playerConnected及计时策略。普通视图新增engineState.connectionPolicy。

默认每5秒心跳，15秒不续约离线，之后再等10秒才兜底；初始45秒接入宽限。真实上下线改变版本，正常重复心跳不改变版本；GET不续约，已结束对局拒绝心跳。不带新身份的旧客户端返回CONNECTION_ID_REQUIRED。连接不走actions的requestId缓存，每次成功都实际续约；游戏行动原ID/原请求重放规则不变。详见[完整示例与重连规则](CORE_1边界及心跳协议.md)。

## 9. Boss

### 9.1 查询本局 Boss

```http
GET /api/v1/games/100/bosses
Authorization: Bearer <accessToken>
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{"gameId":100,"bosses":[{
    "gameBossId":71,"bossId":1,"bossCode":"BOSS_001","bossName":"示例 Boss","releasedByPlayerId":1001,
    "sourceInvestigationCardId":null,"status":"RELEASED","statusText":"已释放","progressCount":1,"requiredProgress":3,
    "convertedPartnerId":null,"releasedAt":"2026-09-23T10:40:00","resolvedAt":null,
    "suppressionSkill":"压制技能","benefitSkill":"奖励技能","attrStrength":"5","attrSpeed":"4","attrSocial":"4",
    "attrMagic":"5","attrCharm":"3","attrMind":"4","mainQuestName":"主线任务","mainQuestDescription":"任务说明",
    "rewardDescription":"奖励说明","releaseCondition":"释放条件","suppressionEffectId":"SUPPRESS_EFFECT",
    "benefitEffectId":"BENEFIT_EFFECT","mainQuestType":"CHECK","mainQuestTypeText":"检定","defeatRewardPrestige":3,"defeatRewardCoins":2
  }]}
}
```

## 10. 统一行动接口

### 10.1 请求

```http
POST /api/v1/games/100/actions
Authorization: Bearer <accessToken>
Content-Type: application/json

{
  "playerId":1001,
  "stateVersion":1,
  "actionType":"MOVE_ONE_STEP",
  "payload":{"targetCellId":2}
}
```

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `playerId` | Long | 是 | 对局玩家 ID，不是用户 ID 或房间成员 ID |
| `stateVersion` | Long | 是 | 客户端持有的最新状态版本；过期版本会被拒绝 |
| `actionType` | String | 是 | 行动类型 |
| `payload` | Object | 按行动决定 | 行动参数；无参数时传 `{}` |

### 10.2 主要行动请求样式

| actionType | payload 示例 |
|---|---|
| `MOVE_ONE_STEP` | `{"targetCellId":2}` |
| `USE_RAILWAY` | `{"targetCellId":20}` |
| `END_TURN` | `{}` |
| `WORK` | `{}`，部分效果可能增加可选参数 |
| `SHOP_BUY_ITEM` | `{"shelfSlotId":11}` |
| `SHOP_BUY_RESERVED_ITEM` | `{"reservedItemId":21}` |
| `SHOP_SELL_ITEM` | `{"playerItemId":31}` |
| `SHOP_REFRESH` | `{}` |
| `PLAY_ITEM` | `{"playerItemId":31}`，具体道具可要求额外目标参数 |
| `EQUIP_ITEM` | `{"playerItemId":31}` |
| `USE_ITEM` | `{"playerItemId":31}`，具体道具可要求额外目标参数 |
| `UNEQUIP_ITEM` | `{"playerItemId":31}` |
| `DISCARD_ITEM` | `{"playerItemId":31}` |
| `STEAL` | 目标参数由偷窃规则决定 |
| `DRAW_PARTNER_OFFER` | `{}` |
| `RECRUIT_PARTNER_FROM_OFFER` | `{"offerId":81,"partnerCardId":91,"dismissPlayerPartnerId":null}` |
| `RECRUIT_PARTNER` | `{"partnerId":3}` |
| `USE_PARTNER_SKILL` | 伙伴技能参数由技能规则决定 |
| `USE_CHARACTER_SKILL` | 角色技能参数由技能规则决定 |
| `ACCEPT_QUEST` | `{"slotNo":1}` |
| `REFRESH_QUEST_OFFERS` | `{}` |
| `QUEST_FULL_SOCIAL_CHECK` | 任务参数由任务规则决定 |
| `QUEST_SOCIAL_CHECK` | 任务参数由任务规则决定 |
| `SUBMIT_QUEST_ITEM` | 任务及道具参数由任务规则决定 |
| `PAY_QUEST_RESOURCE` | 任务及资源参数由任务规则决定 |
| `QUEST_EXCHANGE` | 任务交换参数由任务规则决定 |
| `QUEST_DUEL` | 对手及任务参数由任务规则决定 |
| `QUEST_RELEASE_BOSS` | 任务及 Boss 参数由任务规则决定 |
| `RESOURCE_EXCHANGE` | `{"direction":"COINS_TO_PRESTIGE","groups":1}`；反向PRESTIGE_TO_COINS，两方向每组均2社交 |
| `INVESTIGATE` | 调查参数由当前位置和调查规则决定 |
| `RESOLVE_INVESTIGATION_CARD` | 调查卡及选项参数由卡牌规则决定 |
| `SUBMIT_BOSS_PROGRESS` | Boss 及检定参数由 Boss 规则决定 |
| `USE_BOSS_SKILL` | Boss 技能参数由具体 Boss 决定 |
| `CLAIM_SOMBRA_CRYSTAL_HEART` | `{"targetCellId":2}` |
| `SET_CHRYSALIS_INFILTRATION` | `{"partnerIds":[61,62]}` |
| `CHRYSALIS_SWAP_ROYAL_PARTNER` | `{"targetBossPlayerPartnerId":61,"offeredPlayerPartnerId":62}` |
| `RESOLVE_BOSS_PENDING_EFFECT` | `{"pendingEffectId":101}`，具体效果可能要求 `targetCellId` 或选择值 |
| `RESOLVE_TURN_START_EFFECT` | `{"pendingEffectId":111,"decision":"ACCEPT"}`，决定值取决于效果 |

`QUEST_COMPLETED` 和 `GAME_FINISHED` 是服务端日志/结果类型，不应由普通客户端主动提交。

### 10.3 行动成功响应

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{
    "gameId":100,"oldStateVersion":1,"newStateVersion":2,
    "actionType":"MOVE_ONE_STEP","actionTypeText":"移动一步","resultType":"NORMAL_MOVE","resultTypeText":"普通移动",
    "movement":{"fromCellId":1,"fromCellCode":"START","fromCellName":"Start","requestedTargetCellId":2,"requestedTargetCellCode":"CELL_002","requestedTargetCellName":"Ponyville","actualTargetCellId":2,"actualTargetCellCode":"CELL_002","actualTargetCellName":"Ponyville","costSpeed":1,"remainingSpeed":2},
    "work":null,"shopBuy":null,"shopRefresh":null,"itemUse":null,"itemSell":null,"partnerOffer":null,"partnerRecruit":null,
    "questCheck":null,"investigation":null,"bossProgress":null,
    "questUpdates":[],
    "animations":[{"type":"MOVE","typeText":"移动","playerId":1001,"fromCellId":1,"toCellId":2}],
    "logs":["action completed"],"playerFacingLogs":["行动完成"],"playerFacingMessage":"行动完成",
    "playerViewState":{"gameId":100,"roomId":10,"mapConfigId":1,"gameStatus":"RUNNING","gameStatusText":"进行中","currentRound":1,"currentTurnUserId":1,"currentTurnSeq":1,"stateVersion":2,"winnerUserId":null,"players":[]},
    "nextAvailableActions":[{"actionType":"MOVE_ONE_STEP","actionTypeText":"移动一步","available":true,"reason":null,"reasonText":null}]
  }
}
```

`GameActionResponse` 是联合响应：只有当前行动相关的结果对象非空。

| 字段 | 对应行动结果 |
|---|---|
| `movement` | 移动或铁路 |
| `work` | 工作：社交消耗、剩余社交、金币奖励、检定和是否强制结束回合 |
| `shopBuy` | 购买结果、剩余金币和补充到货架的道具 |
| `shopRefresh` | 刷新消耗、剩余社交、货架和消息 |
| `itemUse` | 道具位置变化、属性变化和可能发生的移动 |
| `itemSell` | 出售道具、售价、剩余金币和声望 |
| `partnerOffer` | 伙伴候选结果 |
| `partnerRecruit` | 伙伴招募结果 |
| `questCheck` | 任务检定结果 |
| `investigation` | 调查卡及处理结果 |
| `bossProgress` | Boss 进度、检定、奖励和效果日志 |
| `questUpdates` | 此行动触发的任务进度与奖励 |
| `playerViewState` | 行动后的完整对局视图 |
| `nextAvailableActions` | 行动后的合法操作列表 |

## 11. 常用状态值

- 房间：`WAITING`、`IN_GAME`、`FINISHED`、`CLOSED`
- 房间角色：`OWNER`、`MEMBER`
- 准备：`READY`、`NOT_READY`
- 对局：`RUNNING`、`FINISHED`
- `stateVersion`：每次改变对局状态后递增。客户端应始终使用最近一次响应中的版本。

## 12. 推荐调用流程

```text
POST /auth/register 或 POST /auth/login
GET  /characters
POST /rooms 或 POST /rooms/{roomId}/join
POST /rooms/{roomId}/ready
POST /rooms/{roomId}/start
GET  /games/{gameId}/player-view
GET  /games/{gameId}/available-actions?playerId=...
POST /games/{gameId}/actions
重复查询可用行动并提交行动
POST /rooms/{roomId}/leave
```

## 13. 源码依据

接口以以下 Controller 为准：

- `admission/controller/FormalAdmissionController.java`
- `auth/controller/AuthController.java`
- `boss/controller/BossController.java`
- `character/controller/CharacterController.java`
- `common/health/HealthController.java`
- `game/controller/GameController.java`
- `map/controller/MapController.java`
- `room/controller/RoomController.java`
- `user/controller/UserController.java`

请求和响应字段以各模块的 `dto`、`vo` 类为准。
# 任务主动掷骰接口（2026-09-30）

## GET /api/v1/games/{gameId}/checks/pending

Bearer 认证。返回当前用户在该对局中的活动待判定；没有时 `data` 为 `null`。客户端重连后必须调用此接口恢复掷骰界面。

## POST /api/v1/games/{gameId}/checks/{checkId}/roll

Bearer 认证。请求体：

```json
{"dice": 4, "stateVersion": 9}
```

`dice` 只能为 1 到 6。服务端计算属性、修正、难度、成功结果、任务进度和奖励。免费或付费重掷返回新的 `WAITING_ROLL`，客户端再次提交新骰点。重复提交已完成的 `checkId` 只返回已保存结果，不重复发奖。

原 `POST /api/v1/games/{gameId}/actions` 中 `QUEST_SOCIAL_CHECK`、`QUEST_FULL_SOCIAL_CHECK` 只创建待判定，成功时 `resultType=CHECK_ROLL_PENDING`。其他判定仍由服务端自动掷骰。

### 第一阶段幂等字段

`/actions` 与 `/checks/{checkId}/roll` 的 JSON 请求体均新增可选 `requestId`（建议 UUID，最长 64 字符）。同一次点击重试必须复用 ID，每次重掷必须换新 ID。同 ID 不同请求内容返回 `REQUEST_ID_CONFLICT`；处理中返回 `REQUEST_IN_PROGRESS`；已完成请求返回首次结果。旧客户端不传时仍兼容，但不保证网络重试幂等。完整规则见 `docs/事件驱动任务框架第一阶段.md`。

### ABANDON_QUEST

通过 `/actions` 提交，`payload.playerQuestId` 必填。仅本人回合、任意地点、进行中任务且声望至少 1 时可用；成功扣 1 声望并将任务加入本局弃牌。

事件试点配置缺失时返回 `QUEST_EVENT_CONFIG_MISSING`，行动涉及的资源、物品、任务进度和事件全部回滚。商店购买、出售与资源交换不新增接口字段，继续沿用 `/actions` 和同一次点击复用的 `requestId`。

### 任务目标展示（2026-10-09）

`GET /api/v1/games/{gameId}/quests?playerId=...` 的 `data.quests[]`，以及 `/actions`、`/checks/{checkId}/roll` 的 `data.questUpdates[]` 一致增加非 null 的 `objectives`、`conditions`、`objectiveNotes` 和 `objectivesStatus`。请求与认证不变，所有旧字段和旧 `progress` 保留。

```json
{
  "objectives": [{
    "objectiveKey": "EVENT_1", "text": "在水晶集市购买道具累计消费5金币",
    "completed": false, "currentValue": 2, "requiredValue": 5,
    "unit": "金币", "successful": null, "stateAvailable": true
  }],
  "conditions": [{"conditionKey": "CURRENT_LOCATION", "text": "当前位于水晶集市", "satisfied": true}],
  "objectivesStatus": "READY", "objectiveNotes": []
}
```

052 达到 5 时该目标完成，旧 progress 仍为 5。多属性分别读取真实判定证据；044 显示六项尝试、各项 `successful` 和成功数量目标。失败尝试不勾成成功。地点失效只影响 `conditions`，不清除已完成目标。

客户端按 `playerQuestId + objectiveKey` 更新列表，只对 `stateAvailable=true && completed=true` 划线；整张任务是否完成看原 `status`，不能以全选替代后端结算。PARTIAL/UNSUPPORTED/UNAVAILABLE 要显示说明，不把无法判断画成已完成。任务完成后从进行中查询移除，但本次更新保留最终目标。

任务列表新增 `attemptedAttributes`；`completedSuccessAttributes` 过滤失败记录。`questUpdates[].stateSnapshot=true` 是只读状态快照，其零奖励字段不是奖励凭据；实际奖励仍见结算更新、日志与玩家最终资源。相同 requestId 重试重放首次目标字段，不重新查询或结算。

68 条正式配置的目标/证据清单、002/011/074 的展示限制、完整响应样例、运行库既有迁移前提见 [任务目标展示说明](任务目标展示说明.md)。本批不新增迁移；本机尚缺既有事件框架表，本批未执行迁移或部署。

### 074 持续任务生命周期修复（2026-10-09）

仍使用 QUEST_FULL_SOCIAL_CHECK 与原掷骰接口。发起 payload 必须包含 rewardChoice=PRESTIGE/COINS，continueOnFailure 发起时保存。074 每次最终成功分别领取2声望或4金币，progress 加一，任务保持 IN_PROGRESS；下次仍需满社交并重新消耗全部社交点。最终失败仅在选择保留且有2金币时扣费保留，否则终止弃牌；主动放弃仍扣1声望。达到声望胜利门槛照常结束对局，不触发整张任务完成效果。

pendingCheck 新增 questResolution、settlementOperationId；任务查询及 questUpdates 新增 continuousTask（非持续任务为 null），提供新版明确记录的成功/付费保留/最终判定次数及 historyComplete。074 的目标键为 REWARDED_SUCCESS，历史成功不代表还能再次领取旧奖励；当前 FULL_SOCIAL、TASK_ACTIVE 条件与永久成功目标分开。

### 待掷骰安全维护增量（2026-10-09）

HTTP 路径及请求不变。后台安全取消缺少 attributeValue/modifier/difficulty 或 expiresAt 的判定，保存 CANCELLED 和 CHECK_CANCELLED 系统事件，不取消任务、不退款或补造判定结果。运行中对局取消后 stateVersion 加一，重复取消不重复增加。

`GET /api/v1/games/{gameId}/pending-check` 保持只读：后台处理前损坏记录返回 CHECK_STATE_CONFLICT；取消后 `data=null`。再次提交该旧 checkId 返回 `code=0,errorCode=CHECK_CANCELLED,data=null`，msg 包含原因及刷新提示。原 requestId 已完成响应仍优先原样重放，客户端重放后也应刷新当前 pending-check/player-view，不能将历史 WAITING_ROLL 当作当前状态。

PendingCheckVO 增加可空 cancellationReason（普通状态为 null）；活动查询不会返回已取消记录，无新增取消记录查询接口。后台原因码、事务与游标、部署前提见 [待掷骰并发与异常维护说明](待掷骰并发与异常维护说明.md)。本批无需新数据库结构，但此前074两列和事件框架迁移仍需核定，本次未执行。

### 取消维护与有效判定版本同步（2026-10-09）

取消同局旧异常判定时，服务端在同一事务内将仍有效的 WAITING_ROLL 同步到新的对局版本；保留其 checkId、准备快照、费用、重掷次数与 expiresAt。到期不等于失效，正常到期判定仍允许系统兜底。接口、字段、统一响应和错误码均不新增。

- 网络响应丢失：原 requestId、dice、stateVersion 及其他内容全部原样重试，返回首次响应；首次响应中的旧版本不会被重写。
- 收到 GAME_STATE_VERSION_EXPIRED 或发现响应过时：刷新 pending-check 和 player-view。若该 checkId 仍 WAITING_ROLL，以最新版本和新的 requestId 提交，不重新发起任务判定或重复支付费用。
- 同一已记录 requestId 修改 stateVersion 仍属于不同请求，返回 REQUEST_ID_CONFLICT；不能以版本同步为由放宽指纹。
- 维护不会因为玩家的新请求版本过旧而取消正常判定；已完成/取消状态仍按现有规则处理。

精确同步条件、事务验证和部署前提见 [取消版本联动修复](待掷骰取消版本联动修复说明.md)。本次没有执行运行库迁移或部署。

同 requestId 原样恢复首次响应；新 ID 请求已结算 check 只返回当前状态快照，不再次发奖或扣费。需要 pending_game_check 两列增量迁移，未执行。完整请求响应、事件、迁移、旧记录限制及011/002核对见 [074持续任务生命周期](074持续任务生命周期.md)。此迁移要求只属于后续持续任务修复，不改变前述最初只读展示批次的历史说明。

完整请求响应、超时规则和错误码见 `docs/Godot_任务主动掷骰接入说明.md`。

## 伙伴招募与任务赠送道具事件增量（2026-10-10）

HTTP 路径、Bearer、Result、请求字段和已有响应字段不变。RECRUIT_PARTNER、DRAW_PARTNER_OFFER、RECRUIT_PARTNER_FROM_OFFER 增加内部实际变化事件，不需要客户端提交事件。内部 changes/itemChanges 不出现在 API 响应中。

```json
{"playerId":2,"stateVersion":1,"requestId":"offer-draw-001","actionType":"DRAW_PARTNER_OFFER","payload":{}}
```

```json
{"playerId":2,"stateVersion":2,"requestId":"offer-recruit-001","actionType":"RECRUIT_PARTNER_FROM_OFFER","payload":{"offerId":10,"partnerCardId":200}}
```

需要替换伙伴时沿用 payload.dismissPlayerPartnerId；招募条件选项、道具支付及甜贝儿重掷选项沿用当前接口，不新增平行入口。直接招募仍沿用原 RECRUIT_PARTNER 的 payload.partnerId。

- 读取 partnerOffer.cards、partnerRecruit.recruited/status、最终资源、questUpdates、playerViewState 及中文提示。合法拒绝招募仍可能回收候选，recruited=false 时刷新候选，不假定卡仍在原列表。
- 任务奖励/伙伴赠送实际获得的道具写 ITEM_ACQUIRED，后续事件分发的任务奖励和胜利进入本次响应；客户端不得再次发完成/领奖请求来补结果。
- 原请求响应丢失后复用完整原请求和 requestId，旧 stateVersion 也保持原样，恢复首次结果。改变内容但复用 ID 返回 REQUEST_ID_CONFLICT；刷新后新操作使用新 ID。
- 奖励道具事件不向客户端增加道具编码字段；当前配置没有 item_code，内部事件 itemCode=null，真实身份使用 itemId、playerItemId、gameItemCardId。
- 本批无新增 DDL，但之前事件框架、试点配置、待判定及 074 迁移前提仍有效，不能据此认为运行库已升级。没有运行库清理、迁移、部署或 HTTP 验证。

事件清单、唯一发布位置、测试范围和未覆盖路径见 [本批交接](伙伴招募与任务奖励道具事件接入说明.md)。

## 任务生命周期及奖励事件闭环（2026-10-10）

原 actions/roll 路径、请求字段、Result及响应字段不变。主动/伙伴自动接取、整张任务成功/按失败规则完成、真实资源和奖励候选补入同一操作事件链，不要求客户端上传或消费结构化事件。

```json
{"playerId":2,"stateVersion":1,"requestId":"accept-001","actionType":"ACCEPT_QUEST","payload":{"slotNo":1}}
```

读取本次 questUpdates、日志及最终 playerViewState；链式任务奖励和声望胜利使用最终资源。044失败终止的更新包含 rewardCoins=3；074成功仍 IN_PROGRESS，持续领奖不冒充整张完成。内部 partnerChanges/事件缓冲不暴露为HTTP字段。接取地点/费用/容量与原玩法一致，不由新审计事件改变接取或完成条件。

QUEST_ACCEPTED/QUEST_COMPLETED 在服务端明确仅审计，071/072仍由原完成触发器结算，不新增启用目标。原请求原ID原版本重试恢复首次完整响应，改内容同ID仍REQUEST_ID_CONFLICT；刷新后新操作换新ID。查询保持只读。

本批无需新DDL，未清理、迁移或部署。此前事件框架、待判定及074两列迁移前提仍需核对；详细事件、来源、发布位置、测试边界和累计前提见 [生命周期及奖励交接](任务生命周期及奖励事件闭环.md)。

## 任务支付、刷新和交换事件补齐（2026-10-10）

HTTP路径、请求与响应字段不变：PAY_QUEST_RESOURCE仍传payload.questId及原任务需要的rewardChoice；REFRESH_QUEST_OFFERS仍传空payload；QUEST_EXCHANGE仍传questId、targetPlayerId、exchangeType及双方playerItemId/targetPlayerItemId或playerPartnerId/targetPlayerPartnerId。

服务端记录真实费用、公共候选及双向转移，内部changes不返回。支付与后续奖励分开，不按最终净资源抵消事件；交换不是获得道具或招募伙伴。客户端仍用questUpdates、logs、playerViewState和availableActions更新展示。原ID完整原请求重试原样恢复，修改版本或内容复用ID仍REQUEST_ID_CONFLICT；新操作使用最新版本及新ID。

原支付/交换任务结算入口保留，新增结果/候选/转移事件明确仅审计，不迁移正式目标。无需追加SQL，未清理、迁移或部署。实际验证与范围见 [本批交接](任务支付刷新交换事件接入说明.md)。

## 任务决斗与释放Boss事件补齐（2026-10-10）

HTTP契约不变。QUEST_DUEL的payload仍传questId、targetPlayerId、attributeType、targetAttributeType；QUEST_RELEASE_BOSS仍传questId及可选bossId。决斗保留服务端自动判定，未改为客户端主动掷骰；平局仍返回QUEST_DUEL_FAIL。真实资源和附加任务奖励在本次playerViewState中，questUpdates只显示请求者任务，其他玩家用自己的任务查询刷新。

新增QUEST_DUEL_RESOLVED/QUEST_BOSS_RELEASED是服务端审计事实，不要求客户端上报，不重复推进原任务；内部created及条件快照不外露。原ID与完整原请求重放首次响应，改内容同ID仍REQUEST_ID_CONFLICT。无需追加DDL，未清理、迁移或部署；事件、测试及边界见 [本批交接](任务决斗及任务释放Boss事件接入说明.md)。
