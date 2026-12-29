# CORE_9 丹青与拖车数值勘误

2026-12-10。本轮仅本地后端两项数值勘误，未部署、未打包、未操作运行库或真实对局，未修改Godot、客户端文档、CardLab或测试场。没有扩卡或改变其他玩法。

## 实际变化

|对象|改动|不变项|
|---|---|---|
|110 INITIAL_DAN_QING 丹青|公共模板attr_strength由2改1；新局基础力量/负重1|其余五维2/4/2/2/3，技能与胜负结算规则，卡池及身份|
|1015 拖车|每件EQUIPPED固有负重+2，HAND不加；equipmentState.baseLoadBonus为2/0|原价格3/2、两张实卡、每实例1:1转换、阶段/无伙伴条件、耳机不翻倍、卸装撤销和超载拒绝|

`EngineItemRules.TRAILER_BASE_LOAD_BONUS=2`是已审核规则的统一数值入口；`EngineItemState.capacity`和`EngineQueries.inventory`共同引用。`EngineItemChoices`的选项和超载校验原本就调用该capacity，不另加倍兑换。含PLUS_1的`TRAILER_LOAD_PLUS_1_NO_PARTNER_SWAP`保留为历史稳定身份，准入/映射未改名，不按字符串中的1推算数值；effect_value仍为原来的NULL，不新增一套附加数值效果。

丹青读取路径为character_config→GameResourceCopies开局完整冻结→EngineAttributes/EngineItemState读取本局角色副本。修改权威种子和隔离模板夹具，不是只改UI。拖车正式种子同时修正描述及被后续归一化清空的旧LOAD文案；最终special_effect_id和effect_config=NULL语义不变。运行值不从中文描述解析。

丹青装备一辆未兑换拖车时容量为1+2=3，拖车本身仍占1负重，空手无其他道具时最多把2负重兑换成2速度；不是可以把整3负重换走。转换和卸装只改面板，已发剩余行动/社交点不补发、不回收；下面的小专项沿用这些规则，没有改持有量定义。

## 文件

- `src/main/java/com/ariaplume/es/game/engine/resource/EngineItemRules.java`：统一固有负重常量。
- `src/main/java/com/ariaplume/es/game/engine/resource/EngineItemState.java`：权威容量。
- `src/main/java/com/ariaplume/es/game/engine/EngineQueries.java`：逐实例baseLoadBonus回执。
- `src/main/resources/db/character_test_seed.sql`、`official_item_deck_seed.sql`：仅两卡数值/描述。
- `src/test/resources/engine-v2/source-templates.sql`：仅同步110力量、1015描述。
- `Core9DanQingTrailerCorrectionTest`：新增6个隔离H2小用例。
- `Core9NextItemsIntegrationTest`：只修正受+2影响的三个容量预期，原规则断言保留。
- `Core9DanQingTrailerSqlMySqlTest`：仅两项原生配置SQL验证，不做MySQL业务大回归。

## 配置上线前提

没有新表、字段或表结构迁移。已有安装不能重导完整seed；交付：

1. [只读核验](../src/main/resources/db/core9_danqing_trailer_20261210_preflight.sql)：核对库、唯一角色身份、五维、道具描述/效果标识及触发器。
2. [受保护差量SQL](../src/main/resources/db/core9_danqing_trailer_20261210.sql)：另行批准并停写后，显式设置审核的`@core9_numeric_database`及`@core9_numeric_stopped_write=1`才执行；只更新110.attr_strength、1015.description，显式保留updated_at。已正确的值核验后跳过；意外原值、触发器或环境不符即停止并回滚，不改其他字段或配置。
3. 配套包含本轮程序修正的后端版本；仅更新文案/种子不会让旧程序的硬编码+1自动变2。本轮不制作或部署JAR。

不回填game_copy_*、已有角色/道具实例或历史回执。既有局丹青力量仍以其冻结副本为准；旧拖车副本文案也不自动改写，不能冒称运行库或旧局已经修正。程序负重和回执采用本轮+2规则，不维护旧+1算法。回退须依据执行前核验及另行批准，仅恢复确由本次改变的字段，不能把原本已正确的1统一改2；不批量改局或重导种子。脚本报错后如留下同名辅助过程，应先审核失败原因及过程身份，不盲重跑或跳过保护。

## 验证边界

证据目录：`target/core9-danqing-trailer-20261210/`，使用已有JDK17/Maven离线test，主代码/测试编译成功，没有执行package或clean。

|验证|实际结果|日志|
|---|---|---|
|修改前拖车小基线|7项通过|baseline-trailer.log|
|最终隔离H2相关小专项|14项，0失败/错误/跳过|focused-verified.log|
|原生MySQL配置SQL小专项|2项，0失败/错误/跳过|sql-native-mysql.log|

H2包含新增6项丹青/拖车、原拖车7项及药剂冻结/重投1项：力量/负重1、HAND不加、装备容量3/回执2、两辆叠加、无伙伴START选项、1:1、超载卸装拒绝且不消耗次数、余额不回算和下回合刷新、耳机不翻倍及本局副本隔离。首次新增测试把拖车自身占1负重遗漏，误以为能兑换3；已仅修测试预期为最多2，保留首次失败日志focused-final.log，不改变业务持有量规则。

原生SQL使用经身份校验的本机127.0.0.1:33317/MySQL8.0.46/InnoDB隔离库，实际执行交付的preflight和差量脚本。逐行比较16张保护表全部列，确认只改110.attr_strength和1015.description，updated_at及其他字段保持；再次执行完全不变；未审批/原值异常拒绝且不修改任何目标。不是MySQL业务大回归，不把H2结果描述为MySQL验证。

按本次分级要求，不跑全项目、双库业务大回归、旧JAR升级或整局HTTP。此前已完成的红方、铁路、森林、心跳、FIFO等源码不回退；不声称本轮重新验收这些系统。

需要用户决策的点：本轮未发现。
