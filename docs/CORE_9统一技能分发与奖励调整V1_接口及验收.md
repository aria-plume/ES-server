# CORE_9 统一技能分发与奖励调整 V1

2026-12-15复核补正：原V1存在来源/模式、优先级、羁绊、业务层残留和大麦事实金额问题，已另轮修复。当前以[4+1复核修复验收](CORE_9统一技能分发V1_复核修复验收.md)及其11项受测源码/样例为准；下方原7项记录保留历史身份，不冒充修复后验证。未部署。

2026-12-15。本地后端改造，未部署。仅 EVENT_V2 / CORE_9_PUBLIC_SHOP，不扩角色、伙伴、道具或羁绊；不改客户端项目。项目根 AGENTS.md 不存在，本轮遵守会话提供的 UTF-8 与工作区保护规则。

## 调用与归属

`skill/SkillDispatcher` 是同步入口，不引入独立事务、异步队列、事件表或实时通道。伙伴计算以 SkillContext 的时机和本局 ACTIVE 实例/技能副本为来源，经 SkillEligibility、BondResolver 和 PartnerSkillHandler 的 effectId 注册表执行。SkillResult 仅返回计算结果，奖励计算不在处理器另发一笔钱。

角色主动入口由分发器转入 CharacterSkillHandler 的精确 effectId 注册方法；条件被动、强制阶段和比较时机在该处理器统一裁决，分发器按本局角色时机登记分派。SkillUsageService 复用 game_player_runtime 的原次数条件写入。CharacterSkillHandler 中的角色层临时属性、道具实例类别和铁路计费读取为无写入计算。NORMAL/BOND 与主动/被动继续来自副本，未把 BOND 等同于自动开放。

| 伙伴 | 新裁决归属与保持的规则 |
| --- | --- |
| 露娜 | PartnerSkillHandler.luna，无额外效果；未开放羁绊不执行 |
| 大麦 | bigMac，在任务达标冻结+2金币；appleFamily，仅甜苹果园成功打工按实际ACTIVE家族成员加奖 |
| 天琴 | lyra，正常招募请求多翻1张；实际少抽仍沿原牌堆规则 |
| 起司派 | cheese，仅声望招募费减1，最低0；金币、杂物支付不变 |
| 飞板璐 | scootaloo，读取上一个本人已结束回合的真实速度/社交支出，独立判断，不用余额倒算 |
| 甜贝儿 | sweetie、rerollCost、rerollReason；读取真实生效实例及判定内禁用范围，原链/费用/资格不变 |

甜贝儿仍由 /reroll 一次请求完成授权，不增加第二次“发动技能”。投骰模块继续负责对局/判定上下文、版本/轮次、截止、旧点作废、再出点和最终结算；伙伴处理器负责资格来源、链使用限制与费用。PENDING_ACTIVE 只占栏，不提供任何被动或重投资格；本人 END 最后激活的阶段顺序未改。

| 角色 | CharacterSkillHandler 中归属 |
| --- | --- |
| 红方 | hongFang，当前已出点改有效6；原骰、轮次、期限不变 |
| 机遇骰子 | chance，当前总数+4，每局两次；重投清除本轮加成的职责仍在原投骰模块 |
| 夜灵 | night，主动排入额外回合，非自动触发 |
| 橙羽 | orange，原子接公共任务，只绕过地点 |
| 浊星 | turbid、category，具体实例临时改第二分类 |
| 大布莱恩 | startChoice、resolveStart、ownBonus、ensureOrganization；先角色层再伙伴最高，原强制整理和已发资源例外不变 |
| 循雨 | arrived，首次实际到天气工厂；统一奖励入口发4金币 |
| 蛋黄 | railwayCost、railwayUsed，前两次成功铁路免金币，仍扣行动值 |
| 正负等式 | opening，首次本人START翻3选1，不自动领取 |
| 丹青 | comparisonScore，仅最终胜负比较减2，不改面板声望 |

## 删除与保留核对

- 删除 action/EnginePartnerActions.java，角色代码迁入 CharacterSkillHandler，不保留旧类回退。
- EngineCharacterRules 移除运行时 effect/used/ownBonus/category/railwayCost 实现；仅保留稳定编码及新局配置冻结校验。
- EnginePartnerPassives 移除 active/scootaloo 实现；仅保留配置验证及表现使用的稳定 effect 映射。
- EngineAttributes 不再判断飞板璐身份；按分发器返回的属性调整计算，并传递判定内禁用伙伴实例。
- EngineBusinessChecks 不再逐伙伴计算打工奖励或天琴张数；EngineRewards 不再自行判断起司派存在；EngineRerolls 不再扫描甜贝儿身份或裁决链费用。
- EngineFacts 不再内联循雨发奖；EngineMovementActions 不再内联角色次数消耗；EnginePhases 的开局角色裁决移入处理器；EngineSettlement 不再内联丹青身份分支。
- 业务模块保留通用状态落地、原阶段去重、资源事实及纯公开表现。大麦、天琴、飞板璐等名称仍可存在于表现/协议身份中，不属于第二份技能算法。EngineServerDice 中红方固定来源编码是落盘协议身份，不是另一个发动入口。
- EngineQuests.hasActivePartner 是通用真实持有状态读取（现有测试也使用），不再用它计算大麦奖励。
- 两份现有测试仅机械更新处理器类型/导入，未删除断言、放宽卡池或新增跳过。

完整新增/修改/移除文件清单：[changed-files.json](../target/skill-dispatch-v1-20261215/changed-files.json)。上一批装备最终组合预验和信物实际结果提示保留。

