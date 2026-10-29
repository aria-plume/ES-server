package com.ariaplume.es.character.service.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.service.CharacterQueryService;
import com.ariaplume.es.character.vo.CharacterConfigVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class CharacterQueryServiceImpl implements CharacterQueryService {

    private final CharacterConfigMapper characterConfigMapper;

    public CharacterQueryServiceImpl(CharacterConfigMapper characterConfigMapper) {
        this.characterConfigMapper = characterConfigMapper;
    }

    @Override
    public List<CharacterConfigVO> listEnabledCharacters() {
        List<CharacterConfigVO> characters = new ArrayList<>();
        for (CharacterConfig characterConfig : characterConfigMapper.selectEnabledAll()) {
            if(!com.ariaplume.es.game.engine.EngineAdmission.CHARACTERS.contains(characterConfig.getCode()))continue;
            characters.add(toVO(characterConfig));
        }
        return characters;
    }

    private CharacterConfigVO toVO(CharacterConfig characterConfig) {
        return new CharacterConfigVO(
                characterConfig.getId(),
                characterConfig.getCode(),
                characterConfig.getName(),
                characterConfig.getCharacterType(),
                characterConfig.getTitle(),
                characterConfig.getAttrStrength(),
                characterConfig.getAttrSpeed(),
                characterConfig.getAttrSocial(),
                characterConfig.getAttrCharm(),
                characterConfig.getAttrMagic(),
                characterConfig.getAttrMind(),
                characterConfig.getDescription(),
                characterConfig.getBackground(),
                characterConfig.getSkillName(),
                characterConfig.getSkillText(),
                characterConfig.getSkillEffectId()
        );
    }
}
