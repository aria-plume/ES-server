package com.ariaplume.es.investigation.action;

import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.investigation.service.InvestigationActionService;
import com.ariaplume.es.investigation.service.result.InvestigationActionResult;
import com.ariaplume.es.investigation.vo.InvestigationResultVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Service
public class InvestigationGameActionHandler implements GameActionHandler {

    private final GameActionSupport gameActionSupport;
    private final InvestigationActionService investigationActionService;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameSettlementService gameSettlementService;

    public InvestigationGameActionHandler(GameActionSupport gameActionSupport,
                                          InvestigationActionService investigationActionService,
                                          GamePlayerMapper gamePlayerMapper,
                                          GameSettlementService gameSettlementService) {
        this.gameActionSupport = gameActionSupport;
        this.investigationActionService = investigationActionService;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameSettlementService = gameSettlementService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(
                GameConstants.ACTION_TYPE_INVESTIGATE,
                GameConstants.ACTION_TYPE_RESOLVE_INVESTIGATION_CARD
        );
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        if (GameConstants.ACTION_TYPE_RESOLVE_INVESTIGATION_CARD.equals(request.getActionType())) {
            return resolvePendingCard(gameId, request, authorizationHeader);
        }
        return investigate(gameId, request, authorizationHeader);
    }

    private GameActionResponse investigate(Long gameId,
                                           GameActionRequest request,
                                           String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(
                gameId,
                request,
                authorizationHeader
        );
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        InvestigationActionResult actionResult = investigationActionService.investigate(
                gameId,
                gameSession.getMapConfigId(),
                gamePlayer,
                newStateVersion,
                request.getPayload()
        );
        InvestigationResultVO investigation = actionResult.getInvestigation();
        String message = actionResult.getMessage();
        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                latestPlayer == null ? gamePlayer : latestPlayer,
                latestPlayer == null ? gamePlayer.getPrestige() : latestPlayer.getPrestige(),
                newStateVersion
        );
        if (finishMessage != null) {
            message = message + "; " + finishMessage;
        }
        List<String> logs = new ArrayList<>();
        logs.add(message);
        logs.addAll(actionResult.getLogs());
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_INVESTIGATE,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_INVESTIGATE,
                actionResult.getResultType(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                investigation,
                actionResult.getQuestUpdates(),
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private GameActionResponse resolvePendingCard(Long gameId,
                                                  GameActionRequest request,
                                                  String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(
                gameId,
                request,
                authorizationHeader
        );
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        InvestigationActionResult actionResult = investigationActionService.resolvePendingCard(
                gameSession,
                gamePlayer,
                request.getPayload()
        );
        InvestigationResultVO investigation = actionResult.getInvestigation();
        String message = actionResult.getMessage();
        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                latestPlayer == null ? gamePlayer : latestPlayer,
                latestPlayer == null ? gamePlayer.getPrestige() : latestPlayer.getPrestige(),
                newStateVersion
        );
        if (finishMessage != null) {
            message = message + "; " + finishMessage;
        }
        List<String> logs = new ArrayList<>();
        logs.add(message);
        logs.addAll(actionResult.getLogs());
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_RESOLVE_INVESTIGATION_CARD,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_RESOLVE_INVESTIGATION_CARD,
                actionResult.getResultType(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                investigation,
                actionResult.getQuestUpdates(),
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }
}
