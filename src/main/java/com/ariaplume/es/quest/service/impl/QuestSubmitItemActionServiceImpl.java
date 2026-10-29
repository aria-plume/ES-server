package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.service.QuestSubmitItemActionService;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.service.result.QuestSubmitItemActionResult;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.rule.condition.ConditionChecker;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.shop.vo.ItemUseResultVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class QuestSubmitItemActionServiceImpl implements QuestSubmitItemActionService {

    private static final String ITEM_CARD_DISCARD_REASON_QUEST_SUBMIT = "QUEST_SUBMIT";
    private static final String EVENT_DRIVEN_STATION_FOOD_QUEST = "OFFICIAL_QUEST_023";

    private final PlayerQuestMapper playerQuestMapper;
    private final PlayerItemMapper playerItemMapper;
    private final ItemConfigMapper itemConfigMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final QuestTriggerService questTriggerService;
    private final QuestConfigMapper questConfigMapper;
    private final ConditionChecker conditionChecker;
    private final GameSessionMapper gameSessionMapper;

    public QuestSubmitItemActionServiceImpl(PlayerQuestMapper playerQuestMapper,
                                            PlayerItemMapper playerItemMapper,
                                            ItemConfigMapper itemConfigMapper,
                                            GameItemCardMapper gameItemCardMapper,
                                            QuestTriggerService questTriggerService,
                                            QuestConfigMapper questConfigMapper,
                                            ConditionChecker conditionChecker,
                                            GameSessionMapper gameSessionMapper) {
        this.playerQuestMapper = playerQuestMapper;
        this.playerItemMapper = playerItemMapper;
        this.itemConfigMapper = itemConfigMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.questTriggerService = questTriggerService;
        this.questConfigMapper = questConfigMapper;
        this.conditionChecker = conditionChecker;
        this.gameSessionMapper = gameSessionMapper;
    }

    @Override
    @Transactional
    public QuestSubmitItemActionResult submitItem(Long gameId,
                                                  GamePlayer gamePlayer,
                                                  Long stateVersion,
                                                  Map<String, Object> payload) {
        Long questId = resolveOptionalLong(payload, "questId");
        PlayerQuestDetail questDetail = playerQuestMapper.selectInProgressDetailByTriggerType(
                gameId,
                gamePlayer.getId(),
                QuestTriggerTypes.SUBMIT_ITEM,
                questId
        );
        if (questDetail == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no accepted item submit quest");
        }

        PlayerItem playerItem = resolveSubmittedItem(gamePlayer, questDetail, payload);
        ItemConfig itemConfig = getEnabledItemConfig(playerItem.getItemId());
        validateSubmittedItem(questDetail, playerItem, itemConfig);
        QuestConfig questConfig = questConfigMapper.selectById(questDetail.getQuestId());
        if (questConfig == null
                || !conditionChecker.checkQuest(gamePlayer, questConfig, gamePlayer.getCurrentSocialPoints()).isPassed()
                || !isAcceptedLongEnough(gamePlayer.getGameId(), questDetail)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "quest submit conditions are not satisfied");
        }

        int coinsBefore = gamePlayer.getCoins() == null ? 0 : gamePlayer.getCoins();
        int prestigeBefore = gamePlayer.getPrestige() == null ? 0 : gamePlayer.getPrestige();
        int socialPoints = gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints();
        playerItemMapper.updateLocation(playerItem.getId(), ItemConstants.ITEM_LOCATION_DISCARD);
        if (playerItem.getItemCardId() != null) {
            gameItemCardMapper.discardCard(playerItem.getItemCardId(), ITEM_CARD_DISCARD_REASON_QUEST_SUBMIT);
        }
        QuestTriggerResult triggerResult = EVENT_DRIVEN_STATION_FOOD_QUEST.equals(questDetail.getQuestCode())
                ? new QuestTriggerResult(coinsBefore, prestigeBefore, java.util.List.of(), java.util.List.of())
                : questTriggerService.triggerQuest(
                        gameId, gamePlayer, questDetail.getQuestId(), QuestTriggerTypes.SUBMIT_ITEM,
                        coinsBefore, prestigeBefore, socialPoints, stateVersion
                );
        if (!EVENT_DRIVEN_STATION_FOOD_QUEST.equals(questDetail.getQuestCode())
                && triggerResult.getQuestUpdates().isEmpty()) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "quest submit conditions are not satisfied");
        }

        ItemUseResultVO itemUse = new ItemUseResultVO(
                playerItem.getId(),
                itemConfig.getId(),
                itemConfig.getItemName(),
                itemConfig.getItemType(),
                ItemConstants.ITEM_LOCATION_DISCARD,
                null,
                0,
                gamePlayer.getCurrentSpeedPoints() == null ? 0 : gamePlayer.getCurrentSpeedPoints()
        );
        String message = "submitted item for quest: " + questDetail.getQuestName();
        return new QuestSubmitItemActionResult(
                itemUse, triggerResult, message, questDetail.getQuestId(), questDetail.getQuestCode());
    }

    private PlayerItem resolveSubmittedItem(GamePlayer gamePlayer,
                                            PlayerQuestDetail questDetail,
                                            Map<String, Object> payload) {
        Long playerItemId = resolveOptionalLong(payload, "playerItemId");
        if (playerItemId != null) {
            PlayerItem selected = playerItemMapper.selectById(playerItemId);
            if (selected == null
                    || !gamePlayer.getGameId().equals(selected.getGameId())
                    || !gamePlayer.getId().equals(selected.getPlayerId())
                    || !isSubmittableLocation(selected.getLocation())) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "submitted item is not available");
            }
            return selected;
        }

        if (questDetail.getRequiredItemId() != null) {
            return requireFound(playerItemMapper.selectOwnedItem(
                    gamePlayer.getGameId(),
                    gamePlayer.getId(),
                    questDetail.getRequiredItemId()
            ));
        }
        if (hasText(questDetail.getRequiredItemCategory())) {
            return requireFound(playerItemMapper.selectOwnedItemByCategory(
                    gamePlayer.getGameId(),
                    gamePlayer.getId(),
                    questDetail.getRequiredItemCategory().trim()
            ));
        }
        return requireFound(playerItemMapper.selectStealableItem(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                null
        ));
    }

    private PlayerItem requireFound(PlayerItem playerItem) {
        if (playerItem == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no matching item to submit");
        }
        return playerItem;
    }

    private void validateSubmittedItem(PlayerQuestDetail questDetail,
                                       PlayerItem playerItem,
                                       ItemConfig itemConfig) {
        if (!isSubmittableLocation(playerItem.getLocation())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "submitted item is not available");
        }
        if (questDetail.getRequiredItemId() != null && !questDetail.getRequiredItemId().equals(playerItem.getItemId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "submitted item does not match quest requirement");
        }
        if (hasText(questDetail.getRequiredItemCategory())) {
            String effectiveItemCategory = playerItemMapper.selectEffectiveItemCategory(
                    playerItem.getGameId(),
                    playerItem.getPlayerId(),
                    playerItem.getId()
            );
            if (!questDetail.getRequiredItemCategory().trim().equals(effectiveItemCategory)) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "submitted item category does not match quest requirement");
            }
        }
    }

    private ItemConfig getEnabledItemConfig(Long itemId) {
        ItemConfig itemConfig = itemConfigMapper.selectById(itemId);
        if (itemConfig == null || !Integer.valueOf(1).equals(itemConfig.getEnabled())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "item config is not available");
        }
        return itemConfig;
    }

    private boolean isSubmittableLocation(String location) {
        return ItemConstants.ITEM_LOCATION_HAND.equals(location)
                || ItemConstants.ITEM_LOCATION_EQUIPPED.equals(location);
    }

    private boolean isAcceptedLongEnough(Long gameId, PlayerQuestDetail questDetail) {
        int requiredTurns = questDetail.getRequiredMinTurnsAfterAccept() == null
                ? 0
                : questDetail.getRequiredMinTurnsAfterAccept();
        if (requiredTurns <= 0) {
            return true;
        }
        if (questDetail.getAcceptedTurnSeq() == null) {
            return false;
        }
        GameSession gameSession = gameSessionMapper.selectById(gameId);
        return gameSession != null
                && gameSession.getCurrentTurnSeq() != null
                && gameSession.getCurrentTurnSeq() - questDetail.getAcceptedTurnSeq() >= requiredTurns;
    }

    private Long resolveOptionalLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return null;
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid action");
            }
        }
        return null;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
