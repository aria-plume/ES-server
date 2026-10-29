package com.ariaplume.es.game.turn.action;

import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.turn.AdvanceTurnResult;
import com.ariaplume.es.game.turn.GameTurnService;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Service
public class EndTurnGameActionHandler implements GameActionHandler {

    private static final String ACTION_COMPLETED_MESSAGE = "action completed";

    private final GameActionSupport gameActionSupport;
    private final GameTurnService gameTurnService;
    private final QuestTriggerService questTriggerService;
    private final GameSettlementService gameSettlementService;

    public EndTurnGameActionHandler(GameActionSupport gameActionSupport,
                                    GameTurnService gameTurnService,
                                    QuestTriggerService questTriggerService,
                                    GameSettlementService gameSettlementService) {
        this.gameActionSupport = gameActionSupport;
        this.gameTurnService = gameTurnService;
        this.questTriggerService = questTriggerService;
        this.gameSettlementService = gameSettlementService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(GameConstants.ACTION_TYPE_END_TURN);
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer currentPlayer = context.getGamePlayer();

        List<String> logs = new ArrayList<>();
        QuestTriggerResult questTriggerResult = questTriggerService.triggerQuests(
                gameId,
                currentPlayer,
                QuestTriggerTypes.STAY_END_TURN,
                currentPlayer.getCoins(),
                currentPlayer.getPrestige(),
                currentPlayer.getCurrentSocialPoints(),
                request.getStateVersion()
        );
        logs.addAll(questTriggerResult.getLogs());

        AdvanceTurnResult advanceTurnResult = gameTurnService.advanceTurn(
                gameSession,
                currentPlayer,
                request.getStateVersion(),
                logs
        );
        Long actionLogStateVersion = advanceTurnResult.getFirstStateVersion();
        Long newStateVersion = advanceTurnResult.getFinalStateVersion();
        gameActionSupport.insertActionLog(
                gameId,
                actionLogStateVersion,
                currentPlayer.getId(),
                GameConstants.ACTION_TYPE_END_TURN,
                ACTION_COMPLETED_MESSAGE
        );
        logs.add(0, ACTION_COMPLETED_MESSAGE);
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                currentPlayer,
                questTriggerResult.getPrestigeAfter(),
                newStateVersion
        );
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        GamePlayer nextPlayer = advanceTurnResult.getNextPlayer();
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_END_TURN,
                GameConstants.RESULT_TYPE_END_TURN,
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
                gameActionSupport.buildAvailableActions(gameId, nextPlayer.getId(), nextPlayer.getUserId())
        );
    }
}
