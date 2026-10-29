package com.ariaplume.es.boss.service;

import com.ariaplume.es.boss.entity.GameBossPendingEffect;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;

public interface BossRewardChoiceService {

    void createRandomPartnerOrPrestigeChoice(GameSession gameSession,
                                             Long gameBossId,
                                             Long playerId,
                                             int rewardCount,
                                             List<String> logs);

    String resolveRandomPartnerOrPrestigeChoice(GameSession gameSession,
                                                GamePlayer gamePlayer,
                                                GameBossPendingEffect pendingEffect,
                                                String decision);
}
