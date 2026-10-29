package com.ariaplume.es.quest.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.quest.service.result.QuestPayResourceActionResult;

import java.util.Map;

public interface QuestPayResourceActionService {

    QuestPayResourceActionResult payResource(Long gameId,
                                             GamePlayer gamePlayer,
                                             Long stateVersion,
                                             Map<String, Object> payload);
}
