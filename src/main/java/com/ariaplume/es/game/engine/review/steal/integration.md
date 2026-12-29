# 偷窃组接线（本地未审核）

- 开发1号按局内模板准入 FLASH_SENTRY / DIAMOND_TIARA_SILVER_SPOON / TRIXIE / SUNSET_SHIMMER 的普通技能；持续羁绊 BOND_DIAMOND_CMC_MIND_MINUS_1 为 anyOf=[APPLE_BLOOM,SCOOTALOO,SWEETIE_BELLE]，BOND_TRIXIE_SUNSET_STEAL_SOCIAL_COST_2 为 allOf=[SUNSET_SHIMMER]，均 TEAM 去重。闪卫调查、余晖大师姐由对应组处理。
- 本组提供 StealReviewService implements ReviewModule，key()=steal，原 STEAL / RESOLVE_TURN_START_EFFECT 接口，无新增 action。美式霸凌通过 PartnerPassiveEffect 的 ATTRIBUTES 返回 mind=-1；请 EngineAttributes 非本人回合也采纳此常驻团队效果（不要放开原角色临时效果或飞板璐）。其余资格通过 SkillEligibility.partners；遁走提供 PartnerActiveEffect，原队首确认后内部调用 PartnerSkillHandler.active，复用权威 PARTNER_SKILL，非自由发动。
- 请开发1号在 EngineGameFacade 的 RESOLVE_TURN_START_EFFECT 已创建判定回执分支（原 STORYBOOK）也识别 PARTNER_SKILL，返回 pendingCheck 并走原 CHECK_PREPARED。若共用判定失效取消入口存在，请在取消成功后同事务调用 EngineTheftPenalty.cancelEscape(PendingGameCheck check)，只在运行中处理损坏/过期上下文，不在结束局调用。无须新判定类型或待办类型。
- 反派组提供 BossReviewService.hasVillain(long game,long player)、owns(long game,long player,String bossCode)、forbiddenShopCard(long game,long player,long itemCardId)。黑晶王禁偷按实卡过滤货架和手牌。冥影失败计数由反派组在 ReviewModule.fact(long game,long player,String event,Map<String,Object> metadata) 接 THEFT_RESOLVED，metadata.shadowLock=true 且 success=false，按 theftId 一次；免罚不改失败。请勿再发声望或另做偷窃。
- 请开发1号 PendingDispatcher 注册 register("QUEST","THEFT_TRANSFER",b::transfer)；PendingBusinessHandlers.transfer 在放弃分支之后、ITEM 分支之前加 if("QUEST".equals(r.kind()))return quest(r); 领取走原 acceptReward+finishSelection，放弃走既有实卡 discard，两个分支均自动回调 EngineTheft.received。任务满栏同纸笔，请 PendingPolicy.paperCapacity 和 action 的 PAPER_PEN 条件也适用 kind=QUEST 且 source_type=THEFT_TRANSFER；若外层有 PAPER_PEN 专有判断请一起放开至该组合。
- 本组仅依赖统一事实转发，不需重复分发；不改模板、表和公共文件。

已核到主动判定回执、取消、ATTRIBUTES、四卡准入及反派事实接线。任务正向领取走原 QUEST 通配已通过；请特别检查上文任务放弃分支（通配默认回牌堆，非弃牌）以及 EngineGameFacade、EngineQueries 的 PAPER_PEN 外层条件。
