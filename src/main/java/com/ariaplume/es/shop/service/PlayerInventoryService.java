package com.ariaplume.es.shop.service;

import com.ariaplume.es.shop.vo.PlayerInventoryResponse;
import com.ariaplume.es.game.entity.GamePlayer;

public interface PlayerInventoryService {

    PlayerInventoryResponse getPlayerInventory(Long gameId, Long playerId);

    void validateCanGainItem(GamePlayer gamePlayer, int incomingCount);
}
