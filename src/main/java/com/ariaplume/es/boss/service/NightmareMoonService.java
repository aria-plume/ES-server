package com.ariaplume.es.boss.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;

public interface NightmareMoonService {

    boolean hasPendingExtraTurn(GameSession gameSession, GamePlayer currentPlayer);

    void consumePendingExtraTurnAndMarkInProgress(GameSession gameSession, GamePlayer currentPlayer, List<String> logs);

    boolean hasPendingEternalNight(GameSession gameSession, GamePlayer currentPlayer);

    String resolveEternalNight(GameSession gameSession, GamePlayer currentPlayer, Long pendingEffectId, boolean execute);

    boolean applyFearBeforeTargetTurn(GameSession gameSession, GamePlayer turnPlayer, List<String> logs);

    void applyOwnerTurnStartEternalNight(GameSession gameSession, GamePlayer turnPlayer, List<String> logs);
}
