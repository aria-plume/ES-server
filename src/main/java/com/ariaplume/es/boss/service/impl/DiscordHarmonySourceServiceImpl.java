package com.ariaplume.es.boss.service.impl;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.entity.GameBossPendingEffect;
import com.ariaplume.es.boss.mapper.GameBossPendingEffectMapper;
import com.ariaplume.es.boss.service.DiscordHarmonySourceService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.GameMapEffectState;
import com.ariaplume.es.effect.mapper.GameMapEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.shop.service.PlayerInventoryService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class DiscordHarmonySourceServiceImpl implements DiscordHarmonySourceService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_RESOLVED = "RESOLVED";
    private static final int ANY_CELL_PLAYER_COUNT_THRESHOLD = 4;
    private static final Set<String> BUILDING_TAGS = Set.of(
            "BUILDING",
            "START",
            "CITY_HALL",
            "QUEST_BOARD",
            "WORK",
            "SHOP",
            "BOSS_SUMMON",
            "PARTNER_SUMMON"
    );

    private final GameMapEffectStateMapper gameMapEffectStateMapper;
    private final GameBossPendingEffectMapper gameBossPendingEffectMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final MapCellMapper mapCellMapper;
    private final ItemConfigMapper itemConfigMapper;
    private final PlayerItemMapper playerItemMapper;
    private final PlayerInventoryService playerInventoryService;

    public DiscordHarmonySourceServiceImpl(GameMapEffectStateMapper gameMapEffectStateMapper,
                                           GameBossPendingEffectMapper gameBossPendingEffectMapper,
                                           GamePlayerMapper gamePlayerMapper,
                                           MapCellMapper mapCellMapper,
                                           ItemConfigMapper itemConfigMapper,
                                           PlayerItemMapper playerItemMapper,
                                           PlayerInventoryService playerInventoryService) {
        this.gameMapEffectStateMapper = gameMapEffectStateMapper;
        this.gameBossPendingEffectMapper = gameBossPendingEffectMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.mapCellMapper = mapCellMapper;
        this.itemConfigMapper = itemConfigMapper;
        this.playerItemMapper = playerItemMapper;
        this.playerInventoryService = playerInventoryService;
    }

    @Override
    public void createHideHarmonySourcePendingEffect(GameSession gameSession,
                                                     GamePlayer sourcePlayer,
                                                     GameBossDetail boss,
                                                     List<String> logs) {
        if (gameSession == null || sourcePlayer == null || boss == null) {
            addLog(logs, "谐律之源隐藏效果缺少上下文，暂时无法处理");
            return;
        }
        if (hasActiveHarmonySourceMarker(gameSession)) {
            addLog(logs, "谐律之源已经藏在地图上");
            return;
        }
        GameBossPendingEffect pending = new GameBossPendingEffect();
        pending.setGameId(gameSession.getId());
        pending.setPlayerId(sourcePlayer.getId());
        pending.setGameBossId(boss.getId());
        pending.setEffectId(HIDE_HARMONY_SOURCE_PENDING_EFFECT_ID);
        pending.setStatus(STATUS_ACTIVE);
        int inserted = gameBossPendingEffectMapper.insertIgnore(pending);
        if (inserted > 0) {
            addLog(logs, "无序需要秘密选择一个格子隐藏谐律之源");
        }
    }

    @Override
    public boolean hasPendingHideHarmonySource(GameSession gameSession, GamePlayer gamePlayer) {
        if (gameSession == null || gamePlayer == null) {
            return false;
        }
        return gameBossPendingEffectMapper.countActiveByGamePlayer(
                gameSession.getId(),
                gamePlayer.getId()
        ) > 0;
    }

    @Override
    public String resolveHideHarmonySource(GameSession gameSession,
                                           GamePlayer gamePlayer,
                                           Long pendingEffectId,
                                           Long targetCellId) {
        GameBossPendingEffect pending = pendingEffectId == null
                ? gameBossPendingEffectMapper.selectFirstActiveByGamePlayer(gameSession.getId(), gamePlayer.getId())
                : gameBossPendingEffectMapper.selectActiveById(pendingEffectId, gameSession.getId(), gamePlayer.getId());
        if (pending == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no pending boss effect");
        }
        if (!HIDE_HARMONY_SOURCE_PENDING_EFFECT_ID.equals(pending.getEffectId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "unsupported pending boss effect");
        }
        if (hasActiveHarmonySourceMarker(gameSession)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "harmony source is already hidden");
        }

        MapCell targetCell = mapCellMapper.selectById(targetCellId);
        validateHiddenCell(gameSession, targetCell);
        hideHarmonySourceAtCell(gameSession, gamePlayer, targetCell);

        String message = "无序已秘密选定谐律之源的隐藏格";
        gameBossPendingEffectMapper.updateStatus(pending.getId(), STATUS_RESOLVED, message);
        return message;
    }

    @Override
    public void claimHarmonySourceIfPresent(GameSession gameSession,
                                            GamePlayer gamePlayer,
                                            Long arrivedCellId,
                                            List<String> logs) {
        if (arrivedCellId == null) {
            return;
        }
        List<GameMapEffectState> activeMarkers = gameMapEffectStateMapper.selectActiveByGameAndEffect(
                gameSession.getId(),
                HIDDEN_HARMONY_SOURCE_EFFECT_ID
        );
        for (GameMapEffectState marker : activeMarkers) {
            if (!arrivedCellId.equals(marker.getTargetCellId())) {
                continue;
            }
            if (!tryGrantHarmonySource(gamePlayer, logs)) {
                return;
            }
            gameMapEffectStateMapper.expireById(marker.getId());
            addLog(logs, "你找到了谐律之源，它已加入你的手牌");
            return;
        }
    }

    private void validateHiddenCell(GameSession gameSession, MapCell targetCell) {
        if (targetCell == null || !gameSession.getMapConfigId().equals(targetCell.getMapId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "targetCellId is invalid");
        }
        int playerCount = gamePlayerMapper.selectByGameId(gameSession.getId()).size();
        if (playerCount <= ANY_CELL_PLAYER_COUNT_THRESHOLD && !isBuildingCell(targetCell)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "4人及以下只能把谐律之源藏在建筑格");
        }
    }

    private void hideHarmonySourceAtCell(GameSession gameSession, GamePlayer sourcePlayer, MapCell targetCell) {
        GameMapEffectState effectState = new GameMapEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setMapId(gameSession.getMapConfigId());
        effectState.setSourcePlayerId(sourcePlayer.getId());
        effectState.setSourceItemId(null);
        effectState.setTargetCellId(targetCell.getId());
        effectState.setSpecialEffectId(HIDDEN_HARMONY_SOURCE_EFFECT_ID);
        effectState.setRangeDistance(0);
        effectState.setDifficultyModifier(0);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(safeRound(gameSession));
        effectState.setStartTurnSeq(safeTurnSeq(gameSession));
        effectState.setExpireRound(null);
        effectState.setExpireTurnSeq(null);
        gameMapEffectStateMapper.insert(effectState);
    }

    private boolean hasActiveHarmonySourceMarker(GameSession gameSession) {
        return !gameMapEffectStateMapper.selectActiveByGameAndEffect(
                gameSession.getId(),
                HIDDEN_HARMONY_SOURCE_EFFECT_ID
        ).isEmpty();
    }

    private boolean tryGrantHarmonySource(GamePlayer gamePlayer, List<String> logs) {
        ItemConfig harmonySource = itemConfigMapper.selectBySpecialEffectId(HARMONY_SOURCE_ITEM_EFFECT_ID);
        if (harmonySource == null) {
            addLog(logs, "谐律之源道具配置不存在，暂时无法领取");
            return false;
        }
        try {
            playerInventoryService.validateCanGainItem(gamePlayer, 1);
        } catch (BusinessException exception) {
            addLog(logs, "谐律之源藏在这里，但你的负重已满，请整理道具后再来");
            return false;
        }

        PlayerItem playerItem = new PlayerItem();
        playerItem.setGameId(gamePlayer.getGameId());
        playerItem.setPlayerId(gamePlayer.getId());
        playerItem.setItemId(harmonySource.getId());
        playerItem.setItemCardId(null);
        playerItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
        playerItemMapper.insert(playerItem);
        return true;
    }

    private boolean isBuildingCell(MapCell cell) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }
        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (BUILDING_TAGS.contains(tag.trim().toUpperCase())) {
                return true;
            }
        }
        return false;
    }

    private int safeRound(GameSession gameSession) {
        return gameSession.getCurrentRound() == null ? 1 : gameSession.getCurrentRound();
    }

    private long safeTurnSeq(GameSession gameSession) {
        return gameSession.getCurrentTurnSeq() == null ? 1L : gameSession.getCurrentTurnSeq();
    }

    private void addLog(List<String> logs, String message) {
        if (logs != null && message != null && !message.isBlank()) {
            logs.add(message);
        }
    }
}
