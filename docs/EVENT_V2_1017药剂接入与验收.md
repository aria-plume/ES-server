# EVENT_V2 药剂1017

2026-10-23。本批只新增1017，不开放其他卡牌、不恢复旧运行链、不改变心跳协议。未操作运行库、未清库、未执行运行库迁移、未部署或推送。

## 需要用户决策的点

本轮未发现。下述两个人回合、叠加、额外/跳过回合和结束待办时效均为用户已确认规则。没有把建议当作新规则。

## 最终配置与批次

`official_item_deck_seed.sql`最终1017和隔离模板一致：消耗品、六维各+1、买2卖1金币、两张实卡、`attribute_duration_type=ROUND`、数量2，special_effect_id为空。旧文本`TEAM_ALL_ATTRIBUTES:+1:DURATION_2_ROUNDS`并不参与按全局轮次执行。

| 批次 | 准入 |
|---|---|
| CORE_1 | 原19任务、4种道具，无052、无1017 |
| CORE_2_QUEST_052 | 原20任务、4种道具，有052、无1017 |
| CORE_3_ITEM_1017 | 新局默认；20任务不变，原4种道具加1017，共5种、10张实卡 |
| 未知批次 | GAME_ENGINE_INCOMPATIBLE |

旧局准入JSON、副本、牌池及效果不回填。运行道具还须同时通过本局manifest与该批次能力清单校验，不能只把副本admitted改为1就越权用药剂。旧局升级后继续使用自己的原效果，未知批次不猜测运行。

只有1017在新局复制时规范化：保留原`source_attribute_duration_type`，本局`attribute_duration_type=TURN`、数量2，增加`duration_basis=PERSONAL_TURN`、`includes_use_turn=true`、`duration_rule=POTION_PERSONAL_TURNS_V1`。完整源配置和规范化结果进入副本及摘要；不修改公共模板，不全局改其他ROUND卡。

初始化和使用前均核对1017完整配置。六维、数量、价格、实卡数、未知附加效果或本局时效标记缺失/错误时，返回`GAME_RULE_DEPENDENCY_MISSING`和可定位的1017中文说明，不能退回一回合、旧引擎或公共模板。未准入仍为GAME_RESOURCE_NOT_ADMITTED，已消耗实例沿用AUTH_PERMISSION_DENIED，待判定占用为CHECK_ROLL_PENDING，版本/幂等错误不变。

## 时效与叠加

- 使用当回合T起，至T+1的结束效果处理完成后失效，即区间[T,T+1]。普通、额外、跳过中的回合都会走个人回合开始和结束；其他玩家行动不递减本人的计数。
- 每次真实使用独立INSERT `game_runtime_effect`，source_key为真实playerItemId，不合并、不刷新旧层。个人5用一张，个人6再用一张，则有效区间分别5～6、6～7；第6回合+2，第7回合只+1。
- 保留公共生命周期顺序：END效果及其待办 → TURN_ENDED → DURATION_EXPIRY → 普通胜利 → 交接。END被队首暂停时保持ACTIVE；恢复只处理持久化游标未完成部分，不重复失效。
- 每条效果分别保存六维增量、真实来源itemId/playerItemId/gameItemCardId、operationId、起止个人回合和状态。复用既有payload_json，未另建药剂计时表。
- 使用即时提高有效六维，但不补当前速度/社交点。下一有效个人回合START刷新使用仍在有效期内的药剂。到期只改变有效属性，不顺带重算剩余行动点；下一次原有刷新正常处理。
- 装备及伙伴原有最高面板/修正计算顺序不变，纯六维计算逐条叠加；负重仍按既有规则，不随药剂或装备提升的力量额外扩栏。
- 使用后实卡进入DISCARD，旧玩家道具实例保留历史。该实卡以后洗回、重新获得会有新的玩家道具实例与效果，不覆盖旧层。

## 唯一事实与事务

