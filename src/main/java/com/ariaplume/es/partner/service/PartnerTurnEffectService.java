package com.ariaplume.es.partner.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;

public interface PartnerTurnEffectService {

    void applyEndTurnEffects(GameSession gameSession,
                             GamePlayer currentPlayer,
                             Long nextTurnSeq,
                             boolean grantExtraTurn,
                             int activePlayerCount,
                             List<String> logs);
}
