# CORE_9 统一技能分发 V1 复核修复

2026-12-15。本地修复及单套隔离H2验证，未部署，交策划独立复核。本记录补正原V1验收，不覆盖原日志或历史样例。本轮不改Godot、客户端目录、正式卡池/模板、运行库或真实对局。

## 1. 真正的来源与奖励调整

SkillResult 不再只包含伙伴实例和数值。内部结果显式提供 effectId、sourceType、sourceId、priority、rewardChanges，调整项有 resource、targetResource、mode、amount、priority；一次效果另有 usageKey，同效组合可有 dedupKey。保留非奖励计算的 values，奖励时机禁止用 values 中的数字隐式推断 ADD。

SkillEffectProvider 是同一同步分发链的扩展来源注册，不是第二个结算器。正式伙伴处理器自行声明自己的PARTNER来源及ADD模式；分发器合并正式处理器与注册来源。RewardAdjuster 不再硬编码 PARTNER，也不再把所有数字当成加法。

七类明确来源全部进入分发：WORK_REWARD、QUEST_REWARD、XUN_FIRST_WEATHER_FACTORY、OPENING_SKILL、TROPHY_SALE_REWARD、GEM_SALE_REWARD、THEFT_WORK_PAYOUT。上下文包含 rewardSource、originalReward 及原业务身份/条件；苹果家族仍只匹配真实成功打工及甜苹果园，不匹配偷打工点。交易、转移、费用、返还、回合刷新和纯控制待办仍排除。

支持 COINS、PRESTIGE、ITEM_COUNT、CANDIDATE_COUNT；未知类型/不支持的跨类型运算明确拒绝，不能静默丢弃。MULTIPLY、ADD、SUBTRACT、APPEND、REPLACE、CANCEL 均有显式指令；REPLACE可将原资源清零并替换为另一类奖励。当前正式卡只有既定加法，其他模式仅由测试注册来源验证，不开放新卡。

RewardSettlementService 支付调整后金币/声望，并将实际道具份数送原FIFO；跨类型结果不能再被pay的资源白名单悄悄吞掉。EngineRewards.frozenItemGrants/frozenChoices只兑现，不再调整。候选张数与可领取份数分开；多份选择建立原FIFO中的多份真实待办，无候选不建空窗口。

任务在达标时保存 original/逐条来源与前后值/adjusted 及实际候选数到原 settlement_json；提交按冻结金额和份数支付，查询/换队/重连/领取/原请求重放不再调整。旧冻结任务和旧回执不回填。大麦组成通过明确effectId及最终仍存在的贡献识别，跨类型替换或取消不会把其他技能金额误记成大麦。

涉及：SkillResult、SkillContext、SkillEffectProvider、SkillDispatcher、PartnerSkillHandler、RewardPlan、RewardAdjuster、RewardSettlementService、EngineRewards、EngineQuests。

## 2. 优先级

分发先收集带来源、优先级和处理回调的注册项，按显式priority升序、effectId/sourceType/sourceId稳定排序后才调用处理器；不是先执行再对结果排序。非奖励时机同样执行，不依赖容器遍历或持有列表顺序，专项同时断言真实回调顺序。正式伙伴注册提供明确默认优先级，副本明确提供priority时使用该值。最后的身份排序仅稳定同级同效来源，不代替优先级。

奖励阶段在此基础上先执行MULTIPLY，再执行其他调整；各阶段内部仍按显式优先级与稳定身份排序。未定义的新卡非交换顺序不自动开放；当前正式技能的既定时机与阶段顺序不变。

## 3. 羁绊

正式准入仍由本局副本控制；未准入羁绊不会因通用匹配器存在而开放。BondResolver 现在按 ACTIVE 且未被本次临时禁用的实例重新计算组合：allOf、anyOf/minCount；不把PENDING_ACTIVE算生效，不把被禁用当真实离队。

