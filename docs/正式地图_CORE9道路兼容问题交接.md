# 正式地图与CORE_9道路兼容问题交接

更新：2026-10-30 13:05:36（北京时间）。本轮为只读审计和交接，不是兼容开发或部署完成记录。

## 用户已确认的执行边界

- 暂不替换线上JAR；不修改正式地图，不导入900001测试图。
- 由开发会话先检查源码适配，提出兼容方案；不能先改地图数据让初始化通过。
- 初始化校验、资源准入、可移动目标查询、实际移动、available-actions和地图响应必须遵循一致的道路语义。
- GAP、EVERFREE不擅自开放；铁路费用、角色效果和其他通行规则不变。原24任务包括010、018、050保持原准入，不自行删池。
- 道路语义不明确时，提交具体记录给用户决定。地图兼容和必要任务路线验证通过后，才能重新打包、验收、安排部署。

## 已确认结论与验证边界

正式图map-id=1，有138格、385条边。当前CORE_9把铁路类型写为RAILWAY，正式图和线上旧铁路处理器使用STATION_ROUTE。13条记录在新初始化中会先报未知类型，不能建立本局副本；不是前端显示错误。

当前准入只接受NORMAL、RAILWAY；正式图没有RAILWAY，因此按当前代码静态复算只可从市政厅到达A区19格。这里的“可达”是按多步、跨回合的静态道路拓扑计算，忽略当前速度、金币、阶段、FIFO和动态封锁；不是即时movable-cells结果，也没有在公网创建CORE_9新局验证。

仅在静态分析中把既有STATION_ROUTE视作铁路连接，保持不经过GAP/EVERFREE，可以连到105格；其余33格全部在B区。这是兼容后的条件拓扑上限，不是批准新规则、不代表可免费坐车或已经实现。单独解决铁路类型不能解决B区任务路线。

## 1. 各边类型、含义及对应配置

| edge_type | 数量 | passable | required_ability | 当前CORE_9行为 |
|---|---:|---|---|---|
| NORMAL | 188 | 全部1 | 全部NULL | 可复制、准入，普通移动花1速度 |
| STATION_ROUTE | 13 | 全部1 | 全部NULL | 初始化拒绝未知类型；准入、实际铁路匹配也不识别 |
| GAP | 98 | 全部0 | 全部GAP_JUMP | 类型可保存，但不准入；普通移动也因passable=0拒绝 |
| EVERFREE | 86 | 全部1 | 74条EVERFREE，12条NULL | 类型可保存，但全部不准入；不因passable=1开放 |
| RAILWAY | 0 | 无实际记录 | 无实际记录 | 新源码可识别并准入的铁路名，普通票价1金币、1速度 |

385条边的required_item_id均为NULL，没有此次静态拓扑计算遗漏的持有道具条件。全部端点存在于图1，没有悬空端点；13条铁路两端均有STATION标签，包括名字仍为“普通格”的D1/H4/I1，不能按显示名称擅自撤销站点资格。

字段含义必须分开：edge_type用于道路分类，passable为配置中的基础可通行标记，required_ability/required_item_id为额外条件；格子的interaction_tags是地点身份。passable=1不等于当前批次准入，也不保证当前玩家此刻可行动。

依据：[当前准入](D:/ES/src/main/java/com/ariaplume/es/game/engine/EngineAdmission.java:72)、[复制前校验](D:/ES/src/main/java/com/ariaplume/es/game/engine/resource/GameResourceCopies.java:115)、[实际移动](D:/ES/src/main/java/com/ariaplume/es/game/engine/action/EngineMovementActions.java:20)。

### 13条STATION_ROUTE完整记录

以下记录均为map-id=1、passable=1、required_ability=NULL、required_item_id=NULL。专用铁路逻辑双向查找边，必须两端STATION。

