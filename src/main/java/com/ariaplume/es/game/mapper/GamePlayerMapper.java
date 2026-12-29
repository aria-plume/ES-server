package com.ariaplume.es.game.mapper;

import com.ariaplume.es.game.entity.GamePlayer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface GamePlayerMapper {

    int insert(GamePlayer gamePlayer);

    GamePlayer selectById(@Param("id") Long id);

    List<GamePlayer> selectByGameId(@Param("gameId") Long gameId);

    GamePlayer selectByGameIdAndUserId(@Param("gameId") Long gameId,
                                       @Param("userId") Long userId);

    List<Long> selectPlayerIdsByGameIdAndCellId(@Param("gameId") Long gameId,
                                                @Param("cellId") Long cellId);

    int updateCurrentCellAndSpeedPoints(@Param("playerId") Long playerId,
                                        @Param("currentCellId") Long currentCellId,
                                        @Param("currentSpeedPoints") Integer currentSpeedPoints);

    int updateTurnResourcePoints(@Param("playerId") Long playerId,
                                 @Param("currentSpeedPoints") Integer currentSpeedPoints,
                                 @Param("currentSocialPoints") Integer currentSocialPoints);

    int updateCoinsAndSocialPoints(@Param("playerId") Long playerId,
                                   @Param("coins") Integer coins,
                                   @Param("currentSocialPoints") Integer currentSocialPoints);

    int updateCoinsPrestigeAndSocialPoints(@Param("playerId") Long playerId,
                                           @Param("coins") Integer coins,
                                           @Param("prestige") Integer prestige,
                                           @Param("currentSocialPoints") Integer currentSocialPoints);

    int updateCoins(@Param("playerId") Long playerId,
                    @Param("coins") Integer coins);

    int updatePrestige(@Param("playerId") Long playerId,
                       @Param("prestige") Integer prestige);

    int updateSpeedPoints(@Param("playerId") Long playerId,
                          @Param("currentSpeedPoints") Integer currentSpeedPoints);

    int updateSocialPoints(@Param("playerId") Long playerId,
                           @Param("currentSocialPoints") Integer currentSocialPoints);

    int updateConnectionStatus(@Param("playerId") Long playerId,
                               @Param("isConnected") Integer isConnected);
}
