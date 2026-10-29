package com.ariaplume.es.partner.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PartnerBondTriggerRecordMapper {

    int countTriggered(@Param("gameId") Long gameId,
                       @Param("playerId") Long playerId,
                       @Param("effectId") String effectId);

    int insertTriggered(@Param("gameId") Long gameId,
                        @Param("playerId") Long playerId,
                        @Param("effectId") String effectId,
                        @Param("turnSeq") Long turnSeq);
}