现有大麦苹果家族的历史规则在处理器边界明确映射为家族集合至少一位，含自己，不改原金额。通用组合、失效、禁用及同效去重不再依赖这一条白名单。未知条件字段、缺组合和损坏数量拒绝，不解析卡面中文猜规则。

同效组合按dedupKey在优先级排序后选择一个来源，避免先遍历到谁就采用谁；原实例独立效果仍可独立存在。CONTINUOUS每次只读重算，不占次数。ONCE必须显式配置稳定onceKey，不自行猜测重获后是否重置；实际冻结/支付时才在原game_phase_execution记录用量，失败同事务回滚。没有新增已准入的一次羁绊或重获奖励规则。

通用组合/一次触发/同效去重测试只注册测试侧来源，不修改正式卡池或公共配置。涉及：BondResolver、SkillEligibility、SkillDispatcher、SkillUsageService、RewardSettlementService。

## 4. 残留入口

- EngineQuests.accept：橙羽身份和次数改为分发器questLocationBypass，不在业务层识别具体角色。
- EngineRewards：角色强制开始待办资格改为分发器startChoiceReason。
- EngineQueries：伙伴技能投影交给partnerView，由处理器判断主动方式与真实资格，不再在查询层识别甜贝儿。
- EngineRerolls：个人回合链读取、绑定与状态投影移入SkillUsageService；费用和链资格由统一入口/伙伴处理器负责。原模块只保留通用判定安全校验、原授权轮次与快照落地、作废旧点、120秒期限及唯一确认。
- 授权事件来源取本次分发返回的effectId，不硬编码猜来源。
- 剩余 `SWEETIE_REROLL` 是资源支出原source编码，保留以免破坏既有历史/任务事实契约；不是第二套资格算法。既有free_reroll_used/paid_reroll_used字段仍由授权事务持久化，不改表。
- 任务 partnerCoins、已有公开表现的伙伴/effect标识是旧接口金额拆分及表现身份；金额取明确审计来源，不给新来源贴大麦标签。

## 5. 大麦打工记录一致

EngineBusinessChecks.settleWork 先prepare，取得实际调整后金币；将 originalRewardCoins 单独记录，再将实际rewardCoins连同rewardPlan传入支付。COINS_GAINED 在写入时已拿到正确的实际值，而不是支付后才改局部Map。

小样本正式甜苹果园基础1金币、大麦家族加1，实际到账2：资源事实change_amount=2、before/after差2、metadata.rewardCoins=2、WORK_RESOLVED.rewardCoins=2、最终workResult.rewardCoins=2。originalRewardCoins=1，大麦公开表现只记加成1；同确认请求重放无新增记录。

## 实际验证与取样

最终命令，仅一个现有隔离H2专项：

```text
mvn -f target/skill-dispatch-v1-reviewfix-20261215/work/pom.xml -Dtest=SkillDispatchV1Test -DargLine=-Dfile.encoding=UTF-8 test
```

最终 [accepted-source-final.log](../target/skill-dispatch-v1-reviewfix-20261215/accepted-source-final.log)：**11项，0失败、0错误、0跳过**，北京时间2026-12-15 18:01:54。沿用原7项断言，新增4个合并样本，没有mock分发器、处理器或数据库，没有删除原断言。原合并角色样本修正为通过正常END等到正负等式本人的首次START，不再假定该角色必定是全局先手，仍断言唯一开局奖励。

[受测源码与证据SHA-256清单](../target/skill-dispatch-v1-reviewfix-20261215/source-and-evidence.json)逐文件核对src与pom共469份文件一致；[本轮源码差异清单](../target/skill-dispatch-v1-reviewfix-20261215/changed-files.json)为新增1、修改17、删除0。正式resources与本轮开始前快照逐文件哈希一致，8份最终服务级样例JSON解析通过、未发现凭据字段。前轮源码保存点与所有日志保留。

