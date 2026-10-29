package com.ariaplume.es.item.effect.special;

import com.ariaplume.es.shop.entity.ItemConfig;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ItemSpecialEffectRegistry {

    private final Map<String, List<ItemSpecialEffectHandler>> handlersByEffectId = new HashMap<>();

    public ItemSpecialEffectRegistry(List<ItemSpecialEffectHandler> handlers) {
        for (ItemSpecialEffectHandler handler : handlers) {
            handlersByEffectId.computeIfAbsent(normalize(handler.effectId()), key -> new ArrayList<>()).add(handler);
        }
    }

    public boolean execute(ItemSpecialEffectTrigger trigger, ItemSpecialEffectContext context) {
        String effectId = resolveEffectId(context.getItemConfig());
        if (effectId.isEmpty()) {
            return false;
        }

        List<ItemSpecialEffectHandler> handlers = handlersByEffectId.get(effectId);
        if (handlers == null || handlers.isEmpty()) {
            return false;
        }

        boolean executed = false;
        for (ItemSpecialEffectHandler handler : handlers) {
            if (handler.supports(trigger)) {
                handler.execute(context);
                executed = true;
            }
        }
        return executed;
    }

    private String resolveEffectId(ItemConfig itemConfig) {
        if (itemConfig == null) {
            return "";
        }
        return normalize(itemConfig.getSpecialEffectId());
    }

    private String normalize(String text) {
        return text == null ? "" : text.trim().toUpperCase(Locale.ROOT);
    }
}
