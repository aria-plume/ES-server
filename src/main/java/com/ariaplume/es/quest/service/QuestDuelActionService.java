package com.ariaplume.es.quest.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.quest.service.result.QuestDuelActionResult;

import java.util.Map;

public interface QuestDuelActionService {

    QuestDuelActionResult duel(Long gameId,
                               GamePlayer gamePlayer,
                               Long stateVersion,
                               Map<String, Object> payload);
}
