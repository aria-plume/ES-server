package com.ariaplume.es.shop.service.result;

import com.ariaplume.es.shop.vo.ShopBuyResultVO;

import java.util.Collections;
import java.util.List;

public class ShopBuyExecutionResult {

    private final ShopBuyResultVO shopBuy;
    private final String boughtItemName;
    private final Integer spentCoins;
    private final List<String> messages;

    public ShopBuyExecutionResult(ShopBuyResultVO shopBuy, String boughtItemName) {
        this(shopBuy, boughtItemName, null, Collections.emptyList());
    }

    public ShopBuyExecutionResult(ShopBuyResultVO shopBuy, String boughtItemName, List<String> messages) {
        this(shopBuy, boughtItemName, null, messages);
    }

    public ShopBuyExecutionResult(ShopBuyResultVO shopBuy,
                                  String boughtItemName,
                                  Integer spentCoins,
                                  List<String> messages) {
        this.shopBuy = shopBuy;
        this.boughtItemName = boughtItemName;
        this.spentCoins = spentCoins;
        this.messages = messages == null ? Collections.emptyList() : messages;
    }

    public ShopBuyResultVO getShopBuy() {
        return shopBuy;
    }

    public String getBoughtItemName() {
        return boughtItemName;
    }

    public Integer getSpentCoins() {
        return spentCoins;
    }

    public List<String> getMessages() {
        return messages;
    }
}