| 事实 | 唯一发布点 | 内容 |
|---|---|---|
| EFFECT_APPLIED | EngineItemActions.item | effectId、1017、真实实例/实卡、操作、起止个人回合、真实六维增量 |
| ITEM_USED | EngineItemActions.change | 原实例HAND到DISCARD，实卡状态同步 |
| EFFECT_EXPIRED | EnginePhases.expire | effectId、sourceKey、来源、有效期，ACTIVE到EXPIRED一次 |

复用GameService/EngineGameFacade对局锁、原requestId账本和事务。扣卡、效果、状态版本、事件和响应共同提交；后续ITEM_USED或EFFECT_EXPIRED事件写入失败整笔回滚，原请求可安全重试。相同ID原样/并发重试只结算一次；改旧ID内容仍冲突；已消耗实例使用新ID不能再用；第二张真实卡的新ID独立生效。

待判定期间不能通过USE_ITEM/PLAY_ITEM改变准备快照。没有新增骰子、重掷或药剂专用HTTP入口。

## HTTP与查询

```http
POST /api/v1/games/{gameId}/actions
Authorization: Bearer <accessToken>
Content-Type: application/json
```
```json
{"requestId":"每次新操作的唯一ID","playerId":1,"stateVersion":20,"actionType":"PLAY_ITEM","payload":{"playerItemId":8}}
```

USE_ITEM可等价使用。客户端不传增量、持续时间或到期回合。网络重试完整保留原requestId和请求体；历史响应原样重放，不能用它替代最新视图。心跳继续使用连接身份、默认5秒续约、15秒识别掉线、再等10秒的原协议。

`GET /api/v1/games/{gameId}/player-view`及行动`data.playerViewState.players[]`新增非null数组`activeItemEffects`，按effectId稳定排序，每条表达：

| 字段 | 含义 |
|---|---|
| effectId | 独立运行效果ID |
| itemId / playerItemId / gameItemCardId | 本局逻辑道具编号、玩家道具实例、真实实卡 |
| operationId | 本次使用原操作编号；旧效果未持久化该元数据时可null，不猜造 |
| durationBasis | PERSONAL_TURN |
| startsPersonalTurn / expiresPersonalTurn | 本人个人回合，含首尾；最后有效END待办完成后失效 |
| currentPersonalTurn | 此效果所属玩家的个人计数，不是当前行动者计数 |
| status / effective | 此列表只含当前实际有效的ACTIVE效果；到期后移出 |
| attributes | 六维实际加成，不包含来源元数据或当前行动点 |

不返回含义容易混淆的剩余回合数。其他玩家回合，所属玩家个人编号仍可能停留在上一回合；客户端不得按全局轮次或本地倒计时清效果。读取不更新状态、不写失效事件、不推进阶段；旧效果身份从原结构化source_key与实例关系只读关联，不重建记录。

原effectiveAttributes和currentSpeedPoints/currentSocialPoints继续分别表示当前有效面板和剩余行动点，不可混用。到期后数组移除对应effectId，六维回落；另一层继续保留自己的期限。

## 数据库、配置及回退

检查既有game_runtime_effect后，确认现有source_key唯一约束、payload_json、个人回合起止和状态字段足够，本批没有新增表列或索引。源1017已有正确六维/数量/价格；仅在新局生成规范化副本，无需把公共ROUND批量更新为TURN。

新增只读`game_engine_v2_1017_preflight.sql`，未来部署前核对唯一1017、rule_matches=1及运行结构；本批未在运行库执行。旧事件框架、074、EVENT_V2、052配置及连接租约迁移前提仍须统一核验，不代表运行库已经迁移完成。

回退旧JAR前须先处理新批次对局或保留支持新批次的程序；禁止改batch_id伪装旧局、删效果或补卡。不存在本批DDL需要执行DROP回退。测试仍使用独立新引擎/052测试地图，没有修改正式地图或其规则。

## 验证与范围

