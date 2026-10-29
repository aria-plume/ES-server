package com.ariaplume.es.item.effect.target.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.target.ItemEffectTarget;
import com.ariaplume.es.item.effect.target.ItemEffectTargetResolver;
import com.ariaplume.es.map.service.MapDistanceService;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class ItemEffectTargetResolverImpl implements ItemEffectTargetResolver {

    private final GamePlayerMapper gamePlayerMapper;
    private final MapDistanceService mapDistanceService;

    public ItemEffectTargetResolverImpl(GamePlayerMapper gamePlayerMapper,
                                        MapDistanceService mapDistanceService) {
        this.gamePlayerMapper = gamePlayerMapper;
        this.mapDistanceService = mapDistanceService;
    }

    @Override
    public ItemEffectTarget requireTargetPlayerInRange(ItemSpecialEffectContext context,
                                                       String payloadKey,
                                                       int maxDistance,
                                                       boolean allowSelf) {
        Long targetPlayerId = resolveRequiredLong(context.getPayload(), payloadKey);
        GamePlayer targetPlayer = gamePlayerMapper.selectById(targetPlayerId);
        if (targetPlayer == null || !context.getGameSession().getId().equals(targetPlayer.getGameId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, payloadKey + " is not a player in this game");
        }
        if (!allowSelf && context.getGamePlayer().getId().equals(targetPlayer.getId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player cannot be yourself");
        }

        ItemEffectTarget target = requireTargetCellInRange(
                context.getGameSession(),
                context.getGamePlayer(),
                targetPlayer.getCurrentCellId(),
                maxDistance
        );
        return ItemEffectTarget.player(targetPlayer, target.getDistance());
    }

    @Override
    public ItemEffectTarget requireTargetCellInRange(GameSession gameSession,
                                                     GamePlayer sourcePlayer,
                                                     Long targetCellId,
                                                     int maxDistance) {
        if (targetCellId == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "targetCellId is required");
        }

        int distance = mapDistanceService.shortestDistance(
                gameSession.getMapConfigId(),
                sourcePlayer.getCurrentCellId(),
                targetCellId,
                maxDistance
        );
        if (distance < 0 || distance > maxDistance) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target is out of range");
        }
        return ItemEffectTarget.cell(targetCellId, distance);
    }

    private Long resolveRequiredLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is required");
        }

        Object rawValue = payload.get(key);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException exception) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
            }
        }

        throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
    }
}
