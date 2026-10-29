package com.ariaplume.es.boss.mainquest;

import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class BossMainQuestRegistry {

    private final Map<String, BossMainQuestHandler> handlersByMainQuestType = new HashMap<>();

    public BossMainQuestRegistry(List<BossMainQuestHandler> handlers) {
        for (BossMainQuestHandler handler : handlers) {
            handlersByMainQuestType.put(normalize(handler.mainQuestType()), handler);
        }
    }

    public BossMainQuestRule resolveRule(String mainQuestType,
                                         BossMainQuestContext context,
                                         BossMainQuestRule defaultRule) {
        String normalizedType = normalize(mainQuestType);
        if (normalizedType.isEmpty()) {
            return defaultRule;
        }

        BossMainQuestHandler handler = handlersByMainQuestType.get(normalizedType);
        if (handler == null) {
            context.addLog("boss main quest not implemented yet: " + normalizedType + ", using default rule");
            return defaultRule;
        }
        return handler.resolveRule(context, defaultRule);
    }

    private String normalize(String text) {
        return text == null ? "" : text.trim().toUpperCase(Locale.ROOT);
    }
}
