package com.ariaplume.es.game.mapper;

import com.ariaplume.es.game.entity.GameCheckLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface GameCheckLogMapper {

    int insert(GameCheckLog checkLog);

    GameCheckLog selectLatestByContext(@Param("gameId") Long gameId,
                                      @Param("playerId") Long playerId,
                                      @Param("stateVersion") Long stateVersion,
                                      @Param("sourceType") String sourceType);

    List<GameCheckLog> selectRecentByGameId(@Param("gameId") Long gameId,
                                            @Param("limit") Integer limit);
}
