package com.ariaplume.es.item.effect.check.impl;

import com.ariaplume.es.item.effect.check.ItemCheckModifierContext;
import com.ariaplume.es.item.effect.check.ItemCheckModifierProvider;
import org.springframework.stereotype.Component;

@Component
public class MachineNoPartnerHandEquipmentProvider implements ItemCheckModifierProvider {

    public static final String EFFECT_ID = "MACHINE_NO_PARTNER_HAND_EQUIPMENT_ACTIVE";

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public boolean activatesHandEquipment(ItemCheckModifierContext context) {
        return context.isNoActivePartner() && context.hasActiveEffect(EFFECT_ID);
    }
}
