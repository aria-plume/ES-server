package com.ariaplume.es.item.effect.check;

public interface ItemCheckModifierProvider {

    String effectId();

    default boolean activatesHandEquipment(ItemCheckModifierContext context) {
        return false;
    }

    default boolean doublesPositiveEquipmentAttributes(ItemCheckModifierContext context) {
        return false;
    }

    default int resolveAttributeModifier(ItemCheckModifierContext context, String attributeType) {
        return 0;
    }

    default int resolveTeamAttributeModifier(ItemCheckModifierContext context, String attributeType) {
        return 0;
    }

    default int resolveDifficultyModifier(ItemCheckModifierContext context) {
        return 0;
    }
}
