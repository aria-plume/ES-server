# CORE_9初始资源任务栏与交换处验收记录

2026-12-08。本地实现及本轮隔离验收完成，尚未部署。不改Godot、CardLab或客户端目录，不访问服务器、运行库、真实账号和对局，不清数据、不回填、不推送、不打包。

## 修改

- EngineInitializer：循环为每名新玩家赋3金币，仅建局事务插入时生效。
- EngineQuests：MAX_HELD_QUESTS=2、hasCapacity统一进行中及READY占位；普通和故事书接取共用。EngineQueries及EngineItemChoices同源校验，不删除旧任务。
- EngineItemActions/EngineQueries：只移除DISCARD_MANUAL写入和禁用，保留UNEQUIP_MANUAL、实卡及容量/整理时机约束。
- EngineResourceExchange：真实EXCHANGE地点、逐组整笔费用、数值界限、原资源事实；EngineAdmission加入RESOURCE_EXCHANGE，不扩卡。
- EngineGameFacade：原锁、requestId账本、事务及最终响应链；GameActionResponse新增非空才返回的resourceExchange，ResourceExchangeResultVO区分实际变化及最终余额。
- 新增Core9EconomyIntegrationTest及Core9EconomyHttpTest；旧测试只调整确受初始0→3和个人3→2影响的预期，奖励本身/费用/回滚断言保留。

完整文件和哈希见target/core9-economy-20261208/source-audit.json及source-sha256.json。根AGENTS.md不存在，Git仍not a git repository，未修复或重置；从开始前baseline源码快照保留已有工作。

## 本轮测试

证据目录：D:/ES/target/core9-economy-20261208/。

修改前6类聚焦基线143项全部通过（无跳过），baseline.log；不是修改前全量。

首轮新增19项有5错误（0失败）：4个参数用例误查公共操作表id列，另一个把1003消耗品当装备。仅修测试为COUNT(*)和1013真实装备，focused-r1.log保留。首轮相关357项有36失败、1错误、1跳过，来自旧0金币余额及3格容量预期，regression-r1.log/对应报告保留。逐项将初始余额加3，但coinsGranted、rewardPreview、预置1金币铁路扣1等原断言不变；READY占位测试改为第3张拒绝，保留同名实例唯一约束。

修正后13类362项：0失败、0错误、1原有条件跳过，regression-r2.log；含本批23项服务级及1项真实HTTP，不把分批计数相加作全量。

隔离MySQL/InnoDB的9类专项241项全部通过、无跳过，mysql-r1.log；包含本轮23项与真实HTTP、并发原单/异单、事件约束故障回滚、任务提交、主动投骰、道具和商店相关回归。不是MySQL全量。

第一次完整H2回归727项、3失败、0错误、42跳过，full-h2-r1.log。失败为EngineDeckLifecycleIntegrationTest三个重复任务参数用例，把“初始本金＋第一笔奖励”整体乘2，错误预期再次发本金。仅将该断言改为“本金＋两次实际奖励”，其他实例、水位、进度、弃牌和唯一发奖断言保留；追加该类34项全部通过，deck-regression.log。随后在独立final-h2快照重新完整回归。

**最终H2默认全量：727项、0失败、0错误、42跳过，实际执行685项，full-h2-r2.log及final-h2/target/surefire-reports。**原有条件跳过保留，本轮未添加跳过、空处理器或删除失败断言。全量包括本轮HTTP、既有权威骰/铁路森林/心跳/牌堆/伙伴/FIFO/任务提交/轮询和胜负回归，不等于线上或Godot验收。

最终计数由finalize.ps1同时核对原日志和对应XML，保存在test-results.json；不同批次不叠加成全量。编译及测试均使用既有JDK17/Maven3.9.15，在target下的隔离源码副本执行`mvn -o test`，没有执行clean/package。最终完整H2的413个src文件与当前源码一致，所有src/main/resources及POM与开始前快照完全相同，未修改正式SQL/配置/地图或卡池。源码范围为10个后端文件（含2新增）及18个测试文件（含2新增），无删除，详见source-audit.json。

MySQL专项运行后仅这个未在9类清单中的牌堆测试断言改变；生产源码和9类实际运行测试与最终源码一致。source-audit.json保留MySQL快照该测试文件的差异，不改旧快照来伪造一致。

## 隔离及覆盖

H2为显式空内存数据源；MySQL复用已核验127.0.0.1:33317、D:/ES/target/isolated-mysql-pending-20261009、8.0.46/InnoDB，各套夹具新建隔离UUID库。缺安全地址/身份即拒绝，不回退application数据源。未安装环境、未清除旧隔离数据，未运行清库验收脚本。

服务级23项：双方初始3和重复扫描/轮转/只读查询；第2张成功/第3张拒绝/READY占栏/故事书整理/公共板3张；连续弃牌和重放/旧弃牌标记/卸装一次；E2/L2双向多组；非法数量/方向/溢出/不足整笔拒绝；地点/阶段/暂停/队首/待骰/他人回合；同ID及不同ID并发；真实数据库事件约束故障整体回滚及原ID重试；052不累计、满社交事实及END胜利。

真实HTTP只在隔离初始化为可达V23保留原标签追加EXCHANGE，不改正式地图文件。随后从注册、选角、服务端开局、持续心跳和正常移动开始，仅HTTP验证两人各3、双向各一组、原单重放、不足拒绝、正常轮转及应用重启恢复，未直接写运行金币/位置/进度。该HTTP不代表逐项任务栏和弃牌HTTP验收，后者由真实事务服务级覆盖。凭据不写入样例。

## 数据库和未执行项

无结构、配置/卡池增量或迁移脚本，公共E2/L2标签不改。个人两格不改公共任务板/商店三格，21种42张不变。已有局初始金币和manifest不回填，不删除旧任务。

MySQL专项结束后，重新核验本轮启动的33317进程、数据目录及仅有核验连接，再用mysqladmin正常停止该隔离实例，mysql-shutdown.log及mysql.stderr.log保留。没有停止其他MySQL实例、删除测试库、重置自增或改数据目录。

未跑MySQL全量、线上/运行库或客户端验收；未部署、打包、Git提交或推送。本批不在上午的道具发布JAR内，旧产物保留，需后续另行授权构建。需要用户决策的点：本轮未发现。

## 文档核验

接口、验收、HTTP说明及原始JSON通过UTF-8、JSON代码块、相对链接和凭据扫描。原始JSON与mysql/target/core9-economy-http/http-mysql.json逐字节一致，未改包装或补造字段；证据为documentation-verification.json。只更新D:\ES主API、清单、覆盖矩阵、进度和后八种道具的当前容量说明，未同步客户端。上午独立发布JAR的SHA-256仍为f6d987e486fc25380e4954f69d37888b33a84370caf8cb06812a884ead983407，本批未覆盖旧产物。
