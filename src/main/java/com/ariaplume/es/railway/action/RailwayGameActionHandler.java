package com.ariaplume.es.railway.action;

import com.ariaplume.es.boss.service.DiscordHarmonySourceService;
import com.ariaplume.es.boss.service.SombraService;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.ActionAnimationVO;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.MovementResultVO;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.history.service.GameHistoryService;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.entity.MapEdge;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.map.mapper.MapEdgeMapper;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Service
public class RailwayGameActionHandler implements GameActionHandler {

    private static final String ACTION_COMPLETED_MESSAGE = "action completed";
    private static final String STATION_TAG = "STATION";
    private static final String STATION_ROUTE_EDGE_TYPE = "STATION_ROUTE";
    private static final int RAILWAY_SPEED_COST = 1;
    private static final int RAILWAY_COIN_COST = 1;

    private final GameActionSupport gameActionSupport;
    private final GamePlayerMapper gamePlayerMapper;
    private final MapCellMapper mapCellMapper;
    private final MapEdgeMapper mapEdgeMapper;
    private final GameHistoryService gameHistoryService;
    private final DiscordHarmonySourceService discordHarmonySourceService;
    private final CharacterSkillService characterSkillService;
    private final QuestTriggerService questTriggerService;
    private final GameSettlementService gameSettlementService;
    private final SombraService sombraService;
    private final StructuredGameEventService structuredEventService;

    public RailwayGameActionHandler(GameActionSupport gameActionSupport,
                                    GamePlayerMapper gamePlayerMapper,
                                    MapCellMapper mapCellMapper,
                                    MapEdgeMapper mapEdgeMapper,
                                    GameHistoryService gameHistoryService,
                                    DiscordHarmonySourceService discordHarmonySourceService,
                                    CharacterSkillService characterSkillService,
                                    QuestTriggerService questTriggerService,
                                    GameSettlementService gameSettlementService,
                                    SombraService sombraService,
                                    StructuredGameEventService structuredEventService) {
        this.gameActionSupport = gameActionSupport;
        this.gamePlayerMapper = gamePlayerMapper;
        this.mapCellMapper = mapCellMapper;
        this.mapEdgeMapper = mapEdgeMapper;
        this.gameHistoryService = gameHistoryService;
        this.discordHarmonySourceService = discordHarmonySourceService;
        this.characterSkillService = characterSkillService;
        this.questTriggerService = questTriggerService;
        this.gameSettlementService = gameSettlementService;
        this.sombraService = sombraService;
        this.structuredEventService = structuredEventService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(GameConstants.ACTION_TYPE_USE_RAILWAY);
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long fromCellId = gamePlayer.getCurrentCellId();
        Long targetCellId = gameActionSupport.resolveRequiredLong(request.getPayload(), "targetCellId");
        MapCell currentCell = gameActionSupport.requireCurrentCell(gamePlayer);
        MapCell targetCell = mapCellMapper.selectById(targetCellId);

        validateRailwayTravel(gameSession, gamePlayer, currentCell, targetCell, targetCellId);

        boolean freeRailway = characterSkillService.canUseFreeRailway(gameSession, gamePlayer);
        int paidCoins = freeRailway ? 0 : RAILWAY_COIN_COST;
        int coinsAfter = safeInt(gamePlayer.getCoins()) - paidCoins;
        int remainingSpeed = safeInt(gamePlayer.getCurrentSpeedPoints()) - RAILWAY_SPEED_COST;
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        if (freeRailway) {
            characterSkillService.markFreeRailwayUsed(gameSession, gamePlayer);
        }
        if (paidCoins > 0) {
            gamePlayerMapper.updateCoins(gamePlayer.getId(), coinsAfter);
        }
        gamePlayerMapper.updateCurrentCellAndSpeedPoints(gamePlayer.getId(), targetCellId, remainingSpeed);
        gamePlayer.setCoins(coinsAfter);
        gamePlayer.setCurrentCellId(targetCellId);
        gamePlayer.setCurrentSpeedPoints(remainingSpeed);

        int eventSequence = 1;
        structuredEventService.publish(gameSession, gamePlayer, new StructuredGameEventService.EventDraft(
                request.getRequestId(), request.getActionType(), GameEventTypes.SPEED_SPENT, "PLAYER",
                eventSequence++, "PLAYER", gamePlayer.getId(), null, null, null, null, null,
                "SUCCESS", "SPEED", -RAILWAY_SPEED_COST, null, newStateVersion
        ));
        if (paidCoins > 0) {
            structuredEventService.publish(gameSession, gamePlayer, new StructuredGameEventService.EventDraft(
                    request.getRequestId(), request.getActionType(), GameEventTypes.COINS_SPENT, "PLAYER",
                    eventSequence++, "PLAYER", gamePlayer.getId(), null, null, null, null, null,
                    "SUCCESS", "COINS", -paidCoins, null, newStateVersion
            ));
        }
        structuredEventService.publish(gameSession, gamePlayer, new StructuredGameEventService.EventDraft(
                request.getRequestId(), request.getActionType(), GameEventTypes.ARRIVE_CELL, "PLAYER",
                eventSequence, GameEventTypes.TARGET_TYPE_CELL, targetCell.getId(),
                targetCell.getInteractionTags(), targetCell.getCellName(), null, null, null,
                "SUCCESS", "POSITION", null, null, newStateVersion
        ));
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_USE_RAILWAY,
                ACTION_COMPLETED_MESSAGE
        );

