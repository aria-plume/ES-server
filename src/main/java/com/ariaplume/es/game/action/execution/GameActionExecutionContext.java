package com.ariaplume.es.game.action.execution;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

public class GameActionExecutionContext {

    private final Long currentUserId;
    private final GameSession gameSession;
    private final GamePlayer gamePlayer;

    public GameActionExecutionContext(Long currentUserId,
                                      GameSession gameSession,
                                      GamePlayer gamePlayer) {
        this.currentUserId = currentUserId;
        this.gameSession = gameSession;
        this.gamePlayer = gamePlayer;
    }

    public Long getCurrentUserId() {
        return currentUserId;
    }

    public GameSession getGameSession() {
        return gameSession;
    }

    public GamePlayer getGamePlayer() {
        return gamePlayer;
    }
}
