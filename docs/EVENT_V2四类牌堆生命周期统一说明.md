# EVENT_V2 四类牌堆生命周期统一说明

2026-10-29。新局批次 `CORE_8_DECK_LIFECYCLE`，本批不扩卡。需要用户决策的点：本轮未发现；宝藏兑现后保留 RESOLVED 归属和4折合声望、不自动弃牌，已由用户确认。

## 范围与兼容

本批在 CORE_7 的24张普通任务、5种道具（原数量共10张）、3种伙伴基础上统一生命周期，不增加任何配置准入。宝藏、调查、Boss、074及其他未准入内容仍关闭。宝藏隔离夹具只验证基础能力，不改变运行准入。

CORE_1～CORE_7继续按原 manifest、旧抽牌/弃牌及重复实例限制运行；不补牌、不重建副本、不回填旧牌序、不改历史响应。CORE_4～CORE_7主动投骰、requestId及授权规则，CORE_6多目标、CORE_7完整停留全部保留。未知批次拒绝。CORE_8的manifest额外冻结deckLifecycle版本1、四类牌堆、耗尽回收、奖励退回洗牌及重复实例能力，缺失/损坏明确拒绝。

历史文档中的“任务永久弃牌不循环”“伙伴遣散直接回牌池”“抽牌时随机挑选”仅描述其原批次，不能套用于CORE_8。本批已替换这些约定。

## 生命周期

| 事实 | CORE_8行为 | 唯一入口 |
|---|---|---|
| 初始化 | 从本局准入副本和原实卡数量创建、每类完整洗牌、持久化顺序 | EngineDecks.initialize → EngineCardLifecycle.initialize |
| 抽取 | 按DECK.deck_position依次移至PENDING（宝藏DRAWN） | EngineCardLifecycle.draw |
| 抽取中耗尽 | 仅DECK为空且仍需抽取时，将DISCARD回收洗牌并补抽 | 同一draw循环 |
| 公共货架/任务板 | 实抽卡移至SHELF/OFFER，清除临时玩家归属 | EngineDecks.replenishShop/replenishQuests |
| 正常使用、出售、弃置 | 道具真实状态变为DISCARD | EngineItemActions → lifecycle.discard |
| 任务完成/放弃/刷新 | 当前实卡进入DISCARD，历史弃置记录保留 | EngineQuests/EngineQuestActions → lifecycle.discard |
| 伙伴替换遣散 | 旧实例DISMISSED、实卡DISCARD | EngineRewards.dismissForReplacement → lifecycle.discard |
| 奖励选择/整批放弃 | 未领取卡整批归还DECK，与剩余DECK一起完整洗牌，不混入DISCARD | EngineRewards.resolve → lifecycle.returnCandidates |
| 宝藏兑现 | 保留RESOLVED、归属及4折合声望，不参与回收 | EngineRewards.acquireTreasure |

应抽3、DECK剩1、DISCARD有2：先移出1，再洗弃牌补2。第一次抽出的卡已不在DECK/DISCARD，不会再次抽到。合计不足时按实抽数量正常完成，原费用不退、不减、后续不补；零张不生成空FIFO。数量守恒损坏、隐藏牌序缺失/重复、错误归属不当作正常不足，明确报错并回滚。

未领取卡与其他待办的卡身份逐张核验。已有HAND/EQUIPPED/HELD/PLAYER/SHELF/OFFER或其他PENDING/DRAWN不会因洗牌被复制或恢复。洗牌执行不要求排列必然不同，验证的是执行事实与完整排列。

## 实例和历史

每次接取/招募均INSERT新player_quest/player_partner。历史实例、目标消费、成功属性、结算快照、伙伴生效记录及事件不删除、不覆盖。player_quest_id是任务实例身份，questId是配置身份；客户端列表和更新按playerQuestId区分同名多次任务。

