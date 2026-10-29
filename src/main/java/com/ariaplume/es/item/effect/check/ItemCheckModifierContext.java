package com.ariaplume.es.item.effect.check;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.shop.entity.ItemConfig;

import java.util.List;
import java.util.Locale;

public class ItemCheckModifierContext {

    private final GameCheckCommand command;
    private final CharacterConfig characterConfig;
    private final List<ItemConfig> activeEquipmentItems;
    private final boolean noActivePartner;
    private final int teamCharm;

    public ItemCheckModifierContext(GameCheckCommand command,
                                    CharacterConfig characterConfig,
                                    List<ItemConfig> activeEquipmentItems,
                                    boolean noActivePartner,
                                    int teamCharm) {
        this.command = command;
        this.characterConfig = characterConfig;
        this.activeEquipmentItems = activeEquipmentItems;
        this.noActivePartner = noActivePartner;
        this.teamCharm = teamCharm;
    }

    public GameCheckCommand getCommand() {
        return command;
    }

    public CharacterConfig getCharacterConfig() {
        return characterConfig;
    }

    public List<ItemConfig> getActiveEquipmentItems() {
        return activeEquipmentItems;
    }

    public boolean isNoActivePartner() {
        return noActivePartner;
    }

    public int getTeamCharm() {
        return teamCharm;
    }

    public boolean hasActiveEffect(String effectId) {
        String normalizedEffectId = normalize(effectId);
        for (ItemConfig itemConfig : activeEquipmentItems) {
            if (normalizedEffectId.equals(normalize(itemConfig.getSpecialEffectId()))) {
                return true;
            }
        }
        return false;
    }

    public boolean isCheckSource(String expectedSourceType) {
        return normalize(expectedSourceType).equals(normalize(command.getSourceType()));
    }

    public boolean isCheckSourceContaining(String expectedText) {
        return normalize(command.getSourceType()).contains(normalize(expectedText));
    }

    private String normalize(String text) {
        return text == null ? "" : text.trim().toUpperCase(Locale.ROOT);
    }
}