| edgeId | 端点一 | 端点二 |
|---:|---|---|
| 200373 | A15（小马谷火车站，100015） | F4（中心城火车站，100086） |
| 200374 | A15（小马谷火车站，100015） | K9（彩虹瀑布，100128） |
| 200375 | F4（中心城火车站，100086） | E8（马哈顿火车站，100080） |
| 200376 | F4（中心城火车站，100086） | G5（巴尔的马，100097） |
| 200377 | E8（马哈顿火车站，100080） | D1（d区普通格，100067） |
| 200378 | E8（马哈顿火车站，100080） | C10（水晶帝国，100063） |
| 200379 | C10（水晶帝国，100063） | L8（云中城，100137） |
| 200380 | C10（水晶帝国，100063） | C1（耗耗斯坦，100054） |
| 200381 | L8（云中城，100137） | K9（彩虹瀑布，100128） |
| 200382 | K9（彩虹瀑布，100128） | J4（苹果鲁萨，100117） |
| 200383 | J4（苹果鲁萨，100117） | I1（i区普通格，100107） |
| 200384 | I1（i区普通格，100107） | H4（h区普通格，100102） |
| 200385 | H4（h区普通格，100102） | G5（巴尔的马，100097） |

## 2. 原系统如何通行，以及新引擎的缺口

### 原专用铁路入口：USE_RAILWAY

本地保留的RailwayGameActionHandler和线上原JAR字节码均使用STATION_ROUTE。执行时核验当前玩家/回合/版本、联网状态、1点速度、当前格和目标格STATION、同一地图及两点间的STATION_ROUTE、动态封锁和金币。默认扣1金币、1速度，再写入位置、版本、到达与费用事件。旧系统另有蛋清免票技能分支；它不意味着当前四个准入初始角色有免票，也不能借本次兼容扩角色或改票价。

旧专用铁路校验没有额外读取passable、required_item_id或required_ability；本次13条全为1/NULL/NULL，所以该差异不影响这些记录的专用铁路判断。但不能因此推广为将来任意关闭铁路都能通行。

依据：[旧铁路处理器](D:/ES/src/main/java/com/ariaplume/es/railway/action/RailwayGameActionHandler.java:222)、[旧可用铁路行动](D:/ES/src/main/java/com/ariaplume/es/railway/action/RailwayAvailableActionProvider.java:34)、[旧免票分支](D:/ES/src/main/java/com/ariaplume/es/character/service/impl/CharacterSkillServiceImpl.java:323)。线上类反汇编见证据目录的RailwayGameActionHandler.deployed.javap.txt、RailwayAvailableActionProvider.deployed.javap.txt。

### 旧普通移动另有类型过滤缺口，不能自动继承为新规则

线上原JAR的MapCellMapper.selectReachableCells仅按邻接和passable=1选目标；MapEdgeMapper.selectBetweenCells不按道路类型过滤。GameMovementServiceImpl和MoveGameActionHandler没有排除STATION_ROUTE；ConditionCheckerImpl仅对EVERFREE能力和required_item_id做附加条件判断。13条铁路均无这些附加条件。

**源码、线上字节码及线上Mapper共同表明：旧普通MOVE_ONE_STEP存在把这些铁路边当普通邻接边走、只扣1速度而不扣铁路金币的路径。** 这是静态分析发现的旧旁路风险，本轮没有发起公网写请求来复现，更没有选择将其作为合法玩法继承。开发应提出普通/铁路模式的明确边界，用户核定该历史行为的性质；不能为了兼容把13条边直接当NORMAL。

相关记录就是上表全部13条；出生区直接涉及200373（A15↔F4）和200374（A15↔K9）。

依据：[旧移动执行](D:/ES/src/main/java/com/ariaplume/es/game/movement/impl/GameMovementServiceImpl.java:85)、[旧条件检查](D:/ES/src/main/java/com/ariaplume/es/rule/condition/impl/ConditionCheckerImpl.java:84)、[旧可移动SQL](D:/ES/src/main/resources/mapper/map/MapCellMapper.xml:43)、[双向查边SQL](D:/ES/src/main/resources/mapper/map/MapEdgeMapper.xml:26)。线上提取的两个Mapper和五个相关类保存在证据目录，未执行旧链或恢复fallback。

