package com.ariaplume.es.quest.event;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.item.service.result.ItemCardChange;
import com.ariaplume.es.partner.service.result.PartnerActionChange;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.Map;

// 只保存已经结算的事实；统一发布入口在原事务结束前同步排空，不在这里推进任务。
public final class QuestOperationEvents {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private QuestOperationEvents() { }

    public static void lifecycle(GameSession session, GamePlayer player, Long instanceId,
                                 Long questId, String code, String name, Long version,
                                 String eventType, String result, String source) {
        enqueue(session, player, version, eventType, instanceId, questId, code, name,
                result, "QUEST_STATUS", null, source, "QUEST", questId, code, Map.of());
    }

    public static void resource(GameSession session, GamePlayer player, Long instanceId,
                                Long questId, String code, String name, Long version,
                                String resource, int before, int after, String source) {
        int delta = after - before;
        if (delta == 0) return;
        enqueue(session, player, version, resource + (delta > 0 ? "_GAINED" : "_SPENT"),
                instanceId, questId, code, name, "SUCCESS", resource, delta, source,
                "QUEST", questId, code, Map.of("beforeValue", before, "afterValue", after));
    }

    public static void partner(GameSession session, GamePlayer player, Long instanceId,
                               Long questId, String code, String name, Long version, PartnerActionChange change) {
        var identity = new LinkedHashMap<String, Object>();
        identity.put("offerId", change.offerId());
        identity.put("gamePartnerCardId", change.gamePartnerCardId());
        identity.put("partnerId", change.partnerId());
        identity.put("partnerCode", change.partnerCode());
        identity.put("playerPartnerId", change.playerPartnerId());
        identity.put("fromStatus", change.fromStatus());
        identity.put("toStatus", change.toStatus());
        enqueue(session, player, version, change.eventType(), instanceId, questId, code, name,
                "SUCCESS", "PARTNER_CARD_STATUS", null, change.source(),
                "PARTNER", change.partnerId(), change.partnerCode(), identity);
    }

    public static void item(GameSession session, GamePlayer player, Long instanceId,
                            String code, Long version, ItemCardChange change) {
        var identity = new LinkedHashMap<String, Object>();
        identity.put("playerItemId", change.playerItemId());
        identity.put("gameItemCardId", change.itemCardId());
        identity.put("itemId", change.itemId());
        identity.put("itemCode", change.itemCode());
        identity.put("fromLocation", change.fromLocation());
        identity.put("toLocation", change.toLocation());
        identity.put("playerQuestId", instanceId);
        identity.put("questCode", code);
        identity.put("source", change.source());
        var scope = GameOperationEventScope.current();
        GameOperationEventScope.recordEvent(session, player, new StructuredGameEventService.EventDraft(
                scope.operationId(), scope.actionType(), change.eventType(), scope.origin(), 1,
                "PLAYER_ITEM", change.playerItemId(), change.source(), change.itemName(),
                "ITEM", change.itemId(), change.itemCode(), "SUCCESS", "ITEM", 1,
                JSON.writeValueAsString(identity), version));
    }

    private static void enqueue(GameSession session, GamePlayer player, Long version, String type,
                                 Long instanceId, Long questId, String code, String name, String result,
                                 String changeType, Integer amount, String source, String objectType,
                                 Long objectId, String objectCode, Map<String, Object> details) {
        var scope = GameOperationEventScope.current();
        if (scope == null) return; // 未接入操作上下文的系统入口不伪造一个独立操作编号。
        var metadata = new LinkedHashMap<String, Object>(details);
        metadata.put("playerQuestId", instanceId);
        metadata.put("questId", questId);
        metadata.put("questCode", code);
        metadata.put("source", source);
        GameOperationEventScope.recordEvent(session, player, new StructuredGameEventService.EventDraft(
                scope.operationId(), scope.actionType(), type, scope.origin(), 1,
                "PLAYER_QUEST", instanceId, code, name, objectType, objectId, objectCode,
                result, changeType, amount, JSON.writeValueAsString(metadata), version));
    }
}
