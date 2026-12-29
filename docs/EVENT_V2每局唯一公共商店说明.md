# EVENT_V2 每局唯一公共商店

2026-10-30。本批只改变库存归属，不扩卡，不修改Godot，不开放074、宝藏、调查、Boss或其他关闭内容。需要用户决策的点：本轮未发现。

## 规则与批次

新局批次为 `CORE_9_PUBLIC_SHOP`。manifest冻结 `publicShop={version:1,scope:GAME,capacity:3,initializeOnce:true}`，缺失/损坏报GAME_SNAPSHOT_MISSING。CORE_1～CORE_8显式兼容，保留各自manifest、库存、牌序和历史响应；不合并旧局的多套货架，不补卡、不回填。CORE_8继续原按格子货架及统一牌堆，新批次同时继承主动投骰、甜贝儿、药剂、049多目标和014完整停留。

新局仍是原24张普通任务、5种道具原实卡10张及3种伙伴。SHOP只是访问入口，每局只有一套容量3的公共商品。初始化所有道具、完成洗牌后，只调用一次公共铺货；不在遍历SHOP时铺货。所有格子运行状态仍正常初始化，商店数量不再乘3要求增加道具或拒绝正常少抽。

| 操作 | 权威行为 |
|---|---|
| 开局 | 原建局事务内一次抽3并上架；合法不足可少于3 |
| 进入/查询/轮询/重连 | 只读同一货架，不补位、不抽牌、不洗牌 |
| 购买 | 当前实际地点必须有SHOP；花1社交及配置金币，取得真实实卡后补满空位 |
| 出售 | 当前SHOP、花1社交，取得配置售价；实卡入DISCARD，不直接上架，也不补位 |
| 刷新 | 当前SHOP、花2社交；现货全部入DISCARD，抽取补至3，不保证商品不同 |
| 不足 | 先抽完DECK，确需补抽时才洗DISCARD；按实际数量成功，费用不退、不补发，无空FIFO |

全部操作仍受自己的合法阶段、资源、负重、待判定及FIFO阻塞限制。公共可见不等于任意地点可购物。052只计算事件发生时玩家位于SHOP+CRYSTAL_MARKET的真实SHOP_BUY金币支出；另一商店购买不计，即使买的是同一公共货架。费用/奖励事件保留实际访问位置，不以公共库存代替地图地点。

## 存储方案

复用shop_shelf，无新表。CORE_9的cell_id=NULL明确表示无格子归属，不使用某个真实/虚构格子代替公共货架。旧批次cell_id非空数据原样保留。

| 字段/索引 | 变化 |
|---|---|
| cell_id | BIGINT允许NULL；新公共记录为NULL，旧格子记录不变 |
| public_slot_no | 新VIRTUAL生成列，cell_id为空时取slot_no，否则NULL |
| uk_public_shop_slot | UNIQUE(game_id,public_slot_no)，每局公共槽位唯一 |
| uk_shop_card_once | UNIQUE(item_card_id)，同一实卡不能重复上架，跨局也不能重复引用 |
| ck_public_shop_slot | 公共记录slot_no必须1～3且item_card_id非空 |
| 原uk_shop_shelf_slot | 保留(game_id,cell_id,slot_no)，继续约束旧格子货架 |

slot_no是固定逻辑位置1～3；shelfSlotId是这一轮实际商品记录的id。售出/刷新后插入新的记录，旧id失效，不能把slot_no当shelfSlotId提交。实卡、player_item及旧使用效果仍保留原生命周期身份，公共货架不复制卡。

EngineDecks统一提供shopRows和replenishPublicShop。新批次发现非空cell_id、损坏或重复槽位明确拒绝，不隐藏残留库存、不合并或修复数据；旧replenishShop保留兼容分支，新批次路由唯一公共入口。初始化只读探测可空列、生成列、两个唯一索引及CHECK约束，缺结构返回GAME_ENGINE_SCHEMA_REQUIRED，没有半局。

## HTTP契约

仍使用Bearer认证及现有Result包装，无新增接口：

```text
GET /api/v1/games/{gameId}/shop/current?playerId={playerId}
GET /api/v1/games/{gameId}/player-view
POST /api/v1/games/{gameId}/actions
```

购买请求不变，不提交商店格子或价格：

