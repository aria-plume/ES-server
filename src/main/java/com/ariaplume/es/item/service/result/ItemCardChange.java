package com.ariaplume.es.item.service.result;

// 保存本次结算实际发生的附加变化，事件入口不再读取日志或重复结算。
public record ItemCardChange(String eventType, Long playerItemId, Long itemCardId,
                             Long itemId, String itemName, String fromLocation,
                             String toLocation, String source, String itemCode) {
    public ItemCardChange(String eventType, Long playerItemId, Long itemCardId,
                          Long itemId, String itemName, String fromLocation,
                          String toLocation, String source) {
        this(eventType, playerItemId, itemCardId, itemId, itemName, fromLocation, toLocation, source, null);
    }
}
