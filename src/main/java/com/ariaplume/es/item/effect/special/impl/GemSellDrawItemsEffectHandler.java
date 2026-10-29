package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.item.service.result.ItemCardChange;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import com.ariaplume.es.shop.entity.GameItemCard;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Component;

@Component
public class GemSellDrawItemsEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "GEM_SELL_DRAW_ITEMS_2";
    private static final String DISCARD_REASON_INVALID_CONFIG = "INVALID_CONFIG";

    private final GameItemCardMapper gameItemCardMapper;
    private final ItemConfigMapper itemConfigMapper;
    private final PlayerItemMapper playerItemMapper;
    private final CharacterConfigMapper characterConfigMapper;

    public GemSellDrawItemsEffectHandler(GameItemCardMapper gameItemCardMapper,
                                         ItemConfigMapper itemConfigMapper,
                                         PlayerItemMapper playerItemMapper,
                                         CharacterConfigMapper characterConfigMapper) {
        this.gameItemCardMapper = gameItemCardMapper;
        this.itemConfigMapper = itemConfigMapper;
        this.playerItemMapper = playerItemMapper;
        this.characterConfigMapper = characterConfigMapper;
    }

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public boolean supports(ItemSpecialEffectTrigger trigger) {
        return ItemSpecialEffectTrigger.ON_SELL.equals(trigger);
    }

    @Override
    public void execute(ItemSpecialEffectContext context) {
        drawItemsToPlayer(context, 2);
    }

    private void drawItemsToPlayer(ItemSpecialEffectContext context, int itemCount) {
        validateCanGainItem(context, itemCount);
        for (int index = 0; index < itemCount; index++) {
            GameItemCard itemCard = drawItemCard(context.getGameSession().getId());
            if (itemCard == null) {
                context.addMessage("Item deck and discard pile are empty");
                return;
            }

            ItemConfig drawnItem = itemConfigMapper.selectById(itemCard.getItemId());
            if (drawnItem == null) {
                gameItemCardMapper.discardCard(itemCard.getId(), DISCARD_REASON_INVALID_CONFIG);
                context.getResult().addItemChange(new ItemCardChange(GameEventTypes.ITEM_DISCARDED, null,
                        itemCard.getId(), itemCard.getItemId(), null,
                        "DECK", "DISCARD", DISCARD_REASON_INVALID_CONFIG));
                continue;
            }

            PlayerItem playerItem = new PlayerItem();
            playerItem.setGameId(context.getGameSession().getId());
            playerItem.setPlayerId(context.getGamePlayer().getId());
            playerItem.setItemId(drawnItem.getId());
            playerItem.setItemCardId(itemCard.getId());
            playerItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
            playerItemMapper.insert(playerItem);
            gameItemCardMapper.moveToPlayer(
                    itemCard.getId(),
                    context.getGamePlayer().getId(),
                    playerItem.getId(),
                    ItemConstants.ITEM_LOCATION_HAND
            );
            context.addMessage("Draw item: " + drawnItem.getItemName());
            context.getResult().addItemChange(new ItemCardChange(GameEventTypes.ITEM_ACQUIRED,
                    playerItem.getId(), itemCard.getId(), drawnItem.getId(), drawnItem.getItemName(),
                    "DECK", ItemConstants.ITEM_LOCATION_HAND, EFFECT_ID));
        }
    }

    private GameItemCard drawItemCard(Long gameId) {
        GameItemCard itemCard = gameItemCardMapper.selectRandomDeckCard(gameId);
        if (itemCard != null) {
            return itemCard;
        }

        gameItemCardMapper.reshuffleDiscardIntoDeck(gameId);
        return gameItemCardMapper.selectRandomDeckCard(gameId);
    }

    private void validateCanGainItem(ItemSpecialEffectContext context, int incomingCount) {
        int usedLoad = playerItemMapper.countLoadItems(
                context.getGamePlayer().getGameId(),
                context.getGamePlayer().getId()
        );
        int capacity = resolveItemLoadCapacity(context);
        if (usedLoad + incomingCount > capacity) {
            throw new BusinessException(
                    ErrorCode.PLAYER_NEED_ORGANIZE_ITEMS,
                    "Load is full. Discard old items before gaining new items"
            );
        }
    }

    private int resolveItemLoadCapacity(ItemSpecialEffectContext context) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(
                context.getGamePlayer().getInitialCharacterId()
        );
        int baseCapacity = characterConfig == null || characterConfig.getAttrStrength() == null
                ? 0
                : characterConfig.getAttrStrength();
        Integer loadBonus = playerItemMapper.sumEquippedLoadBonus(
                context.getGamePlayer().getGameId(),
                context.getGamePlayer().getId()
        );
        Integer activeLoadDelta = playerItemMapper.sumActiveLoadDelta(
                context.getGamePlayer().getGameId(),
                context.getGamePlayer().getId()
        );
        return baseCapacity + safeInt(loadBonus) + safeInt(activeLoadDelta);
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
