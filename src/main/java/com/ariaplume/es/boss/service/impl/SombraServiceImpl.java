package com.ariaplume.es.boss.service.impl;

import com.ariaplume.es.boss.constant.BossConstants;
import com.ariaplume.es.boss.constant.SombraEffectIds;
import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.mapper.GameBossMapper;
import com.ariaplume.es.boss.service.BossRewardChoiceService;
import com.ariaplume.es.boss.service.SombraService;
import com.ariaplume.es.boss.service.result.SombraDefeatRewardResult;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.GameMapEffectState;
import com.ariaplume.es.effect.mapper.GameMapEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.entity.MapEdge;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.map.mapper.MapEdgeMapper;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

@Service
public class SombraServiceImpl implements SombraService {

    private static final String BOSS_CODE_SOMBRA = "KING_SOMBRA";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String COUNTER_TAX_GAIN = "SOMBRA_TAX_GAIN";
    private static final String COUNTER_STORM_USED = "SOMBRA_STORM_USED";
    private static final int TAX_GAIN_LIMIT_PER_TURN = 5;
    private static final int STORM_BLOCK_COST = 4;
    private static final int CRYSTAL_HEART_ITEM_ID = 1041;
    private static final int CRYSTAL_HEART_SOCIAL_COST = 1;
    private static final int CRYSTAL_HEART_RANGE = 2;

    private final GameBossMapper gameBossMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameMapEffectStateMapper gameMapEffectStateMapper;
    private final MapCellMapper mapCellMapper;
    private final MapEdgeMapper mapEdgeMapper;
    private final PlayerItemMapper playerItemMapper;
    private final BossRewardChoiceService bossRewardChoiceService;

    public SombraServiceImpl(GameBossMapper gameBossMapper,
                             GamePlayerMapper gamePlayerMapper,
                             GameMapEffectStateMapper gameMapEffectStateMapper,
                             MapCellMapper mapCellMapper,
                             MapEdgeMapper mapEdgeMapper,
                             PlayerItemMapper playerItemMapper,
                             BossRewardChoiceService bossRewardChoiceService) {
        this.gameBossMapper = gameBossMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameMapEffectStateMapper = gameMapEffectStateMapper;
        this.mapCellMapper = mapCellMapper;
        this.mapEdgeMapper = mapEdgeMapper;
        this.playerItemMapper = playerItemMapper;
        this.bossRewardChoiceService = bossRewardChoiceService;
    }

    @Override
    public List<String> applyShopPurchaseTax(GameSession gameSession, GamePlayer buyer, int paidCoins) {
        List<String> logs = new ArrayList<>();
        if (paidCoins <= 0) {
            return logs;
        }
        GameBossDetail sombra = selectActiveSombra(gameSession.getId());
        if (sombra == null || sombra.getReleasedByPlayerId() == null
                || sombra.getReleasedByPlayerId().equals(buyer.getId())) {
            return logs;
        }

        GamePlayer owner = gamePlayerMapper.selectById(sombra.getReleasedByPlayerId());
        if (owner == null || !owner.getGameId().equals(gameSession.getId())) {
            return logs;
        }
        long turnSeq = safeTurnSeq(gameSession.getCurrentTurnSeq());
        int gained = safeInt(gameBossMapper.selectRuntimeCounterAmount(
                sombra.getId(),
                owner.getId(),
                COUNTER_TAX_GAIN,
                turnSeq
        ));
        int tax = Math.min(paidCoins, Math.max(0, TAX_GAIN_LIMIT_PER_TURN - gained));
        if (tax <= 0) {
            return logs;
        }

        gameBossMapper.addRuntimeCounterAmount(gameSession.getId(), sombra.getId(), owner.getId(), COUNTER_TAX_GAIN, turnSeq, tax);
        gamePlayerMapper.updateCoins(owner.getId(), safeInt(owner.getCoins()) + tax);
        logs.add("黑晶王税收：玩家" + owner.getId() + "获得" + tax + "金币");
        return logs;
    }

    @Override
    public boolean canUseStormBlock(GameSession gameSession, GamePlayer gamePlayer) {
        GameBossDetail sombra = selectActiveSombra(gameSession.getId());
        if (sombra == null || !gamePlayer.getId().equals(sombra.getReleasedByPlayerId())) {
            return false;
        }
        if (safeInt(gamePlayer.getCoins()) < STORM_BLOCK_COST) {
            return false;
        }
        return safeInt(gameBossMapper.selectRuntimeCounterAmount(
                sombra.getId(),
                gamePlayer.getId(),
                COUNTER_STORM_USED,
                safeTurnSeq(gameSession.getCurrentTurnSeq())
        )) <= 0;
    }

