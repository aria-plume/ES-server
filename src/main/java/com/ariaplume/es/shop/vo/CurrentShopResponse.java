package com.ariaplume.es.shop.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

import java.util.List;

public class CurrentShopResponse {

    private Long cellId;
    private String cellName;
    private String cellNameText;
    private Integer refreshSocialCost;
    private Integer shelfSize;
    private List<ShopShelfItemVO> items;
    private List<ReservedShopItemVO> reservedItems;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String inventoryScope;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long inventoryGameId;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Boolean accessAllowed;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long stateVersion;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Integer freeRefreshes;
    public CurrentShopResponse refreshAllowance(int count){freeRefreshes=count;refreshSocialCost=count>0?0:2;return this;}
    public Integer getFreeRefreshes(){return freeRefreshes;}

    public CurrentShopResponse publicInventory(long gameId,Boolean accessAllowed,long stateVersion){this.inventoryScope="GAME";this.inventoryGameId=gameId;this.accessAllowed=accessAllowed;this.stateVersion=stateVersion;return this;}
    public String getInventoryScope(){return inventoryScope;}
    public Long getInventoryGameId(){return inventoryGameId;}
    public Boolean getAccessAllowed(){return accessAllowed;}
    public Long getStateVersion(){return stateVersion;}

    public CurrentShopResponse(Long cellId,
                               String cellName,
                               Integer refreshSocialCost,
                               Integer shelfSize,
                               List<ShopShelfItemVO> items,
                               List<ReservedShopItemVO> reservedItems) {
        this.cellId = cellId;
        this.cellName = cellName;
        this.cellNameText = ChineseTextMapper.mapCellNameText(cellName);
        this.refreshSocialCost = refreshSocialCost;
        this.shelfSize = shelfSize;
        this.items = items;
        this.reservedItems = reservedItems;
    }

    public Long getCellId() {
        return cellId;
    }

    public String getCellName() {
        return cellName;
    }

    public String getCellNameText() {
        return cellNameText;
    }

    public Integer getRefreshSocialCost() {
        return refreshSocialCost;
    }

    public Integer getShelfSize() {
        return shelfSize;
    }

    public List<ShopShelfItemVO> getItems() {
        return items;
    }

    public List<ReservedShopItemVO> getReservedItems() {
        return reservedItems;
    }
}
