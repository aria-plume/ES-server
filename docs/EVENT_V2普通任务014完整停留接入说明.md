# EVENT_V2 普通任务014完整停留接入说明

2026-10-27。本批只增加 OFFICIAL_QUEST_014「萍琪成灾」，新局批次 CORE_7_QUEST_014。需要用户决策的点：本轮未发现。074、宝藏、调查、Boss及其他未准入卡继续关闭，不调用旧任务运行链。

## 核定规则

最终 quest_test_seed.sql：PUBLIC / STAY_END_TURN / SUCCESS_COUNT，目标2，CITY_HALL，奖励2声望，无额外任务判定费用。主动接取仍沿用已有的1社交费用；不因本批增加其他费用。

- 接取的个人回合不计。必须从自己的 BEFORE_START 进入时到 END 最终核验时一直在核定的同一个市政厅格。
- 中途进入不计；实际离开立即清零，并使当回合失去资格。离开后返回不恢复当回合资格，下一次符合条件的完整个人回合才重新累计。
- 他人回合中被移走也清零；额外回合、跳过MIDDLE的回合都经过同一进入/结束核验。其他玩家回合不增加本人数值。
- 被拒绝、回滚及没有实际位移的操作不清零。不是根据actionType、中文日志、最终位置或两个格子都有CITY_HALL标签推断。
- 清零不是任务终止，不弃牌、不扣声望，不影响038、049、052等任务。完成后停止监听，也不追回奖励。
- 满2/2走现有统一完成入口，固定2声望直接入账，有效大麦仅整张完成额外2金币。释放任务栏并永久弃牌，不洗回。
- 附加选择奖励进入现有FIFO；处理完才能继续END胜利检查和交接。不为固定奖励增加确认窗口。

地图依赖是本局唯一且可达的CITY_HALL；初始化从副本解析真实格子身份后冻结到目标，不写死正式地图ID。缺失或多个市政厅返回 GAME_RULE_DEPENDENCY_MISSING，不擅选。独立图900001已具备唯一市政厅及普通道路，复用原配置，不修改正式地图。

## 阶段及唯一事实来源

CORE_7的END持久化游标如下；CORE_1～6原游标不变：

| 游标 | 工作及阻塞边界 |
|---|---|
| 0 | END自动效果及其事件、FIFO |
| 1 | 原TURN_ENDED及事件反应、FIFO |
| 2 | 持续效果到期EFFECT_EXPIRED及事件反应、FIFO |
| 3 | 写入唯一TURN_COMPLETED，游标先保存为4，再同步消费 |
| 4 | 完整停留已核验；任务附加待办处理完后，执行普通胜利检查 |
| 5 | 交接下一人；全部离线则在这里暂停 |

BEFORE_START设置新个人回合时就产生TURN_ENTERED，先于任何开始效果。不是START倒计时，也不是仅监听END_TURN请求。系统强制结束、跳回合及离线结束复用同一阶段流程。

| 事实 | 唯一发布位置 | 内容与消费边界 |
|---|---|---|
| TURN_ENTERED | EnginePhases.beginState → EngineFacts.turnBoundary | 本人个人回合、进入格、原操作及真实阶段执行ID |
| ARRIVE_CELL | EngineFacts.position | 受影响玩家的实际fromCellId/targetCellId/source/positionExecutionId；替换原开放移动入口的历史发布，不再另写同一到达 |
| TURN_COMPLETED | EnginePhases最终END边界 → EngineFacts.turnBoundary | 所有前置事实及待办清空后核验；不会再进入通用效果反应器形成新的结束效果链 |
| QUEST_PROGRESS_RESET | EngineQuests消费实际离开后 | 审计真实前后进度、causeEventId、任务实例和起止格；不是放弃任务 |
| QUEST_COMPLETED及奖励资源事件 | 既有EngineQuests统一完成/EngineFacts.resource | 满2/2才结算；任务来源与大麦附加奖励分开记录 |

沿用GameOperationEventScope连续FIFO及操作编号，事实先于任务判断。ARRIVE_CELL按受影响玩家处理，不将其他玩家的任务更新混进请求者questUpdates。新生命周期事实不是恢复旧STAY_END_TURN批量触发器。

目前开放的位置写入是初始化出生、普通移动及铁路。出生在接取之前；后两者统一进入position。传送/其他玩家强制移动的未来实现必须调用该真实位移入口。本批通过隔离测试效果适配器验证这些来源，但没有开放传送卡、强制移动卡或新接口；不能把该服务级证据称为正式卡已上线。