- 实际任务板接取042、真实1017提交达标、调整冻结、SUBMIT_QUEST支付：3金币×测试侧非伙伴运行效果倍率2＋ACTIVE大麦2＝8；反序来源返回/注册同结果；提交前换队不重算；原请求重放不重复发奖或事件。测试倍率来自TestConfiguration注册的SkillEffectProvider和真实game_runtime_effect测试实例，不改正式模板。
- 七类来源均经过真实分发器取得修正；跨类型COINS→ITEM_COUNT、取消、追加、扣减真正兑现为0金币、1声望、2份FIFO道具待领，实际领一份、放弃另一份，不再次调整。
- 奖励与非奖励优先级、不同持有来源同效去重、组合失效/禁用、持续与一次效果区分；一次用量与资源事实写入失败整体回滚，解除故障后正常支付，不吞同次不同合法奖励。
- 大麦打工四处实际金额一致及重放；原资格、重投、角色入口、任务冻结和事务故障样本继续通过。

最终取样为真实服务返回/持久化内容，**不是HTTP原包**。外层 evidenceType=ISOLATED_H2_SERVICE_NOT_HTTP，data是实际返回或实际记录：

- [8金币提交回执](../target/skill-dispatch-v1-reviewfix-20261215/work/target/skill-dispatch-review-samples/1a983855-7e0a-470b-bb1f-b04e24f3d006/eight-3.json)
- [冻结原始值、调整来源与最终值](../target/skill-dispatch-v1-reviewfix-20261215/work/target/skill-dispatch-review-samples/1a983855-7e0a-470b-bb1f-b04e24f3d006/frozen-plan-3.json)
- [反序来源8金币回执](../target/skill-dispatch-v1-reviewfix-20261215/work/target/skill-dispatch-review-samples/1a983855-7e0a-470b-bb1f-b04e24f3d006/reverse-eight-4.json)
- [跨类型奖励及真实FIFO](../target/skill-dispatch-v1-reviewfix-20261215/work/target/skill-dispatch-review-samples/1a983855-7e0a-470b-bb1f-b04e24f3d006/cross-type-pending-10.json)
- [优先级与羁绊计划](../target/skill-dispatch-v1-reviewfix-20261215/work/target/skill-dispatch-review-samples/1a983855-7e0a-470b-bb1f-b04e24f3d006/bond-plan-20.json)
- [大麦打工回执](../target/skill-dispatch-v1-reviewfix-20261215/work/target/skill-dispatch-review-samples/1a983855-7e0a-470b-bb1f-b04e24f3d006/big-mac-work-5.json)及[资源/业务事实](../target/skill-dispatch-v1-reviewfix-20261215/work/target/skill-dispatch-review-samples/1a983855-7e0a-470b-bb1f-b04e24f3d006/big-mac-facts-5.json)。

过程失败证据原样保留：focused-1是多余结束括号导致编译失败；focused-2暴露旧副本没有rules对象时的空值处理，修正后不再空指针；focused-3是新取样断言把已解析List当字符串再解析，改正辅助调用、未改业务断言。accepted及accepted-final是前一阶段成功记录；随后accepted-dispatch-order暴露旧角色样本误假定正负等式必为全局先手，修正真实轮转前置后accepted-source-final通过。全部分开保留，不覆盖前轮日志。

## 影响与未验证

没有新增HTTP协议、表、字段、迁移、配置或正式准入；新增字段仅在内部技能/奖励模型及既有JSON事实/快照。原路径、动作、requestId、stateVersion、FIFO、角色/伙伴数值不变。未修改/回填旧回执、旧任务或运行数据。

未跑全项目、MySQL、多库、HTTP矩阵、进程重启或所有技能组合；没有将11项小专项说成全项目通过。七类来源中只有代表性任务/打工和跨类型FIFO做完整业务链，其他来源以同分发/调整入口小样本验证，不冒称七类均采集了HTTP闭环。新模式与新羁绊仅测试侧验证，不代表正式开放。

需要用户决策的点：本轮未发现现行玩法冲突。未部署、打包、推送或操作运行库；停在本地交付，待策划按受测版本独立复核。