最终数量及HTTP实际响应样例见本文件后续验收记录，以本批新生成的`target/verification-item1017/`报告为准。基线已实际运行：474项，469通过，1个既有道具处理器覆盖失败、4个MySQL专用跳过、0错误。

未开放074、重掷、调查、Boss、偷窃、其他道具或特殊边；没有改房间、地图、伙伴/角色技能规则。跳过/强制END使用隔离服务夹具验证，HTTP使用普通真实流程；不在运行库制造记录。本批完成1017后停止扩卡，下一批前重新审查需确认的规则。

## 真实响应节选

以下来自本批首次H2真实HTTP，保存在`target/verification-item1017/h2-focused-http.json`，不是手写运行数据；省略无关字段及部分重复身份。该次个人回合为7～8及8～9，其他重跑的回合/ID可不同。完整HTTP仍使用code/msg/errorCode/data包装；行动后的玩家位于data.playerViewState.players，GET直接为data.players。

单次使用，当前有效六维已提升，但剩余点数不回补：
```json
{
  "playerId":1,
  "effectiveAttributes":{"strength":4,"speed":3,"social":3,"charm":4,"magic":3,"mind":3},
  "currentSpeedPoints":2,"currentSocialPoints":1,
  "activeItemEffects":[{
    "effectId":1,"itemId":1017,"playerItemId":1,"gameItemCardId":7,
    "operationId":"60580a52-b163-4748-a3ed-a9cd08324b5f",
    "durationBasis":"PERSONAL_TURN","startsPersonalTurn":7,"expiresPersonalTurn":8,
    "currentPersonalTurn":7,"status":"ACTIVE","effective":true,
    "attributes":{"strength":1,"speed":1,"social":1,"charm":1,"magic":1,"mind":1}
  }]
}
```

第8个个人回合再次使用，旧效果仍在第8回合结束后到期，不延长到9：
```json
{
  "effectiveAttributes":{"strength":5,"speed":4,"social":4,"charm":5,"magic":4,"mind":4},
  "activeItemEffects":[
    {"effectId":1,"itemId":1017,"playerItemId":1,"gameItemCardId":7,"startsPersonalTurn":7,"expiresPersonalTurn":8,"currentPersonalTurn":8,"status":"ACTIVE","effective":true},
    {"effectId":2,"itemId":1017,"playerItemId":2,"gameItemCardId":8,"startsPersonalTurn":8,"expiresPersonalTurn":9,"currentPersonalTurn":8,"status":"ACTIVE","effective":true}
  ]
}
```

本次在双层期间关闭服务上下文、重建HTTP服务并查询，仍返回相同effectId=1/2及上述期限，六维仍为5/4/4/5/4/4。并且原单层使用请求的requestId重试，仍返回首次单层响应，不篡改历史。

个人第8回合END完成后，只剩第二层：
```json
{"playerId":1,"activeItemEffects":[{"effectId":2,"itemId":1017,"playerItemId":2,"gameItemCardId":8,"startsPersonalTurn":8,"expiresPersonalTurn":9,"currentPersonalTurn":8,"status":"ACTIVE","effective":true}]}
```

个人第9回合END完成后`activeItemEffects=[]`，六维恢复角色基础；再次关闭并重建服务查询仍为空，没有恢复已到期效果或发出新奖励。

## 修改清单

