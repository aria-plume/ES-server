# CORE_9 新偷窃 V1 验收记录

2026-12-12后续补验：机器生效的HAND眼镜已与实际prepare共用glassesReduction；WORK/SHOP预览与真实待骰6/7两例通过。原生MySQL8.0.46生成列、活动唯一键、5外键和有历史拒绝回退已实际验证，并从同一冻结源码构建及启动候选JAR。见[后续发布候选与SQL条件清单](CORE_9三道具与偷窃_发布候选20261212.md)。下文36项与“尚未原生MySQL/打包”是此前验收边界，保留历史，不覆盖本次独立补验。仍未部署，未执行运行库迁移或MySQL业务回归。

2026-12-12终版，始于12月11日；证据保留在`D:/ES/target/core9-theft-20261211/`。本地完成、尚未部署、Godot未适配。未访问服务器、运行库或真实对局，未清数据、未推送、未打包发布。D:/ES无AGENTS.md，使用用户UTF-8规范；客户端AGENTS及现行接口索引已读取。现有未提交修改及六角色/丹青拖车成果保留。

## 实现与文件

新`game/engine/theft/EngineTheft.java`为唯一协调模块，复用原随机、待判定、技能、版本同步、请求幂等、FIFO、实卡生命周期和公共轮询，不恢复旧偷窃业务。不改角色/伙伴/道具/任务白名单、地图、普通胜负公式或END效果顺序。

|修改位置（src/main/java/com/ariaplume/es/）|实际作用|
|---|---|
|game/engine/EngineAdmission、EngineInitializer|STEAL能力及新schema预检，旧CORE_9也通过当前能力准入，不重写副本/manifest|
|game/engine/EngineGameFacade、EngineQueries|新动作及只读资格；防守方仅自己的合法判定技能权限；两个阶段明确rewardId|
|game/vo/PlayerViewPlayerVO|服务端最高/最低心灵|
|game/engine/check/EngineChecks、EngineServerDice|只准备未出点能力及唯一最终日志入口；原随机源不替换|
|game/engine/check/EngineCheckContext、EngineRerolls|THEFT真实来源校验、双方轮次与确认资格、甜贝儿本人回合限制、版本同步|
|game/engine/check/EngineCheckFacade、turn/EngineMaintenance|现有draw/confirm/reroll/后台路由到协调器，保存有效点优先|
|game/engine/action/EnginePartnerActions|红方/机遇的本次对抗特例，不放行夜灵等无关技能|
|game/engine/reward/EngineRewards、game/engine/EngineActionViews|选择/转移/领取和单卡弃置；不伪装招募或付费替换|
|game/engine/turn/EngineSettlement|原结束入口只终结协调/未决判定，不改分数、不强行跑END|
|game/publicoperation/GamePublicOperations|同局事务追加偷窃公共事件/恢复，沿用原游标与关闭权限|
|game/vo/GameActionResponse、rule/check/vo/PendingCheckVO、CheckRollResponse|新增可省略theft；对抗难度公开为null，不误用难度0|
|game/log/GameActionLogLocalizer、GameActionResponse|删除旧偷窃“已结算”消息分支及旧专用buildStealMessage；共享常量/翻译保留|

新增SQL：`src/main/resources/db/core9_theft_v1.sql`、`core9_theft_v1_preflight.sql`、`core9_theft_v1_rollback.sql`。新增`Core9TheftTest`与`Core9TheftHttpTest`，隔离夹具`EngineTestDatabase`只增新结构初始化。没有删除当前准入保护测试、未开放卡拒绝断言、公共模板/卡图或历史资料。旧偷窃专用运行类已在此前CORE_9清理中移除，本批不复制回来。

工作区同期开有其他道具工作：相对开工baseline还出现EngineApplePie、EnginePaperPen、EngineEquipmentChanges、EngineEquipmentEligibility、EngineThreeItemRules及Core9ThreeItemIndependentTest变化；这些不是本次偷窃修改，不回退、不据本次36项宣称其验收。本次终版命令使用当前整个src副本，最终只读核对src与work/src逐文件哈希一致；本记录的覆盖范围仍严格限于上述专项。

## 状态、事务、事件

发动时验证最低心灵/同格/本人阶段/真实满社交，扣原费用并记录个人回合目标冷却。同一游戏仅一个活动协调记录；双方判定不伪造任务ID。被偷方先draw，攻击方再draw，双方各自confirm；确认标记及结果JSON独立，不因另一方版本/重投变化清除。所有写调用仍先锁对局再锁判定，写事务资格采用当前读，查询只读不出点。

选卡前不动候选；选择后原实例STOLEN保留历史、同一实卡移至PENDING，商店同步补位；下一队首明确领取才得到新本人实例。满栏等待按原费用整理；放弃只弃所选卡、不恢复原主。偷伙伴成功一次按最终判定记账，放弃不返还。转移/领取不发购买/出售/招募专属事实。

新业务审计：THEFT_STARTED、THEFT_RESOLVED、THEFT_CANCELLED、ITEM_TRANSFERRED/PARTNER_TRANSFERRED；领取/放弃继续真实ITEM_ACQUIRED/PARTNER_ACQUIRED、REWARD_CLAIMED/ABANDONED及原牌堆事实。出点与最终CHECK_ROLLED/CHECK_RESOLVED仍原入口；不把授权当成功、不提前推进。公共记录与业务事件分开，不被任务监听器消费。