    @Override
    public String useStormBlock(GameSession gameSession, GamePlayer gamePlayer, Long targetCellId) {
        GameBossDetail sombra = selectActiveSombra(gameSession.getId());
        if (sombra == null || !gamePlayer.getId().equals(sombra.getReleasedByPlayerId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "只有黑晶王释放者可以使用风暴封锁");
        }
        if (!canUseStormBlock(gameSession, gamePlayer)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "风暴封锁本回合不可用");
        }
        MapCell targetCell = mapCellMapper.selectById(targetCellId);
        if (targetCell == null || !gameSession.getMapConfigId().equals(targetCell.getMapId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "目标格无效");
        }

        gamePlayerMapper.updateCoins(gamePlayer.getId(), safeInt(gamePlayer.getCoins()) - STORM_BLOCK_COST);
        gameBossMapper.addRuntimeCounterAmount(
                gameSession.getId(),
                sombra.getId(),
                gamePlayer.getId(),
                COUNTER_STORM_USED,
                safeTurnSeq(gameSession.getCurrentTurnSeq()),
                1
        );

        GameMapEffectState effectState = new GameMapEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setMapId(gameSession.getMapConfigId());
        effectState.setSourcePlayerId(gamePlayer.getId());
        effectState.setSourceItemId(null);
        effectState.setTargetCellId(targetCellId);
        effectState.setSpecialEffectId(SombraEffectIds.STORM_BLOCK_CELL);
        effectState.setRangeDistance(0);
        effectState.setDifficultyModifier(0);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setExpireRound(null);
        effectState.setExpireTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()) + Math.max(1, gamePlayerMapper.selectByGameId(gameSession.getId()).size()));
        gameMapEffectStateMapper.insert(effectState);

        return "风暴封锁：格子" + targetCellId + "已被封锁，其他玩家暂时无法进入";
    }

    @Override
    public boolean isCellBlockedForPlayer(GameSession gameSession, GamePlayer gamePlayer, Long targetCellId) {
        for (GameMapEffectState effect : gameMapEffectStateMapper.selectActiveByGameAndEffect(
                gameSession.getId(),
                SombraEffectIds.STORM_BLOCK_CELL
        )) {
            if (targetCellId.equals(effect.getTargetCellId())
                    && (effect.getSourcePlayerId() == null || !effect.getSourcePlayerId().equals(gamePlayer.getId()))) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean canClaimCrystalHeart(GameSession gameSession, GamePlayer gamePlayer) {
        GameBossDetail sombra = selectActiveSombra(gameSession.getId());
        if (sombra == null || sombra.getReleasedByPlayerId() == null
                || sombra.getReleasedByPlayerId().equals(gamePlayer.getId())) {
            return false;
        }
        if (safeInt(gamePlayer.getCurrentSocialPoints()) < CRYSTAL_HEART_SOCIAL_COST) {
            return false;
        }
        MapCell cell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        return hasInteractionTag(cell, "SHOP")
                && playerItemMapper.selectHandItemBySpecialEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                SombraEffectIds.CRYSTAL_HEART,
                null
        ) == null;
    }

    @Override
    public String claimCrystalHeart(GameSession gameSession, GamePlayer gamePlayer) {
        if (!canClaimCrystalHeart(gameSession, gamePlayer)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "当前无法领取水晶爱心");
        }
        gamePlayerMapper.updateSocialPoints(
                gamePlayer.getId(),
                safeInt(gamePlayer.getCurrentSocialPoints()) - CRYSTAL_HEART_SOCIAL_COST
        );

        PlayerItem playerItem = new PlayerItem();
        playerItem.setGameId(gameSession.getId());
        playerItem.setPlayerId(gamePlayer.getId());
        playerItem.setItemId((long) CRYSTAL_HEART_ITEM_ID);
        playerItem.setItemCardId(null);
        playerItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
        playerItemMapper.insert(playerItem);
        return "获得水晶爱心：已花费1社交点";
    }

    @Override
    public void validateCrystalHeartChallenge(GameSession gameSession, GamePlayer gamePlayer, GameBossDetail boss) {
        if (boss.getReleasedByPlayerId() == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "黑晶王没有释放者，无法定位目标");
        }
        GamePlayer owner = gamePlayerMapper.selectById(boss.getReleasedByPlayerId());
        if (owner == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "黑晶王释放者不存在");
        }
        if (distance(gameSession.getMapConfigId(), gamePlayer.getCurrentCellId(), owner.getCurrentCellId()) > CRYSTAL_HEART_RANGE) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "需要在黑晶王两格范围内使用水晶爱心");
        }
    }

    @Override
    public SombraDefeatRewardResult applyDefeatRewards(GameSession gameSession, GamePlayer challenger, GameBossDetail boss) {
        List<String> logs = new ArrayList<>();
        GamePlayer owner = boss.getReleasedByPlayerId() == null ? null : gamePlayerMapper.selectById(boss.getReleasedByPlayerId());
        List<GamePlayer> players = gamePlayerMapper.selectByGameId(gameSession.getId());
        List<GamePlayer> righteousPlayers = new ArrayList<>();
        for (GamePlayer player : players) {
            if (owner == null || !player.getId().equals(owner.getId())) {
                righteousPlayers.add(player);
            }
        }
        int challengerCoinsReward = 0;
        if (owner != null && !righteousPlayers.isEmpty()) {
            int ownerCoins = safeInt(owner.getCoins());
            int baseShare = ownerCoins / righteousPlayers.size();
            int remainder = ownerCoins % righteousPlayers.size();
            gamePlayerMapper.updateCoins(owner.getId(), 0);
            for (GamePlayer player : righteousPlayers) {
                int share = baseShare + (remainder > 0 ? 1 : 0);
                if (remainder > 0) {
                    remainder--;
                }
                if (player.getId().equals(challenger.getId())) {
                    challengerCoinsReward += share;
                } else {
                    gamePlayerMapper.updateCoins(player.getId(), safeInt(player.getCoins()) + share);
                }
                logs.add("黑晶王击败奖励：玩家" + player.getId() + "分得" + share + "金币");
            }
        }
        logs.add("黑晶王击败奖励：击败者玩家" + challenger.getId() + "获得1次随机伙伴或4声望选择");
        bossRewardChoiceService.createRandomPartnerOrPrestigeChoice(
                gameSession,
                boss.getId(),
                challenger.getId(),
                1,
                logs
        );
        return new SombraDefeatRewardResult(challengerCoinsReward, 0, logs);
    }

    private GameBossDetail selectActiveSombra(Long gameId) {
        for (GameBossDetail boss : gameBossMapper.selectDetailsByGame(gameId)) {
            if (BOSS_CODE_SOMBRA.equals(boss.getBossCode())
                    && BossConstants.BOSS_STATUS_ACTIVE.equals(boss.getStatus())) {
                return boss;
            }
        }
        return null;
    }

    private int distance(Long mapId, Long fromCellId, Long toCellId) {
        if (fromCellId.equals(toCellId)) {
            return 0;
        }
        Map<Long, List<Long>> graph = new HashMap<>();
        for (MapEdge edge : mapEdgeMapper.selectByMapId(mapId)) {
            if (!Integer.valueOf(1).equals(edge.getPassable())) {
                continue;
            }
            graph.computeIfAbsent(edge.getFromCellId(), key -> new ArrayList<>()).add(edge.getToCellId());
            graph.computeIfAbsent(edge.getToCellId(), key -> new ArrayList<>()).add(edge.getFromCellId());
        }
        Queue<Long> queue = new ArrayDeque<>();
        Map<Long, Integer> distanceByCell = new HashMap<>();
        Set<Long> visited = new HashSet<>();
        queue.add(fromCellId);
        distanceByCell.put(fromCellId, 0);
        visited.add(fromCellId);
        while (!queue.isEmpty()) {
            Long current = queue.poll();
            int currentDistance = distanceByCell.get(current);
            for (Long next : graph.getOrDefault(current, List.of())) {
                if (!visited.add(next)) {
                    continue;
                }
                int nextDistance = currentDistance + 1;
                if (next.equals(toCellId)) {
                    return nextDistance;
                }
                distanceByCell.put(next, nextDistance);
                queue.add(next);
            }
        }
        return Integer.MAX_VALUE;
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }
        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.equalsIgnoreCase(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }
}