## 存储、去重和事务

复用本局单MAIN目标：逻辑键 OFFICIAL_QUEST_014:MAIN，自增目标行ID为实体身份，原单目标source_id=-questId模式保持，不影响049多目标的NULL source_id方案。

目标JSON冻结事件、完整个人回合累计、精确目标格、排除接取回合、离开清零、END效果及待办之后计数、目标量2、单位“完整个人回合”和即时固定奖励规则。EngineStayQuestRules严格核对最终模板与本局目标，数字精确比较，不解析description，不用公共模板补算。

game_quest_runtime增加可空JSON列stay_state_json。原accepted_personal_turn及last_counted_turn继续复用；JSON保存version、targetCellId、observedPersonalTurn、entryExecutionId、entryCellId、eligible、lastPositionExecutionId、lastEndExecutionId、lastEndedTurn和lastProcessedEventId。旧remaining_turns无法表达“离开清零及当回合不可重新合格”，所以不能只用原倒计时替代该最小状态。

进入、位移及最终结束的证据复用game_phase_execution，不新建计时表或主事件表。唯一(gameId,playerId,personalTurnNo,phase,effectCode)结合条件更新last_counted_turn，保证同一任务实例每个人回合最多计一次；不同事件ID也不能重复计入。记录不删除，旧结束/旧位移重放不能加分或破坏后续进度。缺少或损坏的状态、证据或不一致进度明确报GAME_SNAPSHOT_MISSING，不猜测历史。

接取事件水位及原操作缓冲排除保留；事件消费唯一键继续有效。移动、资格、进度、奖励、弃牌、事件、版本及幂等响应同原对局锁事务提交。后续事件写入失败整体回滚，解除故障可用原requestId/原请求体重试。查询不推进、不清零、不写补偿，也不发奖励。

## 批次兼容

| 批次 | 普通任务数 | 014完整停留能力 |
|---|---:|---|
| CORE_1 | 19 | 不补入 |
| CORE_2_QUEST_052 | 20 | 不补入 |
| CORE_3_ITEM_1017 | 20 | 不补入 |
| CORE_4_ACTIVE_DICE_SWEETIE | 20 | 不补入，主动投骰保留 |
| CORE_5_QUESTS_038_042 | 22 | 不补入，主动投骰保留 |
| CORE_6_QUEST_049 | 23 | 不补入，主动投骰与049多目标保留 |
| CORE_7_QUEST_014 | 24 | 新局冻结completeStay能力及014完整目标 |

旧manifest、目标、牌池、历史响应不重建、不补卡。未知批次拒绝。新局初始化探测新增结构；旧CORE_6运行在尚无stay_state_json列时仍能继续，但创建CORE_7必须先迁移。公共模板后续修改不影响已创建的014目标和奖励。

## HTTP及客户端

无新增HTTP路径或请求字段。仍需Bearer认证及Result包装：

```http
POST /api/v1/games/{gameId}/actions
Authorization: Bearer <accessToken>
Content-Type: application/json
```

```json
{"requestId":"每次新操作唯一ID","playerId":1,"stateVersion":3,"actionType":"ACCEPT_QUEST","payload":{"questId":114}}
```

ID、版本及可接任务须从服务端取得，不硬编码示例114。014无需任务判定或专用“停留”请求；正常执行行动/END_TURN，后端自动处理生命周期。GET /api/v1/games/{gameId}/quests?playerId=... 中quests与completedQuests，以及行动questUpdates，统一增加可选stayState；旧任务/历史响应不强制包含该字段。

| stayState字段 | 含义 |
|---|---|
| targetCellId | 本局核定的精确市政厅格 |
| acceptedPersonalTurn | 接取时个人回合，不计入 |
| currentPersonalTurn / observedPersonalTurn | 服务端本人计数/资格证据所处个人回合 |
| entryCellId | 该本人回合真实进入位置 |
| eligibleThisTurn | 当前是否仍具备本回合完整停留资格，不代表已经加分 |
| eligibilityReason | 不具备资格的结构化原因，可为null |
| lastCountedPersonalTurn | 最后一次真正加分的本人回合；从未加分为null |
| lastProcessedEndPersonalTurn | 已核验结束边界；核验但未加分也记录 |

