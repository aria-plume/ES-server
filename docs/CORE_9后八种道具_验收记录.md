# CORE_9后八种道具验收记录

2026-12-07。本地实现与本轮隔离验收完成，尚未部署；不要求用户手测。下文分别报告H2全量、MySQL专项及真实HTTP边界，不宣称全项目所有测试都执行或全量MySQL通过。

## 范围及决定

只新增1012、1030、1025、1007、1031、1011、1015、1010。新局21种42张，公共货架3件；上一批8种及旧5种不回退，4角色/6伙伴/24普通任务不变。未改公共模板、正式地图、原价格、实卡数量或卡图，未补旧局。未开启伙伴替代招募、未准入主动技能/羁绊、074、调查、Boss、宝藏或偷窃。

用户本轮明确补充两项：拖车兑换速度不受耳机翻倍，保持1↔1；法杖离开装备区失去该实例跨缝授权，已发点不变。两个问题均已确认，不按建议擅自定案。两把法杖独立授权，另一把仍装备且已选用时保留它自己的能力。

## 实现位置

- EngineAdmission、EngineItemRules、GameResourceCopies：精确21种及8种效果准入，校验正式最终模板；不启用全部enabled行。正式种子最后将旧effect_config归一为空、以special_effect_id表达规则，按此真实配置严格验证。
- EngineItemState：复用game_runtime_effect，记录话筒额度、逐拖车净兑换、逐法杖本回合授权；带类型前缀的source_key避免同回合状态唯一键相撞。查询只读，移出装备按实例处理。
- EngineAttributes：宠物条件装备增量与普通装备层一致；拖车兑换在独立层加速度，耳机不翻倍兑换。容量与真实伙伴占用通过同一服务供查询、装备和奖励使用。
- EngineItemActions、EngineDecks既有生命周期：用卡、免费刷新、预留购买、负重/伙伴超限与最终实卡一致性。普通货架仍一套，预留实卡为RESERVED，不进入普通刷新或洗回。
- EngineEffectReactions：宝石唯一真实出售入口，精确核验持有/实卡/来源；复用持久化实例结算键；一次抽最多2张、逐件待领，不复制奖杯使用路径。
- EngineItemChoices：同一个FIFO的TELESCOPE、STAFF_START、TRAILER_START、STORYBOOK_TRIGGER、QUEST；不另建商店、回合、判定或公共观战系统。
- EnginePhases：资源刷新后ITEM阶段法杖先于拖车，阶段去重；原奖励结案后才排故事书机会。
- EngineQuests：成功SUBMIT_QUEST时锁定装备故事书；任务牌主动接受沿用实例、目标、水位及014初始化规则，原地免接取费，不自动接受。
- EngineChecks、EngineCheckContext：眼镜成功难度修正冻结；新增明确STORYBOOK业务来源，真实来源实例校验，复用SERVER_DICE_V1、红方、甜贝儿、维护和版本联动，不伪造任务ID。
- EngineMovementActions、EngineMapRules：STAFF_GAP_MOVE合法GAP对岸、4点、真实位移事实；普通移动不因此放开跨缝。
- EngineRewards、EngineGameFacade、EngineQueries、EngineActionViews及相关VO：FIFO、资格/容量、原请求重放、预留SHOP_BUY_ITEM互斥payload、逐项实际费用和结果。新增道具控制待办不发布公共“已得奖励”或新观战流程；原四业务观战保留。

完整相对路径和本轮源文件哈希见target/core9-items-next-20261207/source-audit.json。根AGENTS.md不存在；已读客户端AGENTS和接口索引。根.git仍不可用（git status报not a git repository），未修复或重置，以本轮开始前冻结副本比对和保护已有修改。

### 事实唯一发布位置

