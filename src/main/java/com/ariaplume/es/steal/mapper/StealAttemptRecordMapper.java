package com.ariaplume.es.steal.mapper;

import com.ariaplume.es.steal.entity.StealAttemptRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface StealAttemptRecordMapper {

    int insert(StealAttemptRecord record);

    int countRecentTargetAttempts(@Param("gameId") Long gameId,
                                  @Param("playerId") Long playerId,
                                  @Param("targetType") String targetType,
                                  @Param("targetId") Long targetId,
                                  @Param("minTurnSeq") Long minTurnSeq);

    int countSuccessfulPartnerSteals(@Param("gameId") Long gameId,
                                     @Param("playerId") Long playerId);
}