原因：ACCEPTING_TURN、NOT_OWN_TURN、NOT_AT_TARGET_AT_ENTRY、LEFT_DURING_TURN、CURRENTLY_AWAY、TURN_ALREADY_CHECKED、QUEST_FINALIZED。客户端自行中文映射原因，目标text/conditions.text已经是中文。不要把eligibleThisTurn=true显示成目标已完成。

objectives固定一项，currentValue为0/1/2、requiredValue=2、unit=完整个人回合；conditions区分当前位置、接取回合排除和本回合资格。离开后progress及该目标立即归零，status仍IN_PROGRESS；完成在completedQuests恢复，不能再领奖。

网络重试必须保留原requestId及完整原请求体，包括旧stateVersion，原响应重放不改写。新行动使用新ID及刷新版本。同ID换内容为REQUEST_ID_CONFLICT；新请求旧版本为GAME_STATE_VERSION_EXPIRED。心跳、连接身份、120秒重投与待判定限制不变；普通GET不续约。END暂停时依据engineState.phase及pendingReward处理，不由客户端自己计数、切阶段或判胜。

### 真实响应节选

以下取自本批隔离MySQL HTTP证据http-mysql.json，省略无关字段，不是新增请求格式。示例ID来自独立图，不能用于绑定正式地图。

第一次完整结束，查询仍在quests，进度1/2：

```json
{
  "questId":114,"progress":1,"targetCount":2,"status":"IN_PROGRESS",
  "objectives":[{"objectiveKey":"OFFICIAL_QUEST_014:MAIN","text":"在市政厅完整停留两个个人回合（接取回合不计，实际离开清零）","completed":false,"currentValue":1,"requiredValue":2,"unit":"完整个人回合","successful":null,"stateAvailable":true}],
  "stayState":{"targetCellId":90000101,"acceptedPersonalTurn":1,"currentPersonalTurn":2,"observedPersonalTurn":2,"entryCellId":90000101,"eligibleThisTurn":false,"eligibilityReason":"NOT_OWN_TURN","lastCountedPersonalTurn":2,"lastProcessedEndPersonalTurn":2}
}
```

第三个个人回合实际离开又返回，重启查询仍为0/2，旧lastCountedPersonalTurn是历史依据，不是当前进度：

```json
{
  "questId":114,"progress":0,"targetCount":2,"status":"IN_PROGRESS",
  "objectives":[{"objectiveKey":"OFFICIAL_QUEST_014:MAIN","text":"在市政厅完整停留两个个人回合（接取回合不计，实际离开清零）","completed":false,"currentValue":0,"requiredValue":2,"unit":"完整个人回合","successful":null,"stateAvailable":true}],
  "stayState":{"targetCellId":90000101,"acceptedPersonalTurn":1,"currentPersonalTurn":3,"observedPersonalTurn":3,"entryCellId":90000101,"eligibleThisTurn":false,"eligibilityReason":"LEFT_DURING_TURN","lastCountedPersonalTurn":2,"lastProcessedEndPersonalTurn":2}
}
```

第四回合重新完整结束，progress=1、currentValue=1、lastCountedPersonalTurn=4；第五回合完成后从completedQuests恢复：

```json
{
  "questId":114,"progress":2,"targetCount":2,"status":"COMPLETED",
  "rewardCoins":0,"rewardPrestige":2,"rewardItemCount":0,
  "objectives":[{"objectiveKey":"OFFICIAL_QUEST_014:MAIN","text":"在市政厅完整停留两个个人回合（接取回合不计，实际离开清零）","completed":true,"currentValue":2,"requiredValue":2,"unit":"完整个人回合","successful":null,"stateAvailable":true}],
  "stayState":{"targetCellId":90000101,"acceptedPersonalTurn":1,"currentPersonalTurn":5,"observedPersonalTurn":5,"entryCellId":90000101,"eligibleThisTurn":false,"eligibilityReason":"QUEST_FINALIZED","lastCountedPersonalTurn":5,"lastProcessedEndPersonalTurn":5}
}
```

END附加选择阻塞样例来自end-reward-block-mysql.json，**是隔离服务级测试，不是HTTP自然抽到的新卡**。测试注入QUEST_COMPLETED后抽一张的附加效果，已有有效大麦、原声望18；真实服务返回的data节选：

