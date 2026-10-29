package com.ariaplume.es.partner.mapper;

import com.ariaplume.es.partner.entity.PlayerPartnerOffer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PlayerPartnerOfferMapper {

    int insert(PlayerPartnerOffer offer);

    PlayerPartnerOffer selectOpenByGameAndPlayer(@Param("gameId") Long gameId,
                                                 @Param("playerId") Long playerId);

    int updateStatus(@Param("id") Long id,
                     @Param("status") String status);
}
