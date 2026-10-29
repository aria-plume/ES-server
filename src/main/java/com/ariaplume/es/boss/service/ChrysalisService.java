package com.ariaplume.es.boss.service;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.entity.GameBossPendingEffect;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;

public interface ChrysalisService {

    boolean canSetPartnerInfiltration(GameSession gameSession, GamePlayer gamePlayer);

    String setPartnerInfiltration(GameSession gameSession, GamePlayer gamePlayer, List<Long> partnerIds);

    boolean canSwapRoyalPartner(GameSession gameSession, GamePlayer gamePlayer);

    String swapRoyalPartner(GameSession gameSession,
                            GamePlayer gamePlayer,
                            Long targetBossPlayerPartnerId,
                            Long offeredPlayerPartnerId);

    void validateRoyalWeddingChallenge(GameSession gameSession, GamePlayer gamePlayer, GameBossDetail gameBoss);

    int applyDefeatRewards(GameSession gameSession,
                           GamePlayer challenger,
                           GameBossDetail bossDetail,
                           List<String> effectLogs);

    String resolveInterceptionChoice(GameSession gameSession,
                                     GamePlayer gamePlayer,
                                     GameBossPendingEffect pendingEffect,
                                     String decision);
}
