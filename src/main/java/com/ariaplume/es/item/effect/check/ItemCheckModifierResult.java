package com.ariaplume.es.item.effect.check;

public class ItemCheckModifierResult {

    private final int attributeModifier;
    private final int difficultyModifier;

    public ItemCheckModifierResult(int attributeModifier, int difficultyModifier) {
        this.attributeModifier = attributeModifier;
        this.difficultyModifier = difficultyModifier;
    }

    public int getAttributeModifier() {
        return attributeModifier;
    }

    public int getDifficultyModifier() {
        return difficultyModifier;
    }
}
