package com.ariaplume.es.rule.check.util;

import java.util.Map;

public final class CheckPayloadOptions {

    private CheckPayloadOptions() {
    }

    public static boolean sweetiePaidRerollIfNeeded(Map<String, Object> payload) {
        if (payload == null) {
            return false;
        }
        Object value = payload.get("sweetiePaidRerollIfNeeded");
        if (value == null) {
            value = payload.get("useSweetiePaidRerollIfNeeded");
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof String text) {
            return Boolean.parseBoolean(text.trim());
        }
        return false;
    }
}
