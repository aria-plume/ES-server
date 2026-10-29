package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.GameMapEffectState;
import com.ariaplume.es.effect.mapper.GameMapEffectStateMapper;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import com.ariaplume.es.item.effect.target.ItemEffectTarget;
import com.ariaplume.es.item.effect.target.ItemEffectTargetResolver;
import org.springframework.stereotype.Component;

@Component
public class ThundercloudPlaceCheckDifficultyMarkerEffectHandler implements ItemSpecialEffectHandler {

    public static final String EFFECT_ID = "THUNDERCLOUD_PLACE_CHECK_DIFFICULTY_MARKER";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String PAYLOAD_TARGET_CELL_ID = "targetCellId";
    private static final int PLACE_RANGE = 2;
    private static final int EFFECT_RANGE = 1;
    private static final int DIFFICULTY_MODIFIER = 2;

    private final ItemEffectTargetResolver itemEffectTargetResolver;
    private final GameMapEffectStateMapper gameMapEffectStateMapper;

    public ThundercloudPlaceCheckDifficultyMarkerEffectHandler(ItemEffectTargetResolver itemEffectTargetResolver,
                                                               GameMapEffectStateMapper gameMapEffectStateMapper) {
        this.itemEffectTargetResolver = itemEffectTargetResolver;
        this.gameMapEffectStateMapper = gameMapEffectStateMapper;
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
        Long targetCellId = resolveTargetCellId(context);
        ItemEffectTarget target = itemEffectTargetResolver.requireTargetCellInRange(
                context.getGameSession(),
                context.getGamePlayer(),
                targetCellId,
                PLACE_RANGE
        );

        GameMapEffectState effectState = new GameMapEffectState();
        effectState.setGameId(context.getGameSession().getId());
        effectState.setMapId(context.getGameSession().getMapConfigId());
        effectState.setSourcePlayerId(context.getGamePlayer().getId());
        effectState.setSourceItemId(context.getItemConfig().getId());
        effectState.setTargetCellId(target.getTargetCellId());
        effectState.setSpecialEffectId(EFFECT_ID);
        effectState.setRangeDistance(EFFECT_RANGE);
        effectState.setDifficultyModifier(DIFFICULTY_MODIFIER);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(context.getGameSession().getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(context.getGameSession().getCurrentTurnSeq()));
        gameMapEffectStateMapper.insert(effectState);

        context.addMessage("Thundercloud effect: placed marker on cell "
                + target.getTargetCellId()
                + ", checks within range 1 are difficulty +2 until a 1 or 6 is rolled");
    }

    private Long resolveTargetCellId(ItemSpecialEffectContext context) {
        if (context.getPayload() == null || !context.getPayload().containsKey(PAYLOAD_TARGET_CELL_ID)) {
            return context.getGamePlayer().getCurrentCellId();
        }

        Object rawValue = context.getPayload().get(PAYLOAD_TARGET_CELL_ID);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException exception) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "targetCellId must be a number");
            }
        }
        return context.getGamePlayer().getCurrentCellId();
    }

    private Long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }
}
