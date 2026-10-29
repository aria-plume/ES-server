package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import com.ariaplume.es.shop.mapper.ItemEffectStateMapper;
import org.springframework.stereotype.Component;

@Component
public class MicFreeShopRefreshEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "MIC_FREE_SHOP_REFRESH_2";

    private final ItemEffectStateMapper itemEffectStateMapper;

    public MicFreeShopRefreshEffectHandler(ItemEffectStateMapper itemEffectStateMapper) {
        this.itemEffectStateMapper = itemEffectStateMapper;
    }

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public boolean supports(ItemSpecialEffectTrigger trigger) {
        return ItemSpecialEffectTrigger.ON_PLAY.equals(trigger);
    }

    @Override
    public void execute(ItemSpecialEffectContext context) {
        itemEffectStateMapper.addShopRefreshCredits(
                context.getGamePlayer().getGameId(),
                context.getGamePlayer().getId(),
                2
        );
        context.addMessage("Special effect: gain 2 free shop refreshes");
    }
}
