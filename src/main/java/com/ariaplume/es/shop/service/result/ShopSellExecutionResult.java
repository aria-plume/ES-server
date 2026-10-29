package com.ariaplume.es.shop.service.result;

import com.ariaplume.es.shop.vo.ItemSellResultVO;
import com.ariaplume.es.item.service.result.ItemCardChange;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ShopSellExecutionResult {

    private final ItemSellResultVO itemSell;
    private final Integer prestigeAfter;
    private final List<String> messages;
    private final List<ItemCardChange> itemChanges;

    public ShopSellExecutionResult(ItemSellResultVO itemSell,
                                   Integer prestigeAfter,
                                   List<String> messages) {
        this(itemSell, prestigeAfter, messages, List.of());
    }

    public ShopSellExecutionResult(ItemSellResultVO itemSell, Integer prestigeAfter,
                                   List<String> messages, List<ItemCardChange> itemChanges) {
        this.itemSell = itemSell;
        this.prestigeAfter = prestigeAfter;
        this.messages = messages == null ? Collections.emptyList() : new ArrayList<>(messages);
        this.itemChanges = itemChanges == null ? List.of() : List.copyOf(itemChanges);
    }

    public List<ItemCardChange> getItemChanges() { return itemChanges; }

    public ItemSellResultVO getItemSell() {
        return itemSell;
    }

    public Integer getPrestigeAfter() {
        return prestigeAfter;
    }

    public List<String> getMessages() {
        return Collections.unmodifiableList(messages);
    }
}
