package com.ariaplume.es.character.mapper;

import com.ariaplume.es.character.entity.CharacterConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CharacterConfigMapper {

    CharacterConfig selectById(@Param("id") Long id);

    List<CharacterConfig> selectEnabledAll();

    List<CharacterConfig> selectEnabledInitial();

}
