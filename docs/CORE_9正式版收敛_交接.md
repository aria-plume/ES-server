# CORE_9 正式版收敛交接

2026-12-07后续已确认小批次：[八种道具接入](CORE_9八种道具接入_接口交接.md)，本地新局道具名单由历史五种扩为十三种/二十六张，其他正式范围不变；既有局副本、牌池及本文件历史验收不改写，未部署或打包。

2026-12-06仅现有卡勘误，非扩卡或新清理：[017/018/021/022/1018专项](CORE_9现有卡勘误_接口交接.md)。正式白名单不变，不修改本文件先前清除材料或部署候选。

后续四项验收修正见 [最新修正记录](CORE_9正式版清理_四项修正验收.md)：预检不再引用 game_session.room_id；必保表摘要覆盖实际全部列；大麦既有苹果家族效果的副本标记恢复；删除关闭大公主的开局硬依赖。新候选和 SQL 以该记录为准，旧记录保留历史身份，未通知运维执行。

## 状态与范围

2026-12-05，本地开发及隔离验收批次。未部署、未推送、未修改 Godot，未访问服务器或共享运行库。验收统计以后续本批验收记录为准，不引用旧版本测试作为本批通过证据。

上一轮基线见 [历史验收记录](CORE_9正式版收敛_验收记录.md)：H2 617 项无失败、37 跳过；MySQL 617 项 1 次建连超时，专项重跑通过但原全量未改记全绿。本轮四项修正的 H2 622 项、MySQL 623 项及 40 项专项均完成，结果以页首最新修正记录为准；不覆盖旧日志。

源码保存点由用户独立核验：私有仓库 `aria-plume/ES-server`，分支 `backup/pre-cleanup-core9-20261205`，提交 `c99955dbcab666be0743a97d6b9aa8d413bcc28c`。本批不改变该分支，不推 main，不将脱敏 application.yml 覆盖回原工程。

只支持 `EVENT_V2 / CORE_9_PUBLIC_SHOP`。CORE_1～8 和未知批次返回 `GAME_ENGINE_INCOMPATIBLE`，不迁移、不补卡、不重建、不静默升级。保留 CORE_9 内 CLIENT_DICE_V1 的原 /roll 契约及 SERVER_DICE_V1 的 draw/confirm；停用批次不等于撤销正式客户端协议。

## 独立正式白名单

- 初始角色：INITIAL_HONG_FANG、INITIAL_EQUATIONS、INITIAL_YE_LING、INITIAL_DAN_QING。
- 伙伴：PRINCESS_LUNA、BIG_MAC、SWEETIE_BELLE、LYRA、CHEESE_SANDWICH、SCOOTALOO。
- 道具：1003 苹果、1005 花束、1013 魔法书、1017 药剂、1018 蹄铁。各 2 张，共 10 张实卡。
- 任务：006、007、010、013、014、015、016、017、018、021、022、023、025、026、038、042、045、046、047、049、050、051、052、066，均为 OFFICIAL_QUEST_ 前缀。
- 各角色、任务、伙伴实卡及道具数量、目标、费用、奖励、招募条件和正式被动不变。任务集合直接声明，不依赖旧批次累加。
- 四类牌堆的公共领域基础及 TREASURE 的守恒/牌序结构保留；宝藏运行准入、调查和奖励兑现实现不开放。公共模板及关闭依赖牌面保留，不以删模板配合删实现。
- 未开放羁绊保持关闭。大麦已实现的苹果家族打工加成虽在配置中归类 BOND，仍保留执行及真实展示；不能按 BOND 类型一律禁用。保留伙伴来源配置与原牌面，移除无法在正式伙伴集合中执行的露娜/大公主羁绊实现及可执行注册；未修改普通被动、甜贝儿重投和招募条件。

## 入口和依赖

GameServiceImpl、PendingCheckServiceImpl、RoomGameAutoStartServiceImpl 只委托正式引擎，不再构造旧行动处理器、旧开局、旧任务结算或旧技能图。RoomServiceImpl 房主中止仍按对局再房间加锁，直接使用 EngineSettlement，不补跑 END。

地图继续使用公共 map_cell/map_edge，铁路逐站付费、MAZE 出发方向骰及 014 实际离开清零不变。动态封锁读取从旧 Boss 服务中提取为 MapCellBlockService，沿用 SOMBRA_STORM_BLOCK_CELL 的目标/来源豁免语义，只读，不提供封锁技能。

