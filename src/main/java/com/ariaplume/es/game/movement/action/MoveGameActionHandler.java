package com.ariaplume.es.game.movement.action;

import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.movement.GameMovementService;
import com.ariaplume.es.game.movement.result.GameMovementResult;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.history.service.GameHistoryService;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.boss.service.DiscordHarmonySourceService;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class MoveGameActionHandler implements GameActionHandler {

    private static final String ACTION_COMPLETED_MESSAGE = "action completed";

    private final GameActionSupport gameActionSupport;
    private final GameMovementService gameMovementService;
    private final QuestTriggerService questTriggerService;
    private final GameSettlementService gameSettlementService;
    private final MapCellMapper mapCellMapper;
    private final GameHistoryService gameHistoryService;
    private final DiscordHarmonySourceService discordHarmonySourceService;
    private final CharacterSkillService characterSkillService;
    private final StructuredGameEventService structuredEventService;

    public MoveGameActionHandler(GameActionSupport gameActionSupport,
                                 GameMovementService gameMovementService,
                                 QuestTriggerService questTriggerService,
                                 GameSettlementService gameSettlementService,
                                 MapCellMapper mapCellMapper,
                                 GameHistoryService gameHistoryService,
                                 DiscordHarmonySourceService discordHarmonySourceService,
                                 CharacterSkillService characterSkillService,
                                 StructuredGameEventService structuredEventService) {
        this.gameActionSupport = gameActionSupport;
        this.gameMovementService = gameMovementService;
        this.questTriggerService = questTriggerService;
        this.gameSettlementService = gameSettlementService;
        this.mapCellMapper = mapCellMapper;
        this.gameHistoryService = gameHistoryService;
        this.discordHarmonySourceService = discordHarmonySourceService;
        this.characterSkillService = characterSkillService;
        this.structuredEventService = structuredEventService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(GameConstants.ACTION_TYPE_MOVE_ONE_STEP);
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long targetCellId = gameActionSupport.resolveRequiredLong(request.getPayload(), "targetCellId");
        GameMovementResult movementResult = gameMovementService.moveOneStep(
                gameSession,
                gamePlayer,
                request.getStateVersion(),
                targetCellId
        );
        Long newStateVersion = movementResult.getNewStateVersion();
        MapCell targetCell = mapCellMapper.selectById(movementResult.getTargetCellId());
        gamePlayer.setCurrentCellId(movementResult.getTargetCellId());
        structuredEventService.publish(gameSession, gamePlayer, new StructuredGameEventService.EventDraft(
                request.getRequestId(), request.getActionType(), GameEventTypes.SPEED_SPENT, "PLAYER", 1,
                "PLAYER", gamePlayer.getId(), null, null, null, null, null,
                "SUCCESS", "SPEED", -1, null, newStateVersion
        ));
        structuredEventService.publish(gameSession, gamePlayer, new StructuredGameEventService.EventDraft(
                request.getRequestId(), request.getActionType(), GameEventTypes.ARRIVE_CELL, "PLAYER", 2,
                GameEventTypes.TARGET_TYPE_CELL, targetCell == null ? null : targetCell.getId(),
                targetCell == null ? null : targetCell.getInteractionTags(),
                targetCell == null ? null : targetCell.getCellName(), null, null, null,
                "SUCCESS", "POSITION", null, null, newStateVersion
        ));

        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_MOVE_ONE_STEP,
                ACTION_COMPLETED_MESSAGE
        );

        List<String> logs = new ArrayList<>();
        logs.add(ACTION_COMPLETED_MESSAGE);
        discordHarmonySourceService.claimHarmonySourceIfPresent(
                gameSession,
                gamePlayer,
                movementResult.getTargetCellId(),
                logs
        );
        characterSkillService.applyAfterMoveArrival(gameSession, gamePlayer, targetCell, logs);

        int coinsAfterMove = gamePlayer.getCoins() == null ? 0 : gamePlayer.getCoins();
        int prestigeAfterMove = gamePlayer.getPrestige() == null ? 0 : gamePlayer.getPrestige();
        int socialAfterMove = gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints();
        QuestTriggerResult moveQuestTriggerResult = questTriggerService.triggerQuests(
                gameId,
                gamePlayer,
                QuestTriggerTypes.MOVE_ONE_STEP,
                coinsAfterMove,
                prestigeAfterMove,
                socialAfterMove,
                newStateVersion
        );
        gamePlayer.setCoins(moveQuestTriggerResult.getCoinsAfter());
        gamePlayer.setPrestige(moveQuestTriggerResult.getPrestigeAfter());

        QuestTriggerResult arrivalQuestTriggerResult = questTriggerService.triggerArrivalQuestPoint(
                gameSession,
                gamePlayer,
                movementResult.getTargetCellId(),
                newStateVersion
        );
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayer,
                arrivalQuestTriggerResult.getPrestigeAfter(),
                newStateVersion
        );
        logs.addAll(moveQuestTriggerResult.getLogs());
        logs.addAll(arrivalQuestTriggerResult.getLogs());
        if (finishMessage != null) {
            logs.add(finishMessage);
        }
        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);

        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_MOVE_ONE_STEP,
                GameConstants.RESULT_TYPE_NORMAL_MOVE,
                movementResult.getMovement(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                combinedQuestUpdates(moveQuestTriggerResult, arrivalQuestTriggerResult),
                movementResult.getAnimations(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private List<QuestUpdateVO> combinedQuestUpdates(QuestTriggerResult first, QuestTriggerResult second) {
        List<QuestUpdateVO> updates = new ArrayList<>();
        if (first != null) {
            updates.addAll(first.getQuestUpdates());
        }
        if (second != null) {
            updates.addAll(second.getQuestUpdates());
        }
        return updates;
    }
}
