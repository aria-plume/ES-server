package com.ariaplume.es.rule.condition;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.map.entity.MapEdge;
import com.ariaplume.es.quest.entity.QuestConfig;

public interface ConditionChecker {

    boolean hasOwnedItem(Long gameId, Long playerId, Long itemId);

    ConditionCheckResult checkMapEdge(GamePlayer gamePlayer, MapEdge mapEdge);

    ConditionCheckResult checkQuest(GamePlayer gamePlayer,
                                    QuestConfig questConfig,
                                    Integer currentSocialPoints);
}