PlayerQuestViews 仅负责原有 DTO 纯转换，不依赖旧任务查询器；正式目标展示仍来自 EngineQuests。FormalAdmissionServiceImpl 使用与真实开局相同的只读配置校验，不再借未开放处理器列表宣称支持。关闭模板仍显示 BLOCKED；公共配置未删除。

保留账号认证、房间复用、30 秒选角、公共地图查询、行动/判定日志、心跳与连接版本、FIFO、牌堆、独立遣散、任务提交和公共同步。公共记录与业务仍同事务，原 requestId 的路径/完整请求指纹及首次响应重放不变。没有 SSE 或逐事件整局快照。

## 测试调整原则

删除只调用旧实现、旧批次兼容或关闭玩法的测试及专属夹具；混合测试保留 CORE_9 断言、历史响应重放、地图/牌堆/投骰/伙伴/任务与结构保护。

ItemSpecialEffectCoverageTest 没有被整类删掉，也没有加空处理器。原来“所有公共模板均应有运行处理器”不适用于本次正式白名单，改为真实开局配置校验覆盖五种正式道具，并断言未准入模板保留、不能成为运行处理器。三个缺失效果仍未实现，不能写成修复：
SOMBRA_CRYSTAL_HEART、STORYBOOK_AFTER_QUEST_MAGIC_REVEAL、WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE。

历史迁移 SQL 保持原样；其结构/保护回退测试仍可构造明确的历史元数据夹具，但不会调用旧批次运行准入或业务实现。原始基线保存于 target/core9-only-20261205/baseline-full-h2.log：957 项、3 失败、28 跳过。

## 数据清除材料

新增四个独立脚本，不自动在启动执行，不属于结构迁移：

1. [只读预检](../src/main/resources/db/core9_runtime_cleanup_preflight.sql)
2. [受保护清除](../src/main/resources/db/core9_runtime_cleanup.sql)
3. [只读事后核验](../src/main/resources/db/core9_runtime_cleanup_postcheck.sql)
4. [未提交事务回滚](../src/main/resources/db/core9_runtime_cleanup_rollback.sql)

当前核验结构有 82 张业务基础表；这只是本次隔离结构证据，不是对未来库表数的永恒断言。执行脚本逐项验证已审核表，发现未知表即停止。可选认证和版本表只读生成摘要并保护，不删除。

保护 16 张表：`app_user`、`boss_config`、`character_config`、`investigation_card_config`、`investigation_config`、`item_config`、`map_cell`、`map_edge`、`partner_attribute`、`partner_config`、`partner_recruit_condition`、`partner_skill`、`quest_config`、`quest_event_objective_config`、`quest_point_config`、`work_config`。其中包括全部 app_user 账号，不写死当前账号数量；所有公共配置、未开放卡牌和正式地图内容均受逐行 SHA-256 摘要保护。可选 activation_code、activation_session、flyway_schema_history、schema_version、schema_migration_history、databasechangelog、databasechangeloglock 也只保护，不删除。

清除前须由运维确认：已停应用及其他写入者，目标身份正确，**当前全部现存房间和对局均是本次授权清除的测试数据**。本脚本不从用户名、房间名或表前缀猜“测试”身份。若库内混有真实对局，不得设置全量测试确认变量，停止回交具体范围，不执行本脚本。

需显式设置目标 database、server_uuid、port、停写确认、全量测试数据确认及 commit 选择；未设置即门禁失败。不输出密码、Token 或账号原始密码哈希。脚本只保存临时不可逆摘要，不制作数据库备份或转储。

66 张运行表及明确归属：

