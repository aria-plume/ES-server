# EVENT_V2 地图恢复旧公共模式

> 2026-11-03：地图仍沿用本文的公共读取/配置不改模式，但普通铁路免费及EVERFREE免疫门槛已被本地[移动v2](EVENT_V2铁路与森林移动交付说明.md)替代；专用铁路固定逐站1金币+1行动值，MAZE出发准备方向骰。本地候选尚未部署，本文2026-10-31的移动/验收记录保留为历史证据，不作为新规则接口样例。

2026-10-31。开发与隔离验证交付，不是部署完成证明。需要用户决策的点：本轮未发现。

## 1. 根因与最终边界

未完成实验停止复制 CELL/EDGE，却保留 `game_cell_runtime -> game_copy_cell` 外键；正式默认初始化因此失败。与此同时查询、移动和资源复制仍按 `CORE_10_PUBLIC_MAP/mapCompatibility` 切换地图来源，并存在第二套地图校验，不能作为已验收发布版本。

本次撤回实验批次与地图能力标记，默认批次回到 `CORE_9_PUBLIC_SHOP`，默认地图1。`es.engine.map-id/es.engine.batch` 保留为显式隔离夹具与已支持批次选择，不控制道路能否识别。未知批次包括未验收CORE_10明确拒绝；迁移发现CORE_10记录即停止人工审核，不静默转换或删除。

地图是公共静态数据，以 `game_session.map_config_id` 限定。所有受支持批次查询公共地图，新局不写 CELL/EDGE 副本；旧地图副本保留，但不再作为权威来源。其他资源依旧从本局副本读取，不补卡、不重建旧manifest/牌序、不改历史幂等响应。公共表变化对使用该地图的两局都可见，这是恢复旧模式的明确语义，不再承诺地图模板隔离。

玩家位置、格子调查余量、动态封锁、个人回合、任务资格仍在本局运行表，不变成全局共享。

## 2. 调用链与唯一写入

| 职责 | 最终调用链 |
|---|---|
| 公共/局内地图 | MapController → EngineQueries（局内成员鉴权、运行状态展示）→ MapServiceImpl → 既有 MapCellMapper/MapEdgeMapper；公共/maps/main直接走MapService |
| 资源访问 | EngineStore 对 CELL/EDGE 调用旧Mapper并核验同图；其他ResourceKind仍读game_copy_* |
| 开局 | 房间锁/选角 → EngineInitializer事务 → GameResourceCopies仅复制非地图资源 → EngineDecks实卡/公共货架/任务板/每局格子运行状态 → EnginePhases四阶段与连接宽限 |
| 普通目标 | EngineQueries/EngineMovementActions → EngineMapRules薄适配 → GameMovementServiceImpl原getMovableCells查询/动态封锁；能力回调由本局副本提供 |
| 通行条件 | ConditionCheckerImpl与新适配共用MapEdgeConditions，保留旧EVERFREE/持牌判断 |
| 执行移动 | GameServiceImpl → EngineGameFacade对局锁、幂等、唯一版本 → EngineMovementActions → EngineFacts唯一扣费/位置/ARRIVE_CELL → 原FIFO事实消费/任务响应/阶段 |
| 距离 | 原MapDistanceServiceImpl，公共图、无向等权、基础通行标记，不变成玩家实际行动距离 |

MapService不再注入EngineQueries，避免MapService与EngineQueries互调循环。新增重复MapDataValidator已撤除，完整性校验复用原MapService：坐标、格号、数量、端点、自连接与重复边。不增加道路类型白名单。

没有调用旧moveOneStep执行写入，也不接回旧Move/Railway处理器、QuestTriggerService或即时声望胜利链。普通移动和铁路的版本均由Facade单独持有，一次移动只有一次位置变化、一次到达事实。014通过该事实按受影响玩家处理真实离开，END计数及普通胜利时机保持原新引擎行为。

## 3. 恢复的旧行为

