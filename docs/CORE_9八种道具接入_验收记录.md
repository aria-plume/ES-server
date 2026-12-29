# CORE_9八种道具接入验收记录

2026-12-07。本地开发与隔离验收完成，尚未部署。本批只新增已确认八种卡：1008、1020、1009、1014、1004、1016、1023、1027；旧五种不改。没有访问或清理运行库、真实房间/对局或服务器，没有部署、推送、打发布包或修改Godot，不要求用户手测。隔离夹具的创建与布置不作为运行库操作或真实游玩证据。

## 实现及修改范围

业务源码9处：

1. `game/engine/EngineAdmission.java`：精确13种道具名单；仅补奖杯、耳机两个已实现效果标识。
2. `game/engine/resource/GameResourceCopies.java`：新八种逐项校验；奖杯从通用TURN消耗品限制中精确排除；滑板等伙伴替代招募仍禁用。
3. `game/engine/resource/EngineItemRules.java`：核对类型、价格、数量、持续时间、六维和附加效果；共享奖杯不可使用与耳机识别规则。1017原规则不变。
4. `game/engine/action/EngineItemActions.java`：新卡执行时复核本局配置；奖杯拒绝USE_ITEM及PLAY_ITEM，不增加领取入口。
5. `game/engine/attribute/AttributeCalculator.java`：耳机只在装备层对逐项正增量乘2，基础/伙伴与持续效果不参与。
6. `game/engine/EngineEffectReactions.java`：精确消费本人真实奖杯ITEM_SOLD；核对实例、实卡、状态、操作者、来源；以持有实例绑定持久化唯一执行键，再发2声望和真实资源事实。
7. `game/engine/EngineQueries.java`：没有可使用手牌时PLAY/USE灰态，奖杯不被通用CONSUMABLE判断误纳入。
8. `game/engine/EngineActionViews.java`：出售回执读取本次已持久化的奖杯所得，不用余额差猜测，不再次结算。
9. `shop/vo/ItemSellResultVO.java`：可省略的prestigeGranted；新回执为0或2，旧历史回执缺字段不补造。

以上Java相对目录均在`src/main/java/com/ariaplume/es/`。新增只读`src/main/resources/db/core9_eight_items_preflight.sql`。

测试新增Core9EightItemsIntegrationTest、Core9EightItemsHttpTest；扩充AttributeCalculatorTest，更新EngineItemRulesTest、Core9OnlyContractTest、ItemSpecialEffectCoverageTest的精确正式名单与实际配置检查。EngineDeckLifecycleIntegrationTest、EnginePublicShopIntegrationTest和Core9RuntimeCleanupMySqlTest仅适配已确认26张实卡数量；没有删除断言、新增跳过或空处理器。

源文件共19处src差异，完整路径及哈希在`target/core9-items-eight-20261207/source-audit.json`与`source-sha256.json`。H2全量副本、MySQL聚焦副本与最终源码一致。正式地图、道具种子、任务种子、配置文件和source-templates测试配置相对本轮开始时字节不变。根目录AGENTS.md不存在，已读取客户端AGENTS及接口索引；Git状态无法正常读取，本轮不修复或回退Git，使用冻结源码对比。

## 事件及结算唯一性

数值消耗品沿用每次实际使用独立ITEM_ATTRIBUTE效果、ITEM_USED/EFFECT_APPLIED及END的EFFECT_EXPIRED；装备沿用ITEM_EQUIPPED/ITEM_UNEQUIPPED。不会修改当前剩余行动/社交点，也不为消耗品提前执行下次资源刷新。

奖杯唯一奖励入口为EngineEffectReactions的trophySale。不是按所有出售事件一概发奖：只接受成功SHOP_SELL_ITEM/ITEM_SOLD、ITEM=1023，核对playerItemId与同局gameItemCardId及DISCARD/ITEM_SOLD状态和本人身份。真实支付与弃牌仍由原出售流程负责，奖励为PRESTIGE_GAINED、source=TROPHY_SALE_REWARD，保留原operationId与实物身份。

持久化执行记录复用game_phase_execution，键为持有实例的TROPHY_SOLD，personal_turn_no=0表示实例生命周期身份，不是回合玩法计数；重放不会因进入新个人回合而再次领奖。相同实卡将来正常洗回后再次取得会是新的playerItemId，不覆盖旧持有历史。查询不推进或发奖；事件、卡、支付、奖励、版本和幂等原事务一起提交/回滚。

耳机不运行事件奖励监听或伙伴技能，不根据“无伙伴”标签发动，不把机器手牌生效带进来；只有两个装备栏。两件耳机本身0增量不会凭空增加属性，未设计假想多栏规则。

## 实际测试结果

