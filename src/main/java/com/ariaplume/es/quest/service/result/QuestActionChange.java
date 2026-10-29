package com.ariaplume.es.quest.service.result;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// 内部权威变化快照，不放入客户端响应；允许元数据中的可选身份为 null。
public record QuestActionChange(String eventType, Long affectedPlayerId,
                                String targetType, Long targetId, String targetCode, String targetName,
                                String objectType, Long objectId, String objectCode,
                                String changeType, Integer amount, Map<String, Object> metadata) {
    public QuestActionChange {
        metadata = Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
    }
}
