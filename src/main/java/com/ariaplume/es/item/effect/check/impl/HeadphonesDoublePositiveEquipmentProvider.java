package com.ariaplume.es.item.effect.check.impl;

import com.ariaplume.es.item.effect.check.ItemCheckModifierContext;
import com.ariaplume.es.item.effect.check.ItemCheckModifierProvider;
import org.springframework.stereotype.Component;

@Component
public class HeadphonesDoublePositiveEquipmentProvider implements ItemCheckModifierProvider {

    public static final String EFFECT_ID = "HEADPHONES_DOUBLE_EQUIPMENT_POSITIVE_ATTR";

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public boolean doublesPositiveEquipmentAttributes(ItemCheckModifierContext context) {
        return context.hasActiveEffect(EFFECT_ID);
    }
}
