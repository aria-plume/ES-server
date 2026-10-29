package com.ariaplume.es.game.connection;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

public interface GameConnectionTurnService {

    void updatePlayerConnection(GameSession gameSession,
                                GamePlayer gamePlayer,
                                Boolean connected);
}
