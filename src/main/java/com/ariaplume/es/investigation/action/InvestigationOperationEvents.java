package com.ariaplume.es.investigation.action;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.investigation.vo.InvestigationCardVO;
import com.ariaplume.es.item.service.result.ItemCardChange;
import com.ariaplume.es.partner.service.result.PartnerActionChange;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.Map;

// 只适配调查事实到现有 FIFO；发布、任务分发及胜利检查仍由原事务统一完成。
public final class InvestigationOperationEvents {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private InvestigationOperationEvents() { }

    public static boolean active() {
        var scope = GameOperationEventScope.current();
        return scope != null && ("INVESTIGATE".equals(scope.actionType())
                || "RESOLVE_INVESTIGATION_CARD".equals(scope.actionType()));
    }

    public static Map<String, Object> cardIdentity(InvestigationCardVO card) {
        var data = new LinkedHashMap<String, Object>();
        if (card != null) {
            data.put("gameInvestigationCardId", card.getGameCardId());
            data.put("investigationCardId", card.getInvestigationCardId());
            data.put("cardCode", card.getCardCode());
            data.put("cardType", card.getCardType());
            data.put("targetId", card.getTargetId());
        }
        return data;
    }

    public static void record(GameSession session, GamePlayer player, Long version, String eventType,
                              String targetType, Long targetId, String targetCode, String targetName,
                              String objectType, Long objectId, String objectCode, String result,
                              String changeType, Integer amount, Map<String, Object> data) {
        if (!active()) return; // 共享牌堆的其他调用方尚未接入，不伪造独立操作编号。
        var scope = GameOperationEventScope.current();
        GameOperationEventScope.recordEvent(session, player, new StructuredGameEventService.EventDraft(
                scope.operationId(), scope.actionType(), eventType, scope.origin(), 1,
                targetType, targetId, targetCode, targetName, objectType, objectId, objectCode,
                result, changeType, amount, JSON.writeValueAsString(data), version));
    }

    public static void resource(GameSession session, GamePlayer player, String resource,
                                int before, int after, String source, InvestigationCardVO card) {
        if (before == after) return;
        var data = cardIdentity(card);
        data.put("source", source); data.put("beforeValue", before); data.put("afterValue", after);
        record(session, player, session.getStateVersion(), resource + (after > before ? "_GAINED" : "_SPENT"),
                "PLAYER", player.getId(), source, null, "RESOURCE", null, resource,
                "SUCCESS", resource, after - before, data);
    }

    public static void card(GameSession session, GamePlayer player, InvestigationCardVO card,
                            String eventType, String before, String after) {
        var data = cardIdentity(card);
        data.put("source", "INVESTIGATION_CARD");
        data.put("fromStatus", before); data.put("toStatus", after);
        data.put("fromOwnerPlayerId", "DECK".equals(before) ? null : player.getId());
        data.put("toOwnerPlayerId", "DISCARD".equals(after) ? null : player.getId());
        record(session, player, session.getStateVersion(), eventType, "INVESTIGATION_CARD",
                card.getGameCardId(), card.getCardCode(), card.getCardName(), card.getTargetType(),
                card.getTargetId(), null, "SUCCESS", "INVESTIGATION_CARD_STATUS", null, data);
    }

    public static void item(GameSession session, GamePlayer player, InvestigationCardVO card, ItemCardChange change) {
        var data = cardIdentity(card);
        data.put("source", change.source()); data.put("playerItemId", change.playerItemId());
        data.put("gameItemCardId", change.itemCardId()); data.put("itemId", change.itemId());
        data.put("itemCode", change.itemCode()); data.put("fromLocation", change.fromLocation());
        data.put("toLocation", change.toLocation());
        record(session, player, session.getStateVersion(), change.eventType(), "PLAYER_ITEM",
                change.playerItemId(), change.source(), change.itemName(), "ITEM", change.itemId(),
                change.itemCode(), "SUCCESS", "ITEM", 1, data);
    }

    public static void partner(GameSession session, GamePlayer player, InvestigationCardVO card, PartnerActionChange change) {
        var data = cardIdentity(card);
        data.put("source", change.source()); data.put("playerPartnerId", change.playerPartnerId());
        data.put("partnerId", change.partnerId()); data.put("partnerCode", change.partnerCode());
        data.put("gamePartnerCardId", change.gamePartnerCardId()); data.put("offerId", change.offerId());
        data.put("fromStatus", change.fromStatus()); data.put("toStatus", change.toStatus());
        record(session, player, session.getStateVersion(), change.eventType(), "PLAYER_PARTNER",
                change.playerPartnerId(), change.source(), change.partnerName(), "PARTNER", change.partnerId(),
                change.partnerCode(), "SUCCESS", "PARTNER_STATUS", 1, data);
    }
}
