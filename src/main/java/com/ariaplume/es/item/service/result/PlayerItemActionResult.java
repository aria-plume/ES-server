package com.ariaplume.es.item.service.result;

import com.ariaplume.es.shop.vo.ItemUseResultVO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PlayerItemActionResult {

    private final ItemUseResultVO itemUse;
    private final String itemName;
    private final List<String> messages;
    private final List<ItemCardChange> itemChanges;

    public PlayerItemActionResult(ItemUseResultVO itemUse, String itemName) {
        this(itemUse, itemName, Collections.emptyList());
    }

    public PlayerItemActionResult(ItemUseResultVO itemUse, String itemName, List<String> messages) {
        this(itemUse, itemName, messages, List.of());
    }

    public PlayerItemActionResult(ItemUseResultVO itemUse, String itemName, List<String> messages,
                                 List<ItemCardChange> itemChanges) {
        this.itemUse = itemUse;
        this.itemName = itemName;
        this.messages = messages == null ? Collections.emptyList() : new ArrayList<>(messages);
        this.itemChanges = itemChanges == null ? List.of() : List.copyOf(itemChanges);
    }

    public List<ItemCardChange> getItemChanges() { return itemChanges; }

    public ItemUseResultVO getItemUse() {
        return itemUse;
    }

    public String getItemName() {
        return itemName;
    }

    public List<String> getMessages() {
        return Collections.unmodifiableList(messages);
    }
}
