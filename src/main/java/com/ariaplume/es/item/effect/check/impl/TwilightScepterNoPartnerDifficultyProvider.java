package com.ariaplume.es.item.effect.check.impl;

import com.ariaplume.es.item.effect.check.ItemCheckModifierContext;
import com.ariaplume.es.item.effect.check.ItemCheckModifierProvider;
import org.springframework.stereotype.Component;

@Component
public class TwilightScepterNoPartnerDifficultyProvider implements ItemCheckModifierProvider {

    public static final String EFFECT_ID = "TWILIGHT_SCEPTER_NO_PARTNER_CHECK_DIFFICULTY_MINUS_1";

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public int resolveDifficultyModifier(ItemCheckModifierContext context) {
        return context.isNoActivePartner() && context.hasActiveEffect(EFFECT_ID) ? -1 : 0;
    }
}
