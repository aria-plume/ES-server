package com.ariaplume.es.partner.action;

import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.partner.service.result.PartnerActionChange;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.item.action.ItemChangeEvents;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

@Service
public class PartnerChangeEvents {
    private final StructuredGameEventService events;
    private final GamePlayerMapper players;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    public PartnerChangeEvents(StructuredGameEventService events, GamePlayerMapper players) {
        this.events = events;
        this.players = players;
    }

    public QuestTriggerResult publish(GameSession session, GameActionRequest request, Long version,
                                       List<PartnerActionChange> changes) {
        var actor = players.selectById(request.getPlayerId());
        QuestTriggerResult result = new QuestTriggerResult(actor.getCoins(), actor.getPrestige(), List.of(), List.of());
        int sequence = 1;
        for (var change : changes) {
            if (change.checkLog() == null && change.resource() != null && (change.amount() == null || change.amount() == 0)) continue;
            var affected = players.selectById(change.affectedPlayerId());
            if (affected == null || !session.getId().equals(affected.getGameId())) {
                throw new IllegalStateException("招募变化无法定位受影响玩家");
            }
            String targetType = change.checkLog() != null ? "PARTNER_OFFER" : change.resource() != null ? "PLAYER" : change.playerPartnerId() != null
                    ? "PLAYER_PARTNER" : "PARTNER_CARD";
            Long targetId = change.checkLog() != null ? change.offerId() : change.resource() != null ? affected.getId() : change.playerPartnerId() != null
                    ? change.playerPartnerId() : change.gamePartnerCardId();
            var dispatched = events.publish(session, affected, new StructuredGameEventService.EventDraft(
                    request.getRequestId(), request.getActionType(), change.eventType(), "PLAYER", sequence++,
                    targetType, targetId, change.source(), change.partnerName(),
                    "PARTNER", change.partnerId(), change.partnerCode(),
                    change.checkLog() != null && !Boolean.TRUE.equals(change.checkLog().getSuccess()) ? "FAILURE" : "SUCCESS",
                    change.resource() == null ? "PARTNER_STATUS" : change.resource(), change.amount(),
                    JSON.writeValueAsString(change), version)).questResult();
            result = ItemChangeEvents.merge(result, dispatched);
        }
        return result;
    }
}
