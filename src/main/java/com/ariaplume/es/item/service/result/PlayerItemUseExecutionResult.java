package com.ariaplume.es.item.service.result;

import com.ariaplume.es.shop.vo.ItemUseResultVO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PlayerItemUseExecutionResult {

    private final ItemUseResultVO itemUse;
    private final Long fromCellId;
    private final Long toCellId;
    private final Integer speedAfter;
    private final Integer prestigeAfter;
    private final List<String> messages;
    private final List<ItemCardChange> itemChanges;

    public PlayerItemUseExecutionResult(ItemUseResultVO itemUse,
                                        Long fromCellId,
                                        Long toCellId,
                                        Integer speedAfter,
                                        Integer prestigeAfter,
                                        List<String> messages) {
        this(itemUse, fromCellId, toCellId, speedAfter, prestigeAfter, messages, List.of());
    }

    public PlayerItemUseExecutionResult(ItemUseResultVO itemUse, Long fromCellId, Long toCellId,
                                        Integer speedAfter, Integer prestigeAfter, List<String> messages,
                                        List<ItemCardChange> itemChanges) {
        this.itemUse = itemUse;
        this.fromCellId = fromCellId;
        this.toCellId = toCellId;
        this.speedAfter = speedAfter;
        this.prestigeAfter = prestigeAfter;
        this.messages = messages == null ? Collections.emptyList() : new ArrayList<>(messages);
        this.itemChanges = itemChanges == null ? List.of() : List.copyOf(itemChanges);
    }

    public List<ItemCardChange> getItemChanges() { return itemChanges; }

    public ItemUseResultVO getItemUse() {
        return itemUse;
    }

    public Long getFromCellId() {
        return fromCellId;
    }

    public Long getToCellId() {
        return toCellId;
    }

    public Integer getSpeedAfter() {
        return speedAfter;
    }

    public Integer getPrestigeAfter() {
        return prestigeAfter;
    }

    public List<String> getMessages() {
        return Collections.unmodifiableList(messages);
    }
}
