package com.ariaplume.es.shop.mapper;

import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.entity.PlayerItemDetail;
import com.ariaplume.es.shop.entity.ItemConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PlayerItemMapper {

    int insert(PlayerItem playerItem);

    PlayerItem selectById(@Param("id") Long id);

    int countHandUsableItems(@Param("gameId") Long gameId,
                             @Param("playerId") Long playerId);

    int countHandEquipmentItems(@Param("gameId") Long gameId,
                                @Param("playerId") Long playerId);

    int countSellableItems(@Param("gameId") Long gameId,
                           @Param("playerId") Long playerId);

    int countOwnedItem(@Param("gameId") Long gameId,
                       @Param("playerId") Long playerId,
                       @Param("itemId") Long itemId);

    int countOwnedItemByName(@Param("gameId") Long gameId,
                             @Param("playerId") Long playerId,
                             @Param("itemName") String itemName);

    int countOwnedItemByCategory(@Param("gameId") Long gameId,
                                 @Param("playerId") Long playerId,
                                 @Param("itemCategory") String itemCategory);

    int countEquippedItem(@Param("gameId") Long gameId,
                          @Param("playerId") Long playerId,
                          @Param("itemId") Long itemId);

    int countEquippedItems(@Param("gameId") Long gameId,
                           @Param("playerId") Long playerId);

    int countLoadItems(@Param("gameId") Long gameId,
                       @Param("playerId") Long playerId);

    Integer sumEquippedLoadBonus(@Param("gameId") Long gameId,
                                 @Param("playerId") Long playerId);

    Integer sumActiveLoadDelta(@Param("gameId") Long gameId,
                               @Param("playerId") Long playerId);

    Integer sumEquippedCheckModifier(@Param("gameId") Long gameId,
                                     @Param("playerId") Long playerId,
                                     @Param("attributeType") String attributeType);

    List<ItemConfig> selectEquippedItemConfigs(@Param("gameId") Long gameId,
                                               @Param("playerId") Long playerId);

    List<ItemConfig> selectHandEquipmentItemConfigs(@Param("gameId") Long gameId,
                                                    @Param("playerId") Long playerId);

    PlayerItem selectEquippedItem(@Param("gameId") Long gameId,
                                  @Param("playerId") Long playerId);

    PlayerItem selectStealableItem(@Param("gameId") Long gameId,
                                   @Param("playerId") Long playerId,
                                   @Param("playerItemId") Long playerItemId);

    PlayerItem selectEquippedPlayerItem(@Param("gameId") Long gameId,
                                        @Param("playerId") Long playerId,
                                        @Param("playerItemId") Long playerItemId);

    PlayerItem selectHandItemBySpecialEffect(@Param("gameId") Long gameId,
                                             @Param("playerId") Long playerId,
                                             @Param("specialEffectId") String specialEffectId,
                                             @Param("playerItemId") Long playerItemId);

    PlayerItem selectOwnedItemByName(@Param("gameId") Long gameId,
                                     @Param("playerId") Long playerId,
                                     @Param("itemName") String itemName);

    PlayerItem selectOwnedItem(@Param("gameId") Long gameId,
                               @Param("playerId") Long playerId,
                               @Param("itemId") Long itemId);

    PlayerItem selectOwnedItemByCategory(@Param("gameId") Long gameId,
                                         @Param("playerId") Long playerId,
                                         @Param("itemCategory") String itemCategory);

    String selectEffectiveItemCategory(@Param("gameId") Long gameId,
                                       @Param("playerId") Long playerId,
                                       @Param("playerItemId") Long playerItemId);

    int countEquippedSpecialEffect(@Param("gameId") Long gameId,
                                   @Param("playerId") Long playerId,
                                   @Param("specialEffectId") String specialEffectId);

    List<PlayerItemDetail> selectDetailsByGameIdAndPlayerId(@Param("gameId") Long gameId,
                                                            @Param("playerId") Long playerId);

    List<PlayerItemDetail> selectEquippedTurnStartOptionalItems(@Param("gameId") Long gameId,
                                                                @Param("playerId") Long playerId,
                                                                @Param("effectIds") List<String> effectIds);

    int updateLocation(@Param("id") Long id,
                       @Param("location") String location);

    int transferOwner(@Param("id") Long id,
                      @Param("playerId") Long playerId,
                      @Param("location") String location);
}
