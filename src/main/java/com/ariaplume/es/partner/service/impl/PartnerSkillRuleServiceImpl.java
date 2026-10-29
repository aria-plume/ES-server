package com.ariaplume.es.partner.service.impl;

import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
public class PartnerSkillRuleServiceImpl implements PartnerSkillRuleService {

    private static final int BASE_PARTNER_SLOT_LIMIT = 3;
    private static final int BASE_ACTIVE_QUEST_LIMIT = 2;
    private static final int TWILIGHT_ACTIVE_QUEST_LIMIT = 3;
    private static final int DERPY_BASE_MARKET_SELL_PRESTIGE_THRESHOLD = 3;
    private static final int DERPY_DOCTOR_BOND_MARKET_SELL_PRESTIGE_THRESHOLD = 2;
    private static final int APPLEJACK_COIN_SUBSTITUTION_RATE = 2;
    private static final int MAYOR_DISMISS_SOCIAL_COST = 0;
    private static final int MAYOR_DISMISS_PRESTIGE_REFUND = 1;
    private static final Long SWEET_APPLE_ACRES_TEST_CELL_ID = 2L;
    private static final String PARTNER_CODE_PINKIE = "PINKIE_PIE";
    private static final String PARTNER_CODE_CHEESE = "CHEESE_SANDWICH";
    private static final String PARTNER_CODE_GRANNY = "GRANNY_SMITH";
    private static final String PARTNER_CODE_DOCTOR_HOOVES = "DOCTOR_HOOVES";
    private static final String PARTNER_CODE_TWILIGHT = "TWILIGHT_SPARKLE";
    private static final int SPIKE_TWILIGHT_ACCEPT_QUEST_SOCIAL_COST = 2;
    private static final Set<String> APPLE_FAMILY_CODES = Set.of(
            "APPLEJACK",
            "BIG_MAC",
            "GRANNY_SMITH",
            "APPLE_BLOOM"
    );
    private static final String REQUIRED_ABILITY_EVERFREE = "EVERFREE";
    private static final String REQUIRED_ABILITY_EVERFREE_CN = "无尽之森";

    private final PlayerPartnerMapper playerPartnerMapper;
    private final PartnerSkillMapper partnerSkillMapper;

    public PartnerSkillRuleServiceImpl(PlayerPartnerMapper playerPartnerMapper,
                                       PartnerSkillMapper partnerSkillMapper) {
        this.playerPartnerMapper = playerPartnerMapper;
        this.partnerSkillMapper = partnerSkillMapper;
    }

