package com.ariaplume.es.game.settlement.impl;

import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GameActionLog;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GameActionLogMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.room.lifecycle.RoomGameLifecycleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GameSettlementServiceImpl implements GameSettlementService {

    private static final int WIN_TARGET_PRESTIGE = 20;

    private final GameSessionMapper gameSessionMapper;
    private final RoomGameLifecycleService roomGameLifecycleService;
    private final GameActionLogMapper gameActionLogMapper;
    private final CharacterSkillService characterSkillService;

    public GameSettlementServiceImpl(GameSessionMapper gameSessionMapper,
                                     RoomGameLifecycleService roomGameLifecycleService,
                                     GameActionLogMapper gameActionLogMapper,
                                     CharacterSkillService characterSkillService) {
        this.gameSessionMapper = gameSessionMapper;
        this.roomGameLifecycleService = roomGameLifecycleService;
        this.gameActionLogMapper = gameActionLogMapper;
        this.characterSkillService = characterSkillService;
    }

    @Override
    @Transactional
    public String finishGameIfPrestigeReached(Long gameId,
                                              GamePlayer gamePlayer,
                                              Integer prestigeAfter,
                                              Long stateVersion) {
        int targetPrestige = characterSkillService.resolveWinTargetPrestige(gamePlayer, WIN_TARGET_PRESTIGE);
        if (prestigeAfter == null || prestigeAfter < targetPrestige) {
            return null;
        }

        return finishGame(gameId, gamePlayer, stateVersion, "action completed");
    }

    @Override
    @Transactional
    public String finishGameImmediately(Long gameId,
                                        GamePlayer gamePlayer,
                                        Long stateVersion,
                                        String reason) {
        return finishGame(gameId, gamePlayer, stateVersion, reason);
    }

    private String finishGame(Long gameId,
                              GamePlayer gamePlayer,
                              Long stateVersion,
                              String message) {
        int updatedRows = gameSessionMapper.finishGame(gameId, gamePlayer.getUserId());
        if (updatedRows != 1) {
            return null;
        }

        roomGameLifecycleService.resetRoomAfterGame(gameId);

        insertActionLog(
                gameId,
                stateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_GAME_FINISHED,
                message
        );

        return message;
    }

    private void insertActionLog(Long gameId,
                                 Long stateVersion,
                                 Long playerId,
                                 String actionType,
                                 String message) {
        GameActionLog actionLog = new GameActionLog();
        actionLog.setGameId(gameId);
        actionLog.setStateVersion(stateVersion);
        actionLog.setPlayerId(playerId);
        actionLog.setActionType(actionType);
        actionLog.setMessage(message);
        gameActionLogMapper.insert(actionLog);
    }
}
