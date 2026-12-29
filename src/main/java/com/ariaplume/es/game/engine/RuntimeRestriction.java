package com.ariaplume.es.game.engine;

// 玩法提供实际限制，不由地图或商店识别来源卡牌。
public interface RuntimeRestriction {
    default boolean blocks(long game,long player,long cell){return false;}
    default boolean forbiddenShopCard(long game,long player,long card){return false;}
}
