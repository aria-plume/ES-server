package com.ariaplume.es.item.action;

import com.ariaplume.es.game.action.AvailableActionContext;
import com.ariaplume.es.game.action.AvailableActionProvider;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.vo.AvailableActionVO;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ItemAvailableActionProvider implements AvailableActionProvider {

    private final PlayerItemMapper playerItemMapper;
    private final GameItemCardMapper gameItemCardMapper;

    public ItemAvailableActionProvider(PlayerItemMapper playerItemMapper,
                                       GameItemCardMapper gameItemCardMapper) {
        this.playerItemMapper = playerItemMapper;
        this.gameItemCardMapper = gameItemCardMapper;
    }

    @Override
    public List<AvailableActionVO> getAvailableActions(AvailableActionContext context) {
        GamePlayer gamePlayer = context.getGamePlayer();
        Long gameId = context.getGameSession().getId();
        boolean hasUsableHandItems = playerItemMapper.countHandUsableItems(gameId, gamePlayer.getId()) > 0;
        boolean hasHandEquipmentItems = playerItemMapper.countHandEquipmentItems(gameId, gamePlayer.getId()) > 0;
        boolean hasPlayableHandItems = hasUsableHandItems || hasHandEquipmentItems;
        boolean hasSellableItems = playerItemMapper.countSellableItems(gameId, gamePlayer.getId()) > 0;
        boolean hasEquippedItem = playerItemMapper.selectEquippedItem(gameId, gamePlayer.getId()) != null;
        boolean canDiscard = hasSellableItems
                && gameItemCardMapper.countDiscardTurn(gameId, gamePlayer.getId(), context.getGameSession().getCurrentRound()) == 0;

        List<AvailableActionVO> actions = new ArrayList<>();
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_PLAY_ITEM,
                context.isRunning() && context.isCurrentPlayer() && hasPlayableHandItems,
                resolvePlayItemUnavailableReason(context, hasPlayableHandItems)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_UNEQUIP_ITEM,
                context.isRunning() && context.isCurrentPlayer() && hasEquippedItem,
                resolveUnequipItemUnavailableReason(context, hasEquippedItem)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_DISCARD_ITEM,
                context.isRunning() && context.isCurrentPlayer() && canDiscard,
                resolveDiscardItemUnavailableReason(context, hasSellableItems, canDiscard)
        ));
        return actions;
    }

    private String resolvePlayItemUnavailableReason(AvailableActionContext context, boolean hasPlayableHandItems) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasPlayableHandItems) {
            return "no playable item in hand";
        }
        return null;
    }

    private String resolveUnequipItemUnavailableReason(AvailableActionContext context, boolean hasEquippedItem) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasEquippedItem) {
            return "no equipped item";
        }
        return null;
    }

    private String resolveDiscardItemUnavailableReason(AvailableActionContext context,
                                                       boolean hasDiscardableItems,
                                                       boolean canDiscard) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasDiscardableItems) {
            return "no discardable items";
        }
        if (!canDiscard) {
            return "already discarded this turn";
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
}
