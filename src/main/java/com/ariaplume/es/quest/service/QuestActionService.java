package com.ariaplume.es.quest.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.quest.service.result.QuestAcceptResult;
import com.ariaplume.es.quest.service.result.QuestRefreshResult;

public interface QuestActionService {

    void validateQuestBoardCell(MapCell cell);

    boolean canAcceptQuestAtCell(GamePlayer gamePlayer, MapCell cell);

    boolean shouldConsumeFullSocialWhenAcceptingAtCell(GamePlayer gamePlayer, MapCell cell);

    void markAcceptQuestAnywhereUsedIfNeeded(GamePlayer gamePlayer, MapCell cell);

    QuestAcceptResult acceptQuest(Long gameId,
                                  GamePlayer gamePlayer,
                                  Integer slotNo,
                                  boolean consumeFullSocial);

    QuestAcceptResult acceptFirstAvailableQuestIfPossible(Long gameId, GamePlayer gamePlayer);

    default QuestAcceptResult acceptFirstAvailableQuestIfPossible(Long gameId, GamePlayer gamePlayer, String source) {
        return acceptFirstAvailableQuestIfPossible(gameId, gamePlayer);
    }

    QuestRefreshResult refreshQuestOffers(Long gameId, GamePlayer gamePlayer, int refreshSocialCost);
}
