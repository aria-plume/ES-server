package com.ariaplume.es.boss.effect;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class BossEffectRegistry {

    private final Map<String, List<BossEffectHandler>> handlersByEffectId = new HashMap<>();

    public BossEffectRegistry(List<BossEffectHandler> handlers) {
        for (BossEffectHandler handler : handlers) {
            handlersByEffectId.computeIfAbsent(normalize(handler.effectId()), key -> new ArrayList<>()).add(handler);
        }
    }

    public boolean execute(String effectId, BossEffectTrigger trigger, BossEffectContext context) {
        String normalizedEffectId = normalize(effectId);
        if (normalizedEffectId.isEmpty()) {
            return false;
        }

        List<BossEffectHandler> handlers = handlersByEffectId.get(normalizedEffectId);
        if (handlers == null || handlers.isEmpty()) {
            context.addLog("反派效果暂未实现：" + normalizedEffectId);
            return false;
        }

        boolean executed = false;
        for (BossEffectHandler handler : handlers) {
            if (handler.supports(trigger)) {
                handler.execute(context);
                executed = true;
            }
        }
        if (!executed) {
            context.addLog("反派效果没有适用于当前触发时机的处理器：" + normalizedEffectId);
        }
        return executed;
    }

    private String normalize(String text) {
        return text == null ? "" : text.trim().toUpperCase(Locale.ROOT);
    }
}
