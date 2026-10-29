package com.ariaplume.es.shop.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

import java.time.LocalDateTime;

public class PlayerItemVO {

    private Long playerItemId;
    private Long itemId;
    private String itemName;
    private String itemType;
    private String itemTypeText;
    private String itemCategory;
    private Integer buyPrice;
    private Integer sellPrice;
    private String description;
    private String itemTag;
    private String location;
    private String locationText;
    private LocalDateTime createdAt;

    public PlayerItemVO(Long playerItemId,
                        Long itemId,
                        String itemName,
                        String itemType,
                        String itemCategory,
                        Integer buyPrice,
                        Integer sellPrice,
                        String description,
                        String itemTag,
                        String location,
                        LocalDateTime createdAt) {
        this.playerItemId = playerItemId;
        this.itemId = itemId;
        this.itemName = itemName;
        this.itemType = itemType;
        this.itemTypeText = ChineseTextMapper.itemTypeText(itemType);
        this.itemCategory = itemCategory;
        this.buyPrice = buyPrice;
        this.sellPrice = sellPrice;
        this.description = description;
        this.itemTag = itemTag;
        this.location = location;
        this.locationText = ChineseTextMapper.locationText(location);
        this.createdAt = createdAt;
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

    public String getItemCategory() {
        return itemCategory;
    }

    public Integer getBuyPrice() {
        return buyPrice;
    }

    public Integer getSellPrice() {
        return sellPrice;
    }

    public String getDescription() {
        return description;
    }

    public String getItemTag() {
        return itemTag;
    }

    public String getLocation() {
        return location;
    }

    public String getLocationText() {
        return locationText;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
