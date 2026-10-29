package com.ariaplume.es.shop.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ariaplume.es.item.service.result.ItemCardChange;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ShopRefreshResultVO {

    private Integer socialCost;
    private Integer socialAfter;
    private List<ShopShelfItemVO> items;
    private List<String> messages;
    private final List<ItemCardChange> itemChanges;
    private final int refreshCreditsConsumed;

    public ShopRefreshResultVO() {
        this.itemChanges = List.of();
        this.refreshCreditsConsumed = 0;
    }

    public ShopRefreshResultVO(Integer socialCost,
                               Integer socialAfter,
                               List<ShopShelfItemVO> items) {
        this(socialCost, socialAfter, items, Collections.emptyList());
    }

    public ShopRefreshResultVO(Integer socialCost,
                               Integer socialAfter,
                               List<ShopShelfItemVO> items,
                               List<String> messages) {
        this(socialCost, socialAfter, items, messages, 0, List.of());
    }

    public ShopRefreshResultVO(Integer socialCost, Integer socialAfter, List<ShopShelfItemVO> items,
                               List<String> messages, int refreshCreditsConsumed, List<ItemCardChange> itemChanges) {
        this.socialCost = socialCost;
        this.socialAfter = socialAfter;
        this.items = items;
        this.messages = messages == null ? Collections.emptyList() : new ArrayList<>(messages);
        this.refreshCreditsConsumed = refreshCreditsConsumed;
        this.itemChanges = itemChanges == null ? List.of() : List.copyOf(itemChanges);
    }

    @JsonIgnore
    public int getRefreshCreditsConsumed() { return refreshCreditsConsumed; }

    @JsonIgnore
    public List<ItemCardChange> getItemChanges() { return itemChanges; }

    public Integer getSocialCost() {
        return socialCost;
    }

    public Integer getSocialAfter() {
        return socialAfter;
    }

    public List<ShopShelfItemVO> getItems() {
        return items;
    }

    public List<String> getMessages() {
        return Collections.unmodifiableList(messages);
    }
}
