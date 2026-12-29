package com.ariaplume.es.shop.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class ItemSellResultVO {

    private Long playerItemId;
    private Long itemId;
    private String itemName;
    private String itemType;
    private String itemTypeText;
    private String locationAfter;
    private String locationAfterText;
    private Integer sellPrice;
    private Integer coinsAfter;
    private Integer prestigeAfter;
    private Integer prestigeGranted;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    public Integer getPrestigeGranted(){return prestigeGranted;}
    public void setPrestigeGranted(Integer value){prestigeGranted=value;}

    public ItemSellResultVO(Long playerItemId,
                            Long itemId,
                            String itemName,
                            String itemType,
                            String locationAfter,
                            Integer sellPrice,
                            Integer coinsAfter,
                            Integer prestigeAfter) {
        this.playerItemId = playerItemId;
        this.itemId = itemId;
        this.itemName = itemName;
        this.itemType = itemType;
        this.itemTypeText = ChineseTextMapper.itemTypeText(itemType);
        this.locationAfter = locationAfter;
        this.locationAfterText = ChineseTextMapper.locationText(locationAfter);
        this.sellPrice = sellPrice;
        this.coinsAfter = coinsAfter;
        this.prestigeAfter = prestigeAfter;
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

    public String getItemType() {
        return itemType;
    }

    public String getItemTypeText() {
        return itemTypeText;
    }

    public String getLocationAfter() {
        return locationAfter;
    }

    public String getLocationAfterText() {
        return locationAfterText;
    }

    public Integer getSellPrice() {
        return sellPrice;
    }

    public Integer getCoinsAfter() {
        return coinsAfter;
    }

    public Integer getPrestigeAfter() {
        return prestigeAfter;
    }
}
