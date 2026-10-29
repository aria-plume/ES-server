package com.ariaplume.es.item.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.item.service.result.PlayerItemActionResult;

import java.util.Map;

public interface PlayerItemActionService {

    PlayerItemActionResult unequipItem(GamePlayer gamePlayer, Long playerItemId);

    PlayerItemActionResult discardItem(GamePlayer gamePlayer,
                                       Integer roundNo,
                                       Long playerItemId,
                                       Map<String, Object> payload);
}
