package com.ariaplume.es.item.turnstart.mapper;

import com.ariaplume.es.item.turnstart.entity.PendingTurnStartEffect;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PendingTurnStartEffectMapper {

    int insertIgnore(PendingTurnStartEffect effect);

    int countActiveByGamePlayerTurn(@Param("gameId") Long gameId,
                                    @Param("playerId") Long playerId,
                                    @Param("turnSeq") Long turnSeq);

    List<PendingTurnStartEffect> selectActiveByGamePlayerTurn(@Param("gameId") Long gameId,
                                                              @Param("playerId") Long playerId,
                                                              @Param("turnSeq") Long turnSeq);

    PendingTurnStartEffect selectFirstActiveByGamePlayerTurn(@Param("gameId") Long gameId,
                                                             @Param("playerId") Long playerId,
                                                             @Param("turnSeq") Long turnSeq);

    PendingTurnStartEffect selectActiveById(@Param("id") Long id,
                                            @Param("gameId") Long gameId,
                                            @Param("playerId") Long playerId,
                                            @Param("turnSeq") Long turnSeq);

    int updateStatus(@Param("id") Long id,
                     @Param("status") String status,
                     @Param("resultMessage") String resultMessage);
}
