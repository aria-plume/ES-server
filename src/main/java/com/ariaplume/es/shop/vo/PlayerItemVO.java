package com.ariaplume.es.shop.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;
import com.ariaplume.es.game.engine.resource.EngineItemRules.SalePreview;

import java.time.LocalDateTime;

public class PlayerItemVO {
    // 本人普通出售的基础报价，不代表当前可操作或已获得。
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private SalePreview salePreview;
    public SalePreview getSalePreview(){return salePreview;}
    public void setSalePreview(SalePreview value){salePreview=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private java.util.Map<String,Object> useEligibility;
    public void setUseEligibility(java.util.Map<String,Object> value){useEligibility=value;}
    public java.util.Map<String,Object> getUseEligibility(){return useEligibility;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private java.util.Map<String,Object> equipmentState;
    public void setEquipmentState(java.util.Map<String,Object> state){equipmentState=state;}
    public java.util.Map<String,Object> getEquipmentState(){return equipmentState;}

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
