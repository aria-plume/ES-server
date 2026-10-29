package com.ariaplume.es.boss.spatial;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

public interface BossSpatialService {

    Long resolveBossCellId(GameSession gameSession, GameBossDetail boss);

    int distanceToBoss(GameSession gameSession, GamePlayer sourcePlayer, GameBossDetail boss, int maxDistance);

    void requireBossInRange(GameSession gameSession, GamePlayer sourcePlayer, GameBossDetail boss, int maxDistance);

    void requireBossSameCell(GameSession gameSession, GamePlayer sourcePlayer, GameBossDetail boss);
}