新接取按当前事件水位、个人回合、全新目标状态初始化。014不继承旧stay_state_json，049不继承旧成功属性。当前有效实例仍唯一；已完成实例的旧请求不能结算到新实例。道具实卡再循环不会修改旧playerItemId来源的药剂效果，新的获得创建新player_item，持续效果仍有独立来源与时效。

CORE_8任务行动可额外提交payload.playerQuestId（接取除外）；服务端与当前有效实例严格核对，过时实例ACTION_NOT_AVAILABLE且不扣费。旧questId请求保持兼容，建议新客户端总带实例ID。completedQuests保留多次完成，不能按questId去重。

## 事务和事件

仍先锁game_session，判定随后锁pending_game_check；全部费用、抽牌、牌序、实卡、FIFO、实例、目标、奖励、版本、事件及幂等账本处于原事务。查询只读，不补牌或洗牌。初始化的INIT操作也在创建对局原事务中，任一步失败没有半局。新局初始化只读探测新列及唯一约束，缺失时报GAME_ENGINE_SCHEMA_REQUIRED。

| 新审计事件 | 内容/来源 |
|---|---|
| DECK_INITIALIZED | 每类初始化数量，INIT系统操作 |
| DECK_SHUFFLED | 牌堆类型、数量及INITIALIZE/DISCARD_EXHAUSTION/REWARD_RETURN原因；不含排列 |
| DECK_CARD_DRAWN | 实卡ID、配置ID、drawBatchId、真实前后状态 |
| DECK_CARD_DISCARDED | 实卡/配置、真实来源；任务带playerQuestId |
| DECK_CARD_RETURNED | 每张未领取候选归还事实 |
| DECK_DRAW_COMPLETED | 每批应抽/实抽/不足，不伪造领取 |

以上由EngineCardLifecycle唯一发布，沿用原operationId、玩家/系统来源和连续事件顺序；EngineQuestDispatcher明确审计隔离，即使误配目标也不推进任务。ITEM_ACQUIRED、QUEST_COMPLETED、PARTNER_RECRUITED等既有业务事实仍由原权威入口发布，抽出不等于获得、不重复推进。

## HTTP与前端

路径、统一Result、原请求字段不变。actions、最终roll在CORE_8增加可选data.deckDraws数组：无本玩家抽牌为[]；旧批次/旧响应不强行补字段。每次抽取一条drawBatchId，可区分同操作任务补位、商店补位、奖励等多批。只返回请求者自己的抽牌摘要。

以下摘自本轮MySQL/InnoDB真实HTTP的伙伴少抽回执（省略其他已有字段，ID为此次测试真实值，不应写死）：

```json
{
  "deckDraws": [{
    "drawBatchId": "7d68c5b5-175a-4f8a-b8ad-f8744fb6b5ca",
    "deckType": "PARTNER",
    "source": "PARTNER_RECRUIT",
    "requestedCount": 3,
    "actualCount": 2,
    "shortage": true,
    "shortageCode": "DECK_INSUFFICIENT",
    "message": "伙伴牌库不足，应抽3张，实际抽到2张；原费用不退还，也不补发。"
  }]
}
```

DECK_INSUFFICIENT是成功业务内的提示，不是顶层失败errorCode。actualCount=0时仍返回摘要/中文日志，不打开空候选窗口。对应奖励保存draw_summary_json，所属玩家重连后在player-view.engineState.pendingReward.drawResult恢复同一摘要及固定候选。其他玩家看到安全空候选数组，不提供私有drawResult、配置身份或完整牌序。客户端只能选择已保存cardId，不决定牌序。

同一网络重试复用原requestId及完整原body（包括旧stateVersion）；服务端重放首次响应，不再抽牌/洗牌/扣费。新的点击使用新ID及最新版本，改变原body不能继续使用旧ID。历史响应不改写为最新牌序/进度。

本轮MySQL HTTP同名038第一次playerQuestId=4、再次接取playerQuestId=5，重启恢复后新实例progress=1，旧实例仍COMPLETED；完成列表分别保留两条。不应将旧成功目标合并到新实例。原始回执保存在target/verification-deck8/http-mysql.json，H2另存http-h2.json，各次独立测试的实例ID不同，不能固定这些值。

