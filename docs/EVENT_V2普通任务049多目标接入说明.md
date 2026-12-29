# EVENT_V2 普通任务049多目标接入说明

2026-10-27。本批仅增加普通任务049“蛋糕谜案”，新局批次为 `CORE_6_QUEST_049`。不恢复旧任务链，不开放074、宝藏、调查、Boss或其他新卡。需要用户决策的点：本轮未发现。

## 核定规则与实现

最终 `quest_test_seed.sql` 的049为 PUBLIC / SOCIAL_CHECK / SUCCESS_COUNT，目标3；`required_success_attributes` 与 `check_attribute_types` 均为 `SPEED,SOCIAL,MAGIC`。指定地点是 `CANTERLOT_TRAIN_STATION`，不是泛 `STATION`。难度7，每次独立准备花1社交，全部完成奖励2声望及3金币。

旧 `QuestCheckActionServiceImpl` 已有成功属性拒绝逻辑；旧任务触发器曾通过属性历史行实现分别成功。本批只参考规则，不调用旧实现或其历史聚合。新引擎不读取 `player_quest_check_progress` 推导目标，`success=0` 的旧尝试行不会变成成功。

| 固定顺序 | objectiveKey | 成功条件 |
|---|---|---|
| 1 | OFFICIAL_QUEST_049:ATTRIBUTE:SPEED | 本任务最终速度判定成功一次 |
| 2 | OFFICIAL_QUEST_049:ATTRIBUTE:SOCIAL | 本任务最终社交判定成功一次 |
| 3 | OFFICIAL_QUEST_049:ATTRIBUTE:MAGIC | 本任务最终魔法判定成功一次 |

顺序仅用于展示，不限制执行顺序。完成某属性后，新的该属性判定在扣费及消耗固定骰点效果前拒绝。失败不撤销其他目标，跨个人回合、移动及重连不清空。038仍可使用重复属性累计三次成功，052仍按真实消费金额累计，042仍是提交法器。

每次原费用在准备事务提交。免费/付费重投不再收取原费用；重投授权不推进目标。仅最终成功消费一次。整张完成才弃牌、发基础奖励及有效大麦的2金币，正常胜利仍在END待办完成后检查。

## 目标身份与存储

继续使用 `game_copy_quest_objective`，不新建目标系统：

- 旧单目标 `source_id=-questId`、`:MAIN`、主键和已有进度保留；旧局不补目标。
- 049生成的三项目标 `source_id=NULL`，数据库自增 `id` 是目标实体身份。使用 `UNIQUE(game_id,logical_code)` 保证稳定逻辑键，不拼装负数主键。
- `parent_copy_id` 指向本局真实任务配置副本。JSON冻结事件类型、来源、对象、属性、地点、目标量、费用、难度、结算阶段和中文文本。
- `player_quest_objective_progress` 的 `(player_quest_id,objective_id)` 唯一行保存每项0/1，内部值和完成值一致。查询缺行代表尚未完成，不写行补算。
- 事件消费仍使用 `(event_id,player_quest_id,objective_id)` 去重，另有条件更新 `0→1`，不同事件ID重复同一属性也不能再次贡献。
- 总 `progress` 从三个真实目标派生并在合法消费时一致落库，范围0～3。完成必须三项全真，不能仅相信总数字段；已完成却缺少三项证据时报错，不伪造完成。

目标读取验证恰好三项、启用状态、父副本、逻辑键、属性集合、来源与全部核定字段。数字精确比较，损坏的1.5目标量不能截断成1，未核定的0.5费用也不能截断成0。包括额外非空source_id目标在内的非法目标不隐藏、不兜底。缺失或损坏返回 `QUEST_EVENT_CONFIG_MISSING`；进度/完成事实损坏返回 `GAME_SNAPSHOT_MISSING`。

## 事件唯一来源与事务

`EngineChecks` 是最终判定唯一发布入口，049消费现有 `CHECK_RESOLVED`：

