package com.ariaplume.es.steal.effect;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface StealEffectService {

    Set<String> implementedEffectIds();

    void applyBeforePlayerStealCheck(GameSession gameSession,
                                     GamePlayer thief,
                                     GamePlayer targetPlayer,
                                     Long stateVersion,
                                     Map<String, Object> payload,
                                     List<String> logs);

    boolean cancelFailurePenaltyIfRequested(GameSession gameSession,
                                            GamePlayer thief,
                                            Map<String, Object> payload,
                                            List<String> logs);
}
