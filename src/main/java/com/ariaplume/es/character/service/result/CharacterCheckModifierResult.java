package com.ariaplume.es.character.service.result;

public class CharacterCheckModifierResult {

    private final int valueModifier;
    private final Integer diceOverride;

    public CharacterCheckModifierResult(int valueModifier, Integer diceOverride) {
        this.valueModifier = valueModifier;
        this.diceOverride = diceOverride;
    }

    public int getValueModifier() {
        return valueModifier;
    }

    public Integer getDiceOverride() {
        return diceOverride;
    }
}
