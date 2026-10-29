package com.ariaplume.es.boss.service.impl;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.service.BossRewardChoiceService;
import com.ariaplume.es.boss.service.TirekService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class TirekServiceImpl implements TirekService {

    private static final String PAYLOAD_PLAYER_ITEM_ID = "playerItemId";
    private static final int BASE_REQUIRED_ITEMS = 4;
    private static final int BASE_PLAYER_COUNT = 2;
    private static final int ALL_RIGHTEOUS_PRESTIGE_REWARD = 3;

    private final PlayerItemMapper playerItemMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final BossRewardChoiceService bossRewardChoiceService;

    public TirekServiceImpl(PlayerItemMapper playerItemMapper,
                            GamePlayerMapper gamePlayerMapper,
                            BossRewardChoiceService bossRewardChoiceService) {
        this.playerItemMapper = playerItemMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.bossRewardChoiceService = bossRewardChoiceService;
    }

    @Override
    public int resolveRequiredSubmittedItems(GameSession gameSession) {
        int playerCount = gamePlayerMapper.selectByGameId(gameSession.getId()).size();
        return BASE_REQUIRED_ITEMS + Math.max(0, playerCount - BASE_PLAYER_COUNT);
    }

    @Override
    @Transactional
    public void validateAndConsumeSubmittedItem(GameSession gameSession,
                                                GamePlayer gamePlayer,
                                                GameBossDetail gameBoss,
                                                Map<String, Object> payload,
                                                List<String> effectLogs) {
        Long playerItemId = resolvePlayerItemId(payload);
        PlayerItem playerItem = playerItemMapper.selectById(playerItemId);
        if (playerItem == null
                || !gameSession.getId().equals(playerItem.getGameId())
                || !gamePlayer.getId().equals(playerItem.getPlayerId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "无效的提交道具");
        }
        if (!ItemConstants.ITEM_LOCATION_HAND.equals(playerItem.getLocation())
                && !ItemConstants.ITEM_LOCATION_EQUIPPED.equals(playerItem.getLocation())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "只能提交手牌或装备栏中的道具");
        }

        playerItemMapper.updateLocation(playerItem.getId(), ItemConstants.ITEM_LOCATION_USED);
        addLog(effectLogs, "提雷克主线：玩家" + gamePlayer.getId() + "向宝箱提交了一个道具");
    }

    @Override
    @Transactional
    public int applyDefeatRewards(GameSession gameSession,
                                  GamePlayer challenger,
                                  GameBossDetail bossDetail,
                                  List<Long> topProgressPlayerIds,
                                  List<String> effectLogs) {
        int challengerReward = 0;
        for (GamePlayer player : gamePlayerMapper.selectByGameId(gameSession.getId())) {
            if (isBossOwner(bossDetail, player)) {
                continue;
            }
            int reward = ALL_RIGHTEOUS_PRESTIGE_REWARD;
            if (player.getId().equals(challenger.getId())) {
                challengerReward += reward;
            } else {
                int prestigeBefore = player.getPrestige() == null ? 0 : player.getPrestige();
                gamePlayerMapper.updatePrestige(player.getId(), prestigeBefore + reward);
            }
            addLog(effectLogs, "提雷克击败奖励：玩家" + player.getId() + "获得" + reward + "声望");
        }
        createTopProgressRewardChoices(gameSession, bossDetail, topProgressPlayerIds, effectLogs);
        return challengerReward;
    }

    private void createTopProgressRewardChoices(GameSession gameSession,
                                                GameBossDetail bossDetail,
                                                List<Long> topProgressPlayerIds,
                                                List<String> effectLogs) {
        if (topProgressPlayerIds == null || topProgressPlayerIds.isEmpty()) {
            return;
        }
        for (Long playerId : topProgressPlayerIds) {
            if (playerId == null || isBossOwnerId(bossDetail, playerId)) {
                continue;
            }
            bossRewardChoiceService.createRandomPartnerOrPrestigeChoice(
                    gameSession,
                    bossDetail.getId(),
                    playerId,
                    1,
                    effectLogs
            );
        }
    }

    private Long resolvePlayerItemId(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey(PAYLOAD_PLAYER_ITEM_ID) || payload.get(PAYLOAD_PLAYER_ITEM_ID) == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "playerItemId is required");
        }
        Object rawValue = payload.get(PAYLOAD_PLAYER_ITEM_ID);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid playerItemId");
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid playerItemId");
    }

    private boolean isBossOwner(GameBossDetail bossDetail, GamePlayer player) {
        return bossDetail.getReleasedByPlayerId() != null
                && bossDetail.getReleasedByPlayerId().equals(player.getId());
    }

    private boolean isBossOwnerId(GameBossDetail bossDetail, Long playerId) {
        return bossDetail.getReleasedByPlayerId() != null
                && bossDetail.getReleasedByPlayerId().equals(playerId);
    }

    private void addLog(List<String> logs, String message) {
        if (logs != null && message != null && !message.isBlank()) {
            logs.add(message);
        }
    }
}
