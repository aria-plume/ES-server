package com.ariaplume.es.item.turnstart;

import java.util.Locale;

public enum TurnStartEffectDecision {
    EXECUTE,
    SKIP;

    public static TurnStartEffectDecision from(String value) {
        if (value == null || value.isBlank()) {
            return EXECUTE;
        }
        return TurnStartEffectDecision.valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}
