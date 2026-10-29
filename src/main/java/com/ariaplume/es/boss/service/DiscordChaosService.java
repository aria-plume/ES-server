package com.ariaplume.es.boss.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;

public interface DiscordChaosService {

    void applyOwnerTurnStartChaos(GameSession gameSession, GamePlayer turnPlayer, List<String> logs);

    void applyTargetTurnStartRestrictions(GameSession gameSession, GamePlayer turnPlayer, List<String> logs);
}
