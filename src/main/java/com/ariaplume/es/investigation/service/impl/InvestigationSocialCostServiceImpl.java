package com.ariaplume.es.investigation.service.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.investigation.service.InvestigationSocialCostService;
import com.ariaplume.es.investigation.service.result.InvestigationSocialCost;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import org.springframework.stereotype.Service;

@Service
public class InvestigationSocialCostServiceImpl implements InvestigationSocialCostService {

    private static final int FLASH_SENTRY_BOND_INVESTIGATION_SOCIAL_COST = 2;
    private static final String PARTNER_SHINING_ARMOR = "SHINING_ARMOR";

    private final PartnerSkillMapper partnerSkillMapper;

    public InvestigationSocialCostServiceImpl(PartnerSkillMapper partnerSkillMapper) {
        this.partnerSkillMapper = partnerSkillMapper;
    }

    @Override
    public InvestigationSocialCost resolveCost(GamePlayer gamePlayer, CharacterConfig characterConfig) {
        if (gamePlayer != null && hasFlashSentryRoyalGuardBond(gamePlayer)) {
            return new InvestigationSocialCost(FLASH_SENTRY_BOND_INVESTIGATION_SOCIAL_COST, false);
        }

        int maxSocial = characterConfig == null || characterConfig.getAttrSocial() == null
                ? 0
                : characterConfig.getAttrSocial();
        return new InvestigationSocialCost(maxSocial, true);
    }

    @Override
    public boolean canPay(GamePlayer gamePlayer, InvestigationSocialCost socialCost) {
        if (gamePlayer == null || socialCost == null || gamePlayer.getCurrentSocialPoints() == null) {
            return false;
        }
        int currentSocial = gamePlayer.getCurrentSocialPoints();
        int requiredSocial = socialCost.socialCost() == null ? 0 : socialCost.socialCost();
        if (socialCost.fullSocialRequired()) {
            return currentSocial == requiredSocial;
        }
        return currentSocial >= requiredSocial;
    }

    @Override
    public String unavailableReason(InvestigationSocialCost socialCost) {
        if (socialCost != null && !socialCost.fullSocialRequired()) {
            return "need at least " + socialCost.socialCost() + " social points";
        }
        return "social points must be full";
    }

    private boolean hasFlashSentryRoyalGuardBond(GamePlayer gamePlayer) {
        return partnerSkillMapper.countActivePlayerEffect(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                PartnerSkillEffectIds.BOND_FLASH_SHINING_INVESTIGATION_SOCIAL_COST_2
        ) > 0
                && partnerSkillMapper.countActivePlayerPartnerByCode(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                PARTNER_SHINING_ARMOR
        ) > 0;
    }
}
