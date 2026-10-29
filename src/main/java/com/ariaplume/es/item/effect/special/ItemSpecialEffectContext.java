package com.ariaplume.es.item.effect.special;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.item.effect.ItemEffectExecutionResult;
import com.ariaplume.es.shop.entity.ItemConfig;

import java.util.List;
import java.util.Map;

public class ItemSpecialEffectContext {

    private final ItemSpecialEffectTrigger trigger;
    private final GameSession gameSession;
    private final GamePlayer gamePlayer;
    private final ItemConfig itemConfig;
    private final Map<String, Object> payload;
    private final ItemEffectExecutionResult result;
    private final List<String> logs;

    public ItemSpecialEffectContext(ItemSpecialEffectTrigger trigger,
                                    GameSession gameSession,
                                    GamePlayer gamePlayer,
                                    ItemConfig itemConfig,
                                    Map<String, Object> payload,
                                    ItemEffectExecutionResult result,
                                    List<String> logs) {
        this.trigger = trigger;
        this.gameSession = gameSession;
        this.gamePlayer = gamePlayer;
        this.itemConfig = itemConfig;
        this.payload = payload;
        this.result = result;
        this.logs = logs;
    }

    public ItemSpecialEffectTrigger getTrigger() {
        return trigger;
    }

    public GameSession getGameSession() {
        return gameSession;
    }

    public GamePlayer getGamePlayer() {
        return gamePlayer;
    }

    public ItemConfig getItemConfig() {
        return itemConfig;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public ItemEffectExecutionResult getResult() {
        return result;
    }

    public List<String> getLogs() {
        return logs;
    }

    public void addMessage(String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        if (result != null) {
            result.addMessage(message);
        }
        if (logs != null) {
            logs.add(message);
        }
    }
}
