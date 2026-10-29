package com.ariaplume.es.history.service.impl;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.mapper.GameEventLogMapper;
import com.ariaplume.es.history.service.GameHistoryService;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import org.springframework.stereotype.Service;

@Service
public class GameHistoryServiceImpl implements GameHistoryService {

    private final GameEventLogMapper gameEventLogMapper;

    public GameHistoryServiceImpl(GameEventLogMapper gameEventLogMapper) {
        this.gameEventLogMapper = gameEventLogMapper;
    }

    @Override
    public void recordArriveCell(GameSession gameSession,
                                 GamePlayer gamePlayer,
                                 MapCell mapCell,
                                 Long stateVersion) {
        GameEventLog eventLog = baseEvent(gameSession, gamePlayer, stateVersion);
        eventLog.setEventType(GameEventTypes.ARRIVE_CELL);
        eventLog.setTargetType(GameEventTypes.TARGET_TYPE_CELL);
        eventLog.setTargetId(mapCell == null ? null : mapCell.getId());
        eventLog.setTargetName(mapCell == null ? null : mapCell.getCellName());
        eventLog.setTargetCode(mapCell == null ? null : mapCell.getInteractionTags());
        gameEventLogMapper.insert(eventLog);
    }

    @Override
    public void recordCheckSuccess(GameSession gameSession,
                                   GamePlayer gamePlayer,
                                   String sourceType,
                                   Long stateVersion) {
        GameEventLog checkSuccess = baseEvent(gameSession, gamePlayer, stateVersion);
        checkSuccess.setEventType(GameEventTypes.CHECK_SUCCESS);
        checkSuccess.setSourceType(sourceType);
        checkSuccess.setTargetType(GameEventTypes.TARGET_TYPE_CHECK_SOURCE);
        checkSuccess.setTargetName(sourceType);
        gameEventLogMapper.insert(checkSuccess);

        if (CheckConstants.CHECK_SOURCE_QUEST_FULL_SOCIAL.equals(sourceType)
                || CheckConstants.CHECK_SOURCE_QUEST_SOCIAL.equals(sourceType)) {
            GameEventLog questCheckSuccess = baseEvent(gameSession, gamePlayer, stateVersion);
            questCheckSuccess.setEventType(GameEventTypes.QUEST_CHECK_SUCCESS);
            questCheckSuccess.setSourceType(sourceType);
            questCheckSuccess.setTargetType(GameEventTypes.TARGET_TYPE_CHECK_SOURCE);
            questCheckSuccess.setTargetName(sourceType);
            gameEventLogMapper.insert(questCheckSuccess);
        }
    }

    @Override
    public void recordInvestigationSuccess(GameSession gameSession,
                                           GamePlayer gamePlayer,
                                           Long investigationPointId,
                                           String investigationPointCode,
                                           String investigationPointName,
                                           Long stateVersion) {
        recordCheckSuccess(
                gameSession,
                gamePlayer,
                CheckConstants.CHECK_SOURCE_INVESTIGATION,
                stateVersion
        );

        GameEventLog investigationSuccess = baseEvent(gameSession, gamePlayer, stateVersion);
        investigationSuccess.setEventType(GameEventTypes.INVESTIGATION_SUCCESS);
        investigationSuccess.setSourceType(CheckConstants.CHECK_SOURCE_INVESTIGATION);
        investigationSuccess.setTargetType(GameEventTypes.TARGET_TYPE_INVESTIGATION_POINT);
        investigationSuccess.setTargetId(investigationPointId);
        investigationSuccess.setTargetCode(investigationPointCode);
        investigationSuccess.setTargetName(investigationPointName);
        gameEventLogMapper.insert(investigationSuccess);
    }

    @Override
    public boolean hasEvent(Long gameId,
                            Long playerId,
                            String eventType) {
        return gameEventLogMapper.countByPlayerEvent(gameId, playerId, eventType) > 0;
    }

    @Override
    public boolean hasArrivedCell(Long gameId,
                                  Long playerId,
                                  Long cellId) {
        return gameEventLogMapper.countByPlayerEventAndTarget(
                gameId,
                playerId,
                GameEventTypes.ARRIVE_CELL,
                GameEventTypes.TARGET_TYPE_CELL,
                cellId
        ) > 0;
    }

    @Override
    public boolean hasArrivedCellNamed(Long gameId,
                                       Long playerId,
                                       String cellName) {
        return gameEventLogMapper.countByPlayerEventAndTargetName(
                gameId,
                playerId,
                GameEventTypes.ARRIVE_CELL,
                cellName
        ) > 0;
    }

    @Override
    public boolean hasArrivedCellNameContaining(Long gameId,
                                                Long playerId,
                                                String cellNameKeyword) {
        return gameEventLogMapper.countByPlayerEventAndTargetNameLike(
                gameId,
                playerId,
                GameEventTypes.ARRIVE_CELL,
                cellNameKeyword
        ) > 0;
    }

    @Override
    public boolean hasArrivedCellWithTag(Long gameId,
                                         Long playerId,
                                         String cellTag) {
        return gameEventLogMapper.countByPlayerEventAndTargetCodeTag(
                gameId,
                playerId,
                GameEventTypes.ARRIVE_CELL,
                cellTag
        ) > 0;
    }

    private GameEventLog baseEvent(GameSession gameSession,
                                   GamePlayer gamePlayer,
                                   Long stateVersion) {
        GameEventLog eventLog = new GameEventLog();
        eventLog.setGameId(gameSession.getId());
        eventLog.setPlayerId(gamePlayer.getId());
        eventLog.setStateVersion(stateVersion);
        eventLog.setRoundNo(gameSession.getCurrentRound());
        eventLog.setTurnSeq(gameSession.getCurrentTurnSeq());
        return eventLog;
    }
}
