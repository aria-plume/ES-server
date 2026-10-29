package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import com.ariaplume.es.item.effect.target.ItemEffectTarget;
import com.ariaplume.es.item.effect.target.ItemEffectTargetResolver;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import org.springframework.stereotype.Component;

@Component
public class RopeRangeDisablePartnerEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "ROPE_RANGE_DISABLE_PARTNER_1_ROUND";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String PAYLOAD_TARGET_PLAYER_ID = "targetPlayerId";
    private static final int MAX_RANGE = 2;

    private final ItemEffectTargetResolver itemEffectTargetResolver;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final PlayerPartnerMapper playerPartnerMapper;

    public RopeRangeDisablePartnerEffectHandler(ItemEffectTargetResolver itemEffectTargetResolver,
                                                PlayerEffectStateMapper playerEffectStateMapper,
                                                PlayerPartnerMapper playerPartnerMapper) {
        this.itemEffectTargetResolver = itemEffectTargetResolver;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.playerPartnerMapper = playerPartnerMapper;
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
        if (playerPartnerMapper.countActiveByGameAndPlayer(
                context.getGameSession().getId(),
                target.getTargetPlayer().getId()
        ) <= 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player has no active partner");
        }

        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(context.getGameSession().getId());
        effectState.setSourcePlayerId(context.getGamePlayer().getId());
        effectState.setTargetPlayerId(target.getTargetPlayer().getId());
        effectState.setSourceItemId(context.getItemConfig().getId());
        effectState.setSpecialEffectId(EFFECT_ID);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(context.getGameSession().getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(context.getGameSession().getCurrentTurnSeq()));
        effectState.setExpireRound(context.getGameSession().getCurrentRound() + 1);
        playerEffectStateMapper.insert(effectState);

        context.addMessage("Rope effect: target player "
                + target.getTargetPlayer().getId()
                + "'s partners are disabled for 1 round");
    }

    private Long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }
}