1. 原操作水位及接取操作缓冲排除保护仍有效。
2. 要求 `actionType=QUEST_SOCIAL_CHECK`、`objectType=CHECK`、`source=V2_QUEST`、成功结果、事件发生时指定地点。
3. 核验本局、本玩家、本任务实例、真实checkId和checkLogId、最终成功记录、权威属性和准备地点；准备JSON中的目标ID、key和属性必须一致。
4. 只更新匹配目标；第三项成功时通过统一任务结算唯一弃牌、发奖及发布 `QUEST_COMPLETED` / `COINS_GAINED` / `PRESTIGE_GAINED`，大麦来源单列。不新增049专用成功事件。
5. 沿用游戏锁→判定锁、FIFO发布和任务更新合并。最终判定、目标、资源、事件、弃牌、版本及幂等账本一起提交。最终事务失败回到准备后的状态，不退款、不再次收原费。

准备快照新增049专用 `objectiveId`、`objectiveKey`、`objectiveAttribute`，不是客户端可修改字段。上下文校验和版本同步严格核验该目标尚未完成；损坏快照按既有维护取消流程处理，不放松旧回合/地点/版本检查。正常过期不等于上下文失效。

## 批次兼容

| 批次 | 普通任务数 | 主动投骰/甜贝儿能力 | 049 |
|---|---:|---|---|
| CORE_1 | 19 | 保持旧局原能力 | 不加入 |
| CORE_2_QUEST_052 | 20 | 保持旧局原能力 | 不加入 |
| CORE_3_ITEM_1017 | 20 | 保持旧局原能力 | 不加入 |
| CORE_4_ACTIVE_DICE_SWEETIE | 20 | 保留 | 不加入 |
| CORE_5_QUESTS_038_042 | 22 | 保留 | 不加入 |
| CORE_6_QUEST_049 | 23 | 保留 | 新局加入 |

未知批次拒绝。所有既有manifest、配置副本、牌池、历史幂等响应原样保留。CORE_4/5仍必须requestId及授权轮次，不因升级回到自动投骰。公共模板修改不改变已创建局的三个目标。

## HTTP及前端契约

无新增路径或请求字段。均需Bearer认证，沿用统一 `Result`。以下ID来自本轮H2 HTTP证据，仅演示，客户端必须使用当前服务端返回的ID和版本。

`POST /api/v1/games/1/actions`：

```json
{"requestId":"11111111-1111-4111-8111-111111111111","playerId":1,"stateVersion":4,"actionType":"QUEST_SOCIAL_CHECK","payload":{"questId":149,"attributeType":"SPEED"}}
```

返回 `data.resultType=CHECK_ROLL_PENDING`，尚无骰点、奖励或进度变化；pendingCheck节选：

```json
{
  "checkId":1,"businessType":"QUEST","businessSourceId":1,
  "attributeType":"SPEED","attributeValue":2,"modifier":0,"difficulty":7,
  "socialCost":1,"authorizationRound":0,"status":"WAITING_ROLL",
  "preparation":{
    "questCode":"OFFICIAL_QUEST_049","objectiveId":19,
    "objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:SPEED","objectiveAttribute":"SPEED",
    "businessType":"QUEST","sourceId":1,"cellId":90000120,"socialCost":1,
    "operationId":"4ff26035-47dc-4d9a-82c2-f22399c7bd4c"
  }
}
```

请从实际响应获取 `stateVersion`、`expiresAt`、资格和当前授权轮次，不复用示例版本。可选 `POST /api/v1/games/1/checks/1/reroll` 仅上传requestId/stateVersion/authorizationRound；授权成功重新120秒，到期不得授权延期。前端投物理骰，不上传中间点数，最终 `POST /api/v1/games/1/checks/1/roll`：

```json
{"requestId":"22222222-2222-4222-8222-222222222222","stateVersion":5,"authorizationRound":0,"dice":6}
```

该最终值为8，速度目标完成。示例版本为格式示意，必须使用pendingCheck实际版本。`data.questUpdates[0]` 的真实字段节选：

