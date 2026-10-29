package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;

@Component
public class RelicSellChoosePrestigeOrCoinsEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "RELIC_SELL_CHOOSE_PRESTIGE_5_OR_COINS_15";

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public boolean supports(ItemSpecialEffectTrigger trigger) {
        return ItemSpecialEffectTrigger.ON_SELL.equals(trigger);
    }

    @Override
    public void execute(ItemSpecialEffectContext context) {
        String rewardType = resolveRewardType(context.getPayload());
        if ("PRESTIGE".equals(rewardType)) {
            int prestigeAfter = safeInt(context.getGamePlayer().getPrestige()) + 5;
            context.getResult().setPrestigeAfter(prestigeAfter);
            context.addMessage("Sell effect: choose 5 prestige");
            return;
        }

        context.getResult().setCoinsAfter(context.getResult().getCoinsAfter() + 15);
        context.addMessage("Sell effect: choose 15 coins");
    }

    private String resolveRewardType(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey("rewardType")) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "rewardType is required: PRESTIGE or COINS");
        }

        Object rawRewardType = payload.get("rewardType");
        if (!(rawRewardType instanceof String text) || text.isBlank()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "rewardType must be PRESTIGE or COINS");
        }

        String trimmed = text.trim();
        String rewardType = trimmed.toUpperCase(Locale.ROOT);
        if ("PRESTIGE".equals(rewardType)) {
            return "PRESTIGE";
        }
        if ("GOLD".equals(rewardType) || "COINS".equals(rewardType)) {
            return "COINS";
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "rewardType must be PRESTIGE or COINS");
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
