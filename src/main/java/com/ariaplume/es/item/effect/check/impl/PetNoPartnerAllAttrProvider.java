package com.ariaplume.es.item.effect.check.impl;

import com.ariaplume.es.item.effect.check.ItemCheckModifierContext;
import com.ariaplume.es.item.effect.check.ItemCheckModifierProvider;
import org.springframework.stereotype.Component;

@Component
public class PetNoPartnerAllAttrProvider implements ItemCheckModifierProvider {

    public static final String EFFECT_ID = "PET_NO_PARTNER_ALL_ATTR_PLUS_1_PARTNER_SLOT_MINUS_1";

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public int resolveAttributeModifier(ItemCheckModifierContext context, String attributeType) {
        return context.isNoActivePartner() && context.hasActiveEffect(EFFECT_ID) ? 1 : 0;
    }

    @Override
    public int resolveTeamAttributeModifier(ItemCheckModifierContext context, String attributeType) {
        return resolveAttributeModifier(context, attributeType);
    }
}
