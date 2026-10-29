package com.ariaplume.es.steal.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.steal.service.result.StealActionResult;

import java.util.Map;

public interface StealActionService {

    StealActionResult steal(GameSession gameSession,
                            GamePlayer gamePlayer,
                            Long stateVersion,
                            Map<String, Object> payload);
}
