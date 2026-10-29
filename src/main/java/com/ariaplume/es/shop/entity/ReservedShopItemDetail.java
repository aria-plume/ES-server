package com.ariaplume.es.shop.entity;

public class ReservedShopItemDetail {

    private Long reservedItemId;
    private Long gameId;
    private Long playerId;
    private Long itemId;
    private Long itemCardId;
    private Long sourceShelfSlotId;
    private String itemName;
    private String itemType;
    private String itemCategory;
    private Integer buyPrice;
    private Integer sellPrice;
    private String description;
    private String itemTag;
    private String status;

    public Long getReservedItemId() {
        return reservedItemId;
    }

    public void setReservedItemId(Long reservedItemId) {
        this.reservedItemId = reservedItemId;
    }

    public Long getGameId() {
        return gameId;
    }

    public void setGameId(Long gameId) {
        this.gameId = gameId;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public void setPlayerId(Long playerId) {
        this.playerId = playerId;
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

    public Long getSourceShelfSlotId() {
        return sourceShelfSlotId;
    }

    public void setSourceShelfSlotId(Long sourceShelfSlotId) {
        this.sourceShelfSlotId = sourceShelfSlotId;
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
