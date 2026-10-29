package com.ariaplume.es.quest.mapper;

import com.ariaplume.es.quest.entity.QuestPointConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface QuestPointConfigMapper {

    QuestPointConfig selectById(@Param("id") Long id);

    QuestPointConfig selectEnabledByMapAndCell(@Param("mapId") Long mapId,
                                               @Param("cellId") Long cellId);
}
