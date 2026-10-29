package com.ariaplume.es.item.effect.special;

public interface ItemSpecialEffectHandler {

    String effectId();

    boolean supports(ItemSpecialEffectTrigger trigger);

    void execute(ItemSpecialEffectContext context);
}