```json
{
  "playerQuestId":1,"questId":149,"questName":"蛋糕谜案",
  "progress":1,"targetCount":3,"status":"IN_PROGRESS",
  "rewardCoins":0,"rewardPrestige":0,
  "objectives":[
    {"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:SPEED","text":"在中心城火车站成功完成一次难度7的速度判定","completed":true,"currentValue":1,"requiredValue":1,"unit":"次","successful":null,"stateAvailable":true},
    {"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:SOCIAL","text":"在中心城火车站成功完成一次难度7的社交判定","completed":false,"currentValue":0,"requiredValue":1,"unit":"次","successful":null,"stateAvailable":true},
    {"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:MAGIC","text":"在中心城火车站成功完成一次难度7的魔法判定","completed":false,"currentValue":0,"requiredValue":1,"unit":"次","successful":null,"stateAvailable":true}
  ],
  "conditions":[{"conditionKey":"CURRENT_LOCATION","text":"当前位于中心城火车站","satisfied":true}],
  "checkAttributes":[
    {"attributeType":"SPEED","completed":true,"eligible":false,"available":false,"unavailableReason":"ATTRIBUTE_COMPLETED"},
    {"attributeType":"SOCIAL","completed":false,"eligible":true,"available":false,"unavailableReason":"SOCIAL_NOT_ENOUGH"},
    {"attributeType":"MAGIC","completed":false,"eligible":true,"available":false,"unavailableReason":"SOCIAL_NOT_ENOUGH"}
  ]
}
```

`checkAttributes` 是本批049新增的可选响应字段，出现在任务查询和QuestUpdateVO。`completed`为永久行为目标；`eligible`只表示任务进行中且目标未完成；`available`还核验当前回合/阶段/地点/社交/阻塞。禁止原因可能为 `ATTRIBUTE_COMPLETED`、`QUEST_FINALIZED`、`NOT_ACTIVE_TURN`、`WRONG_LOCATION`、`PENDING_BLOCKED`、`SOCIAL_NOT_ENOUGH`。`stateAvailable`表示目标状态可可靠表达，不等于当前可执行。旧单目标不强制新增此字段；旧JSON无该字段时，历史重放仍不补字段。

本次HTTP实际顺序：速度6成功→魔法1失败→社交6成功→魔法6成功；每次都只提交最终骰点。

失败roll也返回完整三项目标，而不是空questUpdates。实际魔法失败回执节选如下，速度目标保留且没有本次奖励：

```json
{"checkResult":{"dice":1,"attributeType":"MAGIC","attributeValue":2,"modifier":0,"finalValue":3,"difficulty":7,"success":false},"questUpdates":[{"playerQuestId":1,"questId":149,"progress":1,"targetCount":3,"status":"IN_PROGRESS","rewardCoins":0,"rewardPrestige":0,"objectives":[{"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:SPEED","completed":true,"currentValue":1,"requiredValue":1,"unit":"次"},{"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:SOCIAL","completed":false,"currentValue":0,"requiredValue":1,"unit":"次"},{"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:MAGIC","completed":false,"currentValue":0,"requiredValue":1,"unit":"次"}]}]}
```

| 响应位置 | progress | SPEED/SOCIAL/MAGIC completed | 奖励 |
|---|---:|---|---|
| 接取后GET quests | 0/3 | false / false / false | 未结算 |
| 第一次roll questUpdates | 1/3 | true / false / false | 0 |
| 魔法失败roll | 1/3 | true / false / false | 0 |
| 社交成功roll及重启GET | 2/3 | true / true / false | 0 |
| 魔法成功roll及重启completedQuests | 3/3 | true / true / true | 3金币、2声望（本例无大麦） |

最终更新仍含同样三条完整objectives，`status=COMPLETED,rewardCoins=3,rewardPrestige=2`；玩家视图实际coins=3、prestige=2，未即时结束普通对局。完成后从 `GET /api/v1/games/{gameId}/quests?playerId=...` 的 `completedQuests` 恢复，不能拿历史奖励字段再次领取。离开地点仅改变conditions和available，不撤销已完成目标。

以下为同轮真实HTTP响应的字段节选，其余字段未列出，不代表接口删除；1/3完整目标字段见上例。接取后仍在市政厅的0/3查询：

```json
{"code":1,"msg":"success","errorCode":null,"data":{"quests":[{"playerQuestId":1,"questId":149,"progress":0,"targetCount":3,"status":"IN_PROGRESS","objectives":[{"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:SPEED","completed":false,"currentValue":0,"requiredValue":1,"unit":"次"},{"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:SOCIAL","completed":false,"currentValue":0,"requiredValue":1,"unit":"次"},{"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:MAGIC","completed":false,"currentValue":0,"requiredValue":1,"unit":"次"}],"conditions":[{"conditionKey":"CURRENT_LOCATION","text":"当前位于中心城火车站","satisfied":false}]}],"completedQuests":[]}}
```

