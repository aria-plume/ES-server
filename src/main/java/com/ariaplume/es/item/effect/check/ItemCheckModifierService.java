package com.ariaplume.es.item.effect.check;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;

public interface ItemCheckModifierService {

    ItemCheckModifierResult resolveModifiers(GameCheckCommand command, CharacterConfig characterConfig);
}
