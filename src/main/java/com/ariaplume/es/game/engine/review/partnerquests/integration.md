# 伙伴关联任务接线（本地未审核）

## 第二阶段交接 UNREVIEWED_LOCAL（开发2号已停写，未运行测试）

- `grantTreasureQuest`现支持全部8张宝藏067～074，只授予原SPECIAL实卡并复用满栏待领；`slotFree`同时识别071/072。下面旧接线中的“仅071”“上述四张”属于首批历史范围，以本段为准。
- 新增069/070/072/074目标由共享QuestPackRules统一登记，本模块verify可委托TreasureQuests.validate；不要强行纳入旧CODES的单目标PARTNER_QUEST事件。074持续不走READY/自动提交。
- `completed`与`PartnerQuestRewards.repeatOrdinary`均识别rewardSuppressed，071不会补发抑制奖励；本模块的任务选择/特殊永久奖励同样在被抑制时跳过。正常完成事实及SOLO统计仍保留，其他组须遵守相同标记。
- 公共结算须在发任何奖励前调用`TreasureQuests.suppress(game,player,questId)`，冻结到settlement_json并放入QUEST_COMPLETED元数据；第四个普通任务必须先抑制再使072达标。普通任务PUBLIC限定，宝藏任务不得进入偷窃/纸笔/公共板。
- 其余签名、074 FIFO注册与报价接线见`review/investigation/integration.md`。测试仅交`TreasurePackTest`4场景源，由总成统一执行；本组无本轮测试通过声明，无SQL迁移或部署。

只接 engine.review.partnerquests.PartnerQuestReviewService（@Service，循环注入请用 @Lazy），key=partnerQuests。原行动、事务、事实、FIFO、版本及提交路径保留。任务组不改公共文件。

- 开发1号：EngineAdmission.QUESTS 合入 PartnerQuestReviewService.CODES（静态 Set<String>，只加 009/011/044/048/059/061/067/068/071/073）。GameResourceCopies 验证循环命中 CODES 时调用 static void verify(Map<String,Object> quest) 后 continue；生成单目标时命中 CODES 改用 static String eventType(Map<String,Object> quest)，目标 target_count 一律 1，071 为 2；其他字段沿原单目标。不要让六项判定匹配普通 CHECK_RESOLVED。
- 开发1号：EngineCardLifecycle.initialize 对 DeckKind.QUEST 且 quest_pool_type=TREASURE 初态 SPECIAL 不入 DECK；discard 同类到 RETIRED 不入 DISCARD 回收（同样写弃牌记录）。保留每张一实卡和守恒。纸笔仅普通任务。EngineChecks.create 及 preview 的 fullCheckCost 改调本服务 int fullCheckCost(long game,long player,Map<String,Object> instance,String attribute)，非本组委托原 EngineSocialCosts；EngineQuests.checkTarget 入口调 void validateAttempt(long game,long player,Map<String,Object> instance,String attribute) 拒重复属性。沿用服务端骰确认，六项只付首次满社交。
- 经济组：EngineQuests.hasCapacity 改用本服务 boolean hasCapacity(long game,long player)，acceptReward 仅 071 绕过容量；submitQuest 原 payout 后无需另发奖，QUEST_COMPLETED 由模块 fact 接。PartnerRecruitmentRules 计算最终声望费用时调用 int recruitPrestige(long game,long player,long partnerId,int cost)（067，预览和扣费共用）。请勿重复登记任务。
- 调查组：仅调查发放上述四张宝藏任务，调用 public void grantTreasureQuest(long game,long player,long questId)；旧城堡难度在预览及实际准备时加 int investigationDelta(long game,long player,long cellId)（059）。
- 反派组：地狱招募资格/实际扣费处使用 public boolean hasFreeRelease(long game,long player) 和 public void consumeFreeRelease(long game,long player)，在招募成功事务内消费一次，仍由反派组核验地点、候选、容量及其他资格。061 提交不直接给反派。
- 无新HTTP入口。009 走模块 QUEST_EXCHANGE；特殊宝藏状态通过模块 QUEST_VERIFY_PARTNER_STATE 主动核验；011/044/048 走原提交及队首选择。其余触发由 ReviewModule.fact 接收。接线完成前不能单独开放。
- 开发1号：PendingDispatcher 注册 OPTIONAL/PARTNER_QUEST_CHOICE → 本服务 public PendingHandling resolve(PendingRequest request)；EngineAttributes.detail 在 partners.addAll(members.values()) 前调 public void applyMagic(long game,long player,Map<Long,Map<String,Object>> members)，只改临时面板。
- 经济组：EngineQuests.checkTarget 调上文 validateAttempt（只需一次）；snapshot 中本组任务总数取单目标 target_count。011/044 以第六次完成产生一次整组达标事实。可按本服务 static boolean slotFree(Map<String,Object> quest) 判断 071。
- EngineQueries 已按实例复用 fullCheckCost(game,player,instance,null)，不需要再走 continuingContest。create、preview 按上文接线。hasCapacity 内部已调用经济组 economy.questLimit。
- 开发1号：EngineGameFacade 在准备判定前，对 QUEST_FULL_SOCIAL_CHECK 且 PartnerQuestReviewService.requiresServerDice(store.admitted(gameId,ResourceKind.QUEST,number(payload,"questId"))) 为真时要求 serverProtocol，否则 CHECK_PROTOCOL_MISMATCH。该静态方法仅识别 011/044，不影响原任务。
