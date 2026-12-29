# 调查组接线（本地未审核）

## 第二阶段 UNREVIEWED_LOCAL（开发2号已停写，交总成验证；未自行执行Maven）

保留第一阶段1036双实卡隐藏占用/过滤；本组仅扩调查21实卡和TreasureQuests，宝藏道具效果由relics/wish组负责。新增6道具1033/34/35/37/38/39的准入/效果由总成确认登记，调查本身只向原ReviewSupport授予真实SPECIAL_AVAILABLE卡，不混入普通牌堆。

新增@Service TreasureQuests implements ReviewModule，key=treasureQuests：
- `boolean preventInvestigationTreasure(game,player)`：069仍IN_PROGRESS时，真实调查成功不抽宝藏；InvestigationReviewService.finish必须在发布INVESTIGATION_SUCCESS前冻结这个值（第三次也不抽），之后仍关闭实际调查格。
- `boolean suppress(game,player,questId)`：072仍IN_PROGRESS且本次提交为PUBLIC普通任务时true，第四次也抑制。请总成在所有基本/特殊奖励发放前调用，冻结rewardSuppressed并带入QUEST_COMPLETED；保留完成事实和正常技能时机。不得让其他模块从rewardSuppressed=true的事件补发奖励。
- `int exchangeCoinsCost(game,player)`及EngineResourceExchange.quote：070提交后本局金币换声望每组2币，反向仍3币；报价/扣款同源，保持原社交费用。成功新增一次RESOURCE_EXCHANGED，direction/groups/实际变化供028/029。
- `PendingHandling resolve(PendingRequest)`：请PendingDispatcher精确注册OPTIONAL/TREASURE_CONTINUE。074用原QUEST_FULL_SOCIAL_CHECK（CHARM/MIND、CRYSTAL_CASTLE、FULL、9），只由已COMPLETED原QUEST待骰的CHECK_RESOLVED入队；成功FIFO选2声望或4币，失败FIFO选付2币续留/终止，不发QUEST_COMPLETED，不入READY。默认确认后选，客户端不能提前传胜败/领奖值。普通SUBMIT_QUEST须对074拒绝；原手动放弃若保留仍走原费用及门禁，不能把失败终止冒充付费放弃，判定/FIFO中不能插入。

总成请统一放行069/070/072/074原SPECIAL任务实卡，072与既有071免栏；不能进入公共板/纸笔/偷任务。推进只调QuestPackSupport.advance，达标仍原READY→SUBMIT结算，069/072基础15声望覆盖；070已持10币在领取时即锁达标（QUEST_ACCEPTED钩子），074持续不走达标。

调查难度原059减值之上加JourneyQuests.investigationDelta的带符号返回值，不自行再取负或改行旅规则。

交接测试源：`src/test/java/com/ariaplume/es/game/engine/TreasurePackTest.java`，共4个集中场景（本组未运行，不能标通过）：21实卡及1033满包FIFO同卡领取；069三次不抽/关格与070锁定/双向兑换/原单重放；072四次抑制含第四次与071不补发；074确认后FIFO奖励、付费续留、不足无惩罚终止与原单重放。仅允许内存H2，拒绝ES_ENGINE_V2_MYSQL_URL及非内存数据源。位置、面板、牌序是隔离前置，非已验收移动或发奖。074结果写入原scope日志及实例状态，Map业务receipt不是新增客户端响应字段。

静态自查完成后停写。本组未修改共享准入、任务结算、检查/阶段/FIFO分发；上述接线需总成完成并验证后才能整体准入。不需要本组SQL迁移；所有内容仅本地未审核，未启动服务、未访问数据库或生成发布包。

开发 1 号在公共层接线，本组不改公共文件。类均在 engine.review.investigation，建议循环依赖处使用 @Lazy。

1. InvestigationReviewService（ReviewModule，key=investigation）注册 INVESTIGATE；EngineChecks.prepare 原签名 public。execute 返回 pendingCheck（PendingCheckVO），模块主动 begin，EngineGameFacade 对 review.handles 跳过重复 begin。EngineCheckContext.damage 允许 INVESTIGATION，valid 公共校验后该业务调用 boolean investigation.valid(PendingGameCheck check)。EngineChecks.finish：V2_INVESTIGATION 的 logSource=INVESTIGATION，record 后调用 void investigation.finish(PendingGameCheck check,CheckLogVO result)，保持原事务、确认及超时路径。预览可用 investigation.view 返回的规则。
2. PendingDispatcher 注册 kind=OPTIONAL，source 分别为 INVESTIGATION、CADANCE_TREASURE、THORAX_REPLACE、ROCKHOOF_SWAP，均调用 PendingHandling investigation.resolve(PendingRequest request)。沿用 RESOLVE_TURN_START_EFFECT、rewardId/cardId/abandon，星璇另传 starswirlReward，交换以队首候选序号作 cardId，本人另见 payPlayerItemId。无需新路由。
3. EngineAdmission 对 INVESTIGATION、TREASURE 用 InvestigationReviewService.admit(ResourceKind kind, Map<String,Object> config) 静态布尔方法，准入正式调查点、五伙伴、冥影、谐律之源和 067/068/071/073。专属伙伴及 1036 副本可查、可 grantPartner/grantItem，严禁进普通抽牌/回收。1041 水晶爱心是 BOSS 专属，不从宝藏生成。BossReviewService.grantShadow(game,player)、PartnerQuestReviewService.grantTreasureQuest(game,player,questId) 与 investigationDelta(game,player,cellId)（059，预览及发起）由本组调用。
4. 秋烨 capacityBonus=2；石蹄 countsAsPartner=false，ACTIVE 覆盖星璇 countsAsPartner=false，均占栏。银甲特殊招募读 INVESTIGATION_SUCCESS。本组 PartnerPassiveEffect 登记秋烨社交、星璇魔法、银甲+暮光成功奖励、糖糖和天琴各自独立一次、天角降生（两来源都要 allOf 另两名，统一 onceKey=ROYAL_FAMILY_MATCH_HIGHEST_PRESTIGE）。由原 BOND_START/FACT 兑现，不要在模块 start 重复发。
5. ReviewModule.fact 须接到 DECK_CARD_DISCARDED（ITEM，须有实卡 id，若元数据没有请补 cardId）、任务离栏事实；本组会核实真实弃牌与任务状态。请保留原事件元数据。
6. PartnerRosterService.equivalentPrestige 当前按实际持有调查伙伴计 4，不重复计对应 RESOLVED；幻型使用 dismissForSkill(game,player,instance,source) 和 join。非回合方星璇也应有团队魔法，EngineAttributes 若保留非回合方过滤，请仅过滤限本人回合的效果。
7. 核对 runtimeManifest 的 closedScopes 和判定业务清单是否仍沿用旧值。调查快照已校验 reviewDifficultyModifier，不重复应用反派难度。
