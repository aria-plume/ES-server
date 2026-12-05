# EVENT_V2 铁路逐站收费与森林方向骰

2026-11-03。本地候选实现；**尚未部署，不代表公网已生效**。不扩卡、不改公共地图、不重建旧局，不修改Godot源码。测试与候选哈希的最终记录见末节及 `target/verification-railway-forest`。

## 2026-11-27 HTTP样例勘误（不改业务）

[修正样例](服务端权威投骰_隔离HTTP样例.md)保留四业务actions完整请求/统一响应。首次出点读取`data.pendingCheck.currentRoll.effectiveDice`；reroll/draw的data直接是PendingCheckVO，授权WAITING_DRAW时currentRoll省略，draw之后才有新点；confirm是最终结算结构。红方技能后读取`data.playerViewState.engineState.pendingCheck`或刷新GET /checks/pending的data。旧workPrepared/questPrepared不是完整actions，旧forestAfterReroll实际为draw后，不能按旧键名猜层级。

仅新增隔离HTTP取样、断言及交接，原发布JAR无需重打，历史证据不覆盖，未部署或线上验收。

## 2026-11-27 服务端权威投骰候选（未部署）

本轮四业务的新UI协议见 [服务端权威投骰交接](服务端权威投骰_接口交接.md) 和 [真实隔离HTTP样例](服务端权威投骰_隔离HTTP样例.md)。新能力serverDiceVersion=1，准备显式选择SERVER_DICE_V1，服务端出点后confirm不上传dice；甜贝儿先reroll再draw，旧实例继续旧roll。森林无属性难度、铁路不投骰；招募只产生FIFO候选，不自动入队。伙伴招募/遣散/待生效、任务提交及已有玩法保持。本地候选尚未部署或线上验收，不修改Godot。

## 1. 生效与兼容

- 新鲜 `player-view.engineState.movementRulesVersion` 为整数 `2` 才支持本契约；不能凭 CORE_9 名称、HTTP200或旧缓存推断。
- CORE_1～CORE_9 在本程序中均使用新移动规则，已有 CORE_9 无需重新开局。卡池、manifest、任务实例、牌序不改。CORE_1～3仅新增方向待骰本身，不开放甜贝儿或改变旧属性判定时机。
- 历史 requestId 返回首次持久化回执，不补扣历史免费铁路。新增可空字段对历史回执保持省略，不给旧回执伪补成本。
- 网络重试保留原路径、ID和完整body（包括旧stateVersion）。刷新后的新操作用最新版本和新ID。同ID换目标/版本/骰点/判定返回 REQUEST_ID_CONFLICT。历史回执不能覆盖客户端更高版本状态。

## 2. 铁路与普通目标

```http
GET /api/v1/games/{gameId}/players/{playerId}/movable-cells
GET /api/v1/games/{gameId}/players/{playerId}/movable-cells?actionType=MOVE_ONE_STEP
GET /api/v1/games/{gameId}/players/{playerId}/movable-cells?actionType=USE_RAILWAY
Authorization: Bearer <accessToken>
```

省略参数为普通一步。未知actionType返回PARAM_INVALID。data继续是数组，不能操作时返回空数组；资格与available-actions一致，含身份、回合、阶段、离线、暂停、待办、待骰和资源限制。执行时重新核验，不信任旧查询。

| 目标字段 | 类型 | 含义 |
| --- | --- | --- |
| cellId / cellCode / cellName / cellNameText / q / r / interactionTags | 原类型不变 | 实际同图格子身份、展示及坐标 |
| costSpeed | integer | 本次目标固定1行动值，使用currentSpeedPoints |
| costCoins | integer | 普通/森林0；铁路1 |
| requiresRoll | boolean | 仅普通移动出发格有MAZE时为true |

三个成本字段只在movable-cells提供，普通地图不追加无意义费用。铁路目标仅为从当前STATION通过一条STATION_ROUTE直接连接的另一STATION，按既有双向语义；不是全网可达列表。多站逐次提交，各扣1金币+1行动值。所有免票停用，不消费历史免票记录。出售/任务奖励等金币变化不抵消票价。

