package com.ariaplume.es.shop.entity;

public class ShopShelfItem {

    private Long shelfSlotId;
    private Long gameId;
    private Long cellId;
    private Integer slotNo;
    private Long itemId;
    private Long itemCardId;
    private String itemName;
    private String itemType;
    private String itemCategory;
    private Integer buyPrice;
    private Integer sellPrice;
    private String description;
    private String itemTag;

    public Long getShelfSlotId() {
        return shelfSlotId;
    }

    public void setShelfSlotId(Long shelfSlotId) {
        this.shelfSlotId = shelfSlotId;
    }

    public Long getGameId() {
        return gameId;
    }

    public void setGameId(Long gameId) {
        this.gameId = gameId;
    }

    public Long getCellId() {
        return cellId;
    }

    public void setCellId(Long cellId) {
        this.cellId = cellId;
    }

    public Integer getSlotNo() {
        return slotNo;
    }

    public void setSlotNo(Integer slotNo) {
        this.slotNo = slotNo;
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
}
