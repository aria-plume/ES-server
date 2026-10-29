package com.ariaplume.es.history.mapper;

import com.ariaplume.es.history.entity.GameEventLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface GameEventLogMapper {

    int insert(GameEventLog gameEventLog);

    int countByPlayerEvent(@Param("gameId") Long gameId,
                           @Param("playerId") Long playerId,
                           @Param("eventType") String eventType);

    int countByPlayerEventAndTarget(@Param("gameId") Long gameId,
                                    @Param("playerId") Long playerId,
                                    @Param("eventType") String eventType,
                                    @Param("targetType") String targetType,
                                    @Param("targetId") Long targetId);

    int countByPlayerEventAndTargetName(@Param("gameId") Long gameId,
                                        @Param("playerId") Long playerId,
                                        @Param("eventType") String eventType,
                                        @Param("targetName") String targetName);

    int countByPlayerEventAndTargetNameLike(@Param("gameId") Long gameId,
                                            @Param("playerId") Long playerId,
                                            @Param("eventType") String eventType,
                                            @Param("targetNameKeyword") String targetNameKeyword);

    int countByPlayerEventAndTargetCodeTag(@Param("gameId") Long gameId,
                                           @Param("playerId") Long playerId,
                                           @Param("eventType") String eventType,
                                           @Param("targetCodeTag") String targetCodeTag);
}
