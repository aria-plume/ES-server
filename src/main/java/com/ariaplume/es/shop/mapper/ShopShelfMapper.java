package com.ariaplume.es.shop.mapper;

import com.ariaplume.es.shop.entity.ShopShelfItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ShopShelfMapper {

    List<ShopShelfItem> selectShelfItems(@Param("gameId") Long gameId,
                                         @Param("cellId") Long cellId);

    int countShelfItems(@Param("gameId") Long gameId,
                        @Param("cellId") Long cellId);

    ShopShelfItem selectById(@Param("shelfSlotId") Long shelfSlotId);

    int insertShelfItem(@Param("gameId") Long gameId,
                        @Param("cellId") Long cellId,
                        @Param("slotNo") Integer slotNo,
                        @Param("itemId") Long itemId,
                        @Param("itemCardId") Long itemCardId);

    int updateItemId(@Param("shelfSlotId") Long shelfSlotId,
                     @Param("itemId") Long itemId,
                     @Param("itemCardId") Long itemCardId);

    int deleteById(@Param("shelfSlotId") Long shelfSlotId);
}
