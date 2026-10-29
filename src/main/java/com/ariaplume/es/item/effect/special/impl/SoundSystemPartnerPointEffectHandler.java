package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.partner.constant.PartnerConstants;
import com.ariaplume.es.partner.entity.GamePartnerCard;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.mapper.GamePartnerCardMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import org.springframework.stereotype.Component;

@Component
public class SoundSystemPartnerPointEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "SOUND_SYSTEM_PARTNER_POINT_GAIN_DJ_OCTAVIA";
    private static final String PARTNER_SUMMON_TAG = "PARTNER_SUMMON";
    private static final String PARTNER_DJ = "DJ_PON3";
    private static final String PARTNER_OCTAVIA = "OCTAVIA";

    private final MapCellMapper mapCellMapper;
    private final GamePartnerCardMapper gamePartnerCardMapper;
    private final PlayerPartnerMapper playerPartnerMapper;

    public SoundSystemPartnerPointEffectHandler(MapCellMapper mapCellMapper,
                                                GamePartnerCardMapper gamePartnerCardMapper,
                                                PlayerPartnerMapper playerPartnerMapper) {
        this.mapCellMapper = mapCellMapper;
        this.gamePartnerCardMapper = gamePartnerCardMapper;
        this.playerPartnerMapper = playerPartnerMapper;
    }

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public boolean supports(ItemSpecialEffectTrigger trigger) {
        return ItemSpecialEffectTrigger.ON_PLAY.equals(trigger);
    }

    @Override
    public void execute(ItemSpecialEffectContext context) {
        requirePartnerSummonCell(context);
        gamePartnerCardMapper.insertDeckCardsForGame(context.getGameSession().getId());

        int gainedCount = 0;
        gainedCount += gainPartnerIfAvailable(context, PARTNER_DJ);
        gainedCount += gainPartnerIfAvailable(context, PARTNER_OCTAVIA);
        if (gainedCount == 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "DJ and Octavia are not available");
        }
        context.addMessage("Sound system recruited " + gainedCount + " partner card(s), effective next turn");
    }

    private int gainPartnerIfAvailable(ItemSpecialEffectContext context, String partnerCode) {
        if (playerPartnerMapper.countOwnedByPartnerCodeInGame(context.getGameSession().getId(), partnerCode) > 0) {
            context.addMessage(partnerCode + " is already in play");
            return 0;
        }
        GamePartnerCard partnerCard = gamePartnerCardMapper.selectDeckCardByPartnerCode(
                context.getGameSession().getId(),
                partnerCode
        );
        if (partnerCard == null) {
            context.addMessage(partnerCode + " is not in partner deck");
            return 0;
        }

        PlayerPartner playerPartner = new PlayerPartner();
        playerPartner.setGameId(context.getGameSession().getId());
        playerPartner.setPlayerId(context.getGamePlayer().getId());
        playerPartner.setPartnerId(partnerCard.getPartnerId());
        playerPartner.setPartnerCardId(partnerCard.getId());
        playerPartner.setStatus(PartnerConstants.PARTNER_STATUS_PENDING_ACTIVE);
        playerPartner.setEffectiveTurnSeq(safeTurnSeq(context.getGameSession().getCurrentTurnSeq()) + 1);
        playerPartnerMapper.insert(playerPartner);
        gamePartnerCardMapper.moveToPlayer(
                partnerCard.getId(),
                context.getGamePlayer().getId(),
                playerPartner.getId()
        );
        context.addMessage("Sound system recruited " + partnerCode);
        return 1;
    }

    private void requirePartnerSummonCell(ItemSpecialEffectContext context) {
        MapCell cell = mapCellMapper.selectById(context.getGamePlayer().getCurrentCellId());
        if (cell == null || !context.getGameSession().getMapConfigId().equals(cell.getMapId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "current cell is invalid");
        }
        if (!hasInteractionTag(cell, PARTNER_SUMMON_TAG)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "sound system must be submitted at partner summon cell");
        }
    }

    private boolean hasInteractionTag(MapCell cell, String tag) {
        if (cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }
        for (String item : cell.getInteractionTags().split(",")) {
            if (tag.equals(item.trim())) {
                return true;
            }
        }
        return false;
    }

    private Long safeTurnSeq(Long currentTurnSeq) {
        return currentTurnSeq == null || currentTurnSeq < 1 ? 1L : currentTurnSeq;
    }
}
