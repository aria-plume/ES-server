package com.ariaplume.es.game.movement;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.movement.result.GameMovementResult;
import com.ariaplume.es.map.vo.MapCellVO;

import java.util.List;

public interface GameMovementService {

    List<MapCellVO> getMovableCells(GameSession gameSession, GamePlayer gamePlayer);

    // 新引擎仅替换能力的数据来源，邻接、基础通行及动态封锁仍走同一旧查询。
    List<MapCellVO> getMovableCells(GameSession gameSession, GamePlayer gamePlayer,
            java.util.function.Function<com.ariaplume.es.map.entity.MapEdge,com.ariaplume.es.rule.condition.ConditionCheckResult> conditions);

    GameMovementResult moveOneStep(GameSession gameSession,
                                   GamePlayer gamePlayer,
                                   Long oldStateVersion,
                                   Long targetCellId);
}
