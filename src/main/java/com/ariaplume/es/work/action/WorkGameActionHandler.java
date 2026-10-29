package com.ariaplume.es.work.action;

import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.work.service.WorkActionService;
import com.ariaplume.es.work.service.result.WorkActionResult;
import com.ariaplume.es.work.vo.WorkResultVO;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.map.entity.MapCell;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Service
public class WorkGameActionHandler implements GameActionHandler {

    private final GameActionSupport gameActionSupport;
    private final WorkActionService workActionService;
    private final QuestTriggerService questTriggerService;
    private final GameSettlementService gameSettlementService;
    private final StructuredGameEventService structuredEventService;

    public WorkGameActionHandler(GameActionSupport gameActionSupport,
                                 WorkActionService workActionService,
                                 QuestTriggerService questTriggerService,
                                 GameSettlementService gameSettlementService,
                                 StructuredGameEventService structuredEventService) {
        this.gameActionSupport = gameActionSupport;
        this.workActionService = workActionService;
        this.questTriggerService = questTriggerService;
        this.gameSettlementService = gameSettlementService;
        this.structuredEventService = structuredEventService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(GameConstants.ACTION_TYPE_WORK);
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        WorkActionResult workResult = workActionService.work(gameId, gamePlayer, newStateVersion, request.getPayload());
        WorkResultVO work = workResult.getWork();
        String resultType = workResult.getResultType();
        int coinsAfter = workResult.getCoinsAfter();
        int prestigeAfter = workResult.getPrestigeAfter();
        int remainingSocial = workResult.getRemainingSocial();
        String message = workResult.getMessage();

        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_WORK,
                message
        );
        QuestTriggerResult questTriggerResult = workResult.isSuccess()
                ? questTriggerService.triggerQuests(
                gameId,
                gamePlayer,
                QuestTriggerTypes.WORK,
                coinsAfter,
                prestigeAfter,
                remainingSocial,
                newStateVersion
        )
                : new QuestTriggerResult(
                coinsAfter,
                prestigeAfter,
                Collections.emptyList(),
                Collections.emptyList()
        );
        prestigeAfter = questTriggerResult.getPrestigeAfter();
        MapCell currentCell = gameActionSupport.requireCurrentCell(gamePlayer);
        StructuredGameEventService.PublishResult eventResult = structuredEventService.publish(
                context.getGameSession(), gamePlayer,
                new StructuredGameEventService.EventDraft(
                        request.getRequestId(), request.getActionType(), GameEventTypes.WORK_RESOLVED,
                        "PLAYER", 1, "CELL", currentCell.getId(), currentCell.getInteractionTags(),
                        currentCell.getCellName(), "WORK", null, null,
                        workResult.isSuccess() ? "SUCCESS" : "FAILURE", "COINS",
                        workResult.getWork() == null ? null : workResult.getWork().getRewardCoins(),
                        null, newStateVersion
                ));
        QuestTriggerResult eventQuestResult = eventResult.questResult();
        List<com.ariaplume.es.quest.vo.QuestUpdateVO> combinedUpdates = new ArrayList<>(questTriggerResult.getQuestUpdates());
        combinedUpdates.addAll(eventQuestResult.getQuestUpdates());
        List<String> combinedQuestLogs = new ArrayList<>(questTriggerResult.getLogs());
        combinedQuestLogs.addAll(eventQuestResult.getLogs());
        if (!eventQuestResult.getQuestUpdates().isEmpty()) {
            coinsAfter = eventQuestResult.getCoinsAfter();
            prestigeAfter = eventQuestResult.getPrestigeAfter();
        }
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayer,
                prestigeAfter,
                newStateVersion
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        List<String> logs = new ArrayList<>();
        logs.add(message);
        logs.addAll(combinedQuestLogs);
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_WORK,
                resultType,
                null,
                work,
                null,
                null,
                null,
                null,
                null,
                null,
                combinedUpdates,
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }
}