```json
{
  "requestId":"新操作的唯一ID",
  "playerId":11,
  "stateVersion":8,
  "actionType":"SHOP_BUY_ITEM",
  "payload":{"shelfSlotId":31}
}
```

出售为SHOP_SELL_ITEM、payload.playerItemId；刷新为SHOP_REFRESH、payload={}。同一网络重试使用相同ID及完整原body（包括旧stateVersion），原样重放首次响应；新操作用新ID及最新版本。不能修改旧body并沿用ID。同ID不同内容仍REQUEST_ID_CONFLICT，过期新操作仍GAME_STATE_VERSION_EXPIRED。

### 当前入口与库存身份

GET shop/current新增可选字段inventoryScope="GAME"、inventoryGameId、accessAllowed、stateVersion；只在新批次返回，不改旧响应。stateVersion与本次库存同一个只读事务快照，直接轮询本接口也可以丢弃旧响应；publicShop内的版本与player-view顶层版本一致。原cellId/cellName/cellNameText保留，表示玩家当前所在/访问格，不再是商品归属。非SHOP也可只读公共商品，但accessAllowed=false，购物仍拒绝；该字段只说明地点资格，不代表回合/资源/容量全部满足，最终以available-actions及执行校验为准。

以下为字段节选，数字仅示意；完整真实回执在本批验收目录：

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{
    "cellId":90000114,"cellName":"小马谷商店","cellNameText":"小马谷商店",
    "inventoryScope":"GAME","inventoryGameId":1,"accessAllowed":true,"stateVersion":8,
    "refreshSocialCost":2,"shelfSize":3,
    "items":[
      {"shelfSlotId":31,"itemId":1013,"itemName":"魔法书","buyPrice":2},
      {"shelfSlotId":32,"itemId":1003,"itemName":"苹果","buyPrice":1},
      {"shelfSlotId":33,"itemId":1017,"itemName":"药剂","buyPrice":2}
    ],"reservedItems":[]
  }
}
```

items仍保留完整原有牌面、类型、售价等字段。两个入口cellId不同，但items及每件真实shelfSlotId完全一致。不能按cellId建立两份客户端库存。

### player-view

CORE_9的engineState.publicShop是唯一权威公共库存。其cellId=null、cellName="公共商店"、inventoryScope="GAME"、inventoryGameId为本局；不将一个真实入口作为库存归属。global对象不返回accessAllowed，玩家当前入口资格来自shop/current及地图。

engineState.shops保留为仅一项的兼容别名，内容与publicShop相同，不再每个SHOP一项。新增shopAccessPoints[]只含入口cellId、cellName、cellNameText，不含独立items或库存。旧批次仍返回原shops数组，不强行增加publicShop或改其cellId。

前端新批次优先读取publicShop；不要再按当前位置筛选shops找商品，或因公共cellId=null而丢弃库存。入口地图提示用shopAccessPoints/地图标签。每次轮询按stateVersion接收最新状态；同版本普通只读查询不引起变化，无新增推送系统。幂等重放可能带历史版本，业务反馈可照常显示，但不能用较旧playerViewState覆盖最新公共货架；另行只读刷新取得当前版本。

### 购买/刷新/不足

购买回执仍是shopBuy.boughtItem、coinsAfter、newShelfItem。newShelfItem读取公共货架中原逻辑slot_no的真实补位，不再按访问cell_id查找；不足时可能为null。刷新仍是shopRefresh.socialCost、socialAfter、items，为同一公共库存。playerViewState与独立查询必须一致。

沿用CORE_8 data.deckDraws[]区分每次补抽。如下为正常不足的结构节选，不是整个行动失败：

```json
{
  "deckDraws":[{
    "drawBatchId":"本批抽取ID","deckType":"ITEM","source":"SHOP_REPLENISH",
    "requestedCount":2,"actualCount":1,"shortage":true,
    "shortageCode":"DECK_INSUFFICIENT",
    "message":"道具牌库不足，应抽2张，实际抽到1张；原费用不退还，也不补发。"
  }]
}
```

actualCount=0合法，items可能空，不能重试“补发”、强制弹空选择窗口或推断退款。刷新后重复商品合法。出售回执只改变持牌、资源和弃牌，不应凭客户端逻辑自动补货。

## 事务、事件与错误

仍先锁game_session，费用、取得实卡、货架删除/补位、牌序、事件、052进度/奖励、FIFO、胜利、版本及幂等账本同事务。查询没有写入。普通胜利仍在END处理完待办后检查，本批未改骰子或心跳。

沿用EngineCardLifecycle的DECK_CARD_DRAWN/DISCARDED、DECK_SHUFFLED、DECK_DRAW_COMPLETED及原ITEM_ACQUIRED、SHOP_OFFER_REVEALED、SHOP_REFRESHED、资源事实。不新增平行发布链。补位元数据增加inventoryScope=GAME及inventoryGameId，具体实卡/货架身份仍在原事实中；EngineFacts附加的cellId/cellTags始终为实际操作者位置。

旧的ShopShelfMapper和旧服务源码保留，只供旧链测试/历史；生产EVENT_V2入口仍由现有路由和LegacyRuntimeBoundary阻断旧业务，不恢复为fallback。剩余按cell_id的有效库存SQL只在CORE_1～8兼容分支。没有调用旧服务填补公共库存。

| 情况 | 行为 |
|---|---|
| 非SHOP、他局/已售/已刷新shelfSlotId | ACTION_NOT_AVAILABLE，不扣费或写成功事实 |
| 资源不足/负重满 | 原RESOURCE_NOT_ENOUGH/GAME_REWARD_CAPACITY，整笔回滚 |
| 待判定/FIFO/非合法阶段 | 原CHECK_ROLL_PENDING/GAME_PHASE_BLOCKED等，不绕过 |
| 缺结构 | GAME_ENGINE_SCHEMA_REQUIRED，阻止新建局 |
| 能力或公共库存损坏 | GAME_SNAPSHOT_MISSING，不猜测合并/补货 |
| 正常牌量不足 | 顶层成功，deckDraws.DECK_INSUFFICIENT提示 |

## 迁移、回退及部署前提

本批提供src/main/resources/db/event_v2_public_shop_preflight.sql、event_v2_public_shop.sql和event_v2_public_shop_rollback.sql。未连接运行库、未执行运行库SQL。

累计结构前提仍为现有房间/选角及事件框架、074两列历史结构（不开放玩法）、game_engine_v2.sql、core1_connection_leases.sql、event_v2_active_dice.sql、event_v2_multi_objectives.sql、event_v2_quest014_stay.sql、event_v2_deck_lifecycle.sql，然后才是本批public_shop。按实际已应用结构逐项核对，不整份重复执行，不重导模板或重建副本。

人工迁移前先核验库身份、备份、停写；只读检查列/索引/约束/外键、重复实卡、悬空或不一致绑定及批次。发现重复/损坏/部分执行应停止人工审核，绝不通过删数据、合并旧货架、关闭外键或补造牌处理。源结构中shop_shelf无地点外键，本脚本也不依赖删除外键；实际库如不同须以preflight为准，不擅自变更。

MySQL DDL隐式提交，脚本不承诺全份事务或幂等重复执行。回退优先保留兼容结构；存在CORE_9对局或公共cell_id=NULL记录则保护回退拒绝，不能删除历史/改批次绕过。只有从未生成公共历史、停写备份完成时才允许恢复cell_id NOT NULL。更早四类牌堆、014、多目标、主动投骰回退也增加CORE_9保护。

独立测试地图增量game_engine_v2_public_shop_test_map.sql仅为图900001的已有可达小马谷商店加SHOP，复用正常道路，不覆盖正式图。正式图无需新标签，所有既有SHOP自然访问同一公共货架。

## 修改文件

- engine/EngineAdmission.java：独立CORE_9、CORE_8兼容、冻结公共能力。
- engine/resource/EngineDecks.java：只读结构校验、库存读取、一次初始化/公共补位；保留旧分支。
- engine/resource/GameResourceCopies.java：移除入口数量乘3的库存假设，保留配置和可达性校验。
- engine/EngineInitializer.java：原事务内结构前检，不更改房间规则。
- engine/action/EngineItemActions.java：公共商品购买/刷新，出售无补货；当前位置独立检查。
- engine/EngineQueries.java、EngineActionViews.java：唯一公共查询、入口元数据、正确补位回执。
- shop/vo/CurrentShopResponse.java：可选库存身份及地点资格字段，旧字段保留。
- 新三份public_shop脚本、独立测试图增量、四份早期回退脚本的CORE_9保护。
- EnginePublicShopIntegrationTest、EnginePublicShopMigrationMySqlTest、EnginePublicShopHttpTest；EngineTestDatabase、EngineQuest052IntegrationTest只适配隔离夹具的NULL公共归属和迁移。
- 两份API文档、前端迁移、准入覆盖矩阵、进度及累计迁移说明同步更新。

以上Java路径以src/main/java/com/ariaplume/es为根；测试以src/test/java/com/ariaplume/es/game/engine为根。未删旧代码或覆盖其他工作区修改；当前git status不识别为有效仓库，没有使用任何整体回滚命令。

## 验证记录

本批修改前编译通过；新记录的全量基线750项：732通过、1失败、17跳过、0错误。唯一失败仍是ItemSpecialEffectCoverageTest的SOMBRA_CRYSTAL_HEART、STORYBOOK_AFTER_QUEST_MAGIC_REVEAL、WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE三个缺失处理器；没有移除断言或加空处理器。

证据统一保存target/verification-shop9。baseline-compile.log、baseline-test.log、baseline-reports为本轮基线；各隔离/HTTP及最终全量结果在最终验收补充中列出，不能引用旧批次报告当本次执行。

服务级测试允许在隔离库准备资源、位置和实卡保留状态，少抽/零张不冒充HTTP游玩。HTTP只在初始化前固定合法原牌序，之后通过注册、选角、正常打工、移动、购买、出售及刷新完成闭环并保持心跳；不直接改金币、位置、运行库存或进度。H2应用上下文重启与MySQL独立JVM重启分别记录，不能互相冒充。

未验证生产库/生产HTTP、Godot、多节点部署及全部正式地图入口；只验证两个代表入口共享，不宣称遍历全图。未操作运行库、未清理运行数据、未执行运行库迁移、未部署或推送。完成本批后停止，不扩卡或开放其他系统。需要用户决策的点：本轮未发现。

## 本轮MySQL真实HTTP回执节选

来自target/verification-shop9/http-mysql-before-version.json，取本轮补充独立stateVersion字段之前的已通过回执；补齐后的最终回执另存http-mysql.json。以下是业务字段节选，实例及随机商品仅对应本次隔离验收，不能写死到客户端。正常打工获得6金币后，在水晶集市购买魔法书，金币变为4；随后走到第二入口，读取同一补位商品，在第二入口出售并刷新。初始化只固定合法原牌序，不改价格、数量或玩家资源。

开局gameId=3，publicShop库存为：

```json
{
  "inventoryScope":"GAME","inventoryGameId":3,"cellId":null,
  "items":[
    {"shelfSlotId":25,"itemId":1013,"itemName":"魔法书","buyPrice":2},
    {"shelfSlotId":26,"itemId":1003,"itemName":"苹果","buyPrice":1},
    {"shelfSlotId":27,"itemId":1017,"itemName":"药剂","buyPrice":2}
  ]
}
```

购买后动作data节选：

```json
{
  "shopBuy":{
    "boughtItem":{"playerItemId":1,"itemId":1013,"itemName":"魔法书","location":"HAND"},
    "coinsAfter":4,
    "newShelfItem":{"shelfSlotId":28,"itemId":1005,"itemName":"花束","buyPrice":1}
  }
}
```

第二入口读取的同一货架为28、26、27；出售后这三条库存不变。支付2社交刷新后的data节选：

```json
{
  "shopRefresh":{"socialCost":2,"socialAfter":0,"items":[
    {"shelfSlotId":29,"itemId":1013,"itemName":"魔法书"},
    {"shelfSlotId":30,"itemId":1018,"itemName":"蹄铁"},
    {"shelfSlotId":31,"itemId":1005,"itemName":"花束"}
  ]},
  "deckDraws":[{"drawBatchId":"02f1a230-2c47-4bfd-bbcc-18800232cbb0","deckType":"ITEM","source":"SHOP_REPLENISH","requestedCount":3,"actualCount":3,"shortage":false,"shortageCode":null,"message":null}]
}
```

独立JVM重启后仍为29、30、31，不重新铺货。少抽及零张是隔离服务级状态测试，不是这段HTTP流程发生的结果；上文不足样例明确为结构示例，不冒称本轮HTTP抽空牌库。

## 最终验收（本轮执行）

最后一次源码补齐了shop/current独立stateVersion，只读取原game_session版本，没有新增数据库版本计数器或修改结算。本节区分补字段前后的执行证据，不能混作一次运行。

| 验证 | 实际结果 | 证据（target/verification-shop9） |
|---|---|---|
| 修改前编译 | 通过 | baseline-compile.log |
| 修改前全量 | 750项：732通过、1失败、17跳过、0错误 | baseline-test.log、baseline-reports |
| 公共货架最终业务/约束版H2聚焦 | 342项：340通过、2跳过、0失败/错误 | final-focused-h2.log、final-focused-h2-reports |
| 公共货架业务/约束版MySQL扩展回归 | 348/348通过，之后仅补独立只读版本字段 | final-regression-mysql.log、final-mysql-reports |
| 最新源码H2专项 | 本批20项服务及1项HTTP通过；4项MySQL迁移在H2跳过 | final-full-reports中三份EnginePublicShop报告 |
| 最新源码MySQL专项 | 20服务＋4实际迁移/回退＋1真实HTTP，共25/25通过 | final-version-contract-mysql.log、final-version-mysql-reports |
| 最新源码全量 | 775项：753通过、1失败、21跳过、0错误 | full-test-with-shop-version.log、final-full-reports |

全量仍是Maven非零退出，不是全项目全绿。与本轮基线逐项核对，唯一失败及三个处理器名称完全相同；未删除断言或添加空处理器，无新增最终失败。H2跳过的迁移不能算通过，MySQL专项实际执行了DDL、只读预检及保护回退；H2不是MySQL证据。增加只读响应版本之后没有重跑整个MySQL项目/348项组合，最终另跑25项本批相关验证，最新全量是H2及既有单元测试。

HTTP结果：最新H2 333次请求、6次心跳，应用上下文重启恢复；最新MySQL 323次请求、6次心跳、1次独立JVM重启恢复。注册、选角、正常打工赚金币、A购买→B读取/出售/刷新均走HTTP，重复原requestId重放、非SHOP拒绝和只读版本稳定通过。真实回执分别为http-h2.json、http-mysql.json。

最新MySQL重启后的当前入口节选：

```json
{
  "cellId":90000114,"cellName":"小马谷商店",
  "inventoryScope":"GAME","inventoryGameId":3,"accessAllowed":true,"stateVersion":27,
  "items":[
    {"shelfSlotId":29,"itemId":1018,"itemName":"蹄铁"},
    {"shelfSlotId":30,"itemId":1017,"itemName":"药剂"},
    {"shelfSlotId":31,"itemId":1005,"itemName":"花束"}
  ]
}
```

本次刷新动作newStateVersion同样为27，重启后仍是同一套货架实例，普通查询未续抽。上节补字段前的随机商品不同是两个独立隔离对局的正常结果，不要求刷新或新局商品必然不同。

整局声望胜利、回到WAITING及同房再开在H2和MySQL均通过；最新H2全量中992次HTTP请求，MySQL扩展回归中947次。心跳停止后的服务端识别与兜底也在两种数据库真实HTTP通过。证据game-http-h2.json、game-http-mysql.json、heartbeat-http-h2.json、heartbeat-http-mysql.json；MySQL这两项为补独立只读版本字段前运行，未冒称再次执行。

故障注入使用隔离数据库真实CHECK约束：建局事件失败整局/副本/实卡/货架及房间更新回滚；购买补位后事件失败时费用、实卡、牌序、052进度、版本和幂等记录回滚，解除故障后原请求可重试。并发原ID与不同ID购买同一实卡、缺索引、损坏绑定、货架不足/零张、出售不补位、旧CORE_8双库存保留均有服务级数据库证据，不描述为HTTP穷尽全部分支。

开发中的新测试Set与JSON数组表示差异已修正，首轮focused-h2.log保留失败证据；这不是修改前基线失败。只读版本字段补齐后再次执行最新全量与MySQL25项，而非引用之前结果代替。

所有测试只使用内存H2或已核验127.0.0.1:33317、独立target数据目录的MySQL/InnoDB 8.0.46。验收后该隔离实例及测试HTTP/重启子进程已关闭，未关闭用户工程或系统数据库服务。未验证生产库/生产HTTP、Godot、多节点、全部正式图入口或所有MySQL版本；迁移前仍须核验实际服务器是否强制执行CHECK及其真实约束/数据。

交付完成，停止本批。不扩卡、不删除旧代码、不修改Godot；未操作运行库、未清理运行数据、未执行运行库迁移、未部署或推送。需要用户决策的点：本轮未发现。