客户端适配：读取deckDraws并按drawBatchId显示少抽提示；按playerQuestId管理列表；pendingReward仍严格FIFO，零张不弹窗；重连恢复服务端候选，不能重新抽取。原物理投骰、授权轮次、5秒心跳和连接代次协议不变。本批没有修改Godot源码。

## 数据库与累计迁移

本批确需增量结构：`src/main/resources/db/event_v2_deck_lifecycle.sql`。没有新主表、没有公共配置导入。只读前检与受保护回退分别为同目录`event_v2_deck_lifecycle_preflight.sql`、`event_v2_deck_lifecycle_rollback.sql`。上述脚本未对运行库执行。

| 表 | 增量 |
|---|---|
| game_item_card / game_partner_card / game_investigation_card | deck_position INT NULL；UNIQUE(game_id,deck_position) |
| game_quest_deck | deck_position允许NULL；owner_player_id、player_quest_id；牌序唯一及实例绑定唯一 |
| game_pending_reward | draw_summary_json JSON NULL |
| player_quest | VIRTUAL active_quest_id（IN_PROGRESS/READY_TO_SETTLE）及活跃唯一、历史索引；移除终生唯一 |
| player_partner | VIRTUAL active_partner_id（ACTIVE/PENDING_ACTIVE）及活跃唯一、历史索引；移除终生唯一 |
| game_quest_discard | quest_card_id、player_quest_id及非唯一历史索引；移除配置终生唯一 |

生成列使用索引化VIRTUAL，不使用STORED：隔离MySQL已发现partner_id级联外键与存储生成列冲突；修复后保留原外键，没有关闭外键检查。NULL牌序只表示不在DECK，旧局新增列仍NULL、不回填。历史弃置记录不是当前牌的位置，洗回不删除历史。

部署前由人工逐项核定身份、完整备份、停写后按实际已执行状态补齐：房间复用/选角及现有基础结构 → 事件框架第一/二阶段与074两列（仅结构依赖，不开放074）→ game_engine_v2.sql → core1_connection_leases.sql → event_v2_active_dice.sql → event_v2_multi_objectives.sql → event_v2_quest014_stay.sql → 本批event_v2_deck_lifecycle.sql。052/1017/038/042相关配置preflight继续保留；独立测试地图只用于隔离验收，不覆盖正式图。

MySQL DDL会隐式提交，本脚本不是可整笔回滚或任意重复执行的迁移。预检发现同名列/索引、重复活跃实例、旧牌序重复或部分执行必须停止，由结构清单决定续执行，不得重复整份、删数据或关闭外键。本批隔离测试执行实际增量、索引冲突、回退/重应用及历史保留。

回退优先保留兼容结构；有CORE_8、牌序/归属/摘要/弃置新历史或重复实例时保护脚本拒绝。不能删除历史/改batch绕过保护。只有备份停写且从未生成上述历史时才允许恢复旧唯一约束。014、多目标及主动投骰的回退保护也包含CORE_8。

## 验收证据与限制

本批修改前已记录编译通过；全量710项为696通过、1失败、13跳过、0错误。唯一失败是ItemSpecialEffectCoverageTest列出的三个未实现处理器：SOMBRA_CRYSTAL_HEART、STORYBOOK_AFTER_QUEST_MAGIC_REVEAL、WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE。没有删除断言或加空处理器。

当前证据目录：target/verification-deck8。基线baseline-compile.log、baseline-test.log、baseline-reports；扩大H2回归regression-h2-fixed.log（319项，317通过/2跳过）；HTTP原始回执http-h2.json。最终MySQL、全量及HTTP结果见下方最终验收补充，未执行项不得按历史报告推定通过。

