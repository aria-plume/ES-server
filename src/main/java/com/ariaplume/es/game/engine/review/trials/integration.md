# 判定任务 UNREVIEWED_LOCAL（未审核）

总成请注入 @Lazy engine.review.trials.TrialQuests，key=trials。

**联调重点**：EngineChecks.create / preview 的 trial 分支必须在 reviewQuests.fullCheckCost **之前**互斥分流（仅非 trial 才调旧费用），先调旧函数再覆盖 cost 会在第二项因 SOCIAL_SPENT 抛错。EngineQuests.validateLocation 对 040 不可先套 M6_HOME，改调 trials.validate 或冻结 040 的 required_cell_tag=null（本组仍逐格校验六个标签）。EngineQuests.checkTarget 对本组按 trials.validate 校验本次候选，使原预览对已投属性返回 canSelect=false。

1. public static boolean supports(String questCode)；public void validate(long game,long player,Map<String,Object> instance,String attribute)；public int cost(long game,long player,Map<String,Object> instance,String attribute)；public boolean continuing(long game,long player)。预览允许 null 属性。原 QUEST_SOCIAL_CHECK / QUEST_FULL_SOCIAL_CHECK 的资格、preview、create、位置、选项校验用前两方法，不套旧单目标/地点/049，必须 SERVER_DICE_V1。001 改 SOCIAL_CHECK、STRENGTH、难度7、社交2、目标1。041 一律不直接开放原行动。public boolean valid(PendingGameCheck check) 供 EngineCheckContext.valid 做完公共身份/版本/回合校验后使用：TRIAL_ATTRIBUTE 或本组 V2_QUEST 直接返回 trials.valid(check)，不再调用已扣费的 cost。旧任务事件匹配跳过本组。003/027/065 同实例续判免费。012 如方便请让 EngineChecks.finish 对本组以 finalValue == 6 判成功，避免回执显示 >=6；本组独立按恰好6推进。
2. **041** ReviewModule.actions 已登记 QUEST_041_ROLL_ATTRIBUTE，payload 仅 playerQuestId（可带 diceProtocol=SERVER_DICE_V1），本组收2社交后 checks.prepare + dice.begin。首骰业务 TRIAL_ATTRIBUTE，sourceId=playerQuestId，questId 和 playerQuestId 两列均 null，快照含任务双ID；属性存 DIRECTION，首骰不是属性判定。总成需要：
   - EngineChecks.prepare 的 boolean direction 包含 "TRIAL_ATTRIBUTE"；EngineServerDice.addResultBonus 和 effective 的森林封顶也包含它；可可已跳过 DIRECTION。EngineCheckContext.damage 白名单加入 TRIAL_ATTRIBUTE，按无属性值/修正/难度的 DIRECTION 校验，不套森林快照，valid 按第1条。
   - EngineChecks.finish 首骰同森林共用无结果的 pending.complete 分支，在 complete 成功后、forest.finish 前 `if("TRIAL_ATTRIBUTE".equals(check.getBusinessType()))return new Resolution(null,null,null,null,trials.selected(check));`。public Map<String,Object> selected(PendingGameCheck check) 在原事务自动创建并出点第二骰（正常 V2_QUEST、费用0），不发首骰 CHECK_RESOLVED/任务事实。EngineCheckFacade 首骰 message 处理空 result，第二骰从 playerViewState.pendingCheck 实际对应字段恢复。请检查超时回落的空 result 分支。不要在首骰再扣费或额外 begin。
   - EngineGameFacade 的 playerQuestId 通用校验请允许此登记动作（模块自校验实例，不收 questId）。PendingGameCheckMapper.selectDamagedPage 的无属性判定例外目前仅 FOREST_MOVE，请同时核对 TRIAL_ATTRIBUTE 避免被误扫。
   - EngineMaintenance 在 offline 自动 phases.end 前务必加 !review.waitingCheck(gameId)，否则首骰托管刚创建第二骰就跨回合。首骰 triggerType=TRIAL_ATTRIBUTE，actionType=QUEST_041_ROLL_ATTRIBUTE。第二骰为 QUEST_SOCIAL_CHECK / SOCIAL_CHECK，preparation.selectorCheckId 关联首骰。
