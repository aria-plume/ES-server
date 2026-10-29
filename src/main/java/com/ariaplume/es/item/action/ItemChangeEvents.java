package com.ariaplume.es.item.action;

import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.item.service.result.ItemCardChange;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

// 多个行动复用附加变化的身份映射与任务结果合并，不重复执行道具效果。
public final class ItemChangeEvents {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private ItemChangeEvents() { }

    public static QuestTriggerResult publish(StructuredGameEventService service, GameSession session,
                                             GamePlayer player, GameActionRequest request,
                                             List<ItemCardChange> changes, int sequence, Long version,
                                             QuestTriggerResult result) {
        for (ItemCardChange change : changes) {
            boolean discarded = GameEventTypes.ITEM_DISCARDED.equals(change.eventType());
            result = merge(result, service.publish(session, player,
                    new StructuredGameEventService.EventDraft(request.getRequestId(), request.getActionType(),
                            change.eventType(), "PLAYER", sequence++,
                            change.playerItemId() == null ? "ITEM_CARD" : "PLAYER_ITEM",
                            change.playerItemId() == null ? change.itemCardId() : change.playerItemId(),
                            change.source(), change.itemName(), "ITEM", change.itemId(), change.itemName(),
                            "SUCCESS", "ITEM", discarded ? -1 : 1, JSON.writeValueAsString(change), version))
                    .questResult());
        }
        return result;
    }

    public static QuestTriggerResult merge(QuestTriggerResult first, QuestTriggerResult second) {
        var updates = new ArrayList<>(first.getQuestUpdates());
        updates.addAll(second.getQuestUpdates());
        var logs = new ArrayList<>(first.getLogs());
        logs.addAll(second.getLogs());
        return new QuestTriggerResult(second.getQuestUpdates().isEmpty() ? first.getCoinsAfter() : second.getCoinsAfter(),
                second.getQuestUpdates().isEmpty() ? first.getPrestigeAfter() : second.getPrestigeAfter(), updates, logs);
    }
}
