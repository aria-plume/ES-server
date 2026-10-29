package com.ariaplume.es.game.connection.impl;

import com.ariaplume.es.game.connection.GameConnectionTurnService;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GameActionLog;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GameActionLogMapper;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.turn.AdvanceTurnResult;
import com.ariaplume.es.game.turn.GameTurnService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class GameConnectionTurnServiceImpl implements GameConnectionTurnService {

    private static final int DISCONNECT_SKIP_DELAY_SECONDS = 10;

    private final GameSessionMapper gameSessionMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameActionLogMapper gameActionLogMapper;
    private final GameTurnService gameTurnService;
    private final ScheduledExecutorService disconnectSkipExecutor = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "disconnect-skip");
        thread.setDaemon(true);
        return thread;
    });

    public GameConnectionTurnServiceImpl(GameSessionMapper gameSessionMapper,
                                         GamePlayerMapper gamePlayerMapper,
                                         GameActionLogMapper gameActionLogMapper,
                                         GameTurnService gameTurnService) {
        this.gameSessionMapper = gameSessionMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameActionLogMapper = gameActionLogMapper;
        this.gameTurnService = gameTurnService;
    }

    @Override
    public void updatePlayerConnection(GameSession gameSession,
                                       GamePlayer gamePlayer,
                                       Boolean connected) {
        int isConnected = Boolean.TRUE.equals(connected) ? 1 : 0;
        gamePlayerMapper.updateConnectionStatus(gamePlayer.getId(), isConnected);
        gamePlayer.setIsConnected(isConnected);

        if (GameConstants.GAME_STATUS_RUNNING.equals(gameSession.getStatus())
                && isConnected == 0
                && gamePlayer.getUserId().equals(gameSession.getCurrentTurnUserId())) {
            scheduleOfflineTurnSkip(gameSession.getId(), gamePlayer.getId());
        }
    }

    private void scheduleOfflineTurnSkip(Long gameId, Long playerId) {
        disconnectSkipExecutor.schedule(
                () -> skipTurnIfStillDisconnected(gameId, playerId),
                DISCONNECT_SKIP_DELAY_SECONDS,
                TimeUnit.SECONDS
        );
    }

    private void skipTurnIfStillDisconnected(Long gameId, Long playerId) {
        GameSession gameSession = gameSessionMapper.selectById(gameId);
        if (gameSession == null || !GameConstants.GAME_STATUS_RUNNING.equals(gameSession.getStatus())) {
            return;
        }

        GamePlayer gamePlayer = gamePlayerMapper.selectById(playerId);
        if (gamePlayer == null
                || !gameId.equals(gamePlayer.getGameId())
                || gamePlayer.getIsConnected() == null
                || gamePlayer.getIsConnected() != 0
                || gamePlayer.getDisconnectedAt() == null
                || gamePlayer.getDisconnectedAt().isAfter(LocalDateTime.now().minusSeconds(DISCONNECT_SKIP_DELAY_SECONDS))
                || !gamePlayer.getUserId().equals(gameSession.getCurrentTurnUserId())) {
            return;
        }

        skipOfflineCurrentTurn(gameSession, gamePlayer);
    }

    private void skipOfflineCurrentTurn(GameSession gameSession, GamePlayer currentPlayer) {
        GamePlayer nextOnlinePlayer = resolveNextOnlinePlayerOrNull(
                gamePlayerMapper.selectByGameId(gameSession.getId()),
                currentPlayer
        );
        if (nextOnlinePlayer == null || nextOnlinePlayer.getId().equals(currentPlayer.getId())) {
            return;
        }

        List<String> logs = new ArrayList<>();
        AdvanceTurnResult advanceTurnResult = gameTurnService.advanceTurn(
                gameSession,
                currentPlayer,
                gameSession.getStateVersion(),
                logs
        );

        String message = "action completed";
        insertActionLog(
                gameSession.getId(),
                advanceTurnResult.getFirstStateVersion(),
                currentPlayer.getId(),
                GameConstants.ACTION_TYPE_END_TURN,
                message
        );
    }

    private GamePlayer resolveNextOnlinePlayerOrNull(List<GamePlayer> gamePlayers, GamePlayer currentPlayer) {
        List<GamePlayer> activePlayers = new ArrayList<>();
        for (GamePlayer gamePlayer : gamePlayers) {
            if (gamePlayer.getIsConnected() == null || gamePlayer.getIsConnected() == 1) {
                activePlayers.add(gamePlayer);
            }
        }

        if (activePlayers.isEmpty()) {
            return null;
        }

        for (GamePlayer gamePlayer : activePlayers) {
            if (gamePlayer.getTurnOrder() > currentPlayer.getTurnOrder()) {
                return gamePlayer;
            }
        }

        return activePlayers.get(0);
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