| 清除表 | 归属依据 |
| --- | --- |
| `quest_event_consumption` | 先锁定 player_quest.id，再按 player_quest_id |
| `player_quest_objective_progress` | 先锁定 player_quest.id，再按 player_quest_id |
| `player_quest_check_progress` | 目标 game_id |
| `game_action_log` | 目标 game_id |
| `game_boss_pending_effect` | 目标 game_id |
| `game_boss_progress_marker` | 先锁定 game_boss.id，再按 game_boss_id |
| `game_boss_runtime_counter` | 目标 game_id |
| `game_boss_runtime_marker` | 目标 game_id |
| `game_cell_runtime` | 目标 game_id |
| `game_check_log` | 目标 game_id |
| `game_copy_boss` | 目标 game_id |
| `game_copy_cell` | 目标 game_id |
| `game_copy_character` | 目标 game_id |
| `game_copy_edge` | 目标 game_id |
| `game_copy_investigation` | 目标 game_id |
| `game_copy_item` | 目标 game_id |
| `game_copy_partner_attribute` | 目标 game_id |
| `game_copy_partner_recruit` | 目标 game_id |
| `game_copy_partner_skill` | 目标 game_id |
| `game_copy_quest_objective` | 目标 game_id |
| `game_copy_quest_point` | 目标 game_id |
| `game_copy_treasure` | 目标 game_id |
| `game_copy_work` | 目标 game_id |
| `game_effect_definition` | 目标 game_id |
| `game_engine_state` | 目标 game_id |
| `game_event_log` | 目标 game_id |
| `game_extra_turn_qualification` | 目标 game_id |
| `game_final_result` | 目标 game_id |
| `game_investigation_card` | 目标 game_id |
| `game_item_card` | 目标 game_id |
| `game_map_effect_state` | 目标 game_id |
| `game_partner_activation` | 目标 game_id |
| `game_partner_card` | 目标 game_id |
| `game_pending_reward` | 目标 game_id |
| `game_phase_execution` | 目标 game_id |
| `game_player_connection` | 目标 game_id |
| `game_player_turn_bonus` | 目标 game_id |
| `game_public_operation` | 目标 game_id |
| `game_public_state` | 目标 game_id |
| `game_quest_deck` | 目标 game_id |
| `game_quest_discard` | 目标 game_id |
| `game_quest_runtime` | 目标 game_id |
| `game_request_dedup` | 目标 game_id |
| `game_runtime_effect` | 目标 game_id |
| `partner_bond_trigger_log` | 目标 game_id |
| `pending_game_check` | 目标 game_id |
| `pending_turn_start_effect` | 目标 game_id |
| `player_effect_state` | 目标 game_id |
| `player_item` | 目标 game_id |
| `player_item_discard_turn` | 目标 game_id |
| `player_partner_offer` | 目标 game_id |
| `player_quest_offer` | 目标 game_id |
| `player_reserved_shop_item` | 目标 game_id |
| `player_shop_refresh_credit` | 目标 game_id |
| `shop_shelf` | 目标 game_id |
| `steal_attempt_record` | 目标 game_id |
| `game_boss` | 目标 game_id |
| `game_copy_partner` | 目标 game_id |
| `game_copy_quest` | 目标 game_id |
| `game_player_runtime` | 目标 game_id |
| `player_partner` | 目标 game_id |
| `player_quest` | 目标 game_id |
| `game_player` | 目标 game_id |
| `game_session` | 目标 game_session.id |
| `room_member` | 目标 room_id |
| `room` | 目标 room.id |

无外键表也显式处理，包括事件消费、目标进度、Boss 标记、连接、公共操作/状态和幂等账本。孤儿归属不明时拒绝整批提交。先锁定目标根和实例 ID，再按已核实外键及逻辑关系删除，外键始终开启；不 DROP/TRUNCATE、不重置自增，不运行历史通用清库脚本。

在提交前比较所有保护行的内容摘要、行数、表集合和自增值，检查目标运行记录为零。身份或 SQL 错误须立即退出；禁止 mysql --force。原生批处理连接终止会回滚尚未提交事务。演练 commit=0 真实执行删除后 ROLLBACK，不能报告为已清除。

**回退边界**：未提交可回滚；按用户决定不制作数据库备份，因此提交后的已删除测试数据不可通过回滚脚本恢复。源码备份不是数据库备份。

## 发布和共享环境

本批没有新增表、字段、索引或公共配置增量；四个新 SQL 是运维清理材料，不是必须执行的启动迁移。已有 CORE_9 的累计结构依赖继续保留，不能跳过此前必需迁移，也不应为删实现卸载结构或重导配置。

正式发布前：核对源码/产物与验收哈希 → 停写 → 原生 MySQL 只读预检并确认全为测试根 → 明确身份和授权变量 → 先 commit=0 演练 → 同一套 SQL 选择 commit=1 → 只读事后核验 → 按另行授权的运维流程替换程序并验证新 CORE_9 开局。本开发会话不执行共享库或服务器步骤。

具体构建、测试、删除清单、文件保护摘要和产物以后续本批验收记录为准。未删除 target/deploy 历史证据。需要用户决策的点：本轮未发现新的玩法决策；运行库身份及测试数据范围须在运维实际执行前确认。
