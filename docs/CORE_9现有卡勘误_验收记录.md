# CORE_9现有卡勘误验收记录

日期：2026-12-06。只修017、018、021/022、1018；1017只回归。保留工作区已有内容，仅本地实现与隔离验证。尚未部署，不操作运行库、真实对局或服务器，不清理数据、不备份数据库、不提交Git、不推送、不修改Godot。本批不打包JAR，不联系运维。

## 修改清单

业务Java仅三处：

- `src/main/java/com/ariaplume/es/game/engine/check/EngineSocialCosts.java`：共享只读满社交资格及实际费用计算，读取EngineFacts已落库的真实支出事实。
- `src/main/java/com/ariaplume/es/game/engine/check/EngineChecks.java`：预览和正式准备共用上述资格；移除“剩余值必须等于面板”的旧判断。
- `src/main/java/com/ariaplume/es/game/engine/EngineQueries.java`：availableActions沿用相同门禁，原DTO不变。

配置及夹具：

- `src/main/resources/db/formal_map_seed.sql`：仅A2、A6、A7增加PONYVILLE_BUILDING标签。
- `src/main/resources/db/quest_test_seed.sql`：仅018名字改共度难关、location_text改韵律之树（B22）。叙述里的谐律之树保留。
- `src/main/resources/db/official_item_deck_seed.sql`：仅1018名称改马蹄铁。
- `src/test/resources/engine-v2/source-templates.sql`：同步上述已确认配置，不改价格、数量或属性。
- 新增最小配置增量及只读预检，见下节。

测试：新增Core9CardErrataIntegrationTest、Core9CardErrataHttpTest、Core9CardErrataMySqlTest；修正EngineActiveDiceIntegrationTest和EngineCoreIntegrationTest中021回归的前置条件为上一个个人回合接取，保留原奖励/重投断言；EngineHttpLoopTest机器人读取服务端预览，不再按面板/余额比较满社交。

未修改EngineAdmission、GameResourceCopies、伙伴、公开观战、胜利、任务锁定或奖励结算实现，不开放新卡。源码审计相对本批开始时副本恰好15个src路径变化，pom未变，未发现额外源码差异。根目录AGENTS.md不存在；客户端AGENTS.md及接口索引已读取。原工程Git元数据不能用于正常git status，本批不修复或回退Git，用源码SHA-256核对隔离工作副本。

## 实际验证

本轮修改前冻结源码重跑：EngineActiveDiceIntegrationTest＋EngineCoreIntegrationTest，80项，0失败、0错误、0跳过。`target/core9-card-errata-20261206/baseline-frozen.log`。

最终同版H2聚焦回归：250项，0失败、0错误、4跳过。`target/core9-card-errata-20261206/verified-h2.log`。4项跳过为3项MySQL原生配置脚本测试，以及038/042原有的1项MySQL专用用例，不计为通过。

最终同版MySQL/InnoDB聚焦回归：250项，0失败、0错误、0跳过。`target/core9-card-errata-20261206/verified-mysql.log`，2026-12-06 16:33完成。H2与MySQL分别从一致的最终源码副本执行13个选定测试类，不是全项目测试。两组各包含3项真实HTTP测试：本批卡勘误、药剂正常取得/使用/恢复，以及声望胜利/返回房间/同房下一局；这些已计入250，不另行相加。

本批19项业务用例包括：017七格提交成功、A9/A10/A1拒绝且全状态不变；018任务板/个人任务文字、B16当前位置条件不满足、真实到达B22达标；1018名称/价格/数量及装备力量+2；021/022未花社交喝药从3/3到3/4且仅扣3、同ID并发重放、最终确认不再扣费、当回合接取拒绝、花后补满拒绝、TURN_REFRESH下调/零费用/他人支出不计、额外个人回合重新判断；数据库约束故障下费用、待骰、版本、幂等和红方固定效果整体回滚，解除后原请求可重试；1017速度3走一步剩2，喝药面板4仍剩2，下个个人回合正常刷新。

