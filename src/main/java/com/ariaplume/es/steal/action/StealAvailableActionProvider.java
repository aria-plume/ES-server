package com.ariaplume.es.steal.action;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.game.action.AvailableActionContext;
import com.ariaplume.es.game.action.AvailableActionProvider;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.vo.AvailableActionVO;
import com.ariaplume.es.item.effect.check.ItemCheckModifierResult;
import com.ariaplume.es.item.effect.check.ItemCheckModifierService;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
public class StealAvailableActionProvider implements AvailableActionProvider {

    private final CharacterConfigMapper characterConfigMapper;
    private final ItemCheckModifierService itemCheckModifierService;

    public StealAvailableActionProvider(CharacterConfigMapper characterConfigMapper,
                                        ItemCheckModifierService itemCheckModifierService) {
        this.characterConfigMapper = characterConfigMapper;
        this.itemCheckModifierService = itemCheckModifierService;
    }

    @Override
    public List<AvailableActionVO> getAvailableActions(AvailableActionContext context) {
        boolean available = context.isRunning()
                && context.isCurrentPlayer()
                && hasUnlockedMind(context)
                && hasFullSocial(context);
        return Collections.singletonList(new AvailableActionVO(
                GameConstants.ACTION_TYPE_STEAL,
                available,
                available ? null : resolveUnavailableReason(context)
        ));
    }

    private String resolveUnavailableReason(AvailableActionContext context) {
        if (!context.isRunning()) {
            return "game is not running";
        }
        if (!context.isCurrentPlayer()) {
            return "not current turn";
        }
        if (!hasUnlockedMind(context)) {
            return "team mind must be lower than 2";
        }
        if (!hasFullSocial(context)) {
            return "social points must be full";
        }
        return null;
    }

    private boolean hasUnlockedMind(AvailableActionContext context) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(
                context.getGamePlayer().getInitialCharacterId()
        );
        if (characterConfig == null) {
            return false;
        }
        int baseMind = characterConfig.getAttrMind() == null ? 0 : characterConfig.getAttrMind();
        ItemCheckModifierResult modifiers = itemCheckModifierService.resolveModifiers(new GameCheckCommand(
                context.getGameSession().getId(),
                context.getGamePlayer().getId(),
                context.getGamePlayer().getInitialCharacterId(),
                context.getGamePlayer().getCurrentCellId(),
                context.getGameSession().getStateVersion(),
                "ATTRIBUTE_TOTAL",
                "MIND",
                0,
                0
        ), characterConfig);
        return baseMind + modifiers.getAttributeModifier() < 2;
    }

    private boolean hasFullSocial(AvailableActionContext context) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(
                context.getGamePlayer().getInitialCharacterId()
        );
        if (characterConfig == null) {
            return false;
        }
        int maxSocial = characterConfig.getAttrSocial() == null ? 0 : characterConfig.getAttrSocial();
        return context.getGamePlayer().getCurrentSocialPoints() != null
                && context.getGamePlayer().getCurrentSocialPoints() >= maxSocial;
    }
}
