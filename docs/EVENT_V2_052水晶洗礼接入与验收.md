# EVENT_V2 052 水晶洗礼

2026-10-23。本批仅在新局开放052及其累计消费目标；保留CORE_1。未操作运行库、未清库、未执行运行库迁移、未部署、未推送。下列测试均使用独立夹具；运行库结构和配置仍须在未来部署前核验。

## 规则与配置证据

- `quest_test_seed.sql` 最终052更新、隔离配置模板一致：`SHOP_SPEND_COINS / RESOURCE_AMOUNT_SUM / PUBLIC / target_count=5 / CRYSTAL_MARKET`，奖励0金币、3声望、1道具，无额外特殊结算。
- 旧事件迁移的052使用`SHOP_ITEM`对象；新引擎真实资源事件使用`RESOURCE`，不能照搬旧过滤。原目标配置仍完整复制留档，但运行只使用`source_id=-questId`的引擎目标，不接回旧触发器。
- 接取后在水晶集市购买道具累计实际支付5金币，跨回合保留，展示封顶5。完成或主动放弃后永久弃牌，不重新补回。
- 接取前、同操作中先发生后接取的消费、其他玩家、其他地点、出售、铁路、任务支付、招募、刷新、正向金币收入和零支出均不计入。

## 批次与副本

| 批次 | 行为 |
|---|---|
| CORE_1 | 原19张任务、原准入JSON/副本/牌池保持不变；052不可接取，不补卡 |
| CORE_2_QUEST_052 | 新局默认批次，原19张加052，共20张，基础声望41；其他资源和行动清单不变 |
| 未知批次 | GAME_ENGINE_INCOMPATIBLE，不能按最新模板猜测运行 |

新局在开局事务中冻结准入、任务完整配置、目标及地图。公开模板后续修改不影响本局。`EngineStore.admitted`同时核对本局任务准入清单；CORE_1不能通过一个被误改的副本admitted标志获得052。

本局052目标至少冻结：

```json
{
  "objective_key":"OFFICIAL_QUEST_052:MAIN", "objective_no":1,
  "quest_id":152, "event_type":"COINS_SPENT", "object_type":"RESOURCE",
  "source":"SHOP_BUY", "action_type":"SHOP_BUY_ITEM", "resource":"COINS", "required_result_type":"SUCCESS",
  "amount_sign":"NEGATIVE", "progress_mode":"RESOURCE_AMOUNT_SUM",
  "required_cell_tag":"CRYSTAL_MARKET", "required_cell_tags":["SHOP","CRYSTAL_MARKET"],
  "required_identity_fields":["shelfSlotId","itemId","gameItemCardId"],
  "target_count":5, "unit":"金币", "settlement_phase":"IMMEDIATE",
  "text":"在水晶集市购买道具累计消费5金币"
}
```

152是当前隔离配置身份示例，业务按questCode查找，不绑死该主键。开局要求同一格具有SHOP和CRYSTAL_MARKET，且沿开放普通道路/铁路从START可达；准入道具实卡数须大于本图所有商店的开局货架容量，保证有补位来源。

运行时052严格校验目标父副本、逻辑编号、各过滤字段、目标量、单位和结算阶段；缺失/错误返回`QUEST_EVENT_CONFIG_MISSING`并回滚整个行动。任务或地图副本缺失沿用`GAME_SNAPSHOT_MISSING`，未准入沿用`GAME_RESOURCE_NOT_ADMITTED`；开局依赖不完整为`GAME_RULE_DEPENDENCY_MISSING`。不使用公共模板兜底。

## 消费与结算

唯一购买消费入口仍是`EngineItemActions.buy → EngineFacts.resource`。购买金币事件补充真实`gameItemCardId`，与`shelfSlotId/itemId`、operationId、requestId及事件时地点快照共同关联购买。

