package com.ariaplume.es.effect.mapper;

import com.ariaplume.es.effect.entity.PlayerEffectState;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PlayerEffectStateMapper {

    int insert(PlayerEffectState effectState);

    List<PlayerEffectState> selectActiveByTargetAndEffect(@Param("gameId") Long gameId,
                                                          @Param("targetPlayerId") Long targetPlayerId,
                                                          @Param("specialEffectId") String specialEffectId);

    int countActiveByTargetAndEffect(@Param("gameId") Long gameId,
                                     @Param("targetPlayerId") Long targetPlayerId,
                                     @Param("specialEffectId") String specialEffectId);

    int countActiveByTargetAndEffectPrefix(@Param("gameId") Long gameId,
                                           @Param("targetPlayerId") Long targetPlayerId,
                                           @Param("specialEffectPrefix") String specialEffectPrefix);

    int countByTargetAndEffect(@Param("gameId") Long gameId,
                               @Param("targetPlayerId") Long targetPlayerId,
                               @Param("specialEffectId") String specialEffectId);

    int countActiveByGameAndEffect(@Param("gameId") Long gameId,
                                   @Param("specialEffectId") String specialEffectId);

    int consumeOneTrigger(@Param("id") Long id);

    int consumeActiveByTargetAndEffect(@Param("gameId") Long gameId,
                                       @Param("targetPlayerId") Long targetPlayerId,
                                       @Param("specialEffectId") String specialEffectId);

    int consumeActiveByTargetAndEffectPrefix(@Param("gameId") Long gameId,
                                             @Param("targetPlayerId") Long targetPlayerId,
                                             @Param("specialEffectPrefix") String specialEffectPrefix);

    int expireEndedEffects(@Param("gameId") Long gameId,
                           @Param("currentRound") Integer currentRound,
                           @Param("currentTurnSeq") Long currentTurnSeq);
}
