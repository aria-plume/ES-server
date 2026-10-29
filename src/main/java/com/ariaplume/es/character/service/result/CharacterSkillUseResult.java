package com.ariaplume.es.character.service.result;

import java.util.List;

public class CharacterSkillUseResult {

    private final String skillEffectId;
    private final List<String> messages;

    public CharacterSkillUseResult(String skillEffectId, List<String> messages) {
        this.skillEffectId = skillEffectId;
        this.messages = messages;
    }

    public String getSkillEffectId() {
        return skillEffectId;
    }

    public List<String> getMessages() {
        return messages;
    }
}
