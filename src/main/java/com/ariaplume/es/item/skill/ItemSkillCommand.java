package com.ariaplume.es.item.skill;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.shop.entity.ItemConfig;

import java.util.Map;

public class ItemSkillCommand {

    private final GamePlayer gamePlayer;
    private final ItemConfig itemConfig;
    private final Map<String, Object> payload;

    public ItemSkillCommand(GamePlayer gamePlayer,
                            ItemConfig itemConfig,
                            Map<String, Object> payload) {
        this.gamePlayer = gamePlayer;
        this.itemConfig = itemConfig;
        this.payload = payload;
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
}