```json
{
  "resultType":"END_TURN",
  "questUpdates":[{"questId":114,"progress":2,"targetCount":2,"status":"COMPLETED","rewardPrestige":2,"rewardCoins":2}],
  "playerViewState":{
    "gameStatus":"RUNNING",
    "engineState":{
      "phase":"END","phaseCursor":4,"currentPlayerId":47,
      "pendingReward":{"rewardId":2,"playerId":47,"kind":"ITEM","sourceType":"ISOLATED_STAY_EFFECT","hasAuthority":true,"canResolve":true,"canExecute":true,"capacitySatisfied":true,"canAbandon":true}
    }
  }
}
```

玩家资源已经是20声望和2金币，但此时对局仍RUNNING。处理该FIFO后才进入FINISHED；pendingReward中的其他私有候选字段仍按原契约返回，没有改成固定奖励确认。样例只节选现有字段，不代表所有实际ID固定不变。

## 数据库增量与回退

本次提供但没有对运行库执行：

1. event_v2_quest014_preflight.sql：只读核对数据库身份、旧结构、014核定配置、各地图市政厅及已有批次。应由运维先确认目标库并备份，不能自动选择运行库。
2. 在既有事件框架/幂等、074历史两列、新引擎、心跳、主动投骰、多目标迁移已经核验后，停写执行event_v2_quest014_stay.sql，仅新增game_quest_runtime.stay_state_json JSON NULL。非重复可执行脚本，已有列时停止核对，不重建旧副本或进度。
3. 最终模板已是2回合/2声望，不需重导卡牌配置；独立测试地图无需新增量。运行库配置是否一致本批未连接核验，不能保证其已具备正式依赖。
4. 回退优先保留兼容列；event_v2_quest014_rollback.sql仅在无CORE_7历史且无非空停留状态时允许删除列。不能清空记录后绕过保护。多目标及主动投骰回退脚本也增加CORE_7拒绝边界。
5. 已生成CORE_7对局时不得改批次或回填旧manifest以便运行旧程序；应先制定保留历史、停写及数据库/程序配套恢复方案。

旧074实现及历史迁移前提保留，但074运行准入仍关闭。没有执行运行库SQL，没有重导seed，没有清库、部署或推送。

## 修改清单

- 运行准入/初始化/副本：EngineAdmission、EngineInitializer、GameResourceCopies；新增EngineStayQuestRules。
- 事实/生命周期：EngineFacts、EngineMovementActions、EnginePhases、EngineQuestDispatcher。
- 任务与展示：EngineQuests、EngineQueries；新增EngineStayProgress、QuestStayStateVO；扩展PlayerQuestVO、QuestUpdateVO。
- 脚本：新增014 stay/preflight/rollback；更新multi_objectives及active_dice回退保护。
- 新增测试：EngineQuest014IntegrationTest、EngineQuest014ContractTest、EngineQuest014HttpTest、EngineQuest014MigrationMySqlTest。
- 既有隔离/回归适配：EngineTestDatabase、AttributeCalculatorTest、EngineQuest049ContractTest、EngineQuest049IntegrationTest、EngineQuests038042IntegrationTest、EngineHttpLoopTest。
- 文档：本页、两份API、前端迁移、准入矩阵、五步进度、迁移验收。

## 实际验收与响应证据

本轮重新记录修改前基线：652项，641通过、1失败、10跳过、0错误。唯一失败为ItemSpecialEffectCoverageTest.everyOfficialSpecialEffectHasAHandler，缺少SOMBRA_CRYSTAL_HEART、STORYBOOK_AFTER_QUEST_MAGIC_REVEAL、WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE；没有删除断言或添加占位处理器。

| 实际执行范围 | 结果与证据 |
|---|---|
| 本批单元/契约/H2服务/真实HTTP | 55通过，3个MySQL迁移专项跳过；focused-h2-final.log、focused-h2-reports |
| 本批隔离MySQL 8.0.46/InnoDB | 58/58通过，含51服务用例、3契约、1 HTTP、3真实DDL及回退专项；focused-mysql.log、focused-mysql-reports |
| MySQL聚焦回归 | 314/314通过，含旧批次、主动投骰、边界、038/042/049/052、药剂、迁移、地图隔离及整局HTTP；regression-mysql.log、regression-mysql-reports |
| MySQL额外心跳HTTP回归 | 1/1通过，停止续约而不显式离线，重启后自动离线/兜底/暂停、重连恢复及旧连接防误踢；heartbeat-mysql.log、heartbeat-mysql-report.xml、heartbeat-http-mysql.json |
| 最终全量（单元/H2） | 710项：696通过、1失败、13跳过、0错误；full-final.log、full-final-reports。Maven退出1仅因与基线相同的三个道具处理器缺口，无新增最终失败，不宣称全项目全绿 |

