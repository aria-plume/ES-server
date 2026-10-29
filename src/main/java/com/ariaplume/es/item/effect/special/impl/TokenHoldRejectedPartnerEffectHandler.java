package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import com.ariaplume.es.partner.entity.GamePartnerCard;
import com.ariaplume.es.partner.mapper.GamePartnerCardMapper;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class TokenHoldRejectedPartnerEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "TOKEN_HOLD_REJECTED_PARTNER";
    private static final String PAYLOAD_OFFER_ID = "offerId";
    private static final String PAYLOAD_PARTNER_CARD_ID = "partnerCardId";

    private final GamePartnerCardMapper gamePartnerCardMapper;

    public TokenHoldRejectedPartnerEffectHandler(GamePartnerCardMapper gamePartnerCardMapper) {
        this.gamePartnerCardMapper = gamePartnerCardMapper;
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
        Long offerId = resolveRequiredLong(context.getPayload(), PAYLOAD_OFFER_ID);
        Long partnerCardId = resolveRequiredLong(context.getPayload(), PAYLOAD_PARTNER_CARD_ID);
        GamePartnerCard offerCard = gamePartnerCardMapper.selectOpenOfferCard(
                context.getGameSession().getId(),
                offerId,
                partnerCardId
        );
        if (offerCard == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner offer card is not available");
        }

        int updated = gamePartnerCardMapper.moveToTokenHold(
                offerCard.getId(),
                context.getGamePlayer().getId()
        );
        if (updated <= 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner offer card cannot be held");
        }
        context.addMessage("Token held partner card " + partnerCardId + " for next partner offer");
    }

    private Long resolveRequiredLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is required");
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException exception) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
    }
}