只消费SUCCESS、COINS_SPENT、RESOURCE、COINS、SHOP_BUY、SHOP_BUY_ITEM及SHOP+CRYSTAL_MARKET快照。金额必须非空、负数，权威前后值非负且差额相符，真实身份齐全；正数/零不累计，绝不无条件取绝对值。事件来源错误直接不匹配；匹配购买却缺失金额或身份为可定位业务错误，不静默漏计。

`quest_event_consumption(event_id,player_quest_id,objective_id)`继续去重，使用接取事件水位和缓冲事实排除。只消费金币事件，不同时消费ITEM_ACQUIRED。事件发生地点与当时个人回合来自事实快照，不用之后当前地点倒算。

在同一原事务、对局锁和FIFO操作上下文内：实际扣费、购买入包、货架补位、事件、累计目标、任务完成、3声望、大麦实际生效时额外2金币、奖励候选、版本、幂等结果一起提交。完成奖励不为响应再次执行。

道具奖励使用既有持久化FIFO。购买导致背包满不回滚购买，奖励留在队首，整理或明确放弃后继续。ITEM_REWARD_PENDING不是ITEM_ACQUIRED，实际领取才写获得。牌堆不足沿用现状：回收可用弃牌后仍无实卡，不创建候选，仍结算声望；返回实际pendingItemRewardCount/奖励队首，不伪造道具。该分支有隔离测试。

普通声望胜利仅END阶段检查，队首未处理阻塞结束。052到20声望不会即时结束；待办处理后正常END结算。主动放弃仍扣1声望；本批未开放其他任务或复杂机制。

## HTTP与客户端

不新增路径或请求字段。仍需Bearer、每次操作新的requestId；网络重试完整复用原ID和原请求体，包括原stateVersion。刷新版本后的新操作使用新ID，改旧ID内容返回REQUEST_ID_CONFLICT。重复请求优先重放首次结果，不重新消费或发奖。

```http
POST /api/v1/games/1/actions
Authorization: Bearer <accessToken>
Content-Type: application/json
```
```json
{"requestId":"purchase-052-unique-uuid","playerId":1,"stateVersion":46,"actionType":"SHOP_BUY_ITEM","payload":{"shelfSlotId":1}}
```

客户端只提交商品实例，不提交金额、任务进度或完成标志。按questUpdates刷新目标，按playerViewState刷新资源及pendingReward，持续遵守原5秒心跳/连接身份协议。

以下为本批H2真实HTTP运行的响应节选，省略非相关字段；完整原始数据在`target/verification-quest052/http-h2.json`，MySQL另存`http-mysql_innodb.json`。ID是该次夹具实例，不可硬编码。

消费2金币，未完成：
```json
{"code":1,"msg":"success","errorCode":null,"data":{"questUpdates":[{
  "playerQuestId":1,"questId":152,"questName":"水晶洗礼","progress":2,"targetCount":5,"status":"IN_PROGRESS",
  "rewardPrestige":0,"rewardItemCount":0,
  "objectives":[{"objectiveKey":"OFFICIAL_QUEST_052:MAIN","text":"在水晶集市购买道具累计消费5金币","completed":false,"currentValue":2,"requiredValue":5,"unit":"金币","successful":null,"stateAvailable":true}],
  "conditions":[{"conditionKey":"CURRENT_LOCATION","text":"当前位于水晶集市商店（购买时必须在此）","satisfied":true}]
}]}}
```

2+2+1达标，立即3声望，尚未领取道具：
```json
{"code":1,"msg":"success","errorCode":null,"data":{"questUpdates":[{
  "playerQuestId":1,"questId":152,"questName":"水晶洗礼","progress":5,"targetCount":5,"status":"COMPLETED",
  "rewardCoins":0,"rewardPrestige":3,"rewardItemCount":1,
  "objectives":[{"objectiveKey":"OFFICIAL_QUEST_052:MAIN","text":"在水晶集市购买道具累计消费5金币","completed":true,"currentValue":5,"requiredValue":5,"unit":"金币","successful":null,"stateAvailable":true}]
}]}}
```