3. CHECK_RESOLVED 提供 checkId、playerQuestId、原 attributeType、source=V2_QUEST；QUEST_COMPLETED 提供 playerQuestId、rewardSuppressed（072），此时应已写 COMPLETED。037 由本组同事务调用调查道具组提供的 EngineItemActions.placeQuestFashion(long game,long player,long playerQuestId,long checkId)，不要再从旧 reward_special_effect_id 发牌。
4. 本组在 fact 内调用 QuestPackSupport.advance，无须再记进度或跳回合。view 在 partnerReview.trials。仅由集成跑 TrialPackTest。

## 本组交付（未审核 UNREVIEWED_LOCAL）

仅改 review/trials/TrialQuests.java、TrialState.java、本说明及测试包 TrialPackTest.java。总成已提供 QuestPackSupport.advance，调查道具组已提供 placeQuestFashion；本组未修改公共类。上文为接线契约，不是测试结果。当前已看到 001 冻结、012 精确比较、040 位置分流、041 选择骰/实际判定/离线阻塞和 072 抑制接点；连续满社交的 create 与 preview 需确认没有先执行旧费用，预览每个属性需按 validate 校验。

本人 player-view 的 engineState.partnerReview.trials.quests[] 只列本组 IN_PROGRESS 实例。playerQuestId 用于区分持有历史；stageEligible 只代表地点、任务阶段与资源，仍需同时满足 availableActions、队首、回合、本人、无待骰等公共约束。remainingAttributes 是未用项，attributeOptions 是当前阶段可选项；另有 socialCost（不能发起满社交时看 unavailableReason）、requiresFullSocial、progress/target、attemptCount、successCount、lastAttempt、continuing、routeStage、completedHomes/remainingHomes 等。达标转到原任务列表 READY_TO_SUBMIT；SUBMIT_QUEST 才支付。

除 041 外沿用 QUEST_SOCIAL_CHECK 或 QUEST_FULL_SOCIAL_CHECK，payload 含 questId、playerQuestId、attributeType、diceProtocol=SERVER_DICE_V1。041 只收 QUEST_041_ROLL_ATTRIBUTE + playerQuestId，可显式带同一协议。首骰 1 到 6 依次力量、速度、社交、魔法、魅力、心灵。确认后读取本人当前待骰的新 checkId、版本、授权轮；第二骰费用 0。失败重试从第一骰重新付费。记录与重投复用原服务端权威点数。

| 任务 | 本地口径 |
| --- | --- |
| 001 / 004 | 甜苹果园分别力量 7、魔法 6，每次 2 社交。004 仅认本次接取后小蝶家再甜苹果园的真实到达，允许中途经过其他格。 |
| 003 / 027 / 065 | 按本局副本属性集各投一次，第一项必须满社交并付清；同实例后续项在该任务地点免费，允许跨回合，未锁死其他行动。失败记尝试且不能重复。成功数 k：003 得 1 声望 + k 金币，027 得 1+k 声望 + 3 金币，065 得 k 声望 + 2k 金币。 |
| 012 / 019 / 043 | 012 仅最终值恰为 6。019 和 043 每次确认失败写入一次本人 skip_turns，原 START 消费。森林按原 EVERFREE 标签，不扩大至仅有 MAZE 的地点。 |
| 020 / 039 | 020 按每次最终值的正增量累计至 18；039 满社交单次，低于阈值也完成尝试，基础声望为 min(5,max(0,最终值-6))。 |
| 037 / 040 | 037 仅在成功提交且未抑制时以冻结成功 checkId 制衣，沿用 SELL_FASHION；不套旧实施备注售价。040 六个住所分别成功一次，失败可重试，认 FASHION_SHOP。 |
| 041 | 如上。属性骰只定类别，不是成功判定、无任务进度，不消费可可；第二骰才按任务判定。 |

校验与留痕：已有 game_phase_execution 的 EVENT 行按 TRIAL:实例:checkId 存已处理的真实确认记录；TRIAL_SELECTOR、TRIAL_FASHION 防重复续接和发牌。判定原实例、操作、版本链、位置、原属性、费用、难度快照与权威持久化终态核对；重投不新增尝试。无 DDL，不改 031 至 036。

仅静态自查，未启动服务、编译、执行测试或接触运行库。TrialPackTest 交总成在隔离副本执行一次：003 失败计次与免费续判、041 两骰重放、037 提交制衣与 040 时装店唯一、004 接取后路线与 012 精确值。未覆盖其余逐卡、072 抑制实测、重连/超时重投交叉及多组实测。
