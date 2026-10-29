package com.ariaplume.es.quest.mapper;

import com.ariaplume.es.quest.entity.PlayerQuest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 仅查询展示证据，不写进度、事件或奖励。 */
@Mapper
public interface QuestPresentationMapper {
    ContinuousEvidence selectContinuousEvidence(@Param("playerQuestId") Long playerQuestId);

    record ContinuousEvidence(Integer successCount, Integer retainedCount, Integer finalCount,
                              Integer unknownCount, String lastResolution) { }
    PlayerQuest selectOwnedQuest(@Param("gameId") Long gameId, @Param("playerId") Long playerId,
                                 @Param("playerQuestId") Long playerQuestId);

    List<CheckEvidence> selectChecks(@Param("playerQuestId") Long playerQuestId);

    List<QuestState> selectQuestStates(@Param("gameId") Long gameId, @Param("playerId") Long playerId);

    List<EventEvidence> selectEventObjectives(@Param("playerQuestId") Long playerQuestId,
                                              @Param("questId") Long questId);

    record CheckEvidence(String attributeType, boolean success) { }

    record QuestState(Long playerQuestId, Integer progress, String status, Integer attemptCount, Integer successCount) { }

    record EventEvidence(Integer objectiveNo, String eventType, String resultType, String cellTag,
                         String objectType, String objectCode, Integer targetCount, Integer currentValue) { }
}