普通查询与提交均排除STATION_ROUTE；仍可走真实的普通道路，不伪造普通连接。普通目标按passable、持牌、动态封锁等原条件，唯独撤销EVERFREE免疫门槛。专用铁路不额外扩展普通道路的能力/持牌解释，保持原专用铁路连站规则。GAP、传送等新能力不开放。

```json
{"requestId":"新操作UUID","playerId":2,"stateVersion":118,"actionType":"USE_RAILWAY","payload":{"targetCellId":100086}}
```

普通移动将actionType改为MOVE_ONE_STEP，其他字段一致。payload只能有整数目标ID，不接受路径、dice、属性、费用或真实落点。普通移动一次只走一条普通边。

## 3. 森林准备与恢复

只按**出发格MAZE标签**判断，正式图B区33格及B16/B19/B22均覆盖。外部进入直接结算；森林内部、离开森林都准备方向骰。普通目标须先合法；远格、铁路、关闭边等原本非法目标无扣费拒绝。

准备在原事务内扣1行动值、消费并冻结已有固定骰效果、创建唯一WAITING_ROLL；不改位置，不生成到达或属性判定结果。准备后行动值为0仍能确认。已有 pending/roll/reroll 路径复用，不建森林专用HTTP。

- `data.resultType="CHECK_ROLL_PENDING"`，`data.movement=null`。
- `pendingCheck.businessType="FOREST_MOVE"`，`businessSourceId=出发格ID`。
- 权威移动快照统一在 **pendingCheck.preparation**，不另返冲突的movementContext。
- `attributeType/attributeValue/modifier/difficulty/questId` 均为null；方向骰不是六维判定。
- `checkId/gameId/playerId/stateVersion/personalTurnNo/authorizationRound/status/expiresAt` 沿用既有类型。
- `fixedDice` 有冻结效果时为integer，否则省略。canConfirm/canReroll及禁止原因、下一次社交费用、链状态沿用已有契约。

preparation字段均必有：fromCellId/requestedTargetCellId/sourceId/cellId为integer ID；fromQ/fromR/targetQ/targetR为integer；directionIndex为0～5；costSpeed=1、costCoins=0、socialCost=0；businessType字符串；operationId为原准备requestId字符串。socialCost是原移动社交费用0，不包含以后自愿付费重投。

以下为隔离H2真实HTTP的准备回执节选，非可写死的生产身份：

```json
{
  "businessType":"FOREST_MOVE","businessSourceId":100038,"checkId":17,
  "gameId":1,"playerId":2,"stateVersion":118,"personalTurnNo":27,
  "authorizationRound":0,"status":"WAITING_ROLL",
  "attributeType":null,"attributeValue":null,"modifier":null,"difficulty":null,
  "canConfirm":true,"canReroll":true,"nextRerollSocialCost":0,
  "preparation":{
    "fromCellId":100038,"requestedTargetCellId":100039,
    "fromQ":-1,"fromR":9,"targetQ":0,"targetR":9,"directionIndex":0,
    "costSpeed":1,"costCoins":0,"businessType":"FOREST_MOVE",
    "sourceId":100038,"cellId":100038,"socialCost":0,
    "operationId":"8b3d797b-d3dc-4c97-be83-a9d1e19b4383"
  }
}
```

GET checks/pending与player-view只读恢复同一份快照、费用、固定点数、期限与最新版本，不补点、不退款、不重新准备。

## 4. 重投及确认

```http
POST /api/v1/games/{gameId}/checks/{checkId}/reroll
```
```json
{"requestId":"本次重投新UUID","stateVersion":118,"authorizationRound":0}
```

不上传中间骰点。有效甜贝儿每个人回合一条链、绑定同check，先免费再可付1社交；未生效伙伴不授予资格，不能跨check转移。成功授权重新120秒。到期不再授权，但最终确认仍可与系统代掷竞争对局锁。原移动费用不重收，固定骰效果不重消耗。

```http
POST /api/v1/games/{gameId}/checks/{checkId}/roll
```
```json
{"requestId":"本次最终确认新UUID","stateVersion":120,"authorizationRound":2,"dice":3}
```