- 普通移动：无向邻接、passable=1，不限制edge_type。符合旧条件的STATION_ROUTE普通移动只扣1速度、不扣金币。
- EVERFREE能力要求按旧trim/大小写判断检查有效免疫；空值和其他能力值不被赋予新含义。
- required_item_id检查HAND/EQUIPPED持有，不消耗通行道具；目标动态封锁保留来源玩家豁免。
- GAP的passable=0仍拒绝普通移动；完整返回特殊边不是开放跨缝、传送或其他新能力。
- 专用USE_RAILWAY只认原STATION_ROUTE，两端同图STATION、速度与金币/免票及目标封锁。与旧入口一样，不额外加普通移动的passable/能力/道具条件。
- 免票次数按原历史使用次数计数，本局角色配置仍用副本；能力来源未开放时不扩卡。失败、原地和原请求重放不能伪造到达或支出。
- 不承诺当前有限卡池能到达所有正式任务地点；不因路线受限改公共配置、删任务或开放未准入效果。

在本次已核验隔离MySQL的正式图上，按原基础通行、允许使用已准入通行道具及专用铁路、但无EVERFREE免疫的静态拓扑推导，可达113/138格；这不是每回合实际行动距离或任意时刻都付得起费用的保证。任务016「毒玩笑」/047「沼泽热」所需ZECORA_HUT，018「共渡难关」所需TREE_OF_HARMONY在该范围外。原免疫条件仍在，准入伙伴没有提供该能力，不因恢复地图而开放泽科拉或删掉任务。推导证据：`target/map-restore-route-dependencies.json`，不是运行库查询或三张任务已完成的声明。

## 4. 结构迁移与保护边界

新增四份脚本位于src/main/resources/db：

1. `event_v2_public_map_preflight.sql`：只读核对库身份、列/主外键、悬空及跨图数据、实验批次、地图统计。
2. `event_v2_public_map.sql`：守卫程序校验真实旧结构与数据；单次ALTER只替换运行表外键。
3. `event_v2_public_map_verify.sql`：只读核验新约束、同图归属及新旧副本数量。
4. `event_v2_public_map_rollback.sql`：守卫回退；任何运行格子缺少原副本映射时拒绝，禁止补造副本或清历史绕过。

保留原三列与主键 `(game_id,cell_id)`；删除 `fk_cell_runtime_copy`，改为 `fk_cell_runtime_game(game_id)->game_session(id)` 和 `fk_cell_runtime_public_cell(cell_id)->map_cell(id)`，均RESTRICT。同图归属由开局/访问/移动应用层校验，并由预检/核验报告历史异常；不新增map_id列或伪造副本。

迁移不更新任何配置或运行数据，不关闭外键，不DROP公共表，不修改地图、标签、道路、QR或卡牌。MySQL DDL自动提交：必须先备份、停写、确认结构，再运行守卫增量；出错不得继续猜测修复。失败留下过程定义时应由运维审核后只清理该过程定义，再重试；不是可无条件重复执行的脚本。

累计结构顺序：既有房间/选角及事件框架、074两列历史结构（不开放074）→game_engine_v2.sql→core1_connection_leases.sql→event_v2_active_dice.sql→event_v2_multi_objectives.sql→event_v2_quest014_stay.sql→event_v2_deck_lifecycle.sql→event_v2_public_shop.sql→本次public_map。按服务器实际结构逐项核对，不能整份重跑初始化或重导公共模板。旧game_copy_cell/edge结构继续保留。

回退需同时回退应用并停写。若新公共地图局已经留下无副本运行状态，保护脚本拒绝，优先保留兼容结构；不能删除历史或恢复假副本。5份既有回退脚本只撤回CORE_10实验保护条目，CORE_4～9各自所依赖的投骰/多目标/014/牌堆/货架保护不变。

旧程序若仍依赖地图副本，也不能仅回退JAR后继续这些新局。保留本次程序/结构，或另行提交经用户批准的数据处置方案；本次没有任何此类处置授权。

## 5. 前端契约

不新增HTTP路径，不改移动请求字段或统一Result。局内地图与格子详情须为成员，同图限制不变。

```http
GET /api/v1/games/{gameId}/map
GET /api/v1/games/{gameId}/players/{playerId}/movable-cells
GET /api/v1/games/{gameId}/cells/{cellId}
Authorization: Bearer <accessToken>
```

行动仍为POST /api/v1/games/{gameId}/actions：