| 真实变化 | 发布位置及范围 |
|---|---|
| 话筒额度增加/消耗 | EngineItemState.addRefreshes/consumeRefresh；SHOP_REFRESH_CREDITS_GAINED/SPENT。免费刷新不发布SOCIAL_SPENT |
| 消耗手牌、装备/卸装、真实出售 | 原EngineItemActions与牌堆生命周期，继续沿用ITEM_USED/装备变动/ITEM_SOLD；新分支不再重复发布主道具变化 |
| 宝石出售后的翻牌 | EngineEffectReactions精确匹配1030实卡出售后，EngineRewards.itemGrants一次抽取、分别入两个ITEM队列；真正领取才沿用ITEM_ACQUIRED |
| 望远镜锁定及普通补位 | EngineItemChoices.resolve的TELESCOPE分支发布SHOP_ITEM_RESERVED、真实SHOP_OFFER_REVEALED；不把预留当已购买 |
| 拖车兑换/离开装备 | EngineItemChoices.resolve发布TRAILER_CONVERTED；EngineItemState.leftEquipment按来源移除兑换，发布EFFECT_REMOVED |
| 法杖点数分配/授权撤销 | EngineItemChoices.resolve使用原resource事实，source=TURN_REFRESH；来源装备离开时EngineItemState发布EFFECT_REMOVED，不回收余额 |
| 法杖跨缝 | EngineMovementActions.staffJump发布真实4点支出及位置事实，原地或非法请求不伪造到达 |
| 故事书最终判定与接取 | 原EngineChecks唯一最终结算；成功后才真实翻任务。EngineQuests.acceptStorybook真正新建实例后发布QUEST_ACCEPTED，不在展示候选时冒充接取 |
| 本回合临时状态到期 | 原EnginePhases.expire一次性状态转换及EFFECT_EXPIRED；查询无写入 |

以上事实仍在GameOperationEventScope、原对局锁、事件缓冲、版本与requestId结果的同一事务内；没有独立事件提交或新观战来源。宠物占栏查询与018“实际拥有伙伴”的条件分别读取总占用和真实伙伴，避免把道具冒充伙伴。

## 数据库与安全

复用已有CORE_9结构：game_runtime_effect JSON、game_pending_reward、player_reserved_shop_item、pending_game_check、game_phase_execution与四类实卡。状态列为VARCHAR，可存新kind/RESERVED/REMOVED，无新增表、列或索引；本轮无写配置或结构迁移SQL。只读脚本：src/main/resources/db/core9_next_items_preflight.sql。目标库若缺既有列/表或模板，须停止并另核验，不允许导初始化或清库补齐。未访问运行库核验其实际状态。

所有本轮MySQL使用已核验127.0.0.1:33317、D:/ES/target/isolated-mysql-pending-20261009、MySQL8.0.46/InnoDB；每套夹具创建新的es_engine_isolated_UUID库，缺显式安全地址即拒绝，不回退application数据源。只启动既有隔离实例，无安装新环境。初次启动未就绪时只读连接被拒，未执行SQL；待日志ready后核验身份才继续。运行库、真实对局、账号和服务器未访问；隔离库及历史证据不清理。

## 测试结果

证据根目录：`D:/ES/target/core9-items-next-20261207/`。最终汇总为test-results.json，源码范围及保护文件为source-audit.json，逐文件哈希为source-sha256.json。

| 实际执行 | 结果 | 日志/原始证据 |
|---|---|---|
| 修改前选定4类基线 | 42项，0失败/错误/跳过；不是修改前全量基线 | baseline.log |
| 最终本批道具集成专项（H2） | 31项，0失败/错误/跳过；包含在下方全量内，不另加总 | final-h2/target/surefire-reports/TEST-com.ariaplume.es.game.engine.Core9NextItemsIntegrationTest.xml |
| 最终默认全量（单元/H2及有条件跳过的MySQL专属项） | 703项，0失败、0错误、42跳过；实际执行661项 | final-full-h2-r7.log，final-h2/target/surefire-reports |
| 最终MySQL/InnoDB选定18类专项 | 412项，0失败/错误/跳过；不是MySQL全量 | final-mysql-r7.log，final-mysql/target/surefire-reports |
| 整局真实HTTP机器人单独重验（H2） | 1项通过；胜利、重启、同房间再开局，随后全量内也再次通过 | http-loop-final.log，work/target/verification-engine-v2/http-result-h2.json；最终全量同路径位于final-h2 |
| 本批代表性真实HTTP（H2及MySQL） | 两种数据库各1项通过；覆盖话筒/宝石/望远镜，不冒充其他5种HTTP | final-h2/target/core9-next-items-http/http-h2.json；final-mysql/target/core9-next-items-http/http-mysql.json |
| 原生MySQL客户端执行本批只读前置核对 | 成功，21模板/42实卡数量与既有列可读 | native-preflight-final.log |