仅提交最终整数1～6；按服务端最新授权轮次、冻结效果计算effectiveDice。2～5到原目标；1左旋60度，6右旋60度。轴向顺时针次序为 `(1,0),(0,1),(-1,1),(-1,0),(0,-1),(1,-1)`，以出发格为中心，不受摄像机影响。客户端自报最终骰点不能证明随机公平，后端不验证中间物理投掷，不宣称本方案具备防作弊保证。

固定6产生右偏，不是必达。偏移无格、无路、关闭道路、不可通行GAP、缺通行物品或封锁时原地正常结算，仍保留准备时1行动值支出。不能自动改走另一方向、重新投骰或回原目标。

`CheckRollResponse.checkResult=null`，不伪造success/难度/属性日志；submittedDice/effectiveDice为integer，追加movement。旧QUEST/WORK/招募响应含义不变，非移动roll的movement省略。

## 5. 位移回执

铁路及非森林在actions.data.movement；森林在最终roll.data.movement。保留from/requestedTarget/actualTarget的ID、格号、名字和costSpeed/remainingSpeed。

| 新字段 | 类型及可空 | 含义 |
| --- | --- | --- |
| costCoins | integer，新回执必有；历史可省略 | 本次实际票价，非最终金币净差 |
| coinsAfter | integer，新回执必有；历史可省略 | 所有事件/任务奖励链完成后的实际金币 |
| movementOutcome | string，新回执必有；历史可省略 | MOVED或STAYED |
| stayReason | string，可省略 | STAYED原因；MOVED省略 |

remainingSpeed同样在完整结算后重读。历史新字段缺失表示当时没有记录，不能默认补成0费用或当前余额。code=1只表示操作成功结算，**不保证发生位移**。STAYED时actualTarget=from；客户端仍更新资源，但不要移动棋子或自动重新提交。

稳定stayReason：NO_CELL、NO_ROAD、ROAD_CLOSED（含不可通行裂缝）、RAILWAY_ONLY、REQUIRED_ITEM_MISSING、CELL_BLOCKED。属性失败不适用于方向骰。

隔离H2真实最终回执节选：
```json
{
  "submittedDice":3,"effectiveDice":3,"checkResult":null,
  "movement":{
    "fromCellId":100038,"fromCellCode":"B19","fromCellName":"泽可拉小屋",
    "requestedTargetCellId":100039,"requestedTargetCellCode":"B20","requestedTargetCellName":"无尽之森",
    "actualTargetCellId":100039,"actualTargetCellCode":"B20","actualTargetCellName":"无尽之森",
    "costSpeed":1,"remainingSpeed":0,"costCoins":0,"coinsAfter":9,"movementOutcome":"MOVED"
  }
}
```

同一HTTP流程铁路回执节选：
```json
{"fromCellId":100015,"fromCellCode":"A15","fromCellName":"小马谷火车站","requestedTargetCellId":100086,"requestedTargetCellCode":"F4","requestedTargetCellName":"中心城火车站","actualTargetCellId":100086,"actualTargetCellCode":"F4","actualTargetCellName":"中心城火车站","costSpeed":1,"remainingSpeed":0,"costCoins":1,"coinsAfter":8,"movementOutcome":"MOVED"}
```

普通移动的隔离MySQL真实movement：
```json
{"fromCellId":100010,"fromCellCode":"A10","fromCellName":"市政厅","requestedTargetCellId":100005,"requestedTargetCellCode":"A5","requestedTargetCellName":"a区普通格","actualTargetCellId":100005,"actualTargetCellCode":"A5","actualTargetCellName":"a区普通格","costSpeed":1,"remainingSpeed":1,"costCoins":0,"coinsAfter":0,"movementOutcome":"MOVED"}
```

方向偏移到不可通行裂缝的隔离MySQL真实movement（整体code=1）：
```json
{"fromCellId":100043,"fromCellCode":"B24","fromCellName":"无尽之森","requestedTargetCellId":100044,"requestedTargetCellCode":"B25","requestedTargetCellName":"无尽之森","actualTargetCellId":100043,"actualTargetCellCode":"B24","actualTargetCellName":"无尽之森","costSpeed":1,"remainingSpeed":0,"costCoins":0,"coinsAfter":9,"movementOutcome":"STAYED","stayReason":"ROAD_CLOSED"}
```

