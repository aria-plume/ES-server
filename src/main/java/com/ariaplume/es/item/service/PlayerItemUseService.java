package com.ariaplume.es.item.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.item.service.result.PlayerItemUseExecutionResult;

import java.util.Map;

public interface PlayerItemUseService {

    PlayerItemUseExecutionResult playItem(GameSession gameSession,
                                          GamePlayer gamePlayer,
                                          Long playerItemId,
                                          Map<String, Object> payload);

    PlayerItemUseExecutionResult useItem(GameSession gameSession,
                                         GamePlayer gamePlayer,
                                         Long playerItemId,
                                         Map<String, Object> payload);

    PlayerItemUseExecutionResult equipItem(GameSession gameSession,
                                           GamePlayer gamePlayer,
                                           Long playerItemId,
                                           Map<String, Object> payload);
}
