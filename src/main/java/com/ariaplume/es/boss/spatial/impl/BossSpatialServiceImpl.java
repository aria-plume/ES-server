package com.ariaplume.es.boss.spatial.impl;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.spatial.BossSpatialService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.map.service.MapDistanceService;
import org.springframework.stereotype.Service;

@Service
public class BossSpatialServiceImpl implements BossSpatialService {

    private final GamePlayerMapper gamePlayerMapper;
    private final MapDistanceService mapDistanceService;

    public BossSpatialServiceImpl(GamePlayerMapper gamePlayerMapper,
                                  MapDistanceService mapDistanceService) {
        this.gamePlayerMapper = gamePlayerMapper;
        this.mapDistanceService = mapDistanceService;
    }

    @Override
    public Long resolveBossCellId(GameSession gameSession, GameBossDetail boss) {
        if (gameSession == null || boss == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "反派位置上下文无效");
        }
        if (boss.getReleasedByPlayerId() == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "反派没有释放者");
        }

        GamePlayer owner = gamePlayerMapper.selectById(boss.getReleasedByPlayerId());
        if (owner == null || !gameSession.getId().equals(owner.getGameId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "反派释放者不在当前游戏中");
        }
        return owner.getCurrentCellId();
    }

    @Override
    public int distanceToBoss(GameSession gameSession,
                              GamePlayer sourcePlayer,
                              GameBossDetail boss,
                              int maxDistance) {
        if (sourcePlayer == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "玩家信息不能为空");
        }
        Long bossCellId = resolveBossCellId(gameSession, boss);
        return mapDistanceService.shortestDistance(
                gameSession.getMapConfigId(),
                sourcePlayer.getCurrentCellId(),
                bossCellId,
                maxDistance
        );
    }

    @Override
    public void requireBossInRange(GameSession gameSession,
                                   GamePlayer sourcePlayer,
                                   GameBossDetail boss,
                                   int maxDistance) {
        int distance = distanceToBoss(gameSession, sourcePlayer, boss, maxDistance);
        if (distance < 0 || distance > maxDistance) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "反派不在可作用范围内");
        }
    }

    @Override
    public void requireBossSameCell(GameSession gameSession, GamePlayer sourcePlayer, GameBossDetail boss) {
        requireBossInRange(gameSession, sourcePlayer, boss, 0);
    }
}
