package com.ariaplume.es.item.service.result;

import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.PlayerItem;

public class PlayerItemUseResult {

    private final PlayerItem playerItem;
    private final ItemConfig itemConfig;
    private final String locationAfter;
    private final Long replacedPlayerItemId;
    private final boolean skillItem;

    public PlayerItemUseResult(PlayerItem playerItem,
                               ItemConfig itemConfig,
                               String locationAfter,
                               Long replacedPlayerItemId,
                               boolean skillItem) {
        this.playerItem = playerItem;
        this.itemConfig = itemConfig;
        this.locationAfter = locationAfter;
        this.replacedPlayerItemId = replacedPlayerItemId;
        this.skillItem = skillItem;
    }

    public PlayerItem getPlayerItem() {
        return playerItem;
    }

    public ItemConfig getItemConfig() {
        return itemConfig;
    }

    public String getLocationAfter() {
        return locationAfter;
    }

    public Long getReplacedPlayerItemId() {
        return replacedPlayerItemId;
    }

    public boolean isSkillItem() {
        return skillItem;
    }
}
