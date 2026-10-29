package com.ariaplume.es.quest.mapper;

import com.ariaplume.es.quest.entity.QuestConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface QuestConfigMapper {

    List<QuestConfig> selectEnabledByTriggerType(@Param("triggerType") String triggerType);

    QuestConfig selectById(@Param("id") Long id);

    QuestConfig selectByQuestCode(@Param("questCode") String questCode);

    List<QuestConfig> selectEnabledAll();

    List<QuestConfig> selectAllForAdmission();

    List<QuestConfig> selectAvailableForOffer(@Param("gameId") Long gameId,
                                              @Param("limit") Integer limit);

    int insertQuestDiscardIgnore(@Param("gameId") Long gameId,
                                 @Param("questId") Long questId,
                                 @Param("reason") String reason);
}
