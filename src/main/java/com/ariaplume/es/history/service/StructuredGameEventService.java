package com.ariaplume.es.history.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.quest.vo.QuestTriggerResult;

public interface StructuredGameEventService {
    PublishResult publish(GameSession session, GamePlayer player, EventDraft draft);

    record PublishResult(GameEventLog event, QuestTriggerResult questResult) {
    }

    record EventDraft(String operationId, String actionType, String eventType, String origin,
                      int sequence, String targetType, Long targetId, String targetCode,
                      String targetName, String objectType, Long objectId, String objectCode,
                      String resultType, String changeType, Integer changeAmount, String metadata,
                      Long stateVersion) {
    }
}