```text
src/main/java/com/ariaplume/es/game/engine/EngineAdmission.java
src/main/java/com/ariaplume/es/game/engine/EngineStore.java
src/main/java/com/ariaplume/es/game/engine/resource/EngineItemRules.java
src/main/java/com/ariaplume/es/game/engine/resource/GameResourceCopies.java
src/main/java/com/ariaplume/es/game/engine/action/EngineItemActions.java
src/main/java/com/ariaplume/es/game/engine/turn/EnginePhases.java
src/main/java/com/ariaplume/es/game/engine/EngineQueries.java
src/main/java/com/ariaplume/es/game/vo/ItemAttributeEffectVO.java
src/main/java/com/ariaplume/es/game/vo/PlayerViewPlayerVO.java
src/main/resources/db/game_engine_v2_1017_preflight.sql
src/test/java/com/ariaplume/es/game/engine/EnginePotionIntegrationTest.java
src/test/java/com/ariaplume/es/game/engine/EnginePotionHttpTest.java
src/test/java/com/ariaplume/es/game/engine/EngineItemRulesTest.java
src/test/java/com/ariaplume/es/game/engine/EngineQuest052IntegrationTest.java
src/test/java/com/ariaplume/es/game/engine/EngineQuest052HttpTest.java
docs/EVENT_V2_1017药剂接入与验收.md
docs/ES完整API文档.md
小马国之星_后端接口文档_简洁版.md
docs/新引擎前端迁移说明.md
docs/新引擎准入与覆盖矩阵.md
docs/新引擎五步改造进度.md
docs/新引擎迁移与验收说明.md
```

052测试仅调整最新批次断言，以及把模拟旧CORE_1的夹具中移除新批次药剂；没有放宽052结算断言。EngineAttributes/AttributeCalculator不用改，新增测试验证现有纯计算正确叠加。现有.git不可用，不能提供可靠Git变更集或提交哈希；保留原工作区，不整体还原文件。

## 未执行的验证

未连接运行库或线上HTTP，未执行运行库preflight/迁移/部署；未在正式地图和服务器进行容量/长时间负载验证。重启场景为同JVM关闭重建Spring应用及HTTP上下文、从同一隔离数据库恢复，并非跨机器或操作系统重启。跳过、强制结束和离线END已使用实际服务/事务验证，但没有声称这些分支都另走过真实HTTP。

未开放的其他ROUND卡、重掷、074、调查/Boss及其他技能不在本批验证范围。需要用户决策的点：本轮未发现；下一批前重新确认规则，不自动套用本药剂语义。

## 最终验证结果

2026-10-23，本批源码、隔离验证及文档完成；没有扩卡或部署。以下为本批实际执行，不沿用052历史报告。

| 验证集合 | 总数 | 通过 | 失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|---:|
| 修改前完整基线 | 474 | 469 | 1 | 0 | 4 |
| 药剂专项H2（服务17、单元4、HTTP1） | 22 | 22 | 0 | 0 | 0 |
| 最终单元/H2/HTTP相关12类（从最终全量报告筛选） | 108 | 104 | 0 | 0 | 4 |
| 隔离MySQL/InnoDB相关12类 | 108 | 108 | 0 | 0 | 0 |
| 最终全量回归 | 496 | 491 | 1 | 0 | 4 |

上述集合有包含关系，不可相加。最终H2集合实际执行单元9项、服务集成91项、HTTP4项；跳过MySQL迁移3项及Repeatable Read当前读1项，均已在隔离MySQL实际执行。药剂新增22项在两种数据库环境均全过。

唯一全量失败是`ItemSpecialEffectCoverageTest.everyOfficialSpecialEffectHasAHandler`，与本批修改前基线一致，缺少：

- SOMBRA_CRYSTAL_HEART
- STORYBOOK_AFTER_QUEST_MAGIC_REVEAL
- WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE

没有删除断言、添加空处理器或关闭配置掩盖缺口；完整Maven测试因此仍非零退出。本批无新增最终失败，不代表整个工程全绿或其他卡牌可正式开放。

### 时效、回滚及兼容证据

- 单张当回合和下一个个人回合有效，第二个END后失效；其他玩家回合不减少，下一START刷新含加成。
- 同回合两张、连续回合各一张均独立叠加，期限分别保存；额外、跳过、强制END、掉线END走同一生命周期。
- END抽卡待办暂停时仍保留药剂，重复resume不提前或重复失效。
- 魔法书/蹄铁组合不重复加成；力量提升不扩负重；GET及使用不回补当前点数。
- 同ID原样/并发重试只有一层及一次ITEM_USED/EFFECT_APPLIED，旧版本首次结果仍重放；已消耗实例换新ID不能再用；第二张/回收实卡的新实例独立生效。
- 实际数据库CHECK故障分别阻断后续ITEM_USED和EFFECT_EXPIRED事件，验证道具/实卡、效果、阶段、版本和幂等记录回滚；解除故障后原请求可成功重试，不是只mock异常。
- 待判定期间拒绝使用并保留属性准备快照；公开模板变更不影响本局；旧两批次不补1017且仍可行动；损坏时效标记及错误模板明确失败。

