package com.ariaplume.es.partner.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.item.service.result.ItemCardChange;
import com.ariaplume.es.item.service.result.ItemGrantResult;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PartnerItemEffectService;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.shop.entity.GameItemCard;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.shop.service.ItemDeckService;
import com.ariaplume.es.shop.service.PlayerInventoryService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class PartnerItemEffectServiceImpl implements PartnerItemEffectService {

    private static final String PAYLOAD_ROCKHOOF_SWAP_PLAYER_ITEM_ID = "rockhoofSwapPlayerItemId";
    private static final String PAYLOAD_ROCKHOOF_SWAP_DISCARDED_CARD_ID = "rockhoofSwapDiscardedCardId";
    private static final String CARD_STATUS_DISCARD = "DISCARD";
    private static final String DISCARD_REASON_INVALID_CONFIG = "INVALID_CONFIG";
    private static final String DISCARD_REASON_ROCKHOOF_SWAP = "ROCKHOOF_SWAP";
    private static final Long GEM_ITEM_ID = 1030L;

    private final PartnerSkillRuleService partnerSkillRuleService;
    private final PartnerSkillMapper partnerSkillMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final ItemDeckService itemDeckService;
    private final ItemConfigMapper itemConfigMapper;
    private final PlayerItemMapper playerItemMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final PlayerInventoryService playerInventoryService;

    public PartnerItemEffectServiceImpl(PartnerSkillRuleService partnerSkillRuleService,
                                        PartnerSkillMapper partnerSkillMapper,
                                        PlayerPartnerMapper playerPartnerMapper,
                                        ItemDeckService itemDeckService,
                                        ItemConfigMapper itemConfigMapper,
                                        PlayerItemMapper playerItemMapper,
                                        GameItemCardMapper gameItemCardMapper,
                                        PlayerInventoryService playerInventoryService) {
        this.partnerSkillRuleService = partnerSkillRuleService;
        this.partnerSkillMapper = partnerSkillMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.itemDeckService = itemDeckService;
        this.itemConfigMapper = itemConfigMapper;
        this.playerItemMapper = playerItemMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.playerInventoryService = playerInventoryService;
    }

    @Override
    public ItemGrantResult grantQuestCompleteItemRewards(GamePlayer gamePlayer) {
        int drawCount = partnerSkillRuleService.resolveQuestCompleteItemDraws(
                gamePlayer.getGameId(),
                gamePlayer.getId()
        );
        if (drawCount <= 0) {
            return ItemGrantResult.empty();
        }

        playerInventoryService.validateCanGainItem(gamePlayer, drawCount);
        List<String> messages = new ArrayList<>();
        List<ItemCardChange> changes = new ArrayList<>();
        for (int index = 0; index < drawCount; index++) {
            GameItemCard itemCard = itemDeckService.drawItemCard(gamePlayer.getGameId());
            if (itemCard == null) {
                messages.add("Partner effect: item deck is empty");
                return new ItemGrantResult(messages, changes);
            }

            ItemConfig itemConfig = itemConfigMapper.selectById(itemCard.getItemId());
            if (itemConfig == null || !Integer.valueOf(1).equals(itemConfig.getEnabled())) {
                gameItemCardMapper.discardCard(itemCard.getId(), DISCARD_REASON_INVALID_CONFIG);
                continue;
            }

            PlayerItem playerItem = new PlayerItem();
            playerItem.setGameId(gamePlayer.getGameId());
            playerItem.setPlayerId(gamePlayer.getId());
            playerItem.setItemId(itemConfig.getId());
            playerItem.setItemCardId(itemCard.getId());
            playerItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
            requireItemChange(playerItemMapper.insert(playerItem));
            if (playerItem.getId() == null) throw new IllegalStateException("伙伴赠送未生成道具实例");
            requireItemChange(gameItemCardMapper.moveToPlayer(
                    itemCard.getId(),
                    gamePlayer.getId(),
                    playerItem.getId(),
                    ItemConstants.ITEM_LOCATION_HAND
            ));
            messages.add("Partner effect: draw item " + itemConfig.getItemName());
            changes.add(new ItemCardChange(GameEventTypes.ITEM_ACQUIRED, playerItem.getId(), itemCard.getId(),
                    itemConfig.getId(), itemConfig.getItemName(), "DECK", ItemConstants.ITEM_LOCATION_HAND,
                    "PARTNER_QUEST_BONUS", null));
        }
        return new ItemGrantResult(messages, changes);
    }

    @Override
    public List<ItemCardChange> applyRockhoofSwapIfRequested(GamePlayer gamePlayer,
                                             Long discardedCardId,
                                             Map<String, Object> payload,
                                             List<String> messages) {
        Long swapPlayerItemId = resolveOptionalLong(payload, PAYLOAD_ROCKHOOF_SWAP_PLAYER_ITEM_ID);
        if (swapPlayerItemId == null) {
            return List.of();
        }
        Long requestedDiscardedCardId = resolveOptionalLong(payload, PAYLOAD_ROCKHOOF_SWAP_DISCARDED_CARD_ID);
        if (requestedDiscardedCardId != null && !requestedDiscardedCardId.equals(discardedCardId)) {
            return List.of();
        }

        if (!canUseRockhoofSwap(gamePlayer)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "Rockhoof swap is not available");
        }
        if (discardedCardId == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "discarded item card is not available for Rockhoof swap");
        }

        GameItemCard discardedCard = gameItemCardMapper.selectById(discardedCardId);
        if (discardedCard == null
                || !gamePlayer.getGameId().equals(discardedCard.getGameId())
                || !CARD_STATUS_DISCARD.equals(discardedCard.getCardStatus())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "discarded item card is not available for Rockhoof swap");
        }
        if (isGem(discardedCard.getItemId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "gem cannot be exchanged by Rockhoof");
        }

        PlayerItem swapItem = playerItemMapper.selectById(swapPlayerItemId);
        if (swapItem == null
                || !gamePlayer.getGameId().equals(swapItem.getGameId())
                || !gamePlayer.getId().equals(swapItem.getPlayerId())
                || !isSwappableLocation(swapItem.getLocation())
                || swapItem.getItemCardId() == null
                || discardedCardId.equals(swapItem.getItemCardId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "swap item is not available");
        }
        if (isGem(swapItem.getItemId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "gem cannot be exchanged by Rockhoof");
        }

        ItemConfig gainedItemConfig = itemConfigMapper.selectById(discardedCard.getItemId());
        if (gainedItemConfig == null || !Integer.valueOf(1).equals(gainedItemConfig.getEnabled())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "discarded item config unavailable");
        }

        requireItemChange(playerItemMapper.updateLocation(swapItem.getId(), ItemConstants.ITEM_LOCATION_DISCARD));
        requireItemChange(gameItemCardMapper.discardCard(swapItem.getItemCardId(), DISCARD_REASON_ROCKHOOF_SWAP));

        PlayerItem gainedItem = new PlayerItem();
        gainedItem.setGameId(gamePlayer.getGameId());
        gainedItem.setPlayerId(gamePlayer.getId());
        gainedItem.setItemId(gainedItemConfig.getId());
        gainedItem.setItemCardId(discardedCard.getId());
        gainedItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
        requireItemChange(playerItemMapper.insert(gainedItem));
        if (gainedItem.getId() == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "岩蹄换牌未生成道具实例");
        }
        requireItemChange(gameItemCardMapper.moveToPlayer(
                discardedCard.getId(),
                gamePlayer.getId(),
                gainedItem.getId(),
                ItemConstants.ITEM_LOCATION_HAND
        ));
        messages.add("Partner effect: Rockhoof swapped for " + gainedItemConfig.getItemName());
        ItemConfig discardedConfig = itemConfigMapper.selectById(swapItem.getItemId());
        return List.of(
                new ItemCardChange(GameEventTypes.ITEM_DISCARDED, swapItem.getId(),
                        swapItem.getItemCardId(), swapItem.getItemId(),
                        discardedConfig == null ? null : discardedConfig.getItemName(),
                        swapItem.getLocation(), ItemConstants.ITEM_LOCATION_DISCARD, DISCARD_REASON_ROCKHOOF_SWAP),
                new ItemCardChange(GameEventTypes.ITEM_ACQUIRED, gainedItem.getId(),
                        gainedItem.getItemCardId(), gainedItem.getItemId(), gainedItemConfig.getItemName(),
                        CARD_STATUS_DISCARD, ItemConstants.ITEM_LOCATION_HAND, DISCARD_REASON_ROCKHOOF_SWAP));
    }

    private boolean canUseRockhoofSwap(GamePlayer gamePlayer) {
        return playerPartnerMapper.countActiveConsideredByGameAndPlayer(
                gamePlayer.getGameId(),
                gamePlayer.getId()
        ) <= 0 && partnerSkillMapper.countActivePlayerEffect(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                PartnerSkillEffectIds.ROCKHOOF_NOT_CONSIDERED_PARTNER_DISCARD_SWAP_IF_SOLO
        ) > 0;
    }

    private void requireItemChange(int affectedRows) {
        if (affectedRows != 1) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "岩蹄换牌写入失败，请刷新状态后重试");
        }
    }

    private boolean isSwappableLocation(String location) {
        return ItemConstants.ITEM_LOCATION_HAND.equals(location)
                || ItemConstants.ITEM_LOCATION_EQUIPPED.equals(location);
    }

    private boolean isGem(Long itemId) {
        return GEM_ITEM_ID.equals(itemId);
    }

    private Long resolveOptionalLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return null;
        }
        Object rawValue = payload.get(key);
        if (rawValue == null) {
            return null;
        }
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
        throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
    }
}