重启恢复后的2/3查询（速度、社交完成，魔法仍可选）：

```json
{"code":1,"msg":"success","errorCode":null,"data":{"quests":[{"playerQuestId":1,"questId":149,"progress":2,"targetCount":3,"status":"IN_PROGRESS","completedSuccessAttributes":"SPEED,SOCIAL","objectives":[{"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:SPEED","completed":true,"currentValue":1,"requiredValue":1,"unit":"次"},{"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:SOCIAL","completed":true,"currentValue":1,"requiredValue":1,"unit":"次"},{"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:MAGIC","completed":false,"currentValue":0,"requiredValue":1,"unit":"次"}]}],"completedQuests":[]}}
```

完成后再重启的3/3查询（不是再次领奖）：

```json
{"code":1,"msg":"success","errorCode":null,"data":{"quests":[],"completedQuests":[{"playerQuestId":1,"questId":149,"progress":3,"targetCount":3,"status":"COMPLETED","rewardCoins":3,"rewardPrestige":2,"objectives":[{"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:SPEED","completed":true,"currentValue":1,"requiredValue":1,"unit":"次"},{"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:SOCIAL","completed":true,"currentValue":1,"requiredValue":1,"unit":"次"},{"objectiveKey":"OFFICIAL_QUEST_049:ATTRIBUTE:MAGIC","completed":true,"currentValue":1,"requiredValue":1,"unit":"次"}]}]}}
```

重连先恢复连接与真实5秒心跳，再取player-view、`GET /checks/pending`及quests。待判定恢复原checkId、目标、属性、期限和授权序号，不再准备/扣原费。相同requestId+原请求体用于网络重试；刷新后修改版本的请求用新ID。重复已成功属性报 `ACTION_NOT_AVAILABLE`，错误属性报 `PARAM_INVALID`，资源不足 `RESOURCE_NOT_ENOUGH`；版本/授权冲突仍用既有 `GAME_STATE_VERSION_EXPIRED` / `CHECK_AUTHORIZATION_EXPIRED`，同ID不同内容 `REQUEST_ID_CONFLICT`。配置错误应提示服务端处理，禁止前端改属性或金额绕过。

前端按稳定key划线和禁用属性；不能按数组长度、描述或总progress平均分配。`available-actions`仍是行动级入口，具体属性看checkAttributes，执行端再次权威验证。客户端自报最终骰点仍无防作弊保证；未修改Godot源码。

## 数据库、地图与回退

本批需要结构增量，不是仅白名单更新：

1. 保留此前事件框架、074两列、EVENT_V2、连接租约、主动投骰迁移要求；不宣称运行库已具备。
2. 部署前由运维核定连接身份、备份并停写，先运行只读 `event_v2_multi_objectives_preflight.sql`，检查原逻辑键无重复、049配置及指定地点。重复应停下人工审查，禁止删历史行“修复”。
3. 执行 `event_v2_multi_objectives.sql`：source_id可空，增加 `(game_id,logical_code)` 唯一索引。无新表，不修改现有目标主键或进度。MySQL DDL不是可整体事务回滚操作，须检查每步实际结构后再继续，不能盲目重复执行。
4. 新建局前只读元数据校验可空列及完整唯一索引；缺失报 `GAME_ENGINE_SCHEMA_REQUIRED`，不留下半局。
5. 最终模板已经包含核定049，无需重导整份seed或更新旧对局。正式地图需存在真实可达的指定标签；不得用泛STATION替代。
6. `game_engine_v2_049_test_map.sql` 仅追加独立图900001的V220“中心城火车站”，与V27、V28普通道路相接，携带STATION及精确标签。仅测试配置，不覆盖正式图。运行逻辑以标签定位，不硬编码此ID。

优先代码回退时保留兼容结构。`event_v2_multi_objectives_rollback.sql` 只允许停写、备份且从未存在CORE_6或NULLsource目标时恢复旧约束；否则拒绝，禁止清除目标/进度后强退。旧主动投骰回退保护同时增加CORE_6。存在新局时旧程序不认识该批次，不能直接降级或篡改batchId。

