package com.ariaplume.es.game.movement;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.movement.result.GameMovementResult;
import com.ariaplume.es.map.vo.MapCellVO;

import java.util.List;

public interface GameMovementService {

    List<MapCellVO> getMovableCells(GameSession gameSession, GamePlayer gamePlayer);

    GameMovementResult moveOneStep(GameSession gameSession,
                                   GamePlayer gamePlayer,
                                   Long oldStateVersion,
                                   Long targetCellId);
}