构建使用既有JDK17和Maven3.9.15，在临时源码副本运行`mvn -o test`；MySQL专项通过`-Dtest=`明确选择18类，显式注入隔离地址。不执行clean/package、不产发布JAR。42项跳过是原有条件化测试，本轮未增加跳过；未跑项不能并入通过数。没有保留为红色的既有失败断言被删掉、放宽或以空处理器绕过；初轮失败及原因如下逐项保留。

修改前冻结基线选定4类42项，0失败/错误/跳过，baseline.log。初轮MySQL选定17类365项0失败/错误/跳过，但法杖卸装补充确认及HTTP失败取样之后又重跑，不以此替代终版。

早期错误保留：新增测试有JUnit整数重载编译错误；初次误以为最终模板保留旧effect_config字符串；红方真实速度为2而非示例3，改用明确隔离+1面板夹具验证3→5且余额3→1；故事书固定骰技能调整为在奖励队首前合法发动；预留购买场景补足明确隔离金币准备。均非已证明的既有业务失败。

初轮H2全量699项发现2个扩池后旧随机夹具错误：通用PLAY_ITEM抽到仅出售的宝石；普通出售补货场景卖宝石后合法立即抽回而不再在弃牌。改为明确魔法书实卡，原身份、资源、重放、弃牌和补货断言全部保留；宝石真实特效另有专项。没有删除断言、添加跳过或空处理器。该次完整日志和报告保留，终版重新跑全量。

最终续跑时，上次进程已中断，旧临时编译目录报Incompatible magic value 0（0项执行）；改用新的临时目录从当前源码重新编译，未修补业务源码或覆盖旧证据。原隔离MySQL部分旧测试表空间启动报损坏；未修复/删除/强制恢复，正常启动后核验实例身份，再为本轮每套测试新建独立库。最终412项MySQL专项在这些新库完成。结束后核验无其他客户端，以mysqladmin正常关闭仅本轮启动的33317实例，保留全部数据目录及证据；其他MySQL进程未动。

重新执行的H2全量final-full-h2-r6.log为703项、1失败、0错误、42跳过：EngineHttpLoopTest遇到新增故事书SERVER_DICE_V1，却仍提交旧/roll，正确被CHECK_PROTOCOL_MISMATCH拒绝。修正仅在测试机器人：按待判定实例选择/confirm或旧/roll；新增可选装备/故事书控制以合法跳过保持原整局路线，专项继续独立验证新效果；不对宝石/奖杯调用PLAY_ITEM。没有修改断言或业务协议。修正后http-loop-final.log单项通过；其后再跑完整H2，结果以本节最终汇总为准。

MySQL终版412项在上述整局机器人测试调整前运行，全部生产源码和这18类实际执行的测试与最终源码一致；该机器人类不在MySQL专项清单内，不能声称其MySQL整局验证完成。source-audit.json保留该测试类与MySQL运行快照的差异，不覆盖取证快照制造一致。

## 证据和边界

代表性真实HTTP为注册/登录、30秒服务端选角建局、持续心跳、普通打工赚钱、正常移动、按原价购买话筒/宝石/望远镜、拒绝宝石使用、免费刷新、望远镜取消、宝石逐件领取/放弃及应用重启恢复；只有初始化确定三张货架实卡，注册后不直接写金币、位置、回合、效果或任务状态。原始Result包装见配套JSON，未保留密码、Token或注册登录凭据。

眼镜、宠物、法杖、拖车及故事书复杂分支为隔离真实事务服务级测试，不冒充逐卡HTTP。两把法杖/两辆拖车逐实例、两本故事书逐机会、047真实双奖励全部结案后才询问、眼镜冻结、法杖跨缝、满栏、超载、失效选择、同ID并发、真实数据库约束故障回滚与解除后原ID重试均有断言。服务级夹具可明确布置来源，不冒充HTTP游玩。

未执行MySQL全量、运行库SQL、真实服务/客户端/Godot验收、发布打包、部署、Git提交或推送。不自动扩下一批。需要用户决策的点：本轮已发现的两项均已确认，暂无未决。

## 文档核验

客户端`docs/接口交接`只同步本批接口、验收、HTTP说明及原始JSON四份，并以窄范围入口更新保留其他文档改动。四份同名副本SHA-256逐项一致；15份相关文件UTF-8检查、34个JSON代码块解析、10个专项相对链接及原始样例凭据扫描通过，HTTP原件字节一致。证据为target/core9-items-next-20261207/documentation-verification.json；索引及主API链接本批专项，未修改Godot源码、未声称客户端已接入。
