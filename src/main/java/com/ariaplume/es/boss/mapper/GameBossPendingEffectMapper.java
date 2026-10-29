package com.ariaplume.es.boss.mapper;

import com.ariaplume.es.boss.entity.GameBossPendingEffect;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface GameBossPendingEffectMapper {

    int insertIgnore(GameBossPendingEffect pendingEffect);

    int upsertActiveEffectValue(GameBossPendingEffect pendingEffect);

    int countActiveByGamePlayer(@Param("gameId") Long gameId,
                                @Param("playerId") Long playerId);

    int countActiveByGamePlayerEffect(@Param("gameId") Long gameId,
                                      @Param("playerId") Long playerId,
                                      @Param("effectId") String effectId);

    GameBossPendingEffect selectFirstActiveByGamePlayer(@Param("gameId") Long gameId,
                                                        @Param("playerId") Long playerId);

    GameBossPendingEffect selectActiveById(@Param("id") Long id,
                                           @Param("gameId") Long gameId,
                                           @Param("playerId") Long playerId);

    int updateStatus(@Param("id") Long id,
                     @Param("status") String status,
                     @Param("resultMessage") String resultMessage);
}
