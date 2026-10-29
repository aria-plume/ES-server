package com.ariaplume.es.quest.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.quest.service.result.QuestReleaseBossActionResult;

import java.util.Map;

public interface QuestReleaseBossActionService {

    QuestReleaseBossActionResult releaseBoss(GameSession gameSession,
                                             GamePlayer gamePlayer,
                                             Long stateVersion,
                                             Map<String, Object> payload);
}
