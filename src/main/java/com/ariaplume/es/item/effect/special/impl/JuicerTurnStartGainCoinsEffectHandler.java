package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import org.springframework.stereotype.Component;

@Component
public class JuicerTurnStartGainCoinsEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "JUICER_TURN_START_GAIN_COINS_2";

    private final GamePlayerMapper gamePlayerMapper;

    public JuicerTurnStartGainCoinsEffectHandler(GamePlayerMapper gamePlayerMapper) {
        this.gamePlayerMapper = gamePlayerMapper;
    }

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public boolean supports(ItemSpecialEffectTrigger trigger) {
        return ItemSpecialEffectTrigger.ON_TURN_START.equals(trigger);
    }

    @Override
    public void execute(ItemSpecialEffectContext context) {
        int coinsAfter = safeInt(context.getGamePlayer().getCoins()) + 2;
        gamePlayerMapper.updateCoins(context.getGamePlayer().getId(), coinsAfter);
        context.getGamePlayer().setCoins(coinsAfter);
        context.addMessage("Juicer effect: player " + context.getGamePlayer().getId() + " gains 2 coins");
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
