package com.ariaplume.es.history.service.impl;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.mapper.GameEventLogMapper;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestGameEventDispatcher;
import org.springframework.stereotype.Service;

@Service
public class StructuredGameEventServiceImpl implements StructuredGameEventService {
    private final GameEventLogMapper mapper;
    private final QuestGameEventDispatcher questDispatcher;

    public StructuredGameEventServiceImpl(GameEventLogMapper mapper,
                                          QuestGameEventDispatcher questDispatcher) {
        this.mapper = mapper;
        this.questDispatcher = questDispatcher;
    }

    @Override
    public PublishResult publish(GameSession session, GamePlayer player, EventDraft draft) {
        GameEventLog event = new GameEventLog();
        event.setGameId(session.getId());
        event.setPlayerId(player == null ? null : player.getId());
        var scope = GameOperationEventScope.current();
        boolean scoped = scope != null && scope.matches(session.getId(), draft.operationId());
        event.setActorUserId(scoped ? scope.actorUserId() : player == null ? null : player.getUserId());
        event.setOperationId(draft.operationId());
        event.setActionType(draft.actionType());
        event.setEventType(draft.eventType());
        event.setSourceType(draft.origin());
        event.setOrigin(draft.origin());
        event.setEventSequence(scoped ? scope.nextSequence() : draft.sequence());
        event.setTargetType(draft.targetType());
        event.setTargetId(draft.targetId());
        event.setTargetCode(draft.targetCode());
        event.setTargetName(draft.targetName());
        event.setObjectType(draft.objectType());
        event.setObjectId(draft.objectId());
        event.setObjectCode(draft.objectCode());
        event.setResultType(draft.resultType());
        event.setChangeType(draft.changeType());
        event.setChangeAmount(draft.changeAmount());
        event.setStateVersion(draft.stateVersion());
        event.setRoundNo(session.getCurrentRound());
        event.setTurnSeq(session.getCurrentTurnSeq());
        event.setMetadata(draft.metadata());
        if (mapper.insert(event) != 1) {
            throw new IllegalStateException("结构化游戏事件写入失败");
        }
        var result = questDispatcher.dispatch(event);
        if (scoped) scope.collect(player, result);
        return new PublishResult(event, result);
    }
}