覆盖初始化/按序/四类分段回收/不足零张/归还全洗/守恒/候选隐私、真实CHECK故障回滚、并发领取及掉线竞争、038/049/014重复实例、伙伴内部替换遣散后重招、旧批次兼容。通用伙伴遣散行动仍关闭；内部替换路径测试不等于新增可用HTTP入口。宝藏实际HTTP/正式调查未开放，只有基础隔离夹具证据。

未验证生产数据库、生产HTTP、Godot、多节点部署和所有未开放卡牌。没有操作运行库、清库、运行库迁移、部署或推送；完成本批停止扩卡。

## 修改文件清单

以下相对路径均以D:\ES为根，仅列本批改动，不代表删除或替换其他工作区修改。当前工作目录的git status不能识别为有效仓库，未执行任何restore/reset/checkout。

| 分类 | 文件 |
|---|---|
| 新领域模型 | src/main/java/com/ariaplume/es/game/engine/resource/DeckKind.java、EngineCardLifecycle.java；src/main/java/com/ariaplume/es/game/vo/DeckDrawResultVO.java |
| 准入/初始化 | src/main/java/com/ariaplume/es/game/engine/EngineAdmission.java、EngineInitializer.java；resource/EngineDecks.java |
| 权威业务 | 同engine目录下reward/EngineRewards.java、quest/EngineQuests.java、quest/EngineQuestDispatcher.java、action/EngineItemActions.java、action/EngineQuestActions.java、check/EngineBusinessChecks.java |
| 响应/作用域 | 同engine目录EngineGameFacade.java、EngineQueries.java、check/EngineCheckFacade.java；game/vo/GameActionResponse.java；rule/check/vo/CheckRollResponse.java；history/service/GameOperationEventScope.java |
| 新验收 | src/test/java/com/ariaplume/es/game/engine/EngineDeckLifecycleIntegrationTest.java、EngineDeckMigrationMySqlTest.java、EngineDeckLifecycleHttpTest.java |
| 隔离夹具适配 | 同test engine目录EngineTestDatabase.java、EngineCoreIntegrationTest.java、EngineBoundaryIntegrationTest.java、EngineActiveDiceIntegrationTest.java、EnginePotionIntegrationTest.java、EngineQuest052IntegrationTest.java、EngineQuests038042IntegrationTest.java，以及ActiveDice/Potion/Quest014/Quest049/Quest052/Quests038042六份HttpTest |
| 新脚本 | src/main/resources/db/event_v2_deck_lifecycle.sql、event_v2_deck_lifecycle_preflight.sql、event_v2_deck_lifecycle_rollback.sql |
| 既有回退保护 | 同db目录event_v2_active_dice_rollback.sql、event_v2_multi_objectives_rollback.sql、event_v2_quest014_rollback.sql |
| 文档 | 本文；docs/ES完整API文档.md、新引擎前端迁移说明.md、新引擎准入与覆盖矩阵.md、新引擎五步改造进度.md、新引擎迁移与验收说明.md；根目录小马国之星_后端接口文档_简洁版.md |

夹具适配只为有效实卡状态设置独立牌序或初始化确定性排序，未删既有断言、未改正式商品标价、数量和玩法。开发中的错误日志仍保留：初次MySQL STORED生成列冲突、旧夹具缺牌序，以及私有候选原契约为[]而非null的断言不匹配；不得将这些中途失败当成修改前已证明的旧失败。

## 复验命令

PowerShell先设置UTF-8及JAVA_HOME。以下仅使用EngineTestDatabase显式创建的内存H2，绝不读取application数据源：

```powershell
chcp 65001 > $null
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new()
$env:JAVA_HOME = 'D:\developTools\jdk\jdk17'
$env:ES_ENGINE_V2_MYSQL_URL = ''
.\mvnw.cmd -Dtest=EngineDeckLifecycleIntegrationTest,EngineDeckLifecycleHttpTest test
.\mvnw.cmd test
```