证据目录为target/verification-quest014。专项H2 HTTP为266次请求、12次真实心跳、4次应用上下文重启；本轮归档MySQL HTTP为261次请求、12次心跳、4次独立JVM重启，见focused-http-h2.json及focused-http-mysql.json。均从注册、准备、服务端选角、真实任务板接取开始；接受当回合排除、1/2、离开归零、返回当回合不计、重新累计及completedQuests恢复均经HTTP验证。初始化只确定牌序；开始游玩后没有直接改位置、个人回合、进度或金币。心跳HTTP另执行298次请求，使用隔离配置缩短期限，不修改系统时间。

整局MySQL HTTP回归从注册到20声望胜利、房间回WAITING并再开一局，1112次请求；实际路径包含任务、费用、购买、打工、铁路、伙伴候选、道具、奖励队首及角色技能。随机牌序下的整局回归不代替014确定性专项，也不声称该回合覆盖所有关闭机制。

| 014关键分支 | 实际证据 |
|---|---|
| 接取回合排除、完整两回合、跨回合清零及恢复 | H2/MySQL服务及两种HTTP |
| 中途进入、离开返回、其他玩家回合移出、无实际位移 | H2/MySQL服务，普通离开返回另有HTTP |
| 额外、跳过、系统强制、离线结束及全离线暂停/恢复 | H2/MySQL真实数据库服务测试；特殊状态仅隔离夹具准备 |
| BEFORE_START/START/END移动、TURN_ENDED或EFFECT_EXPIRED反应离开返回 | H2/MySQL真实数据库服务；测试专用效果适配器，不是新增卡牌 |
| END附加奖励阻塞胜利、固定奖励直接落库、大麦只加一次 | H2/MySQL服务及归档end-reward-block响应，非自然HTTP卡牌 |
| 同requestId并发、旧事件/换事件ID重放、旧批次无补卡 | H2/MySQL服务及契约；HTTP还比较原END请求响应重放 |
| 最终边界/完成/声望/清零事件失败整体回滚，原请求解除故障后可重试 | 两种数据库真实CHECK约束故障注入，比较状态、目标、消费、弃牌、事件、版本和幂等账本，非mock异常 |
| 规则/状态/阶段证据损坏、缺列、多个市政厅 | H2/MySQL明确拒绝并无半局写入 |
| 新列迁移保护旧进度/模板、CORE_7阻止回退、只读preflight | 仅隔离MySQL实际执行DDL/存储过程，不将H2当作MySQL迁移证明 |

开发中曾出现新增测试夹具失败：H2原地移动假设、故障约束包含旧历史，MySQL不允许CHECK引用自增主键，及旧批次夹具残留新药剂实卡。已分别修正测试目标/按操作ID注入故障/完整还原旧牌池并重跑；first-h2.log及first-mysql-fixture-errors.log保留，不将这些开发期失败冒充旧基线缺口。

本轮命令：显式清空ES_ENGINE_V2_MYSQL_URL后执行 `./mvnw.cmd -q '-Dtest=EngineQuest014*Test' test` 及 `./mvnw.cmd -q test`；MySQL专项/回归仅使用经身份核验的127.0.0.1:33317/es_engine_isolated_*，每个夹具创建独立库，拒绝默认运行地址。使用JDK17、UTF-8；所有Maven运行串行。聚焦/回归返回0，全量因上述既有断言返回1。隔离HTTP上下文、独立JVM及本次启动的隔离MySQL已经关闭，测试库和证据文件保留。

未覆盖范围：Godot客户端未修改或运行，正式地图全路径、运行库实际结构、生产部署、多节点运行未验证；没有执行整个项目的MySQL全量套件，MySQL结果限定上述专项及聚焦回归。传送/强制移动、END附加选择、额外及跳过回合等特殊分支以隔离服务测试说明，不冒充真实HTTP闭环。完成014后停止扩卡，不自动恢复074/宝藏计划。未访问或清理运行库，未执行运行库迁移，未部署或推送。需要用户决策的点：本轮未发现。