以上脚本本次只在随机命名隔离库验证，**未在任何运行库执行**。

## 修改文件

| 范围 | 文件 |
|---|---|
| 准入/初始化 | EngineAdmission、EngineInitializer、resource/GameResourceCopies、resource/EngineAttributeQuestRules（新） |
| 运行/展示 | quest/EngineQuests、check/EngineChecks、check/EngineCheckContext、check/EngineCheckFacade、EngineQueries |
| 兼容DTO | quest/vo/QuestCheckAttributeVO（新）、PlayerQuestVO、QuestUpdateVO |
| 脚本 | multi_objectives增量/只读检查/保护回退三份（新）、049_test_map（新）、active_dice_rollback批次保护 |
| 测试 | EngineQuest049IntegrationTest、EngineQuest049ContractTest、EngineQuest049HttpTest、EngineMultiObjectiveMigrationMySqlTest（新）；EngineTestDatabase、AttributeCalculatorTest、EngineQuests038042IntegrationTest及EngineCoreIntegrationTest的批次/独立图数量断言适配；EngineHttpLoopTest机器人依据真实checkAttributes排除已成功目标，仍完整跑到胜利及房间复用；pom.xml测试默认隔离保护 |
| 文档 | 本文、两份API、前端迁移、准入矩阵、五步进度、迁移验收 |

测试报告和剩余边界见下方验收记录；不将H2称为MySQL，不将服务级测试称为HTTP。

## 验收记录

本批重新执行修改前基线：594项，586通过，1失败，7个MySQL专用跳过，0错误。失败为 `ItemSpecialEffectCoverageTest.everyOfficialSpecialEffectHasAHandler`，缺 `SOMBRA_CRYSTAL_HEART`、`STORYBOOK_AFTER_QUEST_MAGIC_REVEAL`、`WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE`。本批不修改这三个处理器或断言。

修改前基线已通过JVM参数显式指定空内存H2，不访问application运行库。MapApiIntegrationTest原有隔离数据源继续保留；本批在pom的Surefire配置固化空内存默认保护，并对新夹具缺失/未知/文件H2/非白名单MySQL数据源在连接前拒绝。Spring日志中的mysql profile不代表实际测试使用MySQL，分类以实际DataSource元数据为准。

已完成的隔离MySQL验证：8.0.46、端口33317、InnoDB，随机创建 `es_engine_isolated_*` 数据库。最终源码（包含失败回执及精确数值校验）执行204项聚焦回归，全部通过，包含本批58项（049服务51、契约3、HTTP1、MySQL迁移3），以及Core、主动投骰、038/042、052回归。此前较大范围按各测试类最后有效报告合计265项通过，发生在最终回执/数值补丁之前，保留为历史证据，不冒充最新全量MySQL验证；未执行整个项目MySQL全量。

首次MySQL运行发现的新联查排序规则错误已修复：判定表和历史日志表属性列排序规则不同，改为分别绑定同一个权威属性值，保留全部身份、成功和最终值核验，不改表排序规则。保存 `first-mysql.log` 和首次报告，不将这次新增失败伪称既有问题。

扩大回归初次有两处本批测试适配失败：独立图19→20格的旧数量断言、HTTP机器人重复已成功的最高属性。分别修正精确格数和依据真实checkAttributes选择未完成目标，未放宽业务校验、未跳过049或删除断言。随后单独重跑Core35项和整局HTTP1项全部通过；`regression-mysql-first-reports`保留首次265项中的2失败，`regression-mysql-reports`用这两个类的复测结果合并，不能误称首次命令全绿。

