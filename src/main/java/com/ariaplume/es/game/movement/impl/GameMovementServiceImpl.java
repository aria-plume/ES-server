package com.ariaplume.es.game.movement.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.boss.service.SombraService;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.movement.GameMovementService;
import com.ariaplume.es.game.movement.result.GameMovementResult;
import com.ariaplume.es.game.vo.ActionAnimationVO;
import com.ariaplume.es.game.vo.MovementResultVO;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.entity.MapEdge;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.map.mapper.MapEdgeMapper;
import com.ariaplume.es.map.vo.MapCellVO;
import com.ariaplume.es.rule.condition.ConditionCheckResult;
import com.ariaplume.es.rule.condition.ConditionChecker;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.ArrayList;

@Service
public class GameMovementServiceImpl implements GameMovementService {

    private final GameSessionMapper gameSessionMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final MapCellMapper mapCellMapper;
    private final MapEdgeMapper mapEdgeMapper;
    private final ConditionChecker conditionChecker;
    private final SombraService sombraService;

    public GameMovementServiceImpl(GameSessionMapper gameSessionMapper,
                                   GamePlayerMapper gamePlayerMapper,
                                   MapCellMapper mapCellMapper,
                                   MapEdgeMapper mapEdgeMapper,
                                   ConditionChecker conditionChecker,
                                   SombraService sombraService) {
        this.gameSessionMapper = gameSessionMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.mapCellMapper = mapCellMapper;
        this.mapEdgeMapper = mapEdgeMapper;
        this.conditionChecker = conditionChecker;
        this.sombraService = sombraService;
    }

    @Override
    public List<MapCellVO> getMovableCells(GameSession gameSession, GamePlayer gamePlayer) {
        return getMovableCells(gameSession,gamePlayer,edge->conditionChecker.checkMapEdge(gamePlayer,edge));
    }

    @Override
    public List<MapCellVO> getMovableCells(GameSession gameSession, GamePlayer gamePlayer,
            java.util.function.Function<MapEdge,ConditionCheckResult> conditions) {
        if (!GameConstants.GAME_STATUS_RUNNING.equals(gameSession.getStatus())) {
            return Collections.emptyList();
        }

        List<MapCell> cells = mapCellMapper.selectReachableCells(
                gameSession.getMapConfigId(),
                gamePlayer.getCurrentCellId()
        );
        List<MapCellVO> cellViews = new ArrayList<>();
        for (MapCell cell : cells) {
            if (cell.getId().equals(gamePlayer.getCurrentCellId())) {
                continue;
            }
            MapEdge mapEdge = mapEdgeMapper.selectBetweenCells(
                    gameSession.getMapConfigId(),
                    gamePlayer.getCurrentCellId(),
                    cell.getId()
            );
            if (mapEdge == null || !conditions.apply(mapEdge).isPassed()) {
                continue;
            }
            if (sombraService.isCellBlockedForPlayer(gameSession, gamePlayer, cell.getId())) {
                continue;
            }
            cellViews.add(new MapCellVO(cell.getId(), cell.getCellCode(), cell.getCellName()));
        }

        return cellViews;
    }

    @Override
    public GameMovementResult moveOneStep(GameSession gameSession,
                                          GamePlayer gamePlayer,
                                          Long oldStateVersion,
                                          Long targetCellId) {
        if (gamePlayer.getIsConnected() != null && gamePlayer.getIsConnected() == 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "invalid action");
        }

        if (gamePlayer.getCurrentSpeedPoints() == null || gamePlayer.getCurrentSpeedPoints() <= 0) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }

        Long fromCellId = gamePlayer.getCurrentCellId();
        MapCell fromCell = mapCellMapper.selectById(fromCellId);
        MapCell targetCell = mapCellMapper.selectById(targetCellId);
        MapEdge mapEdge = mapEdgeMapper.selectBetweenCells(
                gameSession.getMapConfigId(),
                fromCellId,
                targetCellId
        );

        if (mapEdge == null) {
            throw new BusinessException(ErrorCode.CELL_NOT_ADJACENT);
        }

        if (!Integer.valueOf(1).equals(mapEdge.getPassable())) {
            throw new BusinessException(ErrorCode.EDGE_NOT_PASSABLE);
        }
        if (sombraService.isCellBlockedForPlayer(gameSession, gamePlayer, targetCellId)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "目标格被风暴封锁，暂时无法进入");
        }

        ConditionCheckResult edgeCondition = conditionChecker.checkMapEdge(gamePlayer, mapEdge);
        if (!edgeCondition.isPassed()) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, edgeCondition.getReason());
        }

        int remainingSpeed = gamePlayer.getCurrentSpeedPoints() - 1;
        int updatedVersionRows = gameSessionMapper.incrementStateVersion(gameSession.getId(), oldStateVersion);
        if (updatedVersionRows != 1) {
            throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
        }

        gamePlayerMapper.updateCurrentCellAndSpeedPoints(
                gamePlayer.getId(),
                targetCellId,
                remainingSpeed
        );

        Long newStateVersion = oldStateVersion + 1;
        MovementResultVO movement = new MovementResultVO(
                fromCellId,
                fromCell == null ? null : fromCell.getCellCode(),
                fromCell == null ? null : fromCell.getCellName(),
                targetCellId,
                targetCell == null ? null : targetCell.getCellCode(),
                targetCell == null ? null : targetCell.getCellName(),
                targetCellId,
                targetCell == null ? null : targetCell.getCellCode(),
                targetCell == null ? null : targetCell.getCellName(),
                1,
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

        return new GameMovementResult(newStateVersion, targetCellId, movement, animations);
    }
}
