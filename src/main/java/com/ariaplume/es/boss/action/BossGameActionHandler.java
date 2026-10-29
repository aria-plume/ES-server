package com.ariaplume.es.boss.action;

import com.ariaplume.es.boss.service.BossRuntimeService;
import com.ariaplume.es.boss.service.result.BossProgressActionResult;
import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Set;

@Service
public class BossGameActionHandler implements GameActionHandler {

    private final GameActionSupport gameActionSupport;
    private final BossRuntimeService bossRuntimeService;
    private final GameSettlementService gameSettlementService;

    public BossGameActionHandler(GameActionSupport gameActionSupport,
                                 BossRuntimeService bossRuntimeService,
                                 GameSettlementService gameSettlementService) {
        this.gameActionSupport = gameActionSupport;
        this.bossRuntimeService = bossRuntimeService;
        this.gameSettlementService = gameSettlementService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(GameConstants.ACTION_TYPE_SUBMIT_BOSS_PROGRESS);
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(
                gameId,
                request,
                authorizationHeader
        );
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        BossProgressActionResult actionResult = bossRuntimeService.submitBossProgress(
                gameSession,
                gamePlayer,
                newStateVersion,
                request.getPayload()
        );
        String message = actionResult.getMessage();
        String finishMessage = null;
        if (GameConstants.RESULT_TYPE_BOSS_DEFEATED.equals(actionResult.getResultType())) {
            finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                    gameId,
                    gamePlayer,
                    actionResult.getPrestigeAfter(),
                    newStateVersion
            );
        }
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_SUBMIT_BOSS_PROGRESS,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        java.util.List<String> logs = new java.util.ArrayList<>();
        logs.add(message);
        if (actionResult.getLogs() != null) {
            logs.addAll(actionResult.getLogs());
        }
        if (finishMessage != null) {
            logs.add(finishMessage);
        }
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_SUBMIT_BOSS_PROGRESS,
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
                null,
                actionResult.getBossProgress(),
                Collections.emptyList(),
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }
}
