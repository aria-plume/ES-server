# 调查道具接线（本地未审核 UNREVIEWED_LOCAL）

类 review.relics.RelicEffects implements ReviewModule，key=relics。由总成在公共层 @Lazy 接入，无单独路由。

1. EngineAdmission.ITEMS/EFFECTS 加入 resource.EngineItemRules.RELIC_EFFECTS（Map<Long,String>，1033～1039，含既有1036，注意集合重复）。GameResourceCopies.validate 对这些项调用 static void EngineItemRules.verifyRelic(Map<String,Object> item)，跳过通用消耗品持续时间判断。全部 deck_type=INVESTIGATION，数量1，SPECIAL_AVAILABLE，禁入普通堆。调查组接七种 INV_ITEM_* 的真实发放，1036 沿用第一阶段占用和保护。
2. EngineChecks.preview 和 prepare 对正难度、非方向判定经 reviewDifficultyDelta 合入权杖负修正，沿用 reviewDifficultyModifier 冻结校验，不要叠入眼镜。public int difficultyDelta(long game,long player) 返回 -1 或 0。偷窃组与其他独立预览/禁用者可调同名重载 (long game,long player,Set<Long> excludedItems,Set<Long> excludedPartners)，两集合为局内实例。六维及心灵直接用现有装备增量一次，不再追加。
3. PendingDispatcher 精确登记 kind=OPTIONAL、source=RELIC_BADGE -> public PendingHandling resolve(PendingRequest request)。原 RESOLVE_TURN_START_EFFECT 传 rewardId/cardId，或 abandon=true；原队首拥有者才可选。**EnginePhases START case 5 在 OPTIONAL effects 前执行** `once(gameId,playerId,"START","RELIC_BADGE",0,()->relics.offerBadge(gameId,playerId));if(rewards.head(gameId)!=null)return;`，签名 public void offerBadge(long game,long player)。必须在法杖改点完成后再选目标并消耗全部实际行动；模块 start 只处理榨汁机。无需新表、HTTP。
4. RewardSettlementService.SOURCES 请放行 JUICER_REWARD、RELIC_SALE_REWARD 两种真实来源。EngineQueries 的 SHOP_SELL_ITEM 聚合资格调用 EngineItemRules.ordinarySale(long itemId) 过滤。EngineItemUseEligibility.reason 请对 HAND 1035/1036/1039 在通用 usable 判断前分别返回 USE_SOUND_SYSTEM_REQUIRED / BOSS_USE_HARMONY_REQUIRED / SELL_RELIC_REQUIRED，避免将碟机和谐律之源显示成只能出售。
5. 统一 /actions 的 USE_SOUND_SYSTEM 仅 playerItemId；SELL_RELIC 仅 playerItemId 和 reward=COINS/PRESTIGE；原 USE_ITEM、PLAY_ITEM 不消费上述卡。1037 额外偷窃由 wish 组负责。
6. TrialQuests 在037实际提交且非 rewardSuppressed 时调用 action.EngineItemActions 的 public Map<String,Object> placeQuestFashion(long game,long player,long playerQuestId,long checkId)。checkId 用成功的 V2_QUEST pending_game_check.id，非 checkLogId。沿用扣放实卡、出售及展示，不产生伙伴技能发动。
7. 其他独立预览（例如 EngineItemChoices.display 的 STORYBOOK_TRIGGER）也请按同一规则合并负修正。若 PendingBusinessHandlers.candidateExecutionReason 支持精确分派，RELIC_BADGE 调用 public String badgeReason(long game,long player,Map<String,Object> candidate)，放弃始终保留。

## 本地暂定规则（UNREVIEWED_LOCAL）

- 所有选择沿用 /actions 的 playerId、requestId、stateVersion 和原事务。本人 engineState.partnerReview.relics 返回 soundSystemIds、relicIds、saleRewards 和 reviewStatus，均为本人手牌实例或固定选项，时机看 availableActions。原图鉴、商店、装备、道具和 FIFO 不由模块另建 DTO。
- 圣徽：法杖和拖车之后、进入 MIDDLE 前选一张候选（cardId=targetCellId），实际行动点须大于零，放弃或无可选格不扣费。可跨路、跨缝，不允许原地、外图和封锁目标；确认时重查来源实卡、个人回合和落点，原子扣掉当时全部行动点。LEAVE_CELL 记离开，EngineFacts.position 产生权威 ARRIVE_CELL 及停留依据。榨汁机用 ReviewRuntime.start 的每人每回合模块执行键一次发 2 金币。两件装备均不消耗本体。
- 权杖和心想事成之书的原始六维分别由装备字段提供 +1 全属性、心灵 -2，遵循已有耳机正增量、机器/博士手牌有效性、临时排除和真实伙伴计数。只有权杖生效且无实际伙伴才额外减难 1。
- 碟机需在 PARTNER_SUMMON，本次不额扣社交。按 DJ_PON3、OCTAVIA 顺序，仅授予未在场且仍在普通 DECK 的真实实卡；已持有、待激活、预留、待选、弃堆均不取。无一可发则保留碟机。满栏按原 REVIEW_PARTNER_GRANT 入队。
- 文物在 SHOP 付 1 社交，仅可选 PRESTIGE（5）或 COINS（15），不叠加普通卖价。1033～1037 可按模板卖 5 金币；1038 无模板卖价，禁止普通出售，可弃。1036 反派业务及水晶爱心仍由原组独立控制，不改其保留、使用和回收。
- 037 只由 TrialQuests 对成功提交、非抑制且未发过的任务调用，扣放 source_tag=QUEST_037_FASHION，不公开牌底；同样由 performance.fashionIds 与 SELL_FASHION 处理，不增加第二条提交路径。

## 最小验证边界

RelicPackTest 四个纯内存 H2 场景：圣徽/榨汁机 START 恢复与放弃、机器手牌双装备及原判定、碟机满栏 FIFO、文物选择与重放。夹具只安排本局取得和站位；不在本组启动或运行，由总成统一执行。037 属判定组提交链。未覆盖所有封锁、禁用、叠装、任务抑制、弱网与并发组合。
