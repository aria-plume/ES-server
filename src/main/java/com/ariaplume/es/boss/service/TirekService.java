package com.ariaplume.es.boss.service;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;
import java.util.Map;

public interface TirekService {

    int resolveRequiredSubmittedItems(GameSession gameSession);

    void validateAndConsumeSubmittedItem(GameSession gameSession,
                                         GamePlayer gamePlayer,
                                         GameBossDetail gameBoss,
                                         Map<String, Object> payload,
                                         List<String> effectLogs);

    int applyDefeatRewards(GameSession gameSession,
                           GamePlayer challenger,
                           GameBossDetail bossDetail,
                           List<Long> topProgressPlayerIds,
                           List<String> effectLogs);
}
