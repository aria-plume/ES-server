package com.ariaplume.es.game.mapper;

import com.ariaplume.es.game.entity.GameActionLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface GameActionLogMapper {

    int insert(GameActionLog actionLog);

    List<GameActionLog> selectRecentByGameId(@Param("gameId") Long gameId,
                                             @Param("limit") Integer limit);
}
