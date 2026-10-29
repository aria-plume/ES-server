package com.ariaplume.es.item.turnstart;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface TurnStartEffectService {

    Set<String> implementedEffectIds();

    void createPendingEffects(GameSession gameSession, GamePlayer gamePlayer, List<String> logs);

    boolean hasPendingEffects(GameSession gameSession, GamePlayer gamePlayer);

    TurnStartEffectResolveResult resolveNextEffect(GameSession gameSession,
                                                   GamePlayer gamePlayer,
                                                   Long pendingEffectId,
                                                   TurnStartEffectDecision decision,
                                                   Map<String, Object> payload);
}