购买后背包满，playerViewState.engineState.pendingReward节选：
```json
{"rewardId":1,"kind":"ITEM","sourceType":"QUEST_REWARD","hasAuthority":true,"canResolve":true,"capacitySatisfied":false,"canExecute":false,"canAbandon":true}
```

`canResolve`仅为兼容的处理权限，不能当作容量或领取许可。展示以hasAuthority/canExecute/capacitySatisfied/canAbandon为准。整理原道具后，使用RESOLVE_TURN_START_EFFECT，payload为`{"rewardId":1,"cardId":2}`；也可明确`{"rewardId":1,"abandon":true}`。cardId取当前私有候选，不使用示例值。

完成后重新查询（含重启恢复）：`GET /api/v1/games/1/quests?playerId=1`。
```json
{"code":1,"msg":"success","errorCode":null,"data":{"gameId":1,"playerId":1,"quests":[],"completedQuests":[{
  "playerQuestId":1,"questId":152,"questName":"水晶洗礼","progress":5,"targetCount":5,"status":"COMPLETED","rewardPrestige":3,"rewardItemCount":1,
  "objectives":[{"objectiveKey":"OFFICIAL_QUEST_052:MAIN","text":"在水晶集市购买道具累计消费5金币","completed":true,"currentValue":5,"requiredValue":5,"unit":"金币","successful":null,"stateAvailable":true}]
}]}}
```

`quests`保留进行中列表语义，新增只读`completedQuests`返回本局已完成任务的最终快照；旧运行入口默认空数组。奖励数值是本任务已结算事实，不表示再次可领取。当前位置条件离开后可以false，目标仍保留5/5；查询不推进任务、不写事件、不发奖。旧requestId历史响应不重新补字段。

## 数据库与部署边界

- 本批没有新增表、列或索引；复用JSON目标副本、目标进度/消费去重及奖励队列。不要执行旧SHOP_ITEM目标迁移来代替新局目标生成。
- 新增只读`game_engine_v2_052_preflight.sql`。未来运维须核对052唯一配置及rule_matches=1，地图标签、可达性和实卡来源；还须保留并核验既有事件框架、074、game_engine_v2及core1_connection迁移前提。
- 新增`game_engine_v2_052_test_map.sql`，仅为独立map_id=900001的V22补充水晶集市中文名及SHOP,CRYSTAL_MARKET标签。与基础测试地图配套；不自动执行，不覆盖map_id=1正式地图。测试初始化显式应用。
- 若未来运行库尚无核定052或必要地点，只能在核对备份后补配置，再开新局；本批未查询/修改其现状。代码校验失败会明确阻止缺依赖开局，不回退CORE_1凑局。
- 旧局admission_json、配置副本、牌池不回填。回退旧JAR前必须先处理/结束新批次对局，否则旧程序会拒绝新批次；禁止改batch_id伪装成旧局。仅测试地图配置需要撤销时，可在停止创建新局且确认无依赖后人工恢复V22原名“测试商店”和SHOP标签，不修改已有对局副本。

## 修改入口

生产源码：EngineAdmission、EngineStore、GameResourceCopies、EngineItemActions、EngineQuests、EngineQueries、PlayerQuestListResponse。

隔离测试：EngineQuest052IntegrationTest、EngineQuest052HttpTest；EngineTestDatabase应用地图增量，AttributeCalculatorTest更新20/19边界，EngineHttpLoopTest增加已准入累计消费规划，EngineMigrationMySqlTest显式构造CORE_1旧manifest。

本文件、覆盖矩阵、五步进度、两份API及前端迁移说明同步更新。所有源码及SQL按UTF-8处理，未整体回滚工作区；当前git status失败，不能提供可靠Git变更集或提交哈希。

完整文件清单（相对D:\ES，不包含此前批次已有文件的其他改动）：

