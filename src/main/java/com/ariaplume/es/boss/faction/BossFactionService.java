package com.ariaplume.es.boss.faction;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.game.entity.GamePlayer;

public interface BossFactionService {

    boolean isBossOwner(GameBossDetail boss, GamePlayer gamePlayer);

    void requireBossChallenger(GameBossDetail boss, GamePlayer gamePlayer);
}
