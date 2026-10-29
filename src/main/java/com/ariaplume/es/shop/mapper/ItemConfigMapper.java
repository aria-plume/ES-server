package com.ariaplume.es.shop.mapper;

import com.ariaplume.es.shop.entity.ItemConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ItemConfigMapper {

    ItemConfig selectRandomEnabled();

    ItemConfig selectRandomShopItem(@Param("excludeItemIds") List<Long> excludeItemIds);

    ItemConfig selectById(Long id);

    ItemConfig selectBySpecialEffectId(@Param("specialEffectId") String specialEffectId);

    List<ItemConfig> selectEnabledAll();
}
