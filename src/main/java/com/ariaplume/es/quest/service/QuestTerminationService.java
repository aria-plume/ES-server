package com.ariaplume.es.quest.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;

public interface QuestTerminationService {

    record TerminationContext(String actionType, int firstSequence, Long checkId) { }

    void terminate(Long gameId, GamePlayer gamePlayer, PlayerQuestDetail quest, int prestigeCost,
                   int coinReward, String reason, String operationId, Long stateVersion, String origin,
                   TerminationContext context);

    void terminate(Long gameId,
                   GamePlayer gamePlayer,
                   PlayerQuestDetail quest,
                   int prestigeCost,
                   int coinReward,
                   String reason,
                   String operationId,
                   Long stateVersion,
                   String origin);
}