MySQL必须另外由验证者先确认本机33317、独立datadir、InnoDB及es_engine_isolated_前缀，显式提供ES_ENGINE_V2_MYSQL_URL；测试拒绝非核定URL。不得把生产地址、默认3306或application配置代入。再执行同批集成测试和EngineDeckMigrationMySqlTest；每个测试环境创建全新隔离库，DDL/故障约束仅写该库。本文不提供任何自动修改运行库的命令。

## 最终验收（2026-10-29本轮实际执行）

| 验证 | 实际结果 | 证据 |
|---|---|---|
| 修改前编译 | 通过 | baseline-compile.log |
| 修改前全量 | 710项：696通过、1失败、13跳过、0错误 | baseline-test.log、baseline-reports |
| 新增生命周期H2 | 35/35通过 | full-reports/TEST-...EngineDeckLifecycleIntegrationTest.xml |
| 新增生命周期MySQL/InnoDB | 35/35通过 | mysql-final-reports中同名报告 |
| 本批真实MySQL迁移 | 4/4通过，含旧历史、活跃唯一、NULL牌序、保护回退和再应用 | mysql-regression-reports、final-mysql-migration.log及final-mysql-migration-report.xml |
| MySQL聚焦回归＋HTTP | 328个不同用例均通过（覆盖的新旧用例合并去重统计，非全项目MySQL） | regression-mysql.log、http-and-final-mysql.log及两组mysql报告 |
| 新增真实HTTP H2 | 1/1；最终全量重跑446请求、8心跳、2次应用上下文重启、8次任务刷新 | http-h2.json、full-test.log |
| 新增真实HTTP MySQL | 1/1；449请求、10心跳、2次独立JVM重启、9次任务刷新 | http-mysql.json、http-and-final-mysql.log |
| 真实心跳回归 | H2/MySQL各1/1，停止发送而不主动离线，重启恢复、原等待期、旧连接不误伤 | heartbeat-http-h2.json、heartbeat-http-mysql.json |
| 整局胜利/同房再开 | H2/MySQL各1/1；H2 921请求、MySQL 949请求 | game-http-h2.json、game-http-mysql.json |
| 最终全量 | 750项：732通过、1失败、17跳过、0错误 | full-test.log、full-reports |

新增共40项：35生命周期、4仅MySQL迁移、1HTTP。H2不执行4项MySQL迁移测试；全量17项跳过不等于验证通过。H2结果不替代MySQL/InnoDB或HTTP。最终全量仍是Maven非零退出，因为已保留要求真实失败的道具覆盖断言；与基线逐项核对是同一个失败及同样三个缺失处理器，最终无新增失败。

本轮真实数据库CHECK约束故障注入验证了候选领取/归还洗牌和任务板刷新后续事件失败时，费用、实卡、牌序、候选、任务、历史弃置、版本及幂等账本整体回滚；解除故障后原请求可成功重试。并发领取原ID重放及玩家领取/离线代放弃竞争均在MySQL/InnoDB实际执行。历史药剂来源与同一实卡再次使用独立保存；旧任务冻结结算不能修改新实例，均有新增测试。

本批阶段性初次失败已修正并留日志，不与基线混淆。没有执行生产或运行库SQL，没有运行库清理、迁移、公共配置重导、部署或推送；没有修改Godot。未验证生产真实HTTP、Godot、多节点部署、所有旧批次的独立历史生产库镜像；基础历史夹具不等于生产镜像验收。通用遣散、宝藏/调查、074及其他未开放内容仍未开放。本批源码、脚本、隔离验证和文档完成后停止，不自动扩卡。

需要用户决策的点：本轮未发现。上线仍须由用户另行安排备份、前检、累计结构迁移及客户端适配；不能仅替换JAR而跳过本批DDL。

验收收尾：本轮启动的隔离MySQL（127.0.0.1:33317、D:\ES\target下独立datadir）已核对进程身份后正常关闭，测试HTTP应用及重启子进程均由测试finally关闭。未关闭用户运行库或本地工程服务。
