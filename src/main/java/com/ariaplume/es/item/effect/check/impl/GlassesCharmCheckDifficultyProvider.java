package com.ariaplume.es.item.effect.check.impl;

import com.ariaplume.es.item.effect.check.ItemCheckModifierContext;
import com.ariaplume.es.item.effect.check.ItemCheckModifierProvider;
import org.springframework.stereotype.Component;

@Component
public class GlassesCharmCheckDifficultyProvider implements ItemCheckModifierProvider {

    public static final String EFFECT_ID = "GLASSES_CHARM_GTE_5_CHECK_DIFFICULTY_MINUS_1";

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public int resolveDifficultyModifier(ItemCheckModifierContext context) {
        return context.hasActiveEffect(EFFECT_ID) && context.getTeamCharm() >= 5 ? -1 : 0;
    }
}
