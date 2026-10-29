package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import com.ariaplume.es.item.effect.target.ItemEffectTarget;
import com.ariaplume.es.item.effect.target.ItemEffectTargetResolver;
import com.ariaplume.es.quest.entity.PlayerQuest;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class PaperPenSameCellStealQuestEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "PAPER_PEN_SAME_CELL_STEAL_NORMAL_QUEST";
    private static final String PAYLOAD_TARGET_PLAYER_ID = "targetPlayerId";
    private static final String PAYLOAD_TARGET_QUEST_ID = "targetQuestId";
    private static final int SAME_CELL_RANGE = 0;

    private final ItemEffectTargetResolver itemEffectTargetResolver;
    private final PlayerQuestMapper playerQuestMapper;

    public PaperPenSameCellStealQuestEffectHandler(ItemEffectTargetResolver itemEffectTargetResolver,
                                                   PlayerQuestMapper playerQuestMapper) {
        this.itemEffectTargetResolver = itemEffectTargetResolver;
        this.playerQuestMapper = playerQuestMapper;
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
                SAME_CELL_RANGE,
                false
        );
        Long targetQuestId = resolveOptionalLong(context.getPayload(), PAYLOAD_TARGET_QUEST_ID);

        PlayerQuestDetail stolenQuest = playerQuestMapper.selectStealableInProgressQuest(
                context.getGameSession().getId(),
                target.getTargetPlayer().getId(),
                targetQuestId
        );
        if (stolenQuest == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player has no stealable in-progress quest");
        }

        PlayerQuest existingQuest = playerQuestMapper.selectByGamePlayerAndQuest(
                context.getGameSession().getId(),
                context.getGamePlayer().getId(),
                stolenQuest.getQuestId()
        );
        if (existingQuest != null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "you already have this quest");
        }

        playerQuestMapper.updatePlayerId(stolenQuest.getPlayerQuestId(), context.getGamePlayer().getId());
        context.addMessage("Paper pen effect: stole quest " + stolenQuest.getQuestName()
                + " from player " + target.getTargetPlayer().getId());
    }

    private Long resolveOptionalLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key) || payload.get(key) == null) {
            return null;
        }

        Object rawValue = payload.get(key);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException exception) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
            }
        }

        throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
    }
}
