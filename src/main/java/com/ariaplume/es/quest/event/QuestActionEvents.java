package com.ariaplume.es.quest.event;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.entity.PlayerQuestOfferDetail;
import com.ariaplume.es.quest.service.result.QuestActionChange;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 服务保存已经落库的事实，原操作缓冲在任务权威结算后统一发布。
public final class QuestActionEvents {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private QuestActionEvents() { }

    public static Map<String, Object> source(PlayerQuestDetail quest, String source) {
        var data = new LinkedHashMap<String, Object>();
        data.put("source", source);
        if (quest != null) {
            data.put("playerQuestId", quest.getPlayerQuestId());
            data.put("questId", quest.getQuestId());
            data.put("questCode", quest.getQuestCode());
        }
        return data;
    }

    public static void resource(List<QuestActionChange> changes, GamePlayer player, PlayerQuestDetail quest,
                                String source, String resource, int before, int after) {
        if (before == after) return;
        var data = source(quest, source);
        data.put("beforeValue", before); data.put("afterValue", after);
        changes.add(new QuestActionChange(resource + (after > before ? "_GAINED" : "_SPENT"), player.getId(),
                quest == null ? "QUEST_BOARD" : "PLAYER_QUEST", quest == null ? null : quest.getPlayerQuestId(),
                quest == null ? null : quest.getQuestCode(), quest == null ? null : quest.getQuestName(),
                quest == null ? "QUEST_BOARD" : "QUEST", quest == null ? null : quest.getQuestId(),
                quest == null ? null : quest.getQuestCode(), resource, after - before, data));
    }

    public static QuestActionChange offer(GamePlayer player, PlayerQuestOfferDetail offer, String type,
                                           String from, String to) {
        var data = source(null, "QUEST_BOARD_REFRESH");
        data.put("offerId", offer.getOfferId()); data.put("slotNo", offer.getSlotNo());
        data.put("questId", offer.getQuestId()); data.put("questCode", offer.getQuestCode());
        data.put("boardPlayerId", 0L); data.put("fromStatus", from); data.put("toStatus", to);
        return new QuestActionChange(type, player.getId(), "QUEST_OFFER", offer.getOfferId(),
                offer.getQuestCode(), offer.getQuestName(), "QUEST", offer.getQuestId(), offer.getQuestCode(),
                "QUEST_OFFER_STATUS", null, data);
    }

    public static void record(GameSession session, GamePlayer actor, Long version,
                               List<QuestActionChange> changes, GamePlayerMapper players) {
        if (changes.isEmpty()) return;
        var scope = GameOperationEventScope.current();
        if (scope == null) throw new IllegalStateException("任务行动事件缺少原操作上下文");
        for (var change : changes) {
            GamePlayer affected = actor.getId().equals(change.affectedPlayerId())
                    ? actor : players.selectById(change.affectedPlayerId());
            if (affected == null || !session.getId().equals(affected.getGameId())) {
                throw new IllegalStateException("任务行动事件的受影响玩家不属于当前对局");
            }
            GameOperationEventScope.recordEvent(session, affected, new StructuredGameEventService.EventDraft(
                    scope.operationId(), scope.actionType(), change.eventType(), scope.origin(), 1,
                    change.targetType(), change.targetId(), change.targetCode(), change.targetName(),
                    change.objectType(), change.objectId(), change.objectCode(),
                    String.valueOf(change.metadata().getOrDefault("resultType", "SUCCESS")), change.changeType(),
                    change.amount(), JSON.writeValueAsString(change.metadata()), version));
        }
    }
}
