package com.ariaplume.es.partner.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;

public interface PartnerBondEffectService {

    void resolveBondEffects(GameSession gameSession,
                            GamePlayer gamePlayer,
                            Long stateVersion,
                            List<String> logs);
}
