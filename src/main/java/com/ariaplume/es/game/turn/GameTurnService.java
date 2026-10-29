package com.ariaplume.es.game.turn;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;

public interface GameTurnService {

    AdvanceTurnResult advanceTurn(GameSession gameSession,
                                  GamePlayer currentPlayer,
                                  Long stateVersion,
                                  List<String> logs);
}
