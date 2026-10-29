package com.ariaplume.es.item.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.item.service.PlayerItemActionService;
import com.ariaplume.es.item.service.result.PlayerItemActionResult;
import com.ariaplume.es.item.service.result.ItemCardChange;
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

@Service
public class PlayerItemActionServiceImpl implements PlayerItemActionService {

    private static final String ITEM_CARD_DISCARD_REASON_DISCARDED = "DISCARDED";

    private final PlayerItemMapper playerItemMapper;
    private final ItemConfigMapper itemConfigMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final PartnerItemEffectService partnerItemEffectService;

    public PlayerItemActionServiceImpl(PlayerItemMapper playerItemMapper,
                                       ItemConfigMapper itemConfigMapper,
                                       GameItemCardMapper gameItemCardMapper,
                                       PartnerItemEffectService partnerItemEffectService) {
        this.playerItemMapper = playerItemMapper;
        this.itemConfigMapper = itemConfigMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.partnerItemEffectService = partnerItemEffectService;
    }

    @Override
    public PlayerItemActionResult unequipItem(GamePlayer gamePlayer, Long playerItemId) {
        PlayerItem playerItem = getOwnedPlayerItem(gamePlayer, playerItemId);

        if (!ItemConstants.ITEM_LOCATION_EQUIPPED.equals(playerItem.getLocation())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "\u8be5\u9053\u5177\u672a\u88c5\u5907");
        }

        ItemConfig itemConfig = getEnabledItemConfig(playerItem.getItemId());

        playerItemMapper.updateLocation(playerItem.getId(), ItemConstants.ITEM_LOCATION_HAND);
        if (playerItem.getItemCardId() != null) {
            gameItemCardMapper.movePlayerCardStatus(playerItem.getItemCardId(), ItemConstants.ITEM_LOCATION_HAND);
        }

        ItemUseResultVO itemUse = new ItemUseResultVO(
                playerItem.getId(),
                itemConfig.getId(),
                itemConfig.getItemName(),
                itemConfig.getItemType(),
                ItemConstants.ITEM_LOCATION_HAND,
                null,
                0,
                gamePlayer.getCurrentSpeedPoints() == null ? 0 : gamePlayer.getCurrentSpeedPoints()
        );
        return new PlayerItemActionResult(itemUse, itemConfig.getItemName());
    }

    @Override
    public PlayerItemActionResult discardItem(GamePlayer gamePlayer,
                                              Integer roundNo,
                                              Long playerItemId,
                                              Map<String, Object> payload) {
        if (gameItemCardMapper.countDiscardTurn(gamePlayer.getGameId(), gamePlayer.getId(), roundNo) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "\u672c\u56de\u5408\u5df2\u7ecf\u4e22\u5f03\u8fc7\u9053\u5177");
        }

        PlayerItem playerItem = getOwnedPlayerItem(gamePlayer, playerItemId);

        if (!isDiscardableItemLocation(playerItem.getLocation())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "\u8be5\u9053\u5177\u5f53\u524d\u4e0d\u80fd\u4e22\u5f03");
        }

        ItemConfig itemConfig = getEnabledItemConfig(playerItem.getItemId());

        playerItemMapper.updateLocation(playerItem.getId(), ItemConstants.ITEM_LOCATION_DISCARD);
        if (playerItem.getItemCardId() != null) {
            gameItemCardMapper.discardCard(playerItem.getItemCardId(), ITEM_CARD_DISCARD_REASON_DISCARDED);
        }
        gameItemCardMapper.insertDiscardTurn(gamePlayer.getGameId(), gamePlayer.getId(), roundNo);
        List<String> messages = new ArrayList<>();
        List<ItemCardChange> itemChanges = partnerItemEffectService.applyRockhoofSwapIfRequested(
                gamePlayer,
                playerItem.getItemCardId(),
                payload,
                messages
        );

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
        return new PlayerItemActionResult(itemUse, itemConfig.getItemName(), messages, itemChanges);
    }

    private PlayerItem getOwnedPlayerItem(GamePlayer gamePlayer, Long playerItemId) {
        PlayerItem playerItem = playerItemMapper.selectById(playerItemId);
        if (playerItem == null
                || !gamePlayer.getGameId().equals(playerItem.getGameId())
                || !gamePlayer.getId().equals(playerItem.getPlayerId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "\u73a9\u5bb6\u9053\u5177\u4e0d\u5b58\u5728");
        }
        return playerItem;
    }

    private ItemConfig getEnabledItemConfig(Long itemId) {
        ItemConfig itemConfig = itemConfigMapper.selectById(itemId);
        if (itemConfig == null || !Integer.valueOf(1).equals(itemConfig.getEnabled())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "\u9053\u5177\u914d\u7f6e\u4e0d\u53ef\u7528");
        }
        return itemConfig;
    }

    private boolean isDiscardableItemLocation(String location) {
        return ItemConstants.ITEM_LOCATION_HAND.equals(location)
                || ItemConstants.ITEM_LOCATION_EQUIPPED.equals(location);
    }
}