```json
{"requestId":"每次新操作的新ID","playerId":1,"stateVersion":30,"actionType":"MOVE_ONE_STEP","payload":{"targetCellId":100057}}
```

专用铁路改actionType为USE_RAILWAY，其他相同。实例/格子/版本不能写死，以上是字段示意；真实本轮响应见第6节证据文件。原请求重试必须保持原ID与原body；刷新后新行动使用最新版本和新ID。

地图保留cellCode、中文显示字段、整数q/r、所有原始edgeType/requiredAbility/passable。admitted保留兼容可空字段，但不再表达道路准入，前端不得据此删路；实际可行动目标看服务端。调查余量等按局读取，不在GET补状态或初始化地图。任务板、公共货架/实际访问地点、资源整理白名单、物理投骰/重投、心跳、奖励FIFO、结束回合和重连契约保持。不需要CORE_10前端分支，不修改Godot源码。

本轮隔离MySQL正式图HTTP的真实节选（不是客户端可写死的身份）：玩家6从A15到F4普通移动，6金币不变，速度2→1，版本30→31；专用铁路反向回A15，金币6→5、速度1→0，版本31→32。

```json
{"code":1,"msg":"success","errorCode":null,"data":{"actionType":"MOVE_ONE_STEP","oldStateVersion":30,"newStateVersion":31,"movement":{"fromCellId":100015,"fromCellCode":"A15","actualTargetCellId":100086,"actualTargetCellCode":"F4","costSpeed":1,"remainingSpeed":1},"playerViewState":{"players":[{"playerId":6,"coins":6,"currentSpeedPoints":1}]}}}
```

```json
{"code":1,"msg":"success","errorCode":null,"data":{"actionType":"USE_RAILWAY","oldStateVersion":31,"newStateVersion":32,"movement":{"fromCellId":100086,"fromCellCode":"F4","actualTargetCellId":100015,"actualTargetCellCode":"A15","costSpeed":1,"remainingSpeed":0},"playerViewState":{"players":[{"playerId":6,"coins":5,"currentSpeedPoints":0}]}}}
```

完整回执为`target/verification-map-restore/http-mysql.json`。同版本的真实事件保存在`target/map-restore-railway-events.json`：普通移动只有SPEED_SPENT(-1)、ARRIVE_CELL；专用铁路为SPEED_SPENT(-1)、COINS_SPENT(-1)、ARRIVE_CELL。每组共享原operationId，顺序分别1～2/1～3，没有重复到达或普通移动车费。

## 修改文件定位

逐文件清单：`target/map-restore-changed-files.json`，以本轮修改前`target/map-restore-start-20261031.zip`为比较基准，不以不可用Git判断归属。

最终43个文件：9新增、33局部修改、1撤除（仅未验收的新MapDataValidator）。已核验全部文件UTF-8且原UTF-8 BOM状态未变，公共配置/种子文件变更为0，源码逐文件SHA与最终JAR对应清单一致。

- 撤回：CORE_10/mapCompatibility来源分支、新道路准入分支、重复MapDataValidator；未删除旧地图/旧移动/旧铁路实现。
- 调整Java：EngineAdmission、EngineInitializer、EngineStore、EngineQueries、EngineMovementActions、GameResourceCopies、EngineMapRules；MapController/MapService/MapServiceImpl；GameMovementService及实现；ConditionCheckerImpl。EngineFacts仅纠正历史地点注释。
- 新增共享旧条件入口：rule/condition/MapEdgeConditions。旧条件主体原样提取，数据源回调分开，不建立平行地图引擎。
- 新增4份public_map脚本；整理5份既有保护回退脚本的实验批次条目。不改game_engine_v2原始建表或公共种子，按累计增量安装。
- 测试：新增公共地图HTTP/独立进程及MySQL迁移测试；扩展公共地图集成；调整Core/014/049/052/PublicShop/TestDatabase/整局HTTP机器人的旧地图副本假设。机器人现在用服务端movable-cells核对下一步，不用admitted删道路。
- 文档：两份API、前端迁移/联调交接、覆盖矩阵、进度及本文。
- 保留本轮之前的ChineseTextMapper道路文案、POM隔离测试属性及其他既有架构修改；未整包恢复备份。

