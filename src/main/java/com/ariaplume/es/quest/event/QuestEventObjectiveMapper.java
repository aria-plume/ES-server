package com.ariaplume.es.quest.event;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface QuestEventObjectiveMapper {
    List<QuestEventObjective> selectActiveObjectives(@Param("gameId") Long gameId,
                                                      @Param("playerId") Long playerId,
                                                      @Param("eventType") String eventType);

    int countActiveQuestByCode(@Param("gameId") Long gameId,
                               @Param("playerId") Long playerId,
                               @Param("questCode") String questCode);

    int countExactEnabledConfig(@Param("questCode") String questCode,
                                @Param("objectiveNo") Integer objectiveNo,
                                @Param("eventType") String eventType,
                                @Param("resultType") String resultType,
                                @Param("cellTag") String cellTag,
                                @Param("objectType") String objectType,
                                @Param("objectCode") String objectCode,
                                @Param("targetCount") Integer targetCount);
    int insertConsumptionIgnore(@Param("eventId") Long eventId,
                                @Param("playerQuestId") Long playerQuestId,
                                @Param("objectiveId") Long objectiveId);
    int insertProgressIgnore(@Param("playerQuestId") Long playerQuestId,
                             @Param("objectiveId") Long objectiveId);
    int incrementProgress(@Param("playerQuestId") Long playerQuestId,
                          @Param("objectiveId") Long objectiveId,
                          @Param("targetCount") Integer targetCount,
                          @Param("incrementAmount") Integer incrementAmount);
    Integer selectCompletedCount(@Param("playerQuestId") Long playerQuestId,
                                 @Param("objectiveId") Long objectiveId);
}
