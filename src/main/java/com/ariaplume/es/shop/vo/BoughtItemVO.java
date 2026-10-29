package com.ariaplume.es.shop.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class BoughtItemVO {

    private Long playerItemId;
    private Long itemId;
    private String itemName;
    private String location;
    private String locationText;

    public BoughtItemVO(Long playerItemId, Long itemId, String itemName, String location) {
        this.playerItemId = playerItemId;
        this.itemId = itemId;
        this.itemName = itemName;
        this.location = location;
        this.locationText = ChineseTextMapper.locationText(location);
    }

    public Long getPlayerItemId() {
        return playerItemId;
    }

    public Long getItemId() {
        return itemId;
    }

    public String getItemName() {
        return itemName;
    }

    public String getLocation() {
        return location;
    }

    public String getLocationText() {
        return locationText;
    }
}
