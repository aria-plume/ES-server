package com.ariaplume.es.character.action;

import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.game.action.AvailableActionContext;
import com.ariaplume.es.game.action.AvailableActionProvider;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.vo.AvailableActionVO;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CharacterSkillAvailableActionProvider implements AvailableActionProvider {

    private final CharacterSkillService characterSkillService;

    public CharacterSkillAvailableActionProvider(CharacterSkillService characterSkillService) {
        this.characterSkillService = characterSkillService;
    }

    @Override
    public List<AvailableActionVO> getAvailableActions(AvailableActionContext context) {
        boolean hasAvailableSkill = context.isRunning()
                && context.isCurrentPlayer()
                && characterSkillService.hasAvailableSkill(context.getGameSession(), context.getGamePlayer());
        return List.of(new AvailableActionVO(
                GameConstants.ACTION_TYPE_USE_CHARACTER_SKILL,
                hasAvailableSkill,
                resolveUnavailableReason(context, hasAvailableSkill)
        ));
    }

    private String resolveUnavailableReason(AvailableActionContext context, boolean hasAvailableSkill) {
        if (!context.isRunning()) {
            return "game is not running";
        }
        if (!context.isCurrentPlayer()) {
            return "not current turn";
        }
        if (!hasAvailableSkill) {
            return "no available character skill";
        }
        return null;
    }
}
