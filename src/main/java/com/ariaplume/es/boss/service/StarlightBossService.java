package com.ariaplume.es.boss.service;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;

public interface StarlightBossService {

    void applyPartnerDisableOnRelease(GameSession gameSession,
                                      GamePlayer sourcePlayer,
                                      GameBossDetail boss,
                                      List<String> logs);

    int resolveRequiredRecoveredPlayers(GameSession gameSession, Long excludedPlayerId);

    void validateRegainIdentityChallenge(GameSession gameSession, GamePlayer gamePlayer);

    void recoverIdentityAfterSuccess(GameSession gameSession, GamePlayer gamePlayer, List<String> effectLogs);

    boolean canBorrowDisabledPartnerSkills(GameSession gameSession, GamePlayer gamePlayer);

    String borrowDisabledPartnerSkills(GameSession gameSession, GamePlayer gamePlayer, List<Long> targetPlayerPartnerIds);

    void clearBorrowedPartnerSkills(GameSession gameSession, GamePlayer gamePlayer);

    int applyDefeatRewards(GameSession gameSession,
                           GamePlayer challenger,
                           GameBossDetail bossDetail,
                           List<Long> topProgressPlayerIds,
                           List<String> effectLogs);
}
