package com.ariaplume.es.effect.mapper;

import com.ariaplume.es.effect.entity.GameMapEffectState;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface GameMapEffectStateMapper {

    int insert(GameMapEffectState effectState);

    List<GameMapEffectState> selectActiveByGame(@Param("gameId") Long gameId);

    List<GameMapEffectState> selectActiveByGameAndEffect(@Param("gameId") Long gameId,
                                                         @Param("specialEffectId") String specialEffectId);

    int expireById(@Param("id") Long id);

    int expireEndedEffects(@Param("gameId") Long gameId,
                           @Param("currentRound") Integer currentRound,
                           @Param("currentTurnSeq") Long currentTurnSeq);
}
