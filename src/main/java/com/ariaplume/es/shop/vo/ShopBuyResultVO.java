package com.ariaplume.es.shop.vo;

public class ShopBuyResultVO {

    private BoughtItemVO boughtItem;
    private Integer coinsAfter;
    private ShopShelfItemVO newShelfItem;

    public ShopBuyResultVO(BoughtItemVO boughtItem,
                           Integer coinsAfter,
                           ShopShelfItemVO newShelfItem) {
        this.boughtItem = boughtItem;
        this.coinsAfter = coinsAfter;
        this.newShelfItem = newShelfItem;
    }

    public BoughtItemVO getBoughtItem() {
        return boughtItem;
    }

    public Integer getCoinsAfter() {
        return coinsAfter;
    }

    public ShopShelfItemVO getNewShelfItem() {
        return newShelfItem;
    }
}
