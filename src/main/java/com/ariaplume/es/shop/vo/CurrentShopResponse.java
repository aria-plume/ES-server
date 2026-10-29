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