### 新引擎不是只缺一个初始化枚举

| 层次 | 当前行为 | 开发必须核对的点 |
|---|---|---|
| 初始化结构校验 | GameResourceCopies.validate只接受NORMAL/GAP/RAILWAY/EVERFREE | STATION_ROUTE目前直接失败；不能仅放宽这一处 |
| 本局资源准入 | EngineAdmission.admitted仅接受NORMAL/RAILWAY | 类型认可、能力开放和副本admitted应分层；GAP/EVERFREE继续关闭 |
| 初始化可达性 | reachable只遍历admitted且passable=1的边 | 必须与实际可执行模式、站点条件和已核定道路一致，不能画出实际走不了的路线 |
| 普通目标查询 | EngineQueries.movable仅列NORMAL | 保持普通移动和铁路模式边界；不要把铁路目标塞进普通MOVE列表造成免票 |
| 普通/铁路执行 | EngineMovementActions.edges按NORMAL/RAILWAY精确匹配 | 兼容名称后，铁路仍核验两端STATION，收费及事务保持原规则 |
| available-actions | 当前只按站点/速度/金币给USE_RAILWAY粗粒度资格 | 核对实际存在合法铁路目标时的可用状态，不能显示可执行却没有合法边 |
| 局内地图响应 | 原edge_type、原passable，另给admitted | 明确原始类型与有效通行能力的关系，防止passable=true被前端当成开放 |
| 公共地图及文案 | /maps/main为公共原图，中文映射只有RAILWAY铁路项 | 原图元数据不等于局内合法目标；新增类型文案不能代替执行适配 |

定位：[可达性](D:/ES/src/main/java/com/ariaplume/es/game/engine/resource/GameResourceCopies.java:219)、[目标查询](D:/ES/src/main/java/com/ariaplume/es/game/engine/EngineQueries.java:255)、[地图响应](D:/ES/src/main/java/com/ariaplume/es/game/engine/EngineQueries.java:261)、[行动资格](D:/ES/src/main/java/com/ariaplume/es/game/engine/EngineQueries.java:161)、[文案映射](D:/ES/src/main/java/com/ariaplume/es/common/localization/ChineseTextMapper.java:208)。

## 3. 出生点当前可达范围与任务地点

出生点：A10市政厅，cellId=100010，START/QUEST_BOARD/CITY_HALL。当前允许边内的19格如下；逐格最短路径及edgeId见map-compatibility-analysis.json的reachableCells[].path。

| 格子 | cellId | 名称 | 从A10最少普通移动步数 |
|---|---:|---|---:|
| A1 | 100001 | a区普通格 | 2 |
| A2 | 100002 | 暮光城堡 | 2 |
| A3 | 100003 | a区普通格 | 2 |
| A4 | 100004 | 甜苹果园 | 2 |
| A5 | 100005 | a区普通格 | 1 |
| A6 | 100006 | 友谊学院 | 1 |
| A7 | 100007 | 云宝家 | 2 |
| A8 | 100008 | a区普通格 | 2 |
| A9 | 100009 | 集市 | 1 |
| A10 | 100010 | 市政厅 | 0 |
| A11 | 100011 | a区普通格 | 1 |
| A12 | 100012 | a区普通格 | 2 |
| A13 | 100013 | 方糖屋 | 2 |
| A14 | 100014 | a区普通格 | 1 |
| A15 | 100015 | 小马谷火车站 | 1 |
| A16 | 100016 | 时装店 | 2 |
| A17 | 100017 | a区普通格 | 2 |
| A18 | 100018 | 小蝶家 | 2 |
| A19 | 100019 | a区普通格 | 2 |

### 24条已准入普通任务逐项检查

以下仅核对必要地点，未替代持有道具、伙伴、费用、属性、时间和事件目标等完成条件。现行manifest仍为24条，不以本表重写准入。

