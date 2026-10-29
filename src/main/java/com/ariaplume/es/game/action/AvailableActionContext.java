package com.ariaplume.es.game.action;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.map.entity.MapCell;

public class AvailableActionContext {

    private final GameSession gameSession;
    private final GamePlayer gamePlayer;
    private final Long currentUserId;
    private final MapCell currentCell;
    private final boolean running;
    private final boolean currentPlayer;

    public AvailableActionContext(GameSession gameSession,
                                  GamePlayer gamePlayer,
                                  Long currentUserId,
                                  MapCell currentCell,
                                  boolean running,
                                  boolean currentPlayer) {
        this.gameSession = gameSession;
        this.gamePlayer = gamePlayer;
        this.currentUserId = currentUserId;
        this.currentCell = currentCell;
        this.running = running;
        this.currentPlayer = currentPlayer;
    }

    public GameSession getGameSession() {
        return gameSession;
    }

    public GamePlayer getGamePlayer() {
        return gamePlayer;
    }

    public Long getCurrentUserId() {
        return currentUserId;
    }

    public MapCell getCurrentCell() {
        return currentCell;
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isCurrentPlayer() {
        return currentPlayer;
    }
}
