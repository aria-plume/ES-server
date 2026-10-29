package com.ariaplume.es.shop.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class ReservedShopItemVO {

    private Long reservedItemId;
    private Long itemId;
    private String itemName;
    private String itemType;
    private String itemTypeText;
    private String itemCategory;
    private Integer buyPrice;
    private Integer sellPrice;
    private String description;
    private String itemTag;

    public ReservedShopItemVO(Long reservedItemId,
                              Long itemId,
                              String itemName,
                              String itemType,
                              String itemCategory,
                              Integer buyPrice,
                              Integer sellPrice,
                              String description,
                              String itemTag) {
        this.reservedItemId = reservedItemId;
        this.itemId = itemId;
        this.itemName = itemName;
        this.itemType = itemType;
        this.itemTypeText = ChineseTextMapper.itemTypeText(itemType);
        this.itemCategory = itemCategory;
        this.buyPrice = buyPrice;
        this.sellPrice = sellPrice;
        this.description = description;
        this.itemTag = itemTag;
    }

    public Long getReservedItemId() {
        return reservedItemId;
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
}
