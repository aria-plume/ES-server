package com.ariaplume.es.partner.action;

import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.partner.service.PartnerActiveSkillService;
import com.ariaplume.es.partner.service.result.PartnerSkillActionResult;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Set;

@Service
public class PartnerSkillGameActionHandler implements GameActionHandler {

    private final GameActionSupport gameActionSupport;
    private final PartnerActiveSkillService partnerActiveSkillService;

    public PartnerSkillGameActionHandler(GameActionSupport gameActionSupport,
                                         PartnerActiveSkillService partnerActiveSkillService) {
        this.gameActionSupport = gameActionSupport;
        this.partnerActiveSkillService = partnerActiveSkillService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(GameConstants.ACTION_TYPE_USE_PARTNER_SKILL);
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        PartnerSkillActionResult skillResult = partnerActiveSkillService.useSkill(
                gameSession,
                gamePlayer,
                newStateVersion,
                request.getPayload()
        );
        String message = skillResult.getLogs().isEmpty()
                ? "partner skill used"
                : skillResult.getLogs().get(0);
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_USE_PARTNER_SKILL,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_USE_PARTNER_SKILL,
                GameConstants.RESULT_TYPE_USE_PARTNER_SKILL,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                skillResult.getQuestUpdates(),
                Collections.emptyList(),
                skillResult.getLogs(),
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }
}
