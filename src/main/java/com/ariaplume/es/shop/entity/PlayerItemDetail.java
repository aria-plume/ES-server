package com.ariaplume.es.shop.entity;

import java.time.LocalDateTime;

public class PlayerItemDetail {

    private Long playerItemId;
    private Long itemId;
    private Long itemCardId;
    private String itemName;
    private String itemType;
    private String itemCategory;
    private Integer buyPrice;
    private Integer sellPrice;
    private String description;
    private String itemTag;
    private String specialEffectId;
    private String effectConfig;
    private String location;
    private LocalDateTime createdAt;

    public Long getPlayerItemId() {
        return playerItemId;
    }

    public void setPlayerItemId(Long playerItemId) {
        this.playerItemId = playerItemId;
    }

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public Long getItemCardId() {
        return itemCardId;
    }

    public void setItemCardId(Long itemCardId) {
        this.itemCardId = itemCardId;
    }

    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }

    public String getItemType() {
        return itemType;
    }

    public void setItemType(String itemType) {
        this.itemType = itemType;
    }

    public String getItemCategory() {
        return itemCategory;
    }

    public void setItemCategory(String itemCategory) {
        this.itemCategory = itemCategory;
    }

    public Integer getBuyPrice() {
        return buyPrice;
    }

    public void setBuyPrice(Integer buyPrice) {
        this.buyPrice = buyPrice;
    }

    public Integer getSellPrice() {
        return sellPrice;
    }

    public void setSellPrice(Integer sellPrice) {
        this.sellPrice = sellPrice;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getItemTag() {
        return itemTag;
    }

    public void setItemTag(String itemTag) {
        this.itemTag = itemTag;
    }

    public String getSpecialEffectId() {
        return specialEffectId;
    }

    public void setSpecialEffectId(String specialEffectId) {
        this.specialEffectId = specialEffectId;
    }

    public String getEffectConfig() {
        return effectConfig;
    }

    public void setEffectConfig(String effectConfig) {
        this.effectConfig = effectConfig;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
