package com.ariaplume.es.item.service.result;

import java.util.List;

// 赠送方法只结算并返回真实实例，统一由原操作事务发布获得事件。
public record ItemGrantResult(List<String> messages, List<ItemCardChange> changes) {
    public ItemGrantResult {
        messages = List.copyOf(messages);
        changes = List.copyOf(changes);
    }

    public static ItemGrantResult empty() { return new ItemGrantResult(List.of(), List.of()); }
}