## 奖励边界与冻结

RewardSettlementService 接收业务明确分类的来源、受益人、原始奖励及业务实例上下文。RewardAdjuster 通过同步分发器收集调整，RewardPlan 保存 original、adjustments（effectId/sourceType/sourceId/resource/mode/amount/before/after）、adjusted。内部 sourceId 是实际来源实例，不由客户端价格、正负数或日志推测。

计算支持 MULTIPLY、ADD、SUBTRACT、APPEND、REPLACE、CANCEL；稳定先乘后加。当前正式修正是大麦加法，没有新增倍率卡。3×2+2=8 的纯计算专项通过；未核定的新卡顺序/取整不能靠此模型擅自开放。APPEND 用于数值份数，不代表候选自动入包。

进入调整器：WORK_REWARD、QUEST_REWARD、XUN_FIRST_WEATHER_FACTORY、OPENING_SKILL、TROPHY_SALE_REWARD、GEM_SALE_REWARD、THEFT_WORK_PAYOUT。偷打工点是独立来源，不触发苹果家族打工加奖。

不进入：普通买卖价款、兑换、付费招募、费用/返还、玩家金币/卡转移、偷货架、纸笔转移、基础回合刷新、属性/面板变化、纯控制选择。大布莱恩特例的速度/社交点是既定属性资源规则，不伪装为金币/声望奖励。

任务在全部目标达标时只调整一次，将 rewardPlan 连同既有 coins/prestige/itemCount/partnerCoins 保存在原 settlement_json。提交通过 payFrozenQuest 只支付该快照，不查询当前队伍再调整；查询、领取、重连和原请求重放不重新准备奖励。旧已保存快照仍原样兑现，不回填。大麦实际组成按计划中明确 effectId 的调整识别，不以金币总净差猜来源。

开局的 CANDIDATE_COUNT=3 与 ITEM_COUNT=1 分开；宝石 ITEM_COUNT=2，仍逐件FIFO确认。奖励计划不是已获得道具；只有既有成功领取才写实际获得。牌堆不足、容量、整理、放弃及实卡生命周期不变。开局/宝石计划随真实待领事实保存，任务计划在结算JSON，打工计划随资源及WORK_RESOLVED事实保存。

防重复沿用原权威终结条件：任务状态和实卡弃置、判定唯一终结、开局 opening_processed、道具实例出售的阶段执行记录、偷窃协调状态；未新增按 operationId 一刀切吞掉同次不同奖励的缓存。计划准备无写入；实际支付、事实、版本、原幂等账本仍在原事务，失败全部回滚。

## 接口影响

无新增URL、动作、请求字段、公开能力版本或公开DTO。原 USE_CHARACTER_SKILL、/reroll、/draw、/confirm、任务主动提交及 FIFO 解决路径不变；原 requestId 完整请求体重试和 stateVersion/authorizationRound 语义不变。原公开轮询事件及快照白名单不扩大，内部 rewardPlan 不作为新公开响应透传。

本轮没有采集HTTP原包，不提供手拼“真实HTTP”样例。客户端无需因内部迁移增加新按钮、主动发动被动或重新请求甜贝儿技能；本轮不修改客户端任何文件。

## 最小隔离验证

执行 [SkillDispatchV1Test](../src/test/java/com/ariaplume/es/game/engine/SkillDispatchV1Test.java)，仅一个本机隔离 H2 专项，Primary 数据源核验 jdbc:h2:mem 并拒绝 MySQL 环境变量。构建使用已有JDK17/Maven，在 target/skill-dispatch-v1-20261215/verified-work；未在根目录clean。

```text
mvn -f target/skill-dispatch-v1-20261215/verified-work/pom.xml -Dtest=SkillDispatchV1Test -DargLine=-Dfile.encoding=UTF-8 test
```

最终结果见 [accepted.log](../target/skill-dispatch-v1-20261215/accepted.log)，7项，0失败、0错误、0跳过。一个测试内复用五个旧角色小样本，不等于运行旧测试全类；不会执行其中已过期的整池数量断言。

覆盖：先乘后加审计与非奖励来源拒绝；大麦达标冻结后离队仍唯一兑现；打工/偷地点边界及待生效不加奖；飞板璐真实上回合两项独立和露娜无额外效果；天琴/起司派/甜贝儿查询与禁用、免费/付费链；红方/机遇重放及当前结果；真实事件约束失败后全事务回滚和原请求重试。角色合并样本覆盖夜灵、正负等式、丹青及大布莱恩、橙羽、循雨、蛋黄、浊星既有主流程。

过程日志保留：compile-1 是早期源码阶段编译通过，不代替最终验证；compile-2 是构建副本复制嵌套导致旧文件混入，另换干净 verified-work；focused-1 缺一个分发入口转接，已补；focused-2 发现迁移SQL误选无id的激活表主键及测试打工属性不匹配，改为真实player_partner_id/STRENGTH，未改表或玩法。后续成功日志不覆盖这些失败证据。

## 未验证与后续

未跑全量、MySQL、双库、真实HTTP、进程重启、所有技能×业务×装备组合或并发全排列。未声称历史失败被修复。倍率/替换/取消目前没有新正式技能挂接，不以纯模型单测冒称新玩法已验收。

无表结构、种子、地图、卡池、迁移或运行配置变更；现有运行表是前提。本轮不操作运行库/真实对局、不清数据、不部署、不打发布包、不推送。

故事书招天琴、滑板招飞板璐、蝴蝶结招甜贝儿继续关闭；未开放反派、调查或新羁绊。需要用户决策的点：本轮未发现。停在本地待验收。
