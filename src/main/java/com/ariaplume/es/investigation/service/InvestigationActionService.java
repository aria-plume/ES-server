package com.ariaplume.es.investigation.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.investigation.service.result.InvestigationActionResult;

import java.util.Map;

public interface InvestigationActionService {

    InvestigationActionResult investigate(Long gameId,
                                          Long mapId,
                                          GamePlayer gamePlayer,
                                          Long stateVersion,
                                          Map<String, Object> payload);

    InvestigationActionResult resolvePendingCard(GameSession gameSession,
                                                 GamePlayer gamePlayer,
                                                 Map<String, Object> payload);
}