| 任务 | 服务器地点标签／目标 | 当前地点可达性与原因 | 仅铁路类型兼容后的条件拓扑 |
|---|---|---|
| 006 天角蜕变 | ROYAL_CITY：F5 | 当前不可达：铁路类型兼容阻断 | 可达（仍须合法支付与运行验证） |
| 007 点滴生活 | CITY_HALL：A10 | 至少一个合法标签目标可达 | 可达 |
| 010 新生入校 | 无固定地点 | 不按缺标签判不可达；招募入口A6友谊学院可达 | 招募地点依赖可达，业务条件另验 |
| 013 软糖派对 | SUGARCUBE_CORNER：A13 | 至少一个合法标签目标可达 | 可达 |
| 014 萍琪成灾 | CITY_HALL：A10 | 至少一个合法标签目标可达 | 可达 |
| 015 我为票狂 | CANTERLOT_BANQUET_HALL：F3 | 当前不可达：铁路类型兼容阻断 | 可达（仍须合法支付与运行验证） |
| 016 毒玩笑 | ZECORA_HUT：B19 | 当前不可达：B区道路仍属关闭范围 | 仍不可达 |
| 017 暖炉夜 | PONYVILLE_BUILDING：A4、A13、A16、A18 | 至少一个合法标签目标可达 | 可达 |
| 018 共渡难关 | TREE_OF_HARMONY：B22 | 当前不可达：B区道路仍属关闭范围 | 仍不可达 |
| 021 恶作剧惊魂 | RAINBOW_DASH_HOUSE：A7 | 至少一个合法标签目标可达 | 可达 |
| 022 兄弟之夜 | TWILIGHT_CASTLE：A2 | 至少一个合法标签目标可达 | 可达 |
| 023 苹果鲁萨保卫战 | STATION：A15、C1、C10、D1、E8、F4、G5、H4、I1、J4、K9、L8 | 至少一个合法标签目标可达 | 可达 |
| 025 小马之声 | MARKET | MARKET标签不存在；本地PONYVILLE_SHOP对应A9可达，待核定配置差异 | 命名适配不能修复任务配置 |
| 026 夏日节庆典 | CANTERLOT_BANQUET_HALL：F3 | 当前不可达：铁路类型兼容阻断 | 可达（仍须合法支付与运行验证） |
| 038 萍琪保姆 | SUGARCUBE_CORNER：A13 | 至少一个合法标签目标可达 | 可达 |
| 042 魔法研究 | TWILIGHT_CASTLE：A2 | 至少一个合法标签目标可达 | 可达 |
| 045 违心之声 | MANEHATTAN：E7 | 当前不可达：铁路类型兼容阻断 | 可达（仍须合法支付与运行验证） |
| 046 时装周 | MANEHATTAN：E7 | 当前不可达：铁路类型兼容阻断 | 可达（仍须合法支付与运行验证） |
| 047 沼泽热 | ZECORA_HUT：B19 | 当前不可达：B区道路仍属关闭范围 | 仍不可达 |
| 049 蛋糕谜案 | CANTERLOT_TRAIN_STATION：F4 | 当前不可达：铁路类型兼容阻断 | 可达（仍须合法支付与运行验证） |
| 050 天气工厂参观 | WEATHER_FACTORY：L7 | 当前不可达：铁路类型兼容阻断 | 可达（仍须合法支付与运行验证） |
| 051 阴差阳错 | CRYSTAL_CASTLE：C5 | 当前不可达：铁路类型兼容阻断 | 可达（仍须合法支付与运行验证） |
| 052 水晶洗礼 | CRYSTAL_MARKET：C9 | 当前不可达：铁路类型兼容阻断 | 可达（仍须合法支付与运行验证） |
| 066 彩虹瀑布露营 | RAINBOW_FALLS_MARKET：K8 | 当前不可达：铁路类型兼容阻断 | 可达（仍须合法支付与运行验证） |

关键区分：

