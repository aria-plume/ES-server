package com.ariaplume.es.quest.mapper;

import com.ariaplume.es.quest.entity.PlayerQuest;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PlayerQuestMapper {

    int insert(PlayerQuest playerQuest);

    PlayerQuest selectByGamePlayerAndQuest(@Param("gameId") Long gameId,
                                           @Param("playerId") Long playerId,
                                           @Param("questId") Long questId);

    int countInProgressByGameAndPlayer(@Param("gameId") Long gameId,
                                       @Param("playerId") Long playerId);

    List<PlayerQuestDetail> selectDetailsByGameAndPlayer(@Param("gameId") Long gameId,
                                                         @Param("playerId") Long playerId);

    List<PlayerQuestDetail> selectAcceptedDetailsByGameAndPlayer(@Param("gameId") Long gameId,
                                                                 @Param("playerId") Long playerId);

    PlayerQuestDetail selectInProgressDetailByTriggerType(@Param("gameId") Long gameId,
                                                          @Param("playerId") Long playerId,
                                                          @Param("triggerType") String triggerType,
                                                          @Param("questId") Long questId);

    PlayerQuestDetail selectInProgressDetailById(@Param("playerQuestId") Long playerQuestId);

    PlayerQuestDetail selectStealableInProgressQuest(@Param("gameId") Long gameId,
                                                     @Param("playerId") Long playerId,
                                                     @Param("questId") Long questId);

    int updatePlayerId(@Param("id") Long id,
                       @Param("playerId") Long playerId);

    int updateProgressAndStatus(@Param("id") Long id,
                                @Param("progress") Integer progress,
                                @Param("status") String status);
}
