package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import org.springframework.stereotype.Component;

@Component
public class TrophySellGainPrestigeEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "TROPHY_SELL_GAIN_PRESTIGE_2";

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
        int prestigeAfter = safeInt(context.getGamePlayer().getPrestige()) + 2;
        context.getResult().setPrestigeAfter(prestigeAfter);
        context.addMessage("Sell effect: gain 2 prestige");
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
