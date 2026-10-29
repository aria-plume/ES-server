package com.ariaplume.es.shop.mapper;

import com.ariaplume.es.shop.entity.PlayerReservedShopItem;
import com.ariaplume.es.shop.entity.ReservedShopItemDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PlayerReservedShopItemMapper {

    int insert(PlayerReservedShopItem reservedItem);

    ReservedShopItemDetail selectActiveById(@Param("reservedItemId") Long reservedItemId,
                                            @Param("gameId") Long gameId,
                                            @Param("playerId") Long playerId);

    List<ReservedShopItemDetail> selectActiveByGameAndPlayer(@Param("gameId") Long gameId,
                                                             @Param("playerId") Long playerId);

    int updateStatus(@Param("reservedItemId") Long reservedItemId,
                     @Param("status") String status);

    int countActiveByGameAndPlayer(@Param("gameId") Long gameId,
                                   @Param("playerId") Long playerId);
}
