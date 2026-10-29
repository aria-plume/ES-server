package com.ariaplume.es.work.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.work.service.result.WorkActionResult;
import com.ariaplume.es.work.vo.CurrentWorkResponse;

import java.util.Map;

public interface WorkActionService {

    CurrentWorkResponse getCurrentWork(MapCell currentCell);

    WorkActionResult work(Long gameId, GamePlayer gamePlayer, Long stateVersion, Map<String, Object> payload);
}