完整真实回执（含Result包装、目标、重投、恢复、原地、版本及玩家视图）保存在 `target/verification-railway-forest/http-h2.json` 和 `http-mysql.json`，最终执行可能产生不同的局/玩家/操作ID，不作客户端常量。真实旧JAR开局→同库切新程序→原免费回执重放→新收费/森林请求的证据在 `old-jar-upgrade-mysql.json`；不是手工构造的旧局冒充实际升级。

## 6. 事务与事件唯一来源

Facade仍先锁game_session再锁pending；去重重放先于版本/回合校验。准备/最终各自事务独立，最终失败回滚到已准备状态，不重复扣费或擅自退款。状态、位置、费用、事件、目标、奖励FIFO、版本、幂等响应原事务提交。

| 事实 | 唯一发布点 | 任务推进 |
| --- | --- | --- |
| SPEED_SPENT / COINS_SPENT | EngineFacts.resource | 原结构化资源规则；铁路source=RAILWAY/RAILWAY_FARE，森林准备source=FOREST_MOVE_COST |
| FOREST_MOVE_PREPARED | EngineChecks.createForest | 审计，不是属性判定 |
| CHECK_REROLL_AUTHORIZED及付费SOCIAL_SPENT | 原EngineRerolls | 只授权，不推进判定成功 |
| FOREST_DIRECTION_ROLLED | EngineForestMoves.finish | 审计最终点数；不冒充CHECK_RESOLVED |
| ARRIVE_CELL | EngineFacts.position | 仅真实位移一次；source=RAILWAY/MOVE/FOREST_MOVE，任务只看实际落点 |
| FOREST_MOVE_RESOLVED | EngineForestMoves.finish | MOVED/STAYED审计；原地无到达/离开，不重置014 |

方向骰不写伪造的game_check_log属性结果；结果保存在原pending和结构化事件。原超时、离线、安全取消及连接版本联动复用同一完成/上下文入口，不改变托管时机、重投期限或损坏补偿规则。

## 7. 数据库、发布及回退前提

本批无需结构迁移或配置DML：既有business_type/preparation_json/授权列足够，attribute_type字符串以DIRECTION作内部类型标记（前端返回null），attribute_value/modifier/difficulty原本可空。完成时final_value/success保持null。无新增表、列、索引、地图副本或铁路配置。

提供只读 `src/main/resources/db/event_v2_movement_rules_v2_preflight.sql`，核对基础累计迁移、列/约束、站点/道路、MAZE及新方向待骰。正式图138/385及12站13路是本次快照，不作为任意地图的硬编码门槛。

此前事件框架→新引擎基础→连接租约→主动骰→多目标→014→牌堆→公共货架→public_map累计结构仍是前提；本批不执行任何运行库脚本。旧库缺结构时应先审核累计迁移，不重跑初始化或导入formal_map_seed.sql。

回退旧JAR前必须停写、备份、排查FOREST_MOVE待骰；旧程序会把方向快照当损坏。不能盲目仅换旧JAR，不删除新记录或改旧回执；先完成待骰或经用户另批处置。已完成的方向回执也须做降级兼容审查，旧程序未必能完整重放新movement字段，不能仅清空等待队列就宣称可以无损降级。无需本批DDL回退，不提供破坏历史的伪回退脚本。

## 8. 前端必改

先识别movementRulesVersion=2，再分别查普通/铁路目标，按requiresRoll进入统一骰子UI。准备时只更新资源，不预移动；恢复读取pending.preparation。重投仅申请授权，最终只提交最新骰点；心跳持续。按actualTarget落位，展示STAYED原因，按stateVersion更新，不用历史重放覆盖最新状态。必须部署并完成客户端适配后才启用；本轮没有替客户端实现按钮或物理骰子。

## 9. 验证边界

本批测试、全量基线对照、候选JAR及文件清单统一记录于 `target/verification-railway-forest/验收结果.md`。H2与MySQL、HTTP与服务层证据分开；不将局部移动验收称为全部玩法验收。

未访问运行库或真实对局，未清库、未执行运行库迁移、未部署或推送。需要用户决策的点：本轮未发现。