| 验证层 | 本轮实际范围 |
|---|---|
| 049服务级H2/MySQL | 六种完成顺序、失败重试、不同属性、跨回合和地点、重复属性无扣费/不耗固定6、事件及不同ID重复事实、其他业务/玩家隔离、旧失败尝试不计入、配置破损、并发原请求重放、版本/授权冲突、重投、大麦、主动放弃、END胜利、损坏取消和超时代掷 |
| 真实事务故障 | 在隔离数据库给QUEST_COMPLETED事件加入真实CHECK约束失败点；第三项最终判定、目标、资源、弃牌、版本、事件及账本指纹回滚到准备后，撤销故障后原请求成功且只领奖一次；不是mock异常 |
| MySQL迁移专项 | 旧MAIN主键/负source_id/进度/消费记录不变；三个NULLsource可并存、逻辑键重复拒绝；只读预检实际执行；空环境回退成功、有CORE_6或生成目标历史拒绝回退 |
| 049真实HTTP | 注册、房间准备/选角、任务板接取、普通移动到指定地点、正常回合社交刷新、速度成功/魔法失败/社交成功/魔法成功、相同最终请求重放、已完成属性拒绝、三次重启及完成后查询恢复 |
| 额外整局HTTP | MySQL修正后931次请求，正常声望胜利、原房间回WAITING、再开一局；未直接写进度/金币。该随机牌序回归不等同049每个分支的专用HTTP覆盖 |

最终源码的MySQL专用049 HTTP为266次请求、10次真实心跳、3次独立JVM重启，失败回执也包含三项目标；初始化后不直接修改进度、金币或任务状态。H2也执行HTTP恢复，H2重启是关闭/重建Spring应用上下文，不冒充独立进程持久化。HTTP没有逐一覆盖049全部非法输入、甜贝儿免费/付费链、大麦及049奖励刚好触发20声望；这些在隔离数据库服务测试覆盖。未执行整个项目的MySQL全量或多节点部署验证。

回执核对额外修复：049最终失败原本只保留数据库目标，但roll的questUpdates为空。EngineCheckFacade现仅在049缺少本任务更新时追加统一只读snapshot，使失败也返回三项真实目标，不重消费事件、不重结算。成功已有更新不替换，旧任务及已有历史幂等响应不改写；服务和HTTP测试均增加失败回执断言。

最终H2全量 `mvnw.cmd -q test`：652项，641通过、1失败、10跳过、0错误，命令退出码1，不能称全量全绿。唯一失败与本轮修改前594项基线相同，仍是上述三个处理器缺口；新增最终失败为0。本批H2实际执行55项全部通过，另3个新MySQL迁移专项跳过。最新H2专用HTTP为281次请求、10次心跳、3次应用上下文重启；MySQL为上文266次、3次独立JVM重启。两者均验证了失败回执三目标、部分进度及完成状态恢复。

| 最终执行 | 测试数 | 通过 | 失败 | 跳过 | 错误 |
|---|---:|---:|---:|---:|---:|
| H2本批（从最新全量逐类报告核对） | 58 | 55 | 0 | 3 | 0 |
| 隔离MySQL本批（包含于204项） | 58 | 58 | 0 | 0 | 0 |
| 隔离MySQL最终聚焦回归 | 204 | 204 | 0 | 0 | 0 |
| 最新源码全量（H2隔离模式） | 652 | 641 | 1 | 10 | 0 |

证据目录 `target/verification-quest049/`：`baseline.log`及baseline-reports为本轮修改前基线；`full-h2.log` / full-h2-reports为最终全量；`final-mysql.log` / final-mysql-reports为最终204项；`http-h2.json` / `http-mysql.json`保留完整HTTP响应。`first-mysql.log`、first-mysql-reports、regression-mysql-first-reports及各before修补日志为开发中历史结果，不与最终报告混算。复现时先设置JAVA_HOME及UTF-8；H2清空ES_ENGINE_V2_MYSQL_URL，MySQL必须显式设置核定的127.0.0.1:33317隔离地址，不能指向运行库。

MySQL最终命令选择：`-Dtest=EngineQuest049*Test,EngineMultiObjectiveMigrationMySqlTest,EngineCoreIntegrationTest,EngineActiveDiceIntegrationTest,EngineQuests038042IntegrationTest,EngineQuest052IntegrationTest test`。全量命令无test过滤。所有测试已结束，自己启动的隔离MySQL已正常关闭；未停止用户运行服务。

未验证生产/运行库、整个项目的MySQL全量、真实Godot客户端、多节点部署及正式地图全图通路。不宣称全部任务或整个事件框架完成。需要用户决策的点：本轮未发现。

完成049后停止扩卡。**未操作运行库、未清库、未执行运行库迁移、未部署或推送。**
