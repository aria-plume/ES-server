package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.partner.entity.PartnerRecruitCondition;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.mapper.GamePartnerCardMapper;
import com.ariaplume.es.partner.mapper.PartnerRecruitConditionMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.service.QuestExchangeActionService;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.service.result.QuestExchangeActionResult;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class QuestExchangeActionServiceImpl implements QuestExchangeActionService {

    private static final String EXCHANGE_TYPE_ITEM = "ITEM";
    private static final String EXCHANGE_TYPE_PARTNER = "PARTNER";
    private static final String DEFAULT_PRESTIGE_CONDITION = "DEFAULT_PRESTIGE";
    private static final int DEFAULT_EXCHANGE_SOCIAL_COST = 1;

    private final GamePlayerMapper gamePlayerMapper;
    private final MapCellMapper mapCellMapper;
    private final PlayerQuestMapper playerQuestMapper;
    private final PlayerItemMapper playerItemMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final GamePartnerCardMapper gamePartnerCardMapper;
    private final PartnerRecruitConditionMapper partnerRecruitConditionMapper;
    private final QuestTriggerService questTriggerService;
    private final PartnerSkillRuleService partnerSkillRuleService;
    private final com.ariaplume.es.game.mapper.GameSessionMapper gameSessionMapper;
    private final com.ariaplume.es.shop.mapper.ItemConfigMapper itemConfigMapper;
    private final com.ariaplume.es.partner.mapper.PartnerConfigMapper partnerConfigMapper;

    public QuestExchangeActionServiceImpl(GamePlayerMapper gamePlayerMapper,
                                          MapCellMapper mapCellMapper,
                                          PlayerQuestMapper playerQuestMapper,
                                          PlayerItemMapper playerItemMapper,
                                          GameItemCardMapper gameItemCardMapper,
                                          PlayerPartnerMapper playerPartnerMapper,
                                          GamePartnerCardMapper gamePartnerCardMapper,
                                          PartnerRecruitConditionMapper partnerRecruitConditionMapper,
                                          QuestTriggerService questTriggerService,
                                          PartnerSkillRuleService partnerSkillRuleService,
                                          com.ariaplume.es.game.mapper.GameSessionMapper gameSessionMapper,
                                          com.ariaplume.es.shop.mapper.ItemConfigMapper itemConfigMapper,
                                          com.ariaplume.es.partner.mapper.PartnerConfigMapper partnerConfigMapper) {
        this.gamePlayerMapper = gamePlayerMapper;
        this.mapCellMapper = mapCellMapper;
        this.playerQuestMapper = playerQuestMapper;
        this.playerItemMapper = playerItemMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.gamePartnerCardMapper = gamePartnerCardMapper;
        this.partnerRecruitConditionMapper = partnerRecruitConditionMapper;
        this.questTriggerService = questTriggerService;
        this.partnerSkillRuleService = partnerSkillRuleService;
        this.gameSessionMapper = gameSessionMapper;
        this.itemConfigMapper = itemConfigMapper;
        this.partnerConfigMapper = partnerConfigMapper;
    }

    @Override
    @Transactional
    public QuestExchangeActionResult exchange(Long gameId,
                                              GamePlayer gamePlayer,
                                              Long stateVersion,
                                              Map<String, Object> payload) {
        Long questId = resolveOptionalLong(payload, "questId");
        PlayerQuestDetail questDetail = playerQuestMapper.selectInProgressDetailByTriggerType(
                gameId,
                gamePlayer.getId(),
                QuestTriggerTypes.QUEST_EXCHANGE,
                questId
        );
        if (questDetail == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no accepted exchange quest");
        }
        gamePlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        if (gamePlayer == null || !gameId.equals(gamePlayer.getGameId())) {
            throw new IllegalStateException("任务交换玩家状态缺失");
        }
        validateQuestCell(gamePlayer, questDetail);
        int socialCost = partnerSkillRuleService.resolveQuestExchangeSocialCost(
                gameId,
                gamePlayer.getId(),
                DEFAULT_EXCHANGE_SOCIAL_COST
        );
        int currentSocial = safeInt(gamePlayer.getCurrentSocialPoints());
        if (currentSocial < socialCost) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "not enough social points");
        }

        Long targetPlayerId = resolveRequiredLong(payload, "targetPlayerId");
        GamePlayer targetPlayer = validateTargetPlayer(gameId, gamePlayer, targetPlayerId);
        String exchangeType = resolveExchangeType(payload);
        var changes = new java.util.ArrayList<com.ariaplume.es.quest.service.result.QuestActionChange>();
        if (EXCHANGE_TYPE_ITEM.equals(exchangeType)) {
            exchangeItems(gamePlayer, targetPlayer, payload, questDetail, changes);
        } else if (EXCHANGE_TYPE_PARTNER.equals(exchangeType)) {
            exchangePartners(gamePlayer, targetPlayer, payload, questDetail, changes);
        } else {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "exchangeType must be ITEM or PARTNER");
        }
        int socialAfterCost = currentSocial - socialCost;
        if (socialCost > 0) {
            requireWrite(gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfterCost));
            gamePlayer.setCurrentSocialPoints(socialAfterCost);
        }

        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        if (latestPlayer == null) throw new IllegalStateException("任务交换后的玩家状态缺失");
        GamePlayer rewardBasePlayer = latestPlayer;
        int coinsBefore = safeInt(rewardBasePlayer.getCoins());
        int prestigeBefore = safeInt(rewardBasePlayer.getPrestige());
        int socialBefore = safeInt(rewardBasePlayer.getCurrentSocialPoints());
        com.ariaplume.es.quest.event.QuestActionEvents.resource(changes, rewardBasePlayer, questDetail, "QUEST_EXCHANGE",
                "SOCIAL", currentSocial, socialBefore);
        com.ariaplume.es.quest.event.QuestActionEvents.record(gameSessionMapper.selectById(gameId), rewardBasePlayer,
                stateVersion, changes, gamePlayerMapper);
        QuestTriggerResult questTriggerResult = questTriggerService.triggerQuest(
                gameId,
                rewardBasePlayer,
                questDetail.getQuestId(),
                QuestTriggerTypes.QUEST_EXCHANGE,
                coinsBefore,
                prestigeBefore,
                socialBefore,
                stateVersion
        );
        String message = "Player " + gamePlayer.getId() + " exchanged "
                + exchangeType.toLowerCase() + " with player " + targetPlayerId
                + " for quest: " + questDetail.getQuestName();
        return new QuestExchangeActionResult(
                questTriggerResult,
                exchangeType,
                targetPlayerId,
                message
        ).withChanges(changes);
    }

    private void exchangeItems(GamePlayer gamePlayer, GamePlayer targetPlayer, Map<String, Object> payload,
                               PlayerQuestDetail quest, List<com.ariaplume.es.quest.service.result.QuestActionChange> changes) {
        Long playerItemId = resolveRequiredLong(payload, "playerItemId");
        Long targetPlayerItemId = resolveRequiredLong(payload, "targetPlayerItemId");
        PlayerItem ownItem = validateOwnedItem(gamePlayer, playerItemId);
        PlayerItem targetItem = validateOwnedItem(targetPlayer, targetPlayerItemId);
        String ownCardStatus = ownItem.getItemCardId() == null ? null
                : gameItemCardMapper.selectById(ownItem.getItemCardId()).getCardStatus();
        String targetCardStatus = targetItem.getItemCardId() == null ? null
                : gameItemCardMapper.selectById(targetItem.getItemCardId()).getCardStatus();

        requireWrite(playerItemMapper.transferOwner(ownItem.getId(), targetPlayer.getId(), ItemConstants.ITEM_LOCATION_HAND));
        requireWrite(playerItemMapper.transferOwner(targetItem.getId(), gamePlayer.getId(), ItemConstants.ITEM_LOCATION_HAND));
        if (ownItem.getItemCardId() != null) {
            requireWrite(gameItemCardMapper.moveToPlayer(
                    ownItem.getItemCardId(),
                    targetPlayer.getId(),
                    ownItem.getId(),
                    ItemConstants.ITEM_LOCATION_HAND
            ));
        }
        if (targetItem.getItemCardId() != null) {
            requireWrite(gameItemCardMapper.moveToPlayer(
                    targetItem.getItemCardId(),
                    gamePlayer.getId(),
                    targetItem.getId(),
                    ItemConstants.ITEM_LOCATION_HAND
            ));
        }
        itemTransfer(changes, quest, ownItem, targetPlayer, ownCardStatus);
        itemTransfer(changes, quest, targetItem, gamePlayer, targetCardStatus);
    }

    private void exchangePartners(GamePlayer gamePlayer, GamePlayer targetPlayer, Map<String, Object> payload,
                                  PlayerQuestDetail quest, List<com.ariaplume.es.quest.service.result.QuestActionChange> changes) {
        Long playerPartnerId = resolveRequiredLong(payload, "playerPartnerId");
        Long targetPlayerPartnerId = resolveRequiredLong(payload, "targetPlayerPartnerId");
        PlayerPartner ownPartner = validateOwnedPartner(gamePlayer, playerPartnerId);
        PlayerPartner targetPartner = validateOwnedPartner(targetPlayer, targetPlayerPartnerId);
        String ownCardStatus = ownPartner.getPartnerCardId() == null ? null
                : gamePartnerCardMapper.selectById(ownPartner.getPartnerCardId()).getCardStatus();
        String targetCardStatus = targetPartner.getPartnerCardId() == null ? null
                : gamePartnerCardMapper.selectById(targetPartner.getPartnerCardId()).getCardStatus();

        int ownPrestigeCost = resolveDefaultPrestigeCost(ownPartner.getPartnerId());
        int targetPrestigeCost = resolveDefaultPrestigeCost(targetPartner.getPartnerId());
        if (targetPrestigeCost > ownPrestigeCost) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target partner star level is too high");
        }

        requireWrite(playerPartnerMapper.transferOwner(ownPartner.getId(), targetPlayer.getId()));
        requireWrite(playerPartnerMapper.transferOwner(targetPartner.getId(), gamePlayer.getId()));
        if (ownPartner.getPartnerCardId() != null) {
            requireWrite(gamePartnerCardMapper.moveToPlayer(
                    ownPartner.getPartnerCardId(),
                    targetPlayer.getId(),
                    ownPartner.getId()
            ));
        }
        if (targetPartner.getPartnerCardId() != null) {
            requireWrite(gamePartnerCardMapper.moveToPlayer(
                    targetPartner.getPartnerCardId(),
                    gamePlayer.getId(),
                    targetPartner.getId()
            ));
        }
        partnerTransfer(changes, quest, ownPartner, targetPlayer, ownCardStatus);
        partnerTransfer(changes, quest, targetPartner, gamePlayer, targetCardStatus);
    }

    private void itemTransfer(List<com.ariaplume.es.quest.service.result.QuestActionChange> changes,
                               PlayerQuestDetail quest, PlayerItem before, GamePlayer newOwner, String cardBeforeStatus) {
        var config = itemConfigMapper.selectById(before.getItemId());
        var after = playerItemMapper.selectById(before.getId());
        if (config == null || after == null || !newOwner.getId().equals(after.getPlayerId())) {
            throw new IllegalStateException("任务交换道具身份或归属异常");
        }
        var data = com.ariaplume.es.quest.event.QuestActionEvents.source(quest, "QUEST_EXCHANGE");
        data.put("playerItemId", before.getId()); data.put("itemId", before.getItemId());
        data.put("itemCode", null); data.put("gameItemCardId", before.getItemCardId());
        data.put("fromOwnerPlayerId", before.getPlayerId()); data.put("toOwnerPlayerId", after.getPlayerId());
        data.put("fromLocation", before.getLocation()); data.put("toLocation", after.getLocation());
        data.put("fromCardStatus", cardBeforeStatus);
        data.put("toCardStatus", before.getItemCardId() == null ? null
                : gameItemCardMapper.selectById(before.getItemCardId()).getCardStatus());
        changes.add(new com.ariaplume.es.quest.service.result.QuestActionChange(
                com.ariaplume.es.history.constant.GameEventTypes.ITEM_TRANSFERRED, newOwner.getId(),
                "PLAYER_ITEM", before.getId(), null, config.getItemName(), "ITEM", before.getItemId(), null,
                "ITEM_OWNER", null, data));
    }

    private void partnerTransfer(List<com.ariaplume.es.quest.service.result.QuestActionChange> changes,
                                  PlayerQuestDetail quest, PlayerPartner before, GamePlayer newOwner, String cardBeforeStatus) {
        var config = partnerConfigMapper.selectById(before.getPartnerId());
        var after = playerPartnerMapper.selectOwnedById(newOwner.getGameId(), newOwner.getId(), before.getId());
        if (config == null || after == null) throw new IllegalStateException("任务交换伙伴身份缺失");
        var data = com.ariaplume.es.quest.event.QuestActionEvents.source(quest, "QUEST_EXCHANGE");
        data.put("playerPartnerId", before.getId()); data.put("partnerId", before.getPartnerId());
        data.put("partnerCode", config.getPartnerCode()); data.put("gamePartnerCardId", before.getPartnerCardId());
        data.put("fromOwnerPlayerId", before.getPlayerId()); data.put("toOwnerPlayerId", after.getPlayerId());
        data.put("fromStatus", before.getStatus()); data.put("toStatus", after.getStatus());
        data.put("effectiveTurnSeqBefore", before.getEffectiveTurnSeq());
        data.put("effectiveTurnSeqAfter", after.getEffectiveTurnSeq());
        data.put("fromCardStatus", cardBeforeStatus);
        data.put("toCardStatus", before.getPartnerCardId() == null ? null
                : gamePartnerCardMapper.selectById(before.getPartnerCardId()).getCardStatus());
        changes.add(new com.ariaplume.es.quest.service.result.QuestActionChange(
                com.ariaplume.es.history.constant.GameEventTypes.PARTNER_TRANSFERRED, newOwner.getId(),
                "PLAYER_PARTNER", before.getId(), config.getPartnerCode(), config.getPartnerName(),
                "PARTNER", before.getPartnerId(), config.getPartnerCode(), "PARTNER_OWNER", null, data));
    }

    private void requireWrite(int affected) {
        if (affected != 1) throw new IllegalStateException("任务交换状态写入失败");
    }

    private void validateQuestCell(GamePlayer gamePlayer, PlayerQuestDetail questDetail) {
        if (questDetail.getRequiredCellId() != null
                && !questDetail.getRequiredCellId().equals(gamePlayer.getCurrentCellId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "quest exchange is not available here");
        }
        if (questDetail.getRequiredCellTag() == null || questDetail.getRequiredCellTag().isBlank()) {
            return;
        }
        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        if (!hasInteractionTag(currentCell, questDetail.getRequiredCellTag())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "quest exchange is not available here");
        }
    }

    private GamePlayer validateTargetPlayer(Long gameId, GamePlayer gamePlayer, Long targetPlayerId) {
        if (gamePlayer.getId().equals(targetPlayerId)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "target player cannot be self");
        }
        GamePlayer targetPlayer = gamePlayerMapper.selectById(targetPlayerId);
        if (targetPlayer == null
                || !gameId.equals(targetPlayer.getGameId())
                || !gamePlayer.getCurrentCellId().equals(targetPlayer.getCurrentCellId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player is not on the same cell");
        }
        return targetPlayer;
    }

    private PlayerItem validateOwnedItem(GamePlayer owner, Long playerItemId) {
        PlayerItem playerItem = playerItemMapper.selectById(playerItemId);
        if (playerItem == null
                || !owner.getGameId().equals(playerItem.getGameId())
                || !owner.getId().equals(playerItem.getPlayerId())
                || !isExchangeableItemLocation(playerItem.getLocation())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "item cannot be exchanged");
        }
        if (playerItem.getItemCardId() != null) {
            var card = gameItemCardMapper.selectById(playerItem.getItemCardId());
            if (card == null || !owner.getGameId().equals(card.getGameId())
                    || !owner.getId().equals(card.getOwnerPlayerId())
                    || !playerItem.getId().equals(card.getPlayerItemId())
                    || !playerItem.getItemId().equals(card.getItemId())) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "交换道具实卡归属异常");
            }
        }
        return playerItem;
    }

    private PlayerPartner validateOwnedPartner(GamePlayer owner, Long playerPartnerId) {
        PlayerPartner playerPartner = playerPartnerMapper.selectOwnedById(
                owner.getGameId(),
                owner.getId(),
                playerPartnerId
        );
        if (playerPartner == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner cannot be exchanged");
        }
        if (playerPartner.getPartnerCardId() != null) {
            var card = gamePartnerCardMapper.selectById(playerPartner.getPartnerCardId());
            if (card == null || !owner.getGameId().equals(card.getGameId())
                    || !owner.getId().equals(card.getOwnerPlayerId())
                    || !playerPartner.getId().equals(card.getPlayerPartnerId())
                    || !playerPartner.getPartnerId().equals(card.getPartnerId())) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "交换伙伴实卡归属异常");
            }
        }
        return playerPartner;
    }

    private int resolveDefaultPrestigeCost(Long partnerId) {
        List<PartnerRecruitCondition> conditions = partnerRecruitConditionMapper.selectEnabledByPartnerId(partnerId);
        int bestCost = 0;
        for (PartnerRecruitCondition condition : conditions) {
            if (DEFAULT_PRESTIGE_CONDITION.equals(condition.getConditionType())
                    && condition.getCostPrestige() != null) {
                if (bestCost == 0 || condition.getCostPrestige() < bestCost) {
                    bestCost = condition.getCostPrestige();
                }
            }
        }
        return bestCost;
    }

    private String resolveExchangeType(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey("exchangeType")) {
            return EXCHANGE_TYPE_ITEM;
        }
        Object rawType = payload.get("exchangeType");
        if (rawType == null) {
            return EXCHANGE_TYPE_ITEM;
        }
        return rawType.toString().trim().toUpperCase();
    }

    private Long resolveRequiredLong(Map<String, Object> payload, String key) {
        Long value = resolveOptionalLong(payload, key);
        if (value == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is required");
        }
        return value;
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
                throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
            }
        }
        return null;
    }

    private boolean isExchangeableItemLocation(String location) {
        return ItemConstants.ITEM_LOCATION_HAND.equals(location)
                || ItemConstants.ITEM_LOCATION_EQUIPPED.equals(location);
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
}