- 铁路命名兼容涉及的必要地点：F5皇城（006）、F3宴会厅（015/026）、E7马哈顿（045/046）、F4中心城火车站（049）、L7天气工厂（050）、C5水晶城堡（051）、C9水晶集市（052）、K8彩虹瀑布镇（066）。在不经过GAP/EVERFREE的条件拓扑中存在铁路路线。
- 016/047的B19泽可拉小屋、018的B22韵律之树在铁路兼容后仍不可达，属于关闭EVERFREE范围与已准入任务依赖之间的冲突，不能用改铁路名称解决。保持24任务及关闭EVERFREE的约束，开发先查是否存在其他已核定通路；找不到则继续阻塞发布，交用户决定，不自行删任务或开放道路。
- 025服务器要求MARKET，而正式图没有该标签；本地核定模板使用PONYVILLE_SHOP，对应A9。它是独立配置差异，不是普通路不通；不自动把MARKET改名、加标签或调整任务。
- 010没有固定任务地点，不能将NULL误报为缺失地点。023使用泛STATION，已有A15可达；不因任务标题含“苹果鲁萨”就强制它必须去J4。049则明确要求CANTERLOT_TRAIN_STATION，A15泛车站不能替代。

## 4. 关闭道路与语义不明确记录

GAP的98条边均passable=0、required_ability=GAP_JUMP，当前普通移动拒绝且manifest关闭GAP。本次不设计跨缝技能，不把passable改1，不将GAP转NORMAL。

EVERFREE的86条边虽然passable=1，但当前批次全部admitted=false。旧普通移动对74条required_ability=EVERFREE的边检查通行免疫；12条NULL边不触发该能力检查。不能由“旧检查不拦”推导为用户已批准新批次开放这些森林边。

### 12条EVERFREE但能力字段为空的记录

这些记录实际均连接A区与B区无尽之森格。类型要求与能力字段的关系需要用户核定，开发不得自行将其解释为普通入口、免费森林通行或数据填写错误。字段均为passable=1、required_ability=NULL、required_item_id=NULL。

| edgeId | 端点一 | 端点二 |
|---:|---|---|
| 200022 | A8（a区普通格，100008） | B1（无尽之森，100020） |
| 200033 | A12（a区普通格，100012） | B2（无尽之森，100021） |
| 200039 | A13（方糖屋，100013） | B4（无尽之森，100023） |
| 200046 | A16（时装店，100016） | B2（无尽之森，100021） |
| 200047 | A16（时装店，100016） | B5（无尽之森，100024） |
| 200058 | A17（a区普通格，100017） | B9（无尽之森，100028） |
| 200059 | A17（a区普通格，100017） | B10（无尽之森，100029） |
| 200061 | A18（小蝶家，100018） | B10（无尽之森，100029） |
| 200062 | A18（小蝶家，100018） | B11（无尽之森，100030） |
| 200063 | A19（a区普通格，100019） | B5（无尽之森，100024） |
| 200064 | A19（a区普通格，100019） | B11（无尽之森，100030） |
| 200065 | A19（a区普通格，100019） | B12（无尽之森，100031） |

全部98条GAP、86条EVERFREE以及其他边的原始字段、端点名称和ID均在map-compatibility-analysis.json的allEdgeRecords，不省略异常记录。当前19格与外部区域的边界共32条：16条GAP、14条EVERFREE、2条STATION_ROUTE；不能为扩大可达范围而把前30条当作类型兼容补丁放开。

## 5. 给开发会话的工作输入与验收门槛

本文件请求开发先提出兼容方案，本会话未选择具体实现或修改源码。优先审查道路类型识别/归一、准入、按模式的合法边判定是否可共用同一规则来源；原始地图类型是否保留、接口是否需要明确铁路目标，应在方案中说明，不通过修改正式地图掩盖源码差异。

方案及后续实现至少验证：

