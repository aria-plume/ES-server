package com.ariaplume.es.game.settlement;

import com.ariaplume.es.game.entity.GamePlayer;

public interface GameSettlementService {

    String finishGameIfPrestigeReached(Long gameId,
                                        GamePlayer gamePlayer,
                                        Integer prestigeAfter,
                                        Long stateVersion);

    String finishGameImmediately(Long gameId,
                                 GamePlayer gamePlayer,
                                 Long stateVersion,
                                 String reason);
}