        List<String> logs = new ArrayList<>();
        logs.add(ACTION_COMPLETED_MESSAGE);
        if (freeRailway) {
            logs.add("蛋清技能生效：本次铁路免除1金币。");
        }
        logs.addAll(sombraService.applyRailwayTravelTax(gameSession, gamePlayer, paidCoins));
        discordHarmonySourceService.claimHarmonySourceIfPresent(
                gameSession,
                gamePlayer,
                targetCellId,
                logs
        );
        characterSkillService.applyAfterMoveArrival(gameSession, gamePlayer, targetCell, logs);

        QuestTriggerResult arrivalQuestTriggerResult = questTriggerService.triggerArrivalQuestPoint(
                gameSession,
                gamePlayer,
                targetCellId,
                newStateVersion
        );
        logs.addAll(arrivalQuestTriggerResult.getLogs());
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayerMapper.selectById(gamePlayer.getId()),
                arrivalQuestTriggerResult.getPrestigeAfter(),
                newStateVersion
        );
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        MovementResultVO movement = new MovementResultVO(
                fromCellId,
                currentCell.getCellCode(),
                currentCell.getCellName(),
                targetCellId,
                targetCell.getCellCode(),
                targetCell.getCellName(),
                targetCellId,
                targetCell.getCellCode(),
                targetCell.getCellName(),
                RAILWAY_SPEED_COST,
                remainingSpeed
        );
        List<ActionAnimationVO> animations = Collections.singletonList(
                new ActionAnimationVO(
                        GameConstants.ANIMATION_TYPE_PLAYER_MOVE,
                        gamePlayer.getId(),
                        fromCellId,
                        targetCellId
                )
        );
        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);

        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_USE_RAILWAY,
                GameConstants.RESULT_TYPE_USE_RAILWAY,
                movement,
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
                arrivalQuestTriggerResult.getQuestUpdates(),
                animations,
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private void validateRailwayTravel(GameSession gameSession,
                                       GamePlayer gamePlayer,
                                       MapCell currentCell,
                                       MapCell targetCell,
                                       Long targetCellId) {
        if (gamePlayer.getIsConnected() != null && gamePlayer.getIsConnected() == 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "invalid action");
        }
        if (safeInt(gamePlayer.getCurrentSpeedPoints()) < RAILWAY_SPEED_COST) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }
        if (!hasInteractionTag(currentCell, STATION_TAG)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "current cell is not a station");
        }
        if (targetCell == null || !gameSession.getMapConfigId().equals(targetCell.getMapId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid action");
        }
        if (!hasInteractionTag(targetCell, STATION_TAG)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target cell is not a station");
        }
        MapEdge edge = mapEdgeMapper.selectBetweenCells(
                gameSession.getMapConfigId(),
                gamePlayer.getCurrentCellId(),
                targetCellId
        );
        if (edge == null || !STATION_ROUTE_EDGE_TYPE.equals(edge.getEdgeType())) {
            throw new BusinessException(ErrorCode.CELL_NOT_ADJACENT);
        }
        if (sombraService.isCellBlockedForPlayer(gameSession, gamePlayer, targetCellId)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target cell is blocked");
        }
        boolean freeRailway = characterSkillService.canUseFreeRailway(gameSession, gamePlayer);
        if (!freeRailway && safeInt(gamePlayer.getCoins()) < RAILWAY_COIN_COST) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }
        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.equalsIgnoreCase(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