```text
src/main/java/com/ariaplume/es/game/engine/EngineAdmission.java
src/main/java/com/ariaplume/es/game/engine/EngineStore.java
src/main/java/com/ariaplume/es/game/engine/resource/GameResourceCopies.java
src/main/java/com/ariaplume/es/game/engine/action/EngineItemActions.java
src/main/java/com/ariaplume/es/game/engine/quest/EngineQuests.java
src/main/java/com/ariaplume/es/game/engine/EngineQueries.java
src/main/java/com/ariaplume/es/quest/vo/PlayerQuestListResponse.java
src/main/resources/db/game_engine_v2_052_preflight.sql
src/main/resources/db/game_engine_v2_052_test_map.sql
src/test/java/com/ariaplume/es/game/engine/EngineQuest052IntegrationTest.java
src/test/java/com/ariaplume/es/game/engine/EngineQuest052HttpTest.java
src/test/java/com/ariaplume/es/game/engine/EngineTestDatabase.java
src/test/java/com/ariaplume/es/game/engine/AttributeCalculatorTest.java
src/test/java/com/ariaplume/es/game/engine/EngineHttpLoopTest.java
src/test/java/com/ariaplume/es/game/engine/EngineMigrationMySqlTest.java
docs/EVENT_V2_052水晶洗礼接入与验收.md
docs/新引擎准入与覆盖矩阵.md
docs/新引擎五步改造进度.md
docs/新引擎前端迁移说明.md
docs/新引擎迁移与验收说明.md
docs/ES完整API文档.md
小马国之星_后端接口文档_简洁版.md
```

## 验证记录

本批基线、聚焦及最终完整测试结果以文末补记及`target/verification-quest052`报告为准。首次修改前全量454项：1个道具覆盖失败、2个Windows回环HTTP启动错误、4个MySQL专用跳过。3个缺失处理器仍是SOMBRA_CRYSTAL_HEART、STORYBOOK_AFTER_QUEST_MAGIC_REVEAL、WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE；没有删断言或补空处理器。

HTTP验证使用JDK17及`-Djava.net.preferIPv4Stack=true`，与最初缺少该参数的基线环境差别单独记录，不将网络启动错误归为052玩法错误。真实HTTP从注册、服务端30秒选角、任务板接取、零金币正常打工、普通移动、2+2+1购买、满包待领、重启、整理及领取完成；只有隔离初始化确定牌序/货架，未直接改玩家金币或任务进度。

仍关闭074、调查、Boss、偷窃、重掷、EVERFREE/GAP及其他新卡。正式地图/线上HTTP、运行库配置和生产容量未验证。本批到052停止扩卡，不代表全部任务或完整事件框架已迁移。

## 最终验收补记

2026-10-23中断后继续：保存中断期间完成的MySQL报告，并用当前最终源码重新执行完整回归。本批052开放范围验收完成；整个工程的全绿仍受既有道具覆盖缺口阻挡，不能称为全量零失败。

| 验证 | 总数 | 通过 | 失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|---:|
| 修改前完整基线 | 454 | 447 | 1 | 2 | 4 |
| 最终单元/H2/HTTP聚焦集（从最终全量报告筛选相同9类） | 86 | 82 | 0 | 0 | 4 |
| 最终隔离MySQL回归集（同9类） | 86 | 86 | 0 | 0 | 0 |
| 最终完整回归 | 474 | 469 | 1 | 0 | 4 |

这些集合有包含关系，不能相加。聚焦集含单元5项、核心服务35项、边界21项、052服务19项、HTTP3项、迁移3项。H2跳过的是MySQL迁移3项和Repeatable Read当前读专项1项；它们在隔离MySQL全部实际执行。新增052为19项服务测试和1项HTTP，H2与MySQL均20/20通过。

唯一全量失败：`ItemSpecialEffectCoverageTest.everyOfficialSpecialEffectHasAHandler`，缺少SOMBRA_CRYSTAL_HEART、STORYBOOK_AFTER_QUEST_MAGIC_REVEAL、WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE三个处理器，与本批基线证据一致。Maven完整测试因此非零退出；本批没有新增最终失败，也没有删除断言或加空处理器掩盖它。

