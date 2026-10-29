package com.ariaplume.es.quest.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.quest.service.result.QuestExchangeActionResult;

import java.util.Map;

public interface QuestExchangeActionService {

    QuestExchangeActionResult exchange(Long gameId,
                                       GamePlayer gamePlayer,
                                       Long stateVersion,
                                       Map<String, Object> payload);
}
