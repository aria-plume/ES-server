package com.ariaplume.es.game.mapper;

import com.ariaplume.es.game.entity.GameSession;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface GameSessionMapper {

    int insert(GameSession gameSession);

    GameSession selectById(@Param("id") Long id);

    GameSession selectByIdForUpdate(@Param("id") Long id);

    int incrementStateVersion(@Param("gameId") Long gameId,
                              @Param("stateVersion") Long stateVersion);

    int updateTurnAndIncrementStateVersion(@Param("gameId") Long gameId,
                                           @Param("stateVersion") Long stateVersion,
                                           @Param("currentRound") Integer currentRound,
                                           @Param("currentTurnUserId") Long currentTurnUserId,
                                           @Param("currentTurnSeq") Long currentTurnSeq);

    int finishGame(@Param("gameId") Long gameId,
                   @Param("winnerUserId") Long winnerUserId);
}
