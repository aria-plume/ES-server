package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.item.service.result.ItemCardChange;
import com.ariaplume.es.history.constant.GameEventTypes;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import com.ariaplume.es.shop.entity.PlayerReservedShopItem;
import com.ariaplume.es.shop.entity.ShopShelfItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.PlayerReservedShopItemMapper;
import com.ariaplume.es.shop.mapper.ShopShelfMapper;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class TelescopeReserveShopItemEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "TELESCOPE_PRIVATE_BUY_REMOVED_SHOP_ITEM";
    private static final String PAYLOAD_SHELF_SLOT_ID = "shelfSlotId";
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final ShopShelfMapper shopShelfMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final PlayerReservedShopItemMapper playerReservedShopItemMapper;

    public TelescopeReserveShopItemEffectHandler(ShopShelfMapper shopShelfMapper,
                                                 GameItemCardMapper gameItemCardMapper,
                                                 PlayerReservedShopItemMapper playerReservedShopItemMapper) {
        this.shopShelfMapper = shopShelfMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.playerReservedShopItemMapper = playerReservedShopItemMapper;
    }

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public boolean supports(ItemSpecialEffectTrigger trigger) {
        return ItemSpecialEffectTrigger.ON_PLAY.equals(trigger);
    }

    @Override
    public void execute(ItemSpecialEffectContext context) {
        Long shelfSlotId = resolveRequiredLong(context.getPayload(), PAYLOAD_SHELF_SLOT_ID);
        ShopShelfItem shelfItem = shopShelfMapper.selectById(shelfSlotId);
        if (shelfItem == null || !context.getGameSession().getId().equals(shelfItem.getGameId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "shop shelf item not found");
        }

        PlayerReservedShopItem reservedItem = new PlayerReservedShopItem();
        reservedItem.setGameId(context.getGameSession().getId());
        reservedItem.setPlayerId(context.getGamePlayer().getId());
        reservedItem.setItemId(shelfItem.getItemId());
        reservedItem.setItemCardId(shelfItem.getItemCardId());
        reservedItem.setSourceShelfSlotId(shelfItem.getShelfSlotId());
        reservedItem.setBuyPrice(shelfItem.getBuyPrice() == null ? 0 : shelfItem.getBuyPrice());
        reservedItem.setStatus(STATUS_ACTIVE);
        playerReservedShopItemMapper.insert(reservedItem);

        if (shelfItem.getItemCardId() != null) {
            gameItemCardMapper.moveShelfCardToReserved(
                    shelfItem.getItemCardId(),
                    context.getGamePlayer().getId()
            );
        }
        shopShelfMapper.deleteById(shelfItem.getShelfSlotId());

        context.addMessage("Telescope effect: reserved shop item " + shelfItem.getItemName());
        context.getResult().addItemChange(new ItemCardChange(GameEventTypes.ITEM_RESERVED, null,
                shelfItem.getItemCardId(), shelfItem.getItemId(), shelfItem.getItemName(),
                "SHELF", "RESERVED", EFFECT_ID));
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
