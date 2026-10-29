package com.ariaplume.es.shop.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ItemEffectStateMapper {

    int insertTurnBonus(@Param("gameId") Long gameId,
                        @Param("playerId") Long playerId,
                        @Param("attributeType") String attributeType,
                        @Param("modifier") Integer modifier,
                        @Param("expiresRound") Integer expiresRound);

    Integer sumActiveTurnBonus(@Param("gameId") Long gameId,
                               @Param("playerId") Long playerId,
                               @Param("attributeType") String attributeType);

    int addShopRefreshCredits(@Param("gameId") Long gameId,
                              @Param("playerId") Long playerId,
                              @Param("credits") Integer credits);

    Integer selectShopRefreshCredits(@Param("gameId") Long gameId,
                                     @Param("playerId") Long playerId);

    int consumeShopRefreshCredit(@Param("gameId") Long gameId,
                                 @Param("playerId") Long playerId);
}
