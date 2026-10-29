package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import com.ariaplume.es.item.effect.target.ItemEffectTarget;
import com.ariaplume.es.item.effect.target.ItemEffectTargetResolver;
import org.springframework.stereotype.Component;

@Component
public class ApplePieRangeSkipNextTurnEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "APPLE_PIE_RANGE_SKIP_NEXT_TURN";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String PAYLOAD_TARGET_PLAYER_ID = "targetPlayerId";
    private static final int MAX_RANGE = 2;

    private final ItemEffectTargetResolver itemEffectTargetResolver;
    private final PlayerEffectStateMapper playerEffectStateMapper;

    public ApplePieRangeSkipNextTurnEffectHandler(ItemEffectTargetResolver itemEffectTargetResolver,
                                                  PlayerEffectStateMapper playerEffectStateMapper) {
        this.itemEffectTargetResolver = itemEffectTargetResolver;
        this.playerEffectStateMapper = playerEffectStateMapper;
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
        ItemEffectTarget target = itemEffectTargetResolver.requireTargetPlayerInRange(
                context,
                PAYLOAD_TARGET_PLAYER_ID,
                MAX_RANGE,
                false
        );

        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(context.getGameSession().getId());
        effectState.setSourcePlayerId(context.getGamePlayer().getId());
        effectState.setTargetPlayerId(target.getTargetPlayer().getId());
        effectState.setSourceItemId(context.getItemConfig().getId());
        effectState.setSpecialEffectId(EFFECT_ID);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(context.getGameSession().getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(context.getGameSession().getCurrentTurnSeq()));
        effectState.setExpireRound(context.getGameSession().getCurrentRound() + 2);
        effectState.setRemainingTriggerCount(1);
        playerEffectStateMapper.insert(effectState);

        context.addMessage("Apple pie effect: target player "
                + target.getTargetPlayer().getId()
                + " will skip their next turn");
    }

    private Long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }
}
