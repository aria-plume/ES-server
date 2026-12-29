# 身份与复制组接线（本地未审核）

开发 1 号请按本局副本登记原 effect_id，不改模板：

- PRINCESS_CELESTIA 身份 slots=0；CELESTIA_NO_PARTNER_SLOT；BOND_CELESTIA_ANY_BOND_PARTNER 持续 allOf=[PRINCESS_CELESTIA]。大公主只补每组一个缺位。
- FLUTTERSHY / DOCTOR_HOOVES 身份 countsAsPartner=false，slots=1；FLUTTERSHY_NOT_CONSIDERED_PARTNER_AURA、DOCTOR_NOT_CONSIDERED_PARTNER_HAND_EQUIPMENT_IF_SOLO；BOND_DOCTOR_DERPY_SOCIAL_SET_4 持续 allOf=[DERPY]；小蝶无序羁绊由反派组接。
- STARLIGHT_GLIMMER 身份 capacityBonus=1（不再另加）；STARLIGHT_PARTNER_SLOT_PLUS_1、STARLIGHT_REWRITE_HISTORY_CHOOSE_BOND_TARGET；BOND_STARLIGHT_TRIXIE_REFORM_GAIN_PRESTIGE_5 ONCE allOf=[TRIXIE]，沿用旧 ID 实际加 3。
- APPLE_BLOOM：APPLE_BLOOM_COPY_PARTNER_ACTIVE_SKILL；与 SWEETIE_BELLE、SCOOTALOO 同登记 BOND_CMC_GAIN_PRESTIGE_8 ONCE allOf=[APPLE_BLOOM,SCOOTALOO,SWEETIE_BELLE]，同 onceKey。PRINCESS_LUNA 增开 BOND_LUNA_CELESTIA_MATCH_HIGHEST_PRESTIGE ONCE allOf=[PRINCESS_CELESTIA]。
- SUNSET_SHIMMER：SUNSET_MASTER_SISTER_CHOICE 是 **BOND**，持续 allOf=[TWILIGHT_SPARKLE]，主动一局一次；偷窃由其他组接。上述三个主动由本组 PartnerActiveEffect 注册、三项 ONCE 由本组 PartnerPassiveEffect 走 BOND_START。无需另加分发、次数、奖励。TeamReviewService implements ReviewModule，key=team；经济组可调 public boolean m6Present(long game)。

公共接点（本组不改公共文件）：

1. PartnerSkillHandler 注入 SkillEligibility，在 source、activeViews 将按 partner_id 筛选的技能集合换成 eligibility.activeRules(game,player,owned)（返回 List<Map<String,Object>>，已限定本实例，保留后续 effect、handler、bonds.eligible 等过滤），使小苹花可用所获主动，仍走原费用/次数/判定/续接。请不要再按 partner_id 过滤返回值。
2. EngineAttributes.detail 在 members 填完、MEMBER_ATTRIBUTES 循环前调用 snapshot.applyTeamAttributes(members)（Map<Long,Map<String,Object>>；只改本次工作副本），处理博士社交、崔克茜和余晖心灵缺项。装备改为 equipmentEligibility.effective(gameId,playerId,excludedItems,excludedPartners)，1007 的无伙伴判断用 identities.partnerCount(gameId,playerId,excludedPartners)==0。
3. PartnerTeam.projected、EngineItemState.rosterChangeReason / projectedLoadCapacity 的 equipment.effective(game,player,held,Set.of(),partners==0) 追加第六参 removed==null?Set.of():Set.of(removed)（按各处实际变量名，Set<Long>，防遣散博士仍算手牌装备）。END、非自愿失效仍走原 EngineEquipmentChanges + FORCED_ORGANIZE。
4. PartnerRosterService 请提供 public void dismissForSkill(long game,long player,long instance,String source)，内部复用 leave(game,player,dismissiblePartner(game,player,instance),source)，大师姐免费遣散专用。本组负责事前资格容量、失效清理及发奖。
5. 其他组非分发器的组合查询可用 BondResolver.hasBond(long game,long player,String sourceCode,String targetCode,Set<Long> excluded)，只用于羁绊，不能替代实卡所有权。
6. GameResourceCopies 注意 EngineSweetieRules.freezeSkill 会预先把甜贝儿的 CMC 标为 runtime_enabled=false，需仅对其 LEGACY 重投做原规范化，CMC 走新准入。小呆、无畏、石灰、泽可拉、石蹄请与博士一样冻结 countsAsPartner=false。婆婆家族、小蝶光环、石蹄覆盖星璇由本组动态处理。
7. 本组已从 PartnerIdentity、PartnerSnapshot 对接 BossReviewService.partnerDisabled；请确保该方法只读反派状态，不调用伙伴查询，避免递归。禁用期间实卡占栏不消失，禁用和解除可能改变装备、容量，请反派组/开发1号在状态切换处用原 EngineEquipmentChanges 做被动失效整理，原主动遣散拦截不得挡免费强制整理。
8. 反派星光 BOSS_BORROW：PartnerSkillHandler.source 查 owned 改为 eligibility.activeSources(game,player).stream().filter(p->n(p,"id")==instance && "ACTIVE".equals(s(p,"status"))).findFirst().orElse(null)；activeViews 外层用 eligibility.activeSources(game,player)，两处内层仍用第 1 项 activeRules。PartnerIdentity.identity(game,owned).skills() 保留。本组只返回仍被禁用的真实 ACTIVE 来源，不转移实卡。PartnerPresentations.effect 只按 game+instance 查询 partner_id 用于展示，不要假设发动者一定是实卡持有者（包含已冻结的奖励）；甜贝儿和飞板璐原 activation 检查请传真实来源持有者，或仅对 source.skill().get("bossBorrowed")==true 跳过 activation 子查询。PartnerTeam.projected 计入 boss.convertedPartnerSlots 时需考虑移走小蝶的投影。
9. 反派组请拒绝 PENDING_ACTIVE 借技及无可借技能的选择（PartnerIdentity.borrowableRule(Map<String,Object> rule) 只允许 NORMAL，排除递归、实卡身份、专属持有动作）。
10. 必接：GamePublicOperations.partner 查技能的 findFirst() 与 orElseThrow 之间追加 `.or(()->com.ariaplume.es.game.engine.review.team.TeamBorrowing.presentationRule(store,game,actor,code,effectId,n(effect,"playerPartnerId")))`。否则小苹花成功借技后按原卡找不到该技能，会整笔回滚。该方法只核验已提交的本局本人选择、来源实例、技能和本局副本，保留小苹花卡面。
