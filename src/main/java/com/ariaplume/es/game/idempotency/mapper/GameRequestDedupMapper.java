package com.ariaplume.es.game.idempotency.mapper;

import com.ariaplume.es.game.idempotency.entity.GameRequestDedup;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface GameRequestDedupMapper {
    GameRequestDedup selectByKey(@Param("gameId") Long gameId,
                                 @Param("playerId") Long playerId,
                                 @Param("requestId") String requestId);

    int insert(GameRequestDedup record);

    int complete(@Param("id") Long id, @Param("responseJson") String responseJson);
}
