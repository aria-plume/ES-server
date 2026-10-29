package com.ariaplume.es.item.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.item.effect.ItemEffectEngine;
import com.ariaplume.es.item.effect.ItemEffectExecutionResult;
import com.ariaplume.es.item.service.PlayerItemUseService;
import com.ariaplume.es.item.service.result.PlayerItemUseExecutionResult;
import com.ariaplume.es.item.service.result.PlayerItemUseResult;
import com.ariaplume.es.item.service.result.ItemCardChange;
import com.ariaplume.es.item.skill.ItemSkillCommand;
import com.ariaplume.es.item.skill.ItemSkillResult;
import com.ariaplume.es.item.skill.ItemSkillService;
import com.ariaplume.es.partner.service.PartnerItemEffectService;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.shop.vo.ItemUseResultVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PlayerItemUseServiceImpl implements PlayerItemUseService {

    private static final int EQUIPMENT_SLOT_COUNT = 2;
    private static final String ITEM_CARD_DISCARD_REASON_USED = "USED";

    private final PlayerItemMapper playerItemMapper;
    private final ItemConfigMapper itemConfigMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final ItemSkillService itemSkillService;
    private final ItemEffectEngine itemEffectEngine;
    private final PartnerItemEffectService partnerItemEffectService;

    public PlayerItemUseServiceImpl(PlayerItemMapper playerItemMapper,
                                    ItemConfigMapper itemConfigMapper,
                                    GameItemCardMapper gameItemCardMapper,
                                    ItemSkillService itemSkillService,
                                    ItemEffectEngine itemEffectEngine,
                                    PartnerItemEffectService partnerItemEffectService) {
        this.playerItemMapper = playerItemMapper;
        this.itemConfigMapper = itemConfigMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.itemSkillService = itemSkillService;
        this.itemEffectEngine = itemEffectEngine;
        this.partnerItemEffectService = partnerItemEffectService;
    }

    @Override
    public PlayerItemUseExecutionResult playItem(GameSession gameSession,
                                                 GamePlayer gamePlayer,
                                                 Long playerItemId,
                                                 Map<String, Object> payload) {
        return executeItemAction(gameSession, gamePlayer, playerItemId, payload, Set.of(
                ItemConstants.ITEM_TYPE_CONSUMABLE,
                ItemConstants.ITEM_TYPE_EQUIPMENT,
                ItemConstants.ITEM_TYPE_SKILL
        ));
    }

    @Override
    public PlayerItemUseExecutionResult useItem(GameSession gameSession,
                                                GamePlayer gamePlayer,
                                                Long playerItemId,
                                                Map<String, Object> payload) {
        return executeItemAction(gameSession, gamePlayer, playerItemId, payload, Set.of(
                ItemConstants.ITEM_TYPE_CONSUMABLE,
                ItemConstants.ITEM_TYPE_SKILL
        ));
    }

    @Override
    public PlayerItemUseExecutionResult equipItem(GameSession gameSession,
                                                  GamePlayer gamePlayer,
                                                  Long playerItemId,
                                                  Map<String, Object> payload) {
        return executeItemAction(gameSession, gamePlayer, playerItemId, payload, Set.of(
                ItemConstants.ITEM_TYPE_EQUIPMENT
        ));
    }

    private PlayerItemUseExecutionResult executeItemAction(GameSession gameSession,
                                                           GamePlayer gamePlayer,
                                                           Long playerItemId,
                                                           Map<String, Object> payload,
                                                           Set<String> allowedItemTypes) {
        PlayerItemUseResult useResult = prepareUseItem(gamePlayer, playerItemId, allowedItemTypes);
        PlayerItem playerItem = useResult.getPlayerItem();
        ItemConfig itemConfig = useResult.getItemConfig();

        int speedDelta = 0;
        int speedAfter = gamePlayer.getCurrentSpeedPoints() == null ? 0 : gamePlayer.getCurrentSpeedPoints();
        Integer socialDelta = null;
        Integer socialAfter = null;
        Integer prestigeAfter = null;
        Long fromCellId = null;
        Long toCellId = null;
        List<String> messages = new ArrayList<>();
        List<ItemCardChange> itemChanges = new ArrayList<>();

        if (useResult.isSkillItem()) {
            ItemSkillResult skillResult = itemSkillService.execute(new ItemSkillCommand(
                    gamePlayer,
                    itemConfig,
                    payload
            ));
            speedDelta = skillResult.getSpeedDelta() == null ? 0 : skillResult.getSpeedDelta();
            speedAfter = skillResult.getSpeedAfter();
            socialDelta = skillResult.getSocialDelta();
            socialAfter = skillResult.getSocialAfter();
            fromCellId = skillResult.getFromCellId();
            toCellId = skillResult.getToCellId();
            if (skillResult.getMessage() != null && !skillResult.getMessage().isBlank()) {
                messages.add(skillResult.getMessage());
            }
        }

        if (ItemConstants.ITEM_TYPE_CONSUMABLE.equals(itemConfig.getItemType())) {
            ItemEffectExecutionResult effectOutcome = itemEffectEngine.executeUse(
                    gameSession,
                    gamePlayer,
                    itemConfig,
                    speedAfter,
                    socialAfter,
                    payload
            );
            speedDelta += effectOutcome.getSpeedDelta();
            speedAfter = effectOutcome.getSpeedAfter();
            if (effectOutcome.getSocialDelta() != null) {
                socialDelta = (socialDelta == null ? 0 : socialDelta) + effectOutcome.getSocialDelta();
                socialAfter = effectOutcome.getSocialAfter();
            }
            prestigeAfter = effectOutcome.getPrestigeAfter();
            messages.addAll(effectOutcome.getMessages());
            itemChanges.addAll(effectOutcome.getItemChanges());
        }

        if (ItemConstants.ITEM_LOCATION_USED.equals(useResult.getLocationAfter())) {
            List<ItemCardChange> swapChanges = partnerItemEffectService.applyRockhoofSwapIfRequested(
                    gamePlayer,
                    playerItem.getItemCardId(),
                    payload,
                    messages
            );
            if (swapChanges != null) {
                itemChanges.addAll(swapChanges);
            }
        }

        ItemUseResultVO itemUse = new ItemUseResultVO(
                playerItem.getId(),
                itemConfig.getId(),
                itemConfig.getItemName(),
                itemConfig.getItemType(),
                useResult.getLocationAfter(),
                useResult.getReplacedPlayerItemId(),
                speedDelta,
                speedAfter,
                socialDelta,
                socialAfter,
                fromCellId,
                toCellId
        );

        return new PlayerItemUseExecutionResult(itemUse, fromCellId, toCellId, speedAfter, prestigeAfter, messages, itemChanges);
    }

    private PlayerItemUseResult prepareUseItem(GamePlayer gamePlayer,
                                               Long playerItemId,
                                               Set<String> allowedItemTypes) {
        PlayerItem playerItem = getOwnedPlayerItem(gamePlayer, playerItemId);

        if (!ItemConstants.ITEM_LOCATION_HAND.equals(playerItem.getLocation())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "item must be in hand");
        }

        ItemConfig itemConfig = getEnabledItemConfig(playerItem.getItemId());
        if (!allowedItemTypes.contains(itemConfig.getItemType())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "item type is not available for this action");
        }

        String locationAfter;
        boolean skillItem = false;

        if (ItemConstants.ITEM_TYPE_CONSUMABLE.equals(itemConfig.getItemType())) {
            locationAfter = ItemConstants.ITEM_LOCATION_USED;
        } else if (ItemConstants.ITEM_TYPE_EQUIPMENT.equals(itemConfig.getItemType())) {
            if (playerItemMapper.countEquippedItems(gamePlayer.getGameId(), gamePlayer.getId()) >= EQUIPMENT_SLOT_COUNT) {
                throw new BusinessException(ErrorCode.ITEM_CAPACITY_EXCEEDED, "equipment slots are full");
            }
            locationAfter = ItemConstants.ITEM_LOCATION_EQUIPPED;
        } else if (ItemConstants.ITEM_TYPE_SKILL.equals(itemConfig.getItemType())) {
            skillItem = true;
            locationAfter = ItemConstants.ITEM_LOCATION_USED;
        } else {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "unsupported item type");
        }

        playerItemMapper.updateLocation(playerItem.getId(), locationAfter);
        if (playerItem.getItemCardId() != null) {
            if (ItemConstants.ITEM_LOCATION_EQUIPPED.equals(locationAfter)) {
                gameItemCardMapper.movePlayerCardStatus(playerItem.getItemCardId(), ItemConstants.ITEM_LOCATION_EQUIPPED);
            } else if (ItemConstants.ITEM_LOCATION_USED.equals(locationAfter)) {
                gameItemCardMapper.discardCard(playerItem.getItemCardId(), ITEM_CARD_DISCARD_REASON_USED);
            }
        }

        return new PlayerItemUseResult(playerItem, itemConfig, locationAfter, null, skillItem);
    }

    private PlayerItem getOwnedPlayerItem(GamePlayer gamePlayer, Long playerItemId) {
        PlayerItem playerItem = playerItemMapper.selectById(playerItemId);
        if (playerItem == null
                || !gamePlayer.getGameId().equals(playerItem.getGameId())
                || !gamePlayer.getId().equals(playerItem.getPlayerId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "player item not found");
        }
        return playerItem;
    }

    private ItemConfig getEnabledItemConfig(Long itemId) {
        ItemConfig itemConfig = itemConfigMapper.selectById(itemId);
        if (itemConfig == null || !Integer.valueOf(1).equals(itemConfig.getEnabled())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "item config unavailable");
        }
        return itemConfig;
    }
}
