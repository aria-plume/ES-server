package com.ariaplume.es.item.effect.check.impl;

import com.ariaplume.es.item.effect.check.ItemCheckModifierContext;
import com.ariaplume.es.item.effect.check.ItemCheckModifierProvider;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import org.springframework.stereotype.Component;

@Component
public class TalismanStealCheckProvider implements ItemCheckModifierProvider {

    public static final String EFFECT_ID = "TALISMAN_STEAL_CHECK_PLUS_2";

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public int resolveAttributeModifier(ItemCheckModifierContext context, String attributeType) {
        return context.hasActiveEffect(EFFECT_ID)
                && context.isCheckSource(CheckConstants.CHECK_SOURCE_STEAL_ATTACK) ? 2 : 0;
    }
}
