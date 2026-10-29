package com.ariaplume.es.steal.action;

import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.turn.AdvanceTurnResult;
import com.ariaplume.es.game.turn.GameTurnService;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.steal.service.StealActionService;
import com.ariaplume.es.steal.service.result.StealActionResult;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Service
public class StealGameActionHandler implements GameActionHandler {

    private final GameActionSupport gameActionSupport;
    private final StealActionService stealActionService;
    private final GameTurnService gameTurnService;
    private final QuestTriggerService questTriggerService;
    private final GameSettlementService gameSettlementService;
    private final GamePlayerMapper gamePlayerMapper;

    public StealGameActionHandler(GameActionSupport gameActionSupport,
                                  StealActionService stealActionService,
                                  GameTurnService gameTurnService,
                                  QuestTriggerService questTriggerService,
                                  GameSettlementService gameSettlementService,
                                  GamePlayerMapper gamePlayerMapper) {
        this.gameActionSupport = gameActionSupport;
        this.stealActionService = stealActionService;
        this.gameTurnService = gameTurnService;
        this.questTriggerService = questTriggerService;
        this.gameSettlementService = gameSettlementService;
        this.gamePlayerMapper = gamePlayerMapper;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(GameConstants.ACTION_TYPE_STEAL);
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long actionStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        StealActionResult stealResult = stealActionService.steal(
                gameSession,
                gamePlayer,
                actionStateVersion,
                request.getPayload()
        );

        List<String> logs = new ArrayList<>(stealResult.getLogs());
        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        GamePlayer questPlayer = latestPlayer == null ? gamePlayer : latestPlayer;
        QuestTriggerResult questTriggerResult = questTriggerService.triggerQuests(
                gameId,
                questPlayer,
                QuestTriggerTypes.STEAL_ATTEMPT,
                questPlayer.getCoins(),
                questPlayer.getPrestige(),
                questPlayer.getCurrentSocialPoints(),
                actionStateVersion
        );
        logs.addAll(questTriggerResult.getLogs());
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                questPlayer,
                questTriggerResult.getPrestigeAfter(),
                actionStateVersion
        );
        if (finishMessage != null) {
            logs.add(finishMessage);
        }
        Long finalStateVersion = actionStateVersion;
        if (finishMessage == null && !stealResult.isSuccess() && stealResult.getPenaltyTurns() > 0) {
            GameSession latestSession = gameActionSupport.getExistingGameSession(gameId);
            AdvanceTurnResult advanceTurnResult = gameTurnService.advanceTurn(
                    latestSession,
                    gamePlayer,
                    actionStateVersion,
                    logs
            );
            finalStateVersion = advanceTurnResult.getFinalStateVersion();
        }

        gameActionSupport.insertActionLog(
                gameId,
                actionStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_STEAL,
                stealResult.isSuccess() ? "steal success" : "steal failed"
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                finalStateVersion,
                GameConstants.ACTION_TYPE_STEAL,
                stealResult.getResultType(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                questTriggerResult.getQuestUpdates(),
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }
}