公共事件完整清单及客户端字段见[接口交接](CORE_9新偷窃_接口交接.md)。本次用户只决策一项：WORK/SHOP以7/8为基础，沿用眼镜减难度；已按确认实现，双人对抗无固定难度。无其他未决玩法。

## 实际最小验证

使用已有JDK17、Maven3.9.15、同一套隔离H2设施；真实HTTP绑定127.0.0.1动态端口。数据源显式拒绝ES_ENGINE_V2_MYSQL_URL混入，没有application库回退。独立baseline/work构建副本，不在项目根clean，不改系统时钟或搭环境。

|执行|结果|证据|
|---|---|---|
|改前正式准入基线|10项，0失败/错误/跳过|baseline.log|
|编译|通过|compile-1.log及最终构建日志|
|本轮最终小专项|36项，0失败/错误/跳过|release-check.log（终版以同源哈希核对）|
|其中偷窃服务级|21项|Core9TheftTest|
|其中真实HTTP|1项，18条完整原包|Core9TheftHttpTest、http-samples.json|
|直接相关旧回归|正式准入10＋原机遇四业务4|同一条终版命令|

终版命令，在work目录：

```powershell
mvn -o '-Dtest=Core9TheftTest,Core9TheftHttpTest,Core9OnlyContractTest,Core9InitialCharactersTest#机遇同轮两次加四不伪造原骰且最终只结算一次' test
```

服务级覆盖资格/非法目标/社交支出/查询零副作用、T+1冷却/T+2恢复、单方成功真实2金币/失败正常END、眼镜一次减难度、最高/最低心灵区别、双方出点顺序/独立确认/平局失败、被偷方当前改点和禁止重投、攻击方重投保持对方确认、无关技能拒绝、商店转移补位、满背包等待/只弃所选、道具历史及新实例、ACTIVE/PENDING_ACTIVE伙伴、满栏实扣2社交遣散、放弃不退成功次数、原请求重放/两个阶段编号不混用、改点与确认并发、上下线版本同步、超时有效点优先、原中止入口，以及准备/最终结算/选卡后的真实数据库故障整体回滚与原单重试。

早期新增测试暴露了集合被误当JSON解析、夹具生成键/多行写入误用，以及眼镜被减两次；已修正，不放宽规则。新拒绝边界覆盖大小写非法属性不扣费、选卡缺rewardId拒绝、旧选择头不能变相领取下一头。首次失败日志保留，不称这些为既有失败。无删除断言/新增skip/空处理器。

HTTP通过真实注册/房间选角/Bearer/心跳、双人准备→依次出点→独立确认→机遇→甜贝儿授权→再次出点→唯一结算、上下文重启恢复、原动作响应重放、下回合单方商店成功→真实选卡补货→主动领取→有序公共补读。夹具低心灵/位置/真实甜贝儿与确定性随机明确标识，不冒充正常游玩获得。全部原始包装及httpStatus/rawResponseBody见[原包索引](CORE_9新偷窃_隔离HTTP样例.md)，无密码/令牌/认证头。

## 迁移与回退

需要新增一张game_theft，不是“无需迁移”。没有更改既有表、公共配置或卡池：

- flow_id、双方身份、目标类型/冷却键、cellId、个人回合、原社交费。
- 双方check外键、独立confirmed、冻结结果JSON、总体结果JSON与状态。
- 选择/领取reward关联，创建/结案时间。
- active_game_id生成列＋唯一索引保证同局仅一个活动流程，冷却/伙伴成功查询索引；游戏、玩家、判定外键保留。

交付[只读预检](/D:/ES/src/main/resources/db/core9_theft_v1_preflight.sql)→按另行授权停写/备份→只在表不存在且依赖正确时执行[增量DDL](/D:/ES/src/main/resources/db/core9_theft_v1.sql)→完整列/索引/外键核验→匹配程序。已存在正确结构跳过，部分/旧草案/未知结构停止，不删重建、不重导seed。

[保护回退](/D:/ES/src/main/resources/db/core9_theft_v1_rollback.sql)仅允许表无任何记录时删除新结构；有历史直接拒绝，不能先清空规避。存在THEFT待判定/协调记录时，不能直接回退不理解协议的旧JAR。新表对后续获授权运行数据清理增加外键依赖，本批不执行或改写清库方案。

本轮只执行H2等价新表结构；**MySQL原生DDL、生成列/外键及保护回退未在MySQL执行**，不是InnoDB验收。未在运行库执行任何迁移。

## 未验证与交接

未跑全项目、双库、MySQL/InnoDB并发或迁移、完整整局胜利、所有角色×属性×业务组合、Godot或公网验收；不对既有全量失败作新结论。HTTP不覆盖WORK失败/伙伴/满栏/故障分支，只有对应服务级证据，不冒充HTTP。未测试未来未开放卡、调查/Boss/宝藏/偷窃相关其他卡效果，均未开放。

后端及客户端docs/接口交接已同步本专项、验收、原包及主API/索引；不修改Godot，不宣称客户端已接入。最终源文件/SQL/文档/原包SHA-256见target证据清单。需要用户决策的点：本轮未发现未决项，眼镜答复已落实。完成后停止扩展。