## 6. 验证记录与构建

验证仅使用显式隔离H2与127.0.0.1:33317、target目录的MySQL/InnoDB 8.0.46；不回退application运行库。

开始前完整基线：785项，1断言失败、19错误、21跳过。1失败为原ItemSpecialEffectCoverageTest的三个真实缺口：SOMBRA_CRYSTAL_HEART、STORYBOOK_AFTER_QUEST_MAGIC_REVEAL、WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE；9错误是地图副本外键，其余10为本机IPv6/回环连接启动错误。报告见target/verification-map-restore-baseline.log及map-restore-baseline-reports。最终验证显式使用IPv4及短临时目录参数，不删除断言或添加占位处理器。

新增测试覆盖正式138格/385边、13铁路/98GAP/关键坐标、两局共享读取与独立运行状态、同图拒绝、同配置旧新移动目标等价、普通与专用铁路、真实资源/版本/事件唯一、并发重放及后续事件失败回滚。MySQL迁移测试实际执行增量/保护回退/约束异常与跨图异常；HTTP从注册、选角、任务接取、打工、移动到052购买完成，包含心跳与恢复。MySQL HTTP独立JVM不传map-id或batch覆盖，验证真实生产默认路径；H2 HTTP为显式正式图配置下的上下文重启，不冒称独立进程。

本次最终结果（均为本轮执行，不引用历史通过报告）：

| 验证 | 实际结果 | 证据 |
|---|---|---|
| 完整H2/单元回归 | 795项：769通过、25条件跳过、1既有失败、0错误 | target/verification-map-restore-full-h2.log、map-restore-final-h2-reports |
| MySQL/InnoDB专项 | 309/309通过，含15正式地图、4真实DDL/保护回退及正式默认配置HTTP | target/verification-map-restore-mysql.log |
| MySQL其他HTTP回归 | 心跳、牌堆、公共商店、014共4项通过；整局机器人适配后单独重跑1项通过 | target/verification-map-restore-http-regression-mysql.log、verification-map-restore-game-http-mysql.log |
| MySQL去重汇总 | 共314项全部通过；没有称为全项目MySQL全量 | target/map-restore-mysql-evidence.json |
| 正式图HTTP | 最新H2 381请求/4心跳；MySQL 373请求/6心跳/2独立JVM启动，注册到052完成、铁路、货架和会话恢复均通过 | target/verification-map-restore/http-h2.json、http-mysql.json |
| 整局HTTP | MySQL首局3→同房新局4，1181请求；真实声望胜利、WAITING复用通过。H2最终全量中也通过 | target/verification-map-restore-game-http-mysql.log、全量H2日志 |
| 编译与打包 | 构建成功；在已执行完整测试后用skipTests打包，不把跳测打包当测试通过 | target/verification-map-restore-package.log |

完整基线与最终失败测试集合经过XML核对，最终没有新增失败；基线9项外键错误、10项本机回环启动错误在最终全部消失。三个既有道具处理器缺口仍由原断言真实报错，未删断言、未新增空处理器。因此Maven完整test退出码仍为1，不宣称全量全绿。

开发过程的新增失败包括旧夹具仍写地图副本、机器人按admitted删道路、故障CHECK误拦出生事件及隔离引导库未建立；均修正后复验，不将它们冒称既有失败。MySQL309专项之后仅做未用方法/导入清理、注释及HTTP机器人适配；随后5个MySQL HTTP和最终完整H2/单元验证当前源码。最终逐报告和构建核对为`target/map-restore-verification-result.json`。

整局胜利/房间复用HTTP用既有独立测试图900001；正式图1的HTTP验证移动、铁路、052与重启，不把这两者混称完整正式地图20声望整局。兼容行为比较则明确使用同一张正式地图、同一位置/资源/能力/动态状态，138个位置逐一对照旧查询与恢复路径。其他038/042/049/014/052的累计、物品、部分目标、奖励、FIFO、放弃、END和回滚分支已由本轮H2/MySQL服务测试覆盖。

公共配置只读证据包括构建/查询/移动/结束前后按内容比较全部模板，不仅比数量；只有独立测试夹具的目标条件测试临时修改本隔离库模板并恢复。正式地图和公共配置SQL、application配置不改，实际逐文件校验将写入交付证据。

