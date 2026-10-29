package com.ariaplume.es.partner.service;

public interface PartnerSkillRuleService {

    int resolvePartnerSlotLimit(Long gameId, Long playerId);

    int resolveOccupiedPartnerSlots(Long gameId, Long playerId);

    boolean wouldExceedPartnerSlotLimit(Long gameId, Long playerId, Long incomingPartnerId);

    int resolveQuestCompletePrestigeBonus(Long gameId, Long playerId);

    int resolveQuestCompleteCoinBonus(Long gameId, Long playerId);

    int resolveQuestCompleteItemDraws(Long gameId, Long playerId);

    int resolvePartnerOfferExtraCards(Long gameId, Long playerId);

    int resolveActiveQuestLimit(Long gameId, Long playerId);

    boolean canAcceptQuestAnywhere(Long gameId, Long playerId);

    Integer resolveAcceptQuestAnywhereSocialCost(Long gameId, Long playerId);

    boolean shouldAutoAcceptQuestAfterRecruit(Long gameId, Long playerId, Long recruitedPartnerId);

    int resolveRecruitPrestigeCostReduction(Long gameId, Long playerId);

    int resolveRecruitPrestigeCoinSubstitutionRate(Long gameId, Long playerId);

    int resolveShopSellPrestigeBonus(Long gameId, Long playerId, Integer sellPrice);

    boolean ignoresMapEdgeRequirement(Long gameId, Long playerId, String requiredAbility);

    int resolveSweetAppleWorkCoinBonus(Long gameId, Long playerId, Long cellId);

    int resolveQuestExchangeSocialCost(Long gameId, Long playerId, int defaultCost);

    int resolvePartnerDismissSocialCost(Long gameId, Long playerId, int defaultCost);

    int resolvePartnerDismissPrestigeRefund(Long gameId, Long playerId);

    int resolveStealSuccessPrestigeBonus(Long gameId, Long playerId);

    boolean canTryTrixieStealEscape(Long gameId, Long playerId);

    boolean canStealQuest(Long gameId, Long playerId, int teamMind);
}
