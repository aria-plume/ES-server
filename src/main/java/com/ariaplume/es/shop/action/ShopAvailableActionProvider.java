package com.ariaplume.es.shop.action;

import com.ariaplume.es.game.action.AvailableActionContext;
import com.ariaplume.es.game.action.AvailableActionProvider;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.vo.AvailableActionVO;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.shop.mapper.ItemEffectStateMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.shop.mapper.PlayerReservedShopItemMapper;
import com.ariaplume.es.shop.mapper.ShopShelfMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ShopAvailableActionProvider implements AvailableActionProvider {

    private static final int SHOP_REFRESH_SOCIAL_COST = 2;
    private static final int SHOP_BUY_SOCIAL_COST = 1;
    private static final int SHOP_SELL_SOCIAL_COST = 1;
    private static final String SHOP_CELL_TAG = "SHOP";

    private final ShopShelfMapper shopShelfMapper;
    private final PlayerItemMapper playerItemMapper;
    private final PlayerReservedShopItemMapper playerReservedShopItemMapper;
    private final ItemEffectStateMapper itemEffectStateMapper;

    public ShopAvailableActionProvider(ShopShelfMapper shopShelfMapper,
                                       PlayerItemMapper playerItemMapper,
                                       PlayerReservedShopItemMapper playerReservedShopItemMapper,
                                       ItemEffectStateMapper itemEffectStateMapper) {
        this.shopShelfMapper = shopShelfMapper;
        this.playerItemMapper = playerItemMapper;
        this.playerReservedShopItemMapper = playerReservedShopItemMapper;
        this.itemEffectStateMapper = itemEffectStateMapper;
    }

    @Override
    public List<AvailableActionVO> getAvailableActions(AvailableActionContext context) {
        GamePlayer gamePlayer = context.getGamePlayer();
        Long gameId = context.getGameSession().getId();
        boolean hasShop = hasInteractionTag(context.getCurrentCell(), SHOP_CELL_TAG);
        boolean hasShelfItems = hasShop
                && !shopShelfMapper.selectShelfItems(gameId, gamePlayer.getCurrentCellId()).isEmpty();
        boolean hasReservedItems = playerReservedShopItemMapper.countActiveByGameAndPlayer(
                gameId,
                gamePlayer.getId()
        ) > 0;
        boolean hasSellableItems = playerItemMapper.countSellableItems(gameId, gamePlayer.getId()) > 0;
        boolean hasSocialForShopRefresh = gamePlayer.getCurrentSocialPoints() != null
                && gamePlayer.getCurrentSocialPoints() >= SHOP_REFRESH_SOCIAL_COST;
        Integer shopRefreshCredits = itemEffectStateMapper.selectShopRefreshCredits(gameId, gamePlayer.getId());
        boolean hasFreeShopRefresh = shopRefreshCredits != null && shopRefreshCredits > 0;
        boolean hasSocialForShopBuy = gamePlayer.getCurrentSocialPoints() != null
                && gamePlayer.getCurrentSocialPoints() >= SHOP_BUY_SOCIAL_COST;
        boolean hasSocialForShopSell = gamePlayer.getCurrentSocialPoints() != null
                && gamePlayer.getCurrentSocialPoints() >= SHOP_SELL_SOCIAL_COST;

        List<AvailableActionVO> actions = new ArrayList<>();
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_SHOP_BUY_ITEM,
                context.isRunning() && context.isCurrentPlayer() && hasShop && hasShelfItems && hasSocialForShopBuy,
                resolveShopBuyUnavailableReason(context, hasShop, hasShelfItems, hasSocialForShopBuy)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_SHOP_BUY_RESERVED_ITEM,
                context.isRunning() && context.isCurrentPlayer() && hasShop && hasReservedItems && hasSocialForShopBuy,
                resolveShopBuyReservedUnavailableReason(context, hasShop, hasReservedItems, hasSocialForShopBuy)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_SHOP_SELL_ITEM,
                context.isRunning() && context.isCurrentPlayer() && hasShop && hasSellableItems && hasSocialForShopSell,
                resolveShopSellUnavailableReason(context, hasShop, hasSellableItems, hasSocialForShopSell)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_SHOP_REFRESH,
                context.isRunning() && context.isCurrentPlayer() && hasShop && hasShelfItems && (hasSocialForShopRefresh || hasFreeShopRefresh),
                resolveShopRefreshUnavailableReason(context, hasShop, hasShelfItems, hasSocialForShopRefresh || hasFreeShopRefresh)
        ));
        return actions;
    }

    private String resolveShopBuyReservedUnavailableReason(AvailableActionContext context,
                                                           boolean hasShop,
                                                           boolean hasReservedItems,
                                                           boolean hasSocialForShopBuy) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasShop) {
            return "current cell is not a shop";
        }
        if (!hasReservedItems) {
            return "no reserved shop items";
        }
        if (!hasSocialForShopBuy) {
            return "not enough social points";
        }
        return null;
    }

    private String resolveShopBuyUnavailableReason(AvailableActionContext context,
                                                   boolean hasShop,
                                                   boolean hasShelfItems,
                                                   boolean hasSocialForShopBuy) {
        String reason = resolveShopBaseUnavailableReason(context, hasShop, hasShelfItems);
        if (reason != null) {
            return reason;
        }
        if (!hasSocialForShopBuy) {
            return "not enough social points";
        }
        return null;
    }

    private String resolveShopSellUnavailableReason(AvailableActionContext context,
                                                    boolean hasShop,
                                                    boolean hasSellableItems,
                                                    boolean hasSocialForShopSell) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasShop) {
            return "current cell is not a shop";
        }
        if (!hasSellableItems) {
            return "no sellable items";
        }
        if (!hasSocialForShopSell) {
            return "not enough social points";
        }
        return null;
    }

    private String resolveShopRefreshUnavailableReason(AvailableActionContext context,
                                                       boolean hasShop,
                                                       boolean hasShelfItems,
                                                       boolean hasSocialForShopRefresh) {
        String reason = resolveShopBaseUnavailableReason(context, hasShop, hasShelfItems);
        if (reason != null) {
            return reason;
        }
        if (!hasSocialForShopRefresh) {
            return "not enough social points";
        }
        return null;
    }

    private String resolveShopBaseUnavailableReason(AvailableActionContext context,
                                                    boolean hasShop,
                                                    boolean hasShelfItems) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasShop) {
            return "current cell is not a shop";
        }
        if (!hasShelfItems) {
            return "shop has no items";
        }
        return null;
    }

    private String resolveCurrentTurnUnavailableReason(AvailableActionContext context) {
        if (!context.isRunning()) {
            return "game is not running";
        }
        if (!context.isCurrentPlayer()) {
            return "not current turn";
        }
        return null;
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }

        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.equals(tag.trim())) {
                return true;
            }
        }
        return false;
    }
}
