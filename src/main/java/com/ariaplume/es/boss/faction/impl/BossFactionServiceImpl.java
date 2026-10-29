package com.ariaplume.es.boss.faction.impl;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.faction.BossFactionService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import org.springframework.stereotype.Service;

@Service
public class BossFactionServiceImpl implements BossFactionService {

    @Override
    public boolean isBossOwner(GameBossDetail boss, GamePlayer gamePlayer) {
        if (boss == null || gamePlayer == null || boss.getReleasedByPlayerId() == null) {
            return false;
        }
        return boss.getReleasedByPlayerId().equals(gamePlayer.getId());
    }

    @Override
    public void requireBossChallenger(GameBossDetail boss, GamePlayer gamePlayer) {
        if (isBossOwner(boss, gamePlayer)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "反派释放者不能挑战自己的反派");
        }
    }
}