首轮MySQL回归曾发现新增052采购规划的HTTP机器人在“去市场”和“金币不足去打工”之间反复往返；这不是052结算失败。已修正测试导航顺序及满包整理规划，保留首轮失败日志/报告；随后MySQL完整对局及最终H2完整回归均通过，没有放宽150步无进展断言。

### 实际HTTP

| 场景 | H2 | MySQL/InnoDB |
|---|---|---|
| 052注册至领取、重启恢复 | 446请求，打工13次，真实心跳4次，实际购买2+2+1 | 355请求，打工7次，真实心跳4次，实际购买2+2+1 |
| 真实停心跳、自行识别离线、重启、旧连接通知保护 | 319请求，通过 | 293请求，通过 |
| 普通声望胜利、任务/判定重启、同房间再开局 | 965请求，通过 | 1062请求，通过 |

052从零金币开始，未直接设置金币或运行进度；只在隔离初始化里确定任务牌序及现有真实商品，未修改正式价格。3声望和满包奖励实际落库，重启后恢复同一队首，弃掉旧道具后实际领取；永久弃牌、主动放弃、空道具牌堆、错误配置、其他来源、接取前事实排除另有隔离服务测试。大麦与达到20声望后仍需处理队首并END才能胜利也已验证。

### 事务和幂等证据

- 实际服务+数据库路径验证同事件消费去重、同ID原样/并发请求只消费一次、旧版本成功响应原样重放、修改旧ID请求体返回REQUEST_ID_CONFLICT。
- 两个不同购买请求持同一版本并发，只有一个提交，另一个返回版本冲突；未删除对局锁。
- 对QUEST_COMPLETED后续事件设置隔离数据库CHECK约束故障，验证费用、资源、物品/实卡、货架、任务、目标进度、消费去重、奖励队列、弃牌、版本、事件和幂等记录整体回滚；解除故障后原请求可以正常执行。不是只mock一次抛异常。
- 052目标逐字段缺失、目标量错误、对象类型误用旧SHOP_ITEM均明确报错，购买及费用回滚；没有公共配置或旧引擎兜底。
- 旧CORE_1快照、牌池和副本不重建，仍可行动但无法接052；新批次可接取和完成；公共模板改变不影响冻结副本。

### 报告位置与复跑

所有证据在`target/verification-quest052/`：baseline-reports、h2-final-reports、mysql-initial-reports、mysql-final-reports、full-final-reports及对应日志；`http-h2.json`、`http-mysql_innodb.json`保留052完整响应，不含访问令牌。原完整对局/心跳的JSON分别在`target/verification-engine-v2/`和`target/verification-core1-boundaries/`，上述请求数来自本轮报告，不引用此前批次结果。

复跑使用JDK17、UTF-8及IPv4回环参数：
```powershell
$env:JAVA_HOME='D:\developTools\jdk\jdk17'
$env:JAVA_TOOL_OPTIONS='-Dfile.encoding=UTF-8 -Djava.net.preferIPv4Stack=true -Djdk.net.unixdomain.tmpdir=D:/ES/target'
$env:ES_ENGINE_V2_MYSQL_URL=''
.\mvnw.cmd -q '-Dspring.sql.init.mode=never' '-Des.engine.initial-delay-ms=3600000' '-Des.room.character-selection.initial-delay-ms=3600000' '-Des.game.pending-check.initial-delay-ms=3600000' test
```
MySQL聚焦复跑仅可设置经EngineTestDatabase白名单核验的`127.0.0.1:33317/es_engine_isolated_*`连接，使用新隔离库；不能改为3306运行库。选择上述9类测试即可；真实HTTP由测试自行启动随机端口并关闭上下文，不需要启动运行服务。

本次没有运行库迁移、清库、部署或推送；本批无新增表列，052只读前置核对及测试地图配置增量未在运行库执行。既有事件框架、074、EVENT_V2和心跳结构迁移要求继续保留。验收后停止扩卡。