未验证生产数据库、生产HTTP、Godot、多实例或所有未开放路线/卡牌；免票来源角色未准入，保留旧计数代码但没有通过HTTP获取该能力验证。025线上MARKET与本地PONYVILLE_SHOP的历史差异不在本次改写；若运维前置检查确认不同，需要另行由用户决定，不添加别名掩盖。

## 构建身份与命令

- 候选包：`D:\ES\target\verification-map-restore\ES-CORE_9-public-map-20261031.jar`，与标准target/ES-0.0.1-SNAPSHOT.jar相同。
- SHA-256：`c104084cae9bda9393ff105d6f9e7d6220de142690499795cd2e45b557f8366b`。
- 源码标识：`6b695dffab9ea27025b04bb33de73d87ef3fdc5e0d535620c964e11b99c22eef`，对src全树与pom.xml按相对路径及文件SHA排序生成；详细算法/逐文件哈希为target/map-restore-source-manifest.json。Git不可用，未捏造commit ID。
- Wrapper Maven 3.9.15、JDK 17.0.12；本轮构建时间2026-10-31 09:26（北京时间），最终批次CORE_9_PUBLIC_SHOP。
- JAR核验：无已撤除MapDataValidator.class，EngineAdmission字节码无CORE_10实验批次，4份地图迁移相关脚本均包含在包内。包含SQL不等于包含数据库，更不等于脚本已执行。

PowerShell在D:\ES，先UTF-8输出、JAVA_HOME指向JDK17；本地测试必须保持POM安全隔离数据源与显式测试配置。示例命令：

```powershell
$env:JAVA_HOME='D:\developTools\jdk\jdk17'
$env:MAVEN_OPTS='-Dfile.encoding=UTF-8'
$env:ES_ENGINE_V2_MYSQL_URL=''
.\mvnw.cmd -B '-DargLine=-Dfile.encoding=UTF-8 -Djava.net.preferIPv4Stack=true -Djdk.net.unixdomain.tmpdir=D:/ES/target' test
# 上一命令保留已知覆盖失败，不能改成绿色声明；另执行构建生成候选包。
.\mvnw.cmd -B '-DskipTests' package
```

MySQL专项需先启动并核验隔离实例身份，显式设置`ES_ENGINE_V2_MYSQL_URL`为白名单127.0.0.1:33317/es_engine_isolated_*，引导隔离库须存在；测试再建立独立UUID库。禁止把地址改成运行库，禁止为省事读取默认application数据源。

## 7. 运维业务冒烟与禁止事项

通过全部专项后才可生成候选JAR和SHA，保留全量基线失败的说明，不作为无条件发布许可。运维须备份、核对累计迁移与外部map-id；不得导入900001隔离测试图，不得使用旧CORE_10包。

外部配置必须核对`spring.sql.init.mode=never`（禁止旧初始化覆盖）、正式`es.engine.map-id=1`或使用该默认值；`es.engine.batch`默认CORE_9，不再用于地图来源判断，不配置CORE_10。POM中的900001只属于隔离测试，不能当成生产默认；本次MySQL独立HTTP子进程未传地图/批次覆盖已验证真正默认路径。

冒烟顺序：注册两人→同房准备/选角到期自动开局→确认EVENT_V2/CORE_9/mapId=1、无新CELL/EDGE副本且其他资源副本/任务板/唯一货架正常→查询完整正式图与合法目标→普通铁路移动只扣1速度、专用铁路按实际费用→原请求重试不再扣费→普通购买/任务/待领奖励及END继续轮转→停止心跳后按原协议恢复→正常胜利回WAITING并同房再开。不能用health成功替代业务验收。具体路线受原通行条件限制。

本会话未操作运行库、未清理数据、未执行运行库迁移、未部署或推送。结束后停止扩展；需要用户决策的点：本轮未发现。

验收结束：本轮HTTP上下文/子进程均已正常关闭，自建33317隔离MySQL已核验PID/数据目录后正常关闭（shutdown complete）；没有删除隔离库或数据文件，也没有关闭用户运行的工程或其他数据库服务。