### 真实HTTP实际结果

| 场景 | H2最终回归 | 隔离MySQL |
|---|---|---|
| 药剂正常取得/使用/重启/到期 | 387请求，正常打工9次，真实心跳4次 | 379请求，正常打工9次，真实心跳4次 |
| 052消费2+2+1及重启/领取 | 318请求，通过 | 399请求，通过 |
| 心跳自行识别掉线及恢复 | 319请求，通过 | 307请求，通过 |
| 普通胜利及同房间再开局 | 1102请求，通过 | 1273请求，通过 |

药剂HTTP包含注册、服务端30秒选角、从零金币正常打工、普通道路移动、原价两次购买、PLAY_ITEM/USE_ITEM、跨个人回合叠加、两次服务上下文重启和到期；没有直接写运行效果、个人回合或玩家金币。隔离初始化仅确定真实商品牌序。首次H2聚焦的345请求/打工6次另存h2-focused-http.json，示例取该次响应；最终回归387请求不能与首次混为一次。

MySQL 8.0.46/InnoDB仅使用核验的127.0.0.1:33317及新建es_engine_isolated_*库。只读preflight也在该隔离库实际执行，rule_matches=1，源ROUND=2与价格/实卡数未改变；未在运行库执行。所有本批Maven任务已结束，本批启动的33317隔离数据库已正常关闭，未删除隔离数据，也未操作运行数据库服务。

### 复跑与证据

报告位于`target/verification-item1017/`：

- baseline.log、baseline-reports：修改前基线。
- potion-h2.log、h2-focused-reports、h2-focused-http.json：新增专项及首次真实HTTP。
- mysql-final.log、mysql-final-reports：本批MySQL实际108项。
- full-final.log、full-final-reports、h2-final-reports：最终496项及H2筛选结果。
- http-h2.json、http-mysql_innodb.json：药剂完整实际响应，不含访问令牌。
- preflight-isolated-mysql.log：仅隔离MySQL的只读脚本验证。

原HTTP回归JSON仍在各自verification-quest052、verification-core1-boundaries、verification-engine-v2目录；上述数字来自本轮对应日志，不使用旧批次数字。

复跑前设置JDK17、UTF-8和IPv4回环参数，避免Windows本机回环启动问题：
```powershell
$env:JAVA_HOME='D:\developTools\jdk\jdk17'
$env:JAVA_TOOL_OPTIONS='-Dfile.encoding=UTF-8 -Djava.net.preferIPv4Stack=true -Djdk.net.unixdomain.tmpdir=D:/ES/target'
$env:ES_ENGINE_V2_MYSQL_URL=''
.\mvnw.cmd -q '-Dspring.sql.init.mode=never' '-Des.engine.initial-delay-ms=3600000' '-Des.room.character-selection.initial-delay-ms=3600000' '-Des.game.pending-check.initial-delay-ms=3600000' test
```

MySQL专项只允许设置经EngineTestDatabase白名单核验的33317隔离URL，并选择上述12类测试；不得将测试连接改为3306运行库。测试自行建立新隔离库及随机HTTP端口，不需启动运行服务。

**最终边界：**本轮未发现需要用户决策的点；未执行项及剩余关闭范围见前节。本批无结构迁移、公共配置SQL改写或正式地图改动，既有迁移前提仍保留；未修改运行库、未清库、未执行运行库迁移、未部署或推送。完成1017后停止扩卡。
