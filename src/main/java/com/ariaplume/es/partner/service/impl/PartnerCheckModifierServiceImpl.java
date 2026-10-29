package com.ariaplume.es.partner.service.impl;

import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.partner.service.PartnerCheckModifierService;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PartnerCheckModifierServiceImpl implements PartnerCheckModifierService {

    private static final String CHECK_SOURCE_RARITY_SKILL = "PARTNER_RARITY_SKILL";
    private static final String ROYAL_CITY_TAG = "ROYAL_CITY";
    private static final String ROYAL_CITY_NAME = "RoyalCity";
    private static final String CANTERLOT_NAME = "Canterlot";
    public static final String EFFECT_COCO_NEXT_CHECK_CHARM = "COCO_NEXT_CHECK_ATTRIBUTE_CHARM";
    public static final String EFFECT_COCO_NEXT_CHECK_MIND = "COCO_NEXT_CHECK_ATTRIBUTE_MIND";
    private static final String PARTNER_SWEETIE_BELLE = "SWEETIE_BELLE";
    private static final String PARTNER_SUNSET_SHIMMER = "SUNSET_SHIMMER";

    private final PartnerSkillMapper partnerSkillMapper;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final MapCellMapper mapCellMapper;

    public PartnerCheckModifierServiceImpl(PartnerSkillMapper partnerSkillMapper,
                                           PlayerEffectStateMapper playerEffectStateMapper,
                                           MapCellMapper mapCellMapper) {
        this.partnerSkillMapper = partnerSkillMapper;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.mapCellMapper = mapCellMapper;
    }

    @Override
    public int resolveDifficultyModifier(GameCheckCommand command) {
        int modifier = 0;
        if (hasEffect(command.getGameId(), command.getPlayerId(),
                PartnerSkillEffectIds.BOND_COZY_ENDGAME_CHECK_DIFFICULTY_MINUS_1)) {
            modifier -= 1;
        }
        if (CHECK_SOURCE_RARITY_SKILL.equals(command.getSourceType())
                && hasEffect(command.getGameId(), command.getPlayerId(),
                PartnerSkillEffectIds.BOND_RARITY_SWEETIE_SKILL_DIFFICULTY_MINUS_2)
                && hasPartner(command.getGameId(), command.getPlayerId(), PARTNER_SWEETIE_BELLE)) {
            modifier -= 2;
        }
        if (CheckConstants.CHECK_SOURCE_INVESTIGATION.equals(command.getSourceType())
                && hasEffect(command.getGameId(), command.getPlayerId(),
                PartnerSkillEffectIds.SHINING_INVESTIGATION_DIFFICULTY_MINUS_2)) {
            modifier -= 2;
        }
        if (CheckConstants.CHECK_SOURCE_INVESTIGATION.equals(command.getSourceType())
                && isRoyalCity(command.getCurrentCellId())
                && hasEffect(command.getGameId(), command.getPlayerId(),
                PartnerSkillEffectIds.BON_BON_ROYAL_CITY_INVESTIGATION_DIFFICULTY_MINUS_1)) {
            modifier -= 1;
        }
        return modifier;
    }

    @Override
    public String resolveAndConsumeAttributeOverride(GameCheckCommand command) {
        PlayerEffectState charmOverride = firstActiveEffect(
                command.getGameId(),
                command.getPlayerId(),
                EFFECT_COCO_NEXT_CHECK_CHARM
        );
        if (charmOverride != null) {
            playerEffectStateMapper.consumeOneTrigger(charmOverride.getId());
            return "CHARM";
        }
        PlayerEffectState mindOverride = firstActiveEffect(
                command.getGameId(),
                command.getPlayerId(),
                EFFECT_COCO_NEXT_CHECK_MIND
        );
        if (mindOverride != null) {
            playerEffectStateMapper.consumeOneTrigger(mindOverride.getId());
            return "MIND";
        }
        return null;
    }

    @Override
    public int resolveStealSocialCost(Long gameId, Long playerId, int defaultCost) {
        if (hasEffect(gameId, playerId, PartnerSkillEffectIds.BOND_TRIXIE_SUNSET_STEAL_SOCIAL_COST_2)
                && hasPartner(gameId, playerId, PARTNER_SUNSET_SHIMMER)) {
            return Math.min(defaultCost, 2);
        }
        return defaultCost;
    }

    @Override
    public boolean isProtectedFromSteal(Long gameId, Long playerId) {
        return hasEffect(gameId, playerId, PartnerSkillEffectIds.FLASH_SENTRY_UNTARGETABLE_BY_STEAL);
    }

    private boolean hasEffect(Long gameId, Long playerId, String effectId) {
        return partnerSkillMapper.countActivePlayerEffect(gameId, playerId, effectId) > 0;
    }

    private boolean hasPartner(Long gameId, Long playerId, String partnerCode) {
        return partnerSkillMapper.countActivePlayerPartnerByCode(gameId, playerId, partnerCode) > 0;
    }

    private boolean isRoyalCity(Long currentCellId) {
        if (currentCellId == null) {
            return false;
        }
        MapCell mapCell = mapCellMapper.selectById(currentCellId);
        if (mapCell == null) {
            return false;
        }
        String tags = mapCell.getInteractionTags();
        if (tags != null && tags.contains(ROYAL_CITY_TAG)) {
            return true;
        }
        String cellName = mapCell.getCellName();
        return ROYAL_CITY_NAME.equalsIgnoreCase(cellName) || CANTERLOT_NAME.equalsIgnoreCase(cellName);
    }

    private PlayerEffectState firstActiveEffect(Long gameId, Long playerId, String effectId) {
        List<PlayerEffectState> effects = playerEffectStateMapper.selectActiveByTargetAndEffect(
                gameId,
                playerId,
                effectId
        );
        return effects.isEmpty() ? null : effects.get(0);
    }
}