| 验证 | 实际结果 | 本轮日志 |
|---|---|---|
| 修改前冻结基线（选定6类） | 54项，0失败/0错误/0跳过 | baseline.log |
| 最终源码H2全量 | 671项，0失败/0错误，42跳过 | full-h2.log |
| 最终源码MySQL/InnoDB聚焦（14类） | 254项，0失败/0错误/0跳过 | focused-mysql.log |
| 原生MySQL只读前置脚本 | 执行成功，13模板/26实卡 | native-preflight.log |

日志都在`D:/ES/target/core9-items-eight-20261207/`，对应隔离副本的target/surefire-reports保留实际XML。H2跳过的MySQL专用用例不计通过；MySQL254项不是全量，不把两组相加或把早期分批结果当作一次全量。

本批23项服务/数据库集成测试实际覆盖：严格名单/每种2张/货架3件及关闭范围；四件新装备只穿戴生效且不补点；两种消耗品独立实例叠加、原请求重放、到期与原实例拒绝再用；耳机在有伙伴时正确计算最高属性/最低心灵、正增量、换装/卸装、蛋糕不翻倍、两耳机零增量、下次正常刷新；待判定时不能换装，冻结快照不变；奖杯不可使用、真正出售唯一+2、普通END胜利、同ID并发、跨回合事件重放、旧回执不加新字段；弃置/提交/杂物招募/刷新/出售其他物品不发奖杯奖励；错误实物身份拒绝；数据库约束故障后卡、效果、支出、奖励、事件、版本、幂等与执行记录全部回滚，解除后原请求重试成功；新配置损坏/缺失拒绝，已创建副本不读变更后的公共数值。

负数/0装备增量的耳机行为用纯计算夹具验证，不意味着开放负属性卡。已有药剂、满社交、伙伴、主动投骰、牌堆、商店、任务主动提交等回归包含在H2全量与MySQL选定集内；不修改其玩法。

真实HTTP的本批代表性流程在H2和MySQL各执行一次：正常注册/选角建局、持续心跳、正常打工获取金币、移动到商店，按原价格取得1008、1027、1023、1016、1004，验证装备、奖杯出售、原请求重放、食品不补当前点、重启恢复和当个人回合结束到期。只在初始化时确定真实牌序，注册后不直接写位置、资源、回合、进度或效果。1009、1014、1020为服务级验证，未逐卡跑HTTP，不伪装为HTTP验收。

初期错误保留：新增测试曾超过原3格负重布置四张卡、以及用不完整事件投影作重放，已修正测试前置；扩池使原牌堆测试的10张全取、9张剩余预期不再成立，分别改为26和25。本轮这些是新增测试/扩池适配错误，不标为已证明的既有业务失败，也没有删断言。最终独立副本重跑结果以上表为准，早期日志保留。

## 隔离、数据库及交接

复用已存在的本机MySQL8.0.46/InnoDB，127.0.0.1:33317、数据目录D:/ES/target/isolated-mysql-pending-20261009；每个夹具创建新的es_engine_isolated_UUID库，核验地址、端口、数据目录与引擎，不回退application数据源。没有搭建新发布环境。服务级测试可布置隔离资源，HTTP流程不以这些布置冒充正常取得。

验证结束后仅关闭本次启动并再次核验身份、进程和连接数的隔离MySQL，数据目录保留，其他实例未操作。

无需结构迁移；工程权威种子已含八种完整模板，本批不改公共配置，不提供写配置或补旧局SQL。部署目标仍须运行只读preflight核对模板；未核验的运行库不能据本报告宣称配置已满足，缺失/冲突应停止，不盲导初始化或历史迁移。原CORE_9结构前提继续保留。

[接口交接](CORE_9八种道具接入_接口交接.md)、[样例说明](CORE_9八种道具接入_隔离HTTP样例.md)、[完整HTTP JSON](CORE_9八种道具接入_隔离HTTP样例.json)与本记录同步客户端docs/接口交接，并局部更新两端API、索引和道具说明；伙伴滑板方式仍关闭。本批无Godot改动或客户端已接入的声明。

交付核验：两端4份同名专项/JSON逐文件SHA-256一致；16个相关文件UTF-8有效，26个新专项JSON代码块可解析，26处本批链接存在。HTTP样例与本轮MySQL隔离原件字节一致，未发现凭据字段或Bearer正文。证据为`target/core9-items-eight-20261207/documentation-verification.json`。

未执行：MySQL全量、MySQL迁移/清理测试、其余三件装备逐卡HTTP、公网/真实对局/Godot验证、运行库SQL、部署、Git提交/推送或发布打包。不要求用户手测，不自动开发剩余卡。需要用户决策的点：本轮未发现。