    @Override
    public int resolvePartnerSlotLimit(Long gameId, Long playerId) {
        int limit = BASE_PARTNER_SLOT_LIMIT;
        limit += partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.PINKIE_PARTNER_SLOT_PLUS_3
        ) * 3;
        limit += partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.STARLIGHT_PARTNER_SLOT_PLUS_1
        );
        limit += partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.AUTUMN_PARTNER_SLOT_PLUS_2
        ) * 2;
        if (hasActiveEffectWithPartner(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_MAYOR_GRANNY_SOCIAL_6_SLOT_PLUS_1,
                PARTNER_CODE_GRANNY
        )) {
            limit++;
        }
        return limit;
    }

    @Override
    public int resolveOccupiedPartnerSlots(Long gameId, Long playerId) {
        return playerPartnerMapper.countOwnedSlotOccupyingByGameAndPlayer(gameId, playerId);
    }

    @Override
    public boolean wouldExceedPartnerSlotLimit(Long gameId, Long playerId, Long incomingPartnerId) {
        int occupiedAfterRecruit = resolveOccupiedPartnerSlots(gameId, playerId);
        if (!hasPartnerEffect(incomingPartnerId, PartnerSkillEffectIds.CELESTIA_NO_PARTNER_SLOT)) {
            occupiedAfterRecruit++;
        }
        return occupiedAfterRecruit > resolvePartnerSlotLimit(gameId, playerId);
    }

    @Override
    public int resolveQuestCompletePrestigeBonus(Long gameId, Long playerId) {
        int bonus = partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.TWILIGHT_QUEST_COMPLETE_PRESTIGE_PLUS_1
        );
        if (playerPartnerMapper.countActiveConsideredByGameAndPlayer(gameId, playerId) <= 0
                && partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.DARING_NOT_CONSIDERED_PARTNER_SOLO_QUEST_PRESTIGE_PLUS_1
        ) > 0) {
            bonus++;
        }
        return bonus;
    }

    @Override
    public int resolveQuestCompleteCoinBonus(Long gameId, Long playerId) {
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.BIG_MAC_QUEST_COMPLETE_COINS_PLUS_2
        ) * 2;
    }

    @Override
    public int resolveQuestCompleteItemDraws(Long gameId, Long playerId) {
        if (playerPartnerMapper.countActiveConsideredByGameAndPlayer(gameId, playerId) > 0) {
            return 0;
        }
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.LIMESTONE_NOT_CONSIDERED_PARTNER_SOLO_QUEST_RANDOM_ITEM
        );
    }

    @Override
    public int resolvePartnerOfferExtraCards(Long gameId, Long playerId) {
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.LYRA_PARTNER_OFFER_CARD_PLUS_1
        );
    }

    @Override
    public int resolveActiveQuestLimit(Long gameId, Long playerId) {
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.TWILIGHT_ACTIVE_QUEST_LIMIT_3
        ) > 0 ? TWILIGHT_ACTIVE_QUEST_LIMIT : BASE_ACTIVE_QUEST_LIMIT;
    }

    @Override
    public boolean canAcceptQuestAnywhere(Long gameId, Long playerId) {
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.SPIKE_ACCEPT_QUEST_ANYWHERE_FULL_SOCIAL
        ) > 0;
    }

    @Override
    public Integer resolveAcceptQuestAnywhereSocialCost(Long gameId, Long playerId) {
        if (hasActiveEffectWithPartner(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_SPIKE_TWILIGHT_ACCEPT_QUEST_SOCIAL_2_SPEED_4,
                PARTNER_CODE_TWILIGHT
        )) {
            return SPIKE_TWILIGHT_ACCEPT_QUEST_SOCIAL_COST;
        }
        return null;
    }

    @Override
    public boolean shouldAutoAcceptQuestAfterRecruit(Long gameId, Long playerId, Long recruitedPartnerId) {
        return playerPartnerMapper.countActiveConsideredByGameAndPlayer(gameId, playerId) <= 0
                && hasPartnerEffect(recruitedPartnerId, PartnerSkillEffectIds.BOND_DARING_SOLO_RECRUIT_ACCEPT_QUEST);
    }

    @Override
    public int resolveRecruitPrestigeCostReduction(Long gameId, Long playerId) {
        int reduction = partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1
        );
        if (hasActiveEffectWithPartner(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_PINKIE_CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1,
                PARTNER_CODE_CHEESE
        )) {
            reduction++;
        }
        if (hasActiveEffectWithPartner(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_CHEESE_PINKIE_RECRUIT_PRESTIGE_COST_MINUS_1,
                PARTNER_CODE_PINKIE
        )) {
            reduction++;
        }
        return reduction;
    }

    @Override
    public int resolveRecruitPrestigeCoinSubstitutionRate(Long gameId, Long playerId) {
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.APPLEJACK_RECRUIT_PRESTIGE_COINS_SUBSTITUTE
        ) > 0 ? APPLEJACK_COIN_SUBSTITUTION_RATE : 0;
    }

    @Override
    public int resolveShopSellPrestigeBonus(Long gameId, Long playerId, Integer sellPrice) {
        if (safeInt(sellPrice) <= 0
                || playerPartnerMapper.countActiveConsideredByGameAndPlayer(gameId, playerId) > 0
                || partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.DERPY_NOT_CONSIDERED_PARTNER_MARKET_SELL_IF_SOLO
        ) <= 0) {
            return 0;
        }

        int threshold = partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_DERPY_DOCTOR_MARKET_SELL_THRESHOLD_2
        ) > 0 && partnerSkillMapper.countActivePlayerPartnerByCode(
                gameId,
                playerId,
                PARTNER_CODE_DOCTOR_HOOVES
        ) > 0
                ? DERPY_DOCTOR_BOND_MARKET_SELL_PRESTIGE_THRESHOLD
                : DERPY_BASE_MARKET_SELL_PRESTIGE_THRESHOLD;
        return sellPrice >= threshold ? 1 : 0;
    }

    @Override
    public boolean ignoresMapEdgeRequirement(Long gameId, Long playerId, String requiredAbility) {
        if (!isEverfreeRequirement(requiredAbility)) {
            return false;
        }
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.ZECORA_NOT_CONSIDERED_PARTNER_IGNORE_EVERFREE
        ) > 0;
    }

    @Override
    public int resolveSweetAppleWorkCoinBonus(Long gameId, Long playerId, Long cellId) {
        if (!SWEET_APPLE_ACRES_TEST_CELL_ID.equals(cellId)) {
            return 0;
        }
        boolean hasAppleFamilyWorkEffect = partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1
        ) > 0;
        boolean hasGrannyFamilyAura = partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.GRANNY_OTHER_PARTNERS_APPLE_FAMILY
        ) > 0;
        if (!hasAppleFamilyWorkEffect && !hasGrannyFamilyAura) {
            return 0;
        }
        if (hasGrannyFamilyAura) {
            return playerPartnerMapper.countActiveByGameAndPlayer(gameId, playerId);
        }
        return countActiveAppleFamilyPartners(gameId, playerId);
    }

    @Override
    public int resolveQuestExchangeSocialCost(Long gameId, Long playerId, int defaultCost) {
        int reduction = partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.GRANNY_QUEST_EXCHANGE_SOCIAL_COST_MINUS_1
        );
        return Math.max(0, defaultCost - reduction);
    }

    @Override
    public int resolvePartnerDismissSocialCost(Long gameId, Long playerId, int defaultCost) {
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.MAYOR_DISMISS_FREE_PRESTIGE_PLUS_1
        ) > 0 ? MAYOR_DISMISS_SOCIAL_COST : defaultCost;
    }

    @Override
    public int resolvePartnerDismissPrestigeRefund(Long gameId, Long playerId) {
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.MAYOR_DISMISS_FREE_PRESTIGE_PLUS_1
        ) > 0 ? MAYOR_DISMISS_PRESTIGE_REFUND : 0;
    }

    @Override
    public int resolveStealSuccessPrestigeBonus(Long gameId, Long playerId) {
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.SUNSET_STEAL_SUCCESS_PRESTIGE_PLUS_1
        );
    }

    @Override
    public boolean canTryTrixieStealEscape(Long gameId, Long playerId) {
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.TRIXIE_STEAL_FAIL_SPEED_CHECK_CANCEL_PENALTY
        ) > 0;
    }

    @Override
    public boolean canStealQuest(Long gameId, Long playerId, int teamMind) {
        return teamMind == 0 && partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.DIAMOND_MIND_0_STEAL_QUEST
        ) > 0;
    }

    private boolean hasPartnerEffect(Long partnerId, String effectId) {
        return partnerSkillMapper.countPartnerEffect(partnerId, effectId) > 0;
    }

    private boolean hasActiveEffectWithPartner(Long gameId, Long playerId, String effectId, String partnerCode) {
        return partnerSkillMapper.countActivePlayerEffect(gameId, playerId, effectId) > 0
                && partnerSkillMapper.countActivePlayerPartnerByCode(gameId, playerId, partnerCode) > 0;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private int countActiveAppleFamilyPartners(Long gameId, Long playerId) {
        return (int) playerPartnerMapper.selectActiveDetailsByGameAndPlayer(gameId, playerId)
                .stream()
                .filter(partner -> APPLE_FAMILY_CODES.contains(partner.getPartnerCode()))
                .count();
    }

    private boolean isEverfreeRequirement(String requiredAbility) {
        if (requiredAbility == null || requiredAbility.isBlank()) {
            return false;
        }
        String normalized = requiredAbility.trim();
        return REQUIRED_ABILITY_EVERFREE.equalsIgnoreCase(normalized)
                || REQUIRED_ABILITY_EVERFREE_CN.equals(normalized);
    }
}
