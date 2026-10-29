package com.ariaplume.es.shop.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.shop.service.result.ShopBuyExecutionResult;
import com.ariaplume.es.shop.service.result.ShopSellExecutionResult;
import com.ariaplume.es.shop.vo.CurrentShopResponse;
import com.ariaplume.es.shop.vo.ShopRefreshResultVO;

import java.util.Map;

public interface ShopService {

    CurrentShopResponse getCurrentShop(Long gameId, Long mapConfigId, Long playerId);

    ShopBuyExecutionResult buyItem(GameSession gameSession, GamePlayer gamePlayer, Long currentCellId, Long shelfSlotId);

    ShopBuyExecutionResult buyReservedItem(GameSession gameSession, GamePlayer gamePlayer, Long reservedItemId);

    ShopRefreshResultVO refreshShop(GamePlayer gamePlayer, Long currentCellId, Map<String, Object> payload);

    ShopSellExecutionResult sellItem(GameSession gameSession,
                                     GamePlayer gamePlayer,
                                     Long playerItemId,
                                     Map<String, Object> payload);
}
