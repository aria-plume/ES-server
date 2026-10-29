package com.ariaplume.es.quest.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.quest.service.result.QuestSubmitItemActionResult;

import java.util.Map;

public interface QuestSubmitItemActionService {

    QuestSubmitItemActionResult submitItem(Long gameId,
                                           GamePlayer gamePlayer,
                                           Long stateVersion,
                                           Map<String, Object> payload);
}
