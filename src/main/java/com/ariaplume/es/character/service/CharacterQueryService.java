package com.ariaplume.es.character.service;

import com.ariaplume.es.character.vo.CharacterConfigVO;

import java.util.List;

public interface CharacterQueryService {

    List<CharacterConfigVO> listEnabledCharacters();
}