1. 使用本轮正式图只读快照的原138格/385边，在隔离库初始化；13条既有铁路的识别与双向站点条件一致，GAP/EVERFREE仍不准入。不是使用900001验收图冒充正式图。
2. 对每一格和每条边检查初始化可达判定、普通movable-cells、普通/铁路实际提交、地图admitted与原passable及available-actions的对应关系。已确认类型的原RAILWAY隔离夹具和旧批次快照仍须兼容，不重建旧局。
3. 普通MOVE不能意外走铁路免票；USE_RAILWAY默认仍扣1速度+1金币。非站点、无边、资源不足、非合法阶段、待判定/FIFO阻塞等拒绝时不改变位置、资源、版本、任务事实或幂等账本。不能“只让初始化通过”。
4. 覆盖A15→F4、A15→K9，以及跨区到达C9、F4、L7的合法任务/商店/工作路线；使用正式地点标签。未核定的025配置与B区任务冲突不得静默修正，明确记录并阻塞相应验收。
5. 保留requestId原响应重放、事务、状态版本、权威到达事件、任务属性快照、心跳及重连。不得利用旧运行链fallback绕过新边界。
6. 兼容实现和必要任务路线实际通过H2、隔离MySQL/InnoDB及真实HTTP验证后，使用Wrapper/JDK17重新打包，产生新的JAR SHA-256。本轮旧候选只作历史构建，不能直接认为可发布。
7. 更新前另核定旧运行对局2/3和停写窗口、累计迁移与最终备份；更新后再做公网业务验收。不得先发布再补地图路线证据。

## 6. 服务器、备份和迁移状态

- 服务器JAR仍为`/opt/equestria-star/app/ES-0.0.1-SNAPSHOT.jar`；SHA-256仍为`95d99efe5e4659583bc2a51d5d334918c2cf2060e930baecf284028f6805fc64`。后端容器es-backend，Compose app服务，端口8080；本轮没有替换或重启。
- 备份目录仍为`/opt/equestria-star/backups/core9-preflight-20261030T044550Z`。本轮重新逐项核验原JAR、application-prod.yml、docker-compose.yml、.env、两容器private inspect、数据库SQL及gzip，共8项全部SHA-256匹配。备份及秘密未清理或公开。
- 原备份为在线一致性预检备份，不是发布停写后的最终备份；恢复导入演练未执行。本轮未回退、未恢复导入。
- 本会话已执行数据库迁移清单为空。只读复核schema_version仍为V20260928_01；game_copy_*、game_engine_state、game_player_connection、game_request_dedup均未出现。累计缺失项保留于前轮server-migration-audit.json，不能盲目重跑已存在的房间/选角结构。
- 运行中旧对局仍有2、3，仍需核定恢复与切换方式。本轮未终止、清理或解除房间关联。
- 外部es.engine.map-id还须核定；服务器只有正式图1，新初始化默认900001，不能自动导入测试图解决。
- 前轮CORE_9候选JAR及所有验收日志、撤销记录保留；本轮没有重新打包或宣称更新后公网通过。

## 7. 证据文件与复算

- [本轮只读快照](D:/ES/target/verification-map-compatibility-20261030/server-readonly-snapshot.json)：实际地图、已开放任务地点字段、版本、旧局和备份核验；不含凭据。
- [逐格路径、24任务、385边及异常记录](D:/ES/target/verification-map-compatibility-20261030/map-compatibility-analysis.json)。
- [只读复算脚本](D:/ES/target/verification-map-compatibility-20261030/analyze_map.py)：`python target/verification-map-compatibility-20261030/analyze_map.py`，仅读已保存快照并写本证据目录，不连库、不执行迁移。
- 线上旧JAR的五个类及两个Mapper只读提取/反汇编均在`target/verification-map-compatibility-20261030`，用于核对实际部署行为。
- [前轮恢复、验证及部署准备报告](D:/ES/target/verification-core9-deploy-20261030/CORE_9恢复验收与部署准备报告.md)。

本轮未改业务源码、SQL、地图或既有测试；只增加本交接及本轮证据，并在前端交接追加当前暂停状态链接。未运行会写运行库的测试或公网动作。

需要用户决策的点：旧普通移动穿过铁路边是否认定为历史旁路缺陷；上述12条森林入口空能力字段的规则语义；保留24任务且不开放EVERFREE时B区必要任务路线冲突；025地点配置差异。开发提出方案后再逐项核定，本轮不自行决定。
