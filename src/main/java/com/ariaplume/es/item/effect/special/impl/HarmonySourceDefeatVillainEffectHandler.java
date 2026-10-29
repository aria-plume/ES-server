package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import com.ariaplume.es.item.effect.target.ItemEffectTarget;
import com.ariaplume.es.item.effect.target.ItemEffectTargetResolver;
import com.ariaplume.es.partner.constant.PartnerConstants;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class HarmonySourceDefeatVillainEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "HARMONY_SOURCE_DEFEAT_VILLAIN_GAIN_PRESTIGE_10";
    private static final String PAYLOAD_TARGET_PLAYER_ID = "targetPlayerId";
    private static final String PAYLOAD_PLAYER_PARTNER_ID = "playerPartnerId";
    private static final int MAX_RANGE = 1;
    private static final int PRESTIGE_REWARD = 10;

    private final ItemEffectTargetResolver itemEffectTargetResolver;
    private final PlayerPartnerMapper playerPartnerMapper;

    public HarmonySourceDefeatVillainEffectHandler(ItemEffectTargetResolver itemEffectTargetResolver,
                                                   PlayerPartnerMapper playerPartnerMapper) {
        this.itemEffectTargetResolver = itemEffectTargetResolver;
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
        ItemEffectTarget target = itemEffectTargetResolver.requireTargetPlayerInRange(
                context,
                PAYLOAD_TARGET_PLAYER_ID,
                MAX_RANGE,
                false
        );
        Long targetPlayerPartnerId = resolveOptionalLong(context.getPayload(), PAYLOAD_PLAYER_PARTNER_ID);
        PlayerPartner villain = playerPartnerMapper.selectActiveByGamePlayerAndType(
                context.getGameSession().getId(),
                target.getTargetPlayer().getId(),
                PartnerConstants.PARTNER_TYPE_VILLAIN,
                targetPlayerPartnerId
        );
        if (villain == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player has no active villain partner");
        }

        playerPartnerMapper.updateStatus(villain.getId(), PartnerConstants.PARTNER_STATUS_DEFEATED);
        int prestigeAfter = safeInt(context.getGamePlayer().getPrestige()) + PRESTIGE_REWARD;
        context.getResult().setPrestigeAfter(prestigeAfter);
        context.addMessage("Harmony Source effect: defeated villain partner and gained 10 prestige");
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private Long resolveOptionalLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return null;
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
        return null;
    }
}
