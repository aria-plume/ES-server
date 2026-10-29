package com.ariaplume.es.quest.mapper;

import com.ariaplume.es.quest.entity.PlayerQuestOffer;
import com.ariaplume.es.quest.entity.PlayerQuestOfferDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PlayerQuestOfferMapper {

    int insert(PlayerQuestOffer offer);

    PlayerQuestOffer selectByGamePlayerAndSlot(@Param("gameId") Long gameId,
                                               @Param("playerId") Long playerId,
                                               @Param("slotNo") Integer slotNo);

    List<PlayerQuestOfferDetail> selectDetailsByGameAndPlayer(@Param("gameId") Long gameId,
                                                              @Param("playerId") Long playerId);

    int countByGameAndPlayer(@Param("gameId") Long gameId,
                             @Param("playerId") Long playerId);

    int deleteById(@Param("id") Long id);

    int deleteByGameAndPlayer(@Param("gameId") Long gameId,
                              @Param("playerId") Long playerId);
}