真实HTTP从正常注册、登录、房间选角、开局开始；正式地图上移动、打工获取金币、商店购买药剂、普通任务板接取021/022、预览拒绝、跨个人回合、用药、SERVER_DICE_V1准备/确认及SUBMIT_QUEST完成。持续真实心跳；只允许初始化固定真实牌序，注册后不直写金币、位置、进度、回合或骰点。HTTP原始正例为丹青4/5面板差且实际扣4；精确3/4只扣3另有服务级证据，不伪装成HTTP。

聚焦列表还包括现有主动投骰、038/042、主动提交、1017药剂、铁路森林、伙伴生效/招募以及HTTP声望胜利、返回房间同房再开局回归。不是全项目测试。

编写阶段失败如实保留：新增测试曾误用record getter、未准入106角色/错误实卡数量，以及故障约束覆盖了接取前置事件，均修正测试前置而未放宽业务断言；首次MySQL配置测试误按partner_attribute.id排序，尚未执行增量即失败，后改为读取实际主键排序，3项原生专项重新通过。旧日志与首次整组MySQL的3个错误均保留，不能写成既有业务失败或删除证据。最新完整聚焦重跑另记，不把分批通过相加当成单次通过。

## 配置增量

- 只读预检：`src/main/resources/db/core9_card_errata_20261206_preflight.sql`。
- 最小配置DML：`src/main/resources/db/core9_card_errata_20261206.sql`。
- 不新增表、列、索引，不重建结构，不回填局内副本或历史响应。
- 原生客户端在127.0.0.1:33317现有隔离MySQL 8.0.46/InnoDB中实际执行；每次创建新es_engine_isolated_UUID库，核验端口、数据目录与引擎，拒绝回退application数据源。
- 3项原生测试：正常修正＋重复执行不变、身份冲突拒绝、未确认环境拒绝。16张账号/公共配置表全字段/实际主键排序对比，正常路径只修改三格标签、018两项文字与1018名称，updated_at及其他字段保持；不输出账号字段正文。原生配置夹具的账号表为空，不能将其称为已有真实账号的保护验收；HTTP另在自己的隔离库注册，不混称同一数据集。
- 外键始终开启，未执行清库/重导种子。过程内DML失败整体回滚；过程创建DDL不属于事务回滚，错误后应核对残留过程和实际位置，不能--force或盲重跑。
- 已提交配置的回退需审核实际前值，不提供无条件删除标签、回写旧任务副本或整库回退。没有对运行库应用这些文件。

源码SHA-256、SQL哈希和隔离副本一致性：`target/core9-card-errata-20261206/source-audit.json`、`source-sha256.json`。原生专项证据位于各MySQL隔离工作副本的`target/core9-card-errata-native/mysql.json`。原始HTTP及3/4服务投影位于`target/core9-card-errata-http`、`target/core9-card-errata-service`。

## 交接与边界

[接口契约](CORE_9现有卡勘误_接口交接.md)、[隔离样例](CORE_9现有卡勘误_隔离样例.md)、[完整HTTP样例JSON](CORE_9现有卡勘误_隔离HTTP样例.json)同步至客户端`docs/接口交接`，另局部更新主API、索引、投骰和任务/道具说明，不覆盖无关文档。

交付核验：两端4份同名专项/JSON逐文件SHA-256一致；20个相关文件UTF-8有效，12个专项JSON代码块可解析，30处本批链接存在；完整HTTP样例与最新MySQL隔离原件哈希一致，未发现凭据字段或Bearer正文。证据：`target/core9-card-errata-20261206/documentation-verification.json`。只关闭本次启动并再次核验身份的33317隔离MySQL，数据目录保留，其他实例未操作。

未执行：全项目测试、Godot联调、公网或真实对局验证、运行库配置增量、旧局回填、打包、部署、推送。只读预检和最小配置增量仍需后续发布审核；本报告不是执行运行库SQL的指令。

需要用户决策的点：本轮未发现。完成后停止扩展。
