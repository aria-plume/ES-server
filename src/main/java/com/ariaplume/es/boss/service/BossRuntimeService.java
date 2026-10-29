package com.ariaplume.es.boss.service;

import com.ariaplume.es.boss.vo.GameBossListResponse;
import com.ariaplume.es.boss.vo.GameBossVO;
import com.ariaplume.es.boss.service.result.BossProgressActionResult;
import com.ariaplume.es.boss.service.result.BossReleaseResult;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;
import java.util.Map;

public interface BossRuntimeService {

    BossReleaseResult releaseBossResult(
            GameSession gameSession, GamePlayer gamePlayer, Long bossId,
            Long sourceInvestigationCardId, List<String> logs);

    GameBossVO releaseBoss(Long gameId, Long bossId, Long releasedByPlayerId, Long sourceInvestigationCardId);

    GameBossVO releaseBoss(GameSession gameSession,
                           GamePlayer gamePlayer,
                           Long bossId,
                           Long sourceInvestigationCardId,
                           List<String> logs);

    GameBossListResponse getGameBosses(Long gameId, Long currentUserId);

    boolean hasActiveBoss(Long gameId);

    boolean hasChallengeableActiveBoss(Long gameId, Long playerId);

    boolean activeBossProgressRequiresFullSocial(Long gameId, Long playerId);

    BossProgressActionResult submitBossProgress(GameSession gameSession,
                                                GamePlayer gamePlayer,
                                                Long stateVersion,
                                                Map<String, Object> payload);
}
