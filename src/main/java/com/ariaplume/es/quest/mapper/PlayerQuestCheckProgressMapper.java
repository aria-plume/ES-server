package com.ariaplume.es.quest.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PlayerQuestCheckProgressMapper {

    int insertIgnore(@Param("gameId") Long gameId,
                     @Param("playerQuestId") Long playerQuestId,
                     @Param("attributeType") String attributeType,
                     @Param("success") Integer success);

    int countByPlayerQuest(@Param("playerQuestId") Long playerQuestId);

    int countSuccessByPlayerQuest(@Param("playerQuestId") Long playerQuestId);

    int countByPlayerQuestAndAttribute(@Param("playerQuestId") Long playerQuestId,
                                       @Param("attributeType") String attributeType);
}
