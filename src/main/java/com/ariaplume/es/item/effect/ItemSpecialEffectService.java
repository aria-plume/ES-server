package com.ariaplume.es.item.effect;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectRegistry;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.PlayerItemDetail;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class ItemSpecialEffectService {

    private final ItemSpecialEffectRegistry itemSpecialEffectRegistry;
    private final PlayerItemMapper playerItemMapper;
    private final ItemConfigMapper itemConfigMapper;

    public ItemSpecialEffectService(ItemSpecialEffectRegistry itemSpecialEffectRegistry,
                                    PlayerItemMapper playerItemMapper,
                                    ItemConfigMapper itemConfigMapper) {
        this.itemSpecialEffectRegistry = itemSpecialEffectRegistry;
        this.playerItemMapper = playerItemMapper;
        this.itemConfigMapper = itemConfigMapper;
    }

    public void executeUse(GameSession gameSession,
                           GamePlayer gamePlayer,
                           ItemConfig itemConfig,
                           Map<String, Object> payload,
                           ItemEffectExecutionResult result) {
        itemSpecialEffectRegistry.execute(
                ItemSpecialEffectTrigger.ON_PLAY,
                new ItemSpecialEffectContext(
                        ItemSpecialEffectTrigger.ON_PLAY,
                        gameSession,
                        gamePlayer,
                        itemConfig,
                        payload,
                        result,
                        null
                )
        );
    }

    public void executeSell(GameSession gameSession,
                            GamePlayer gamePlayer,
                            ItemConfig itemConfig,
                            Map<String, Object> payload,
                            ItemEffectExecutionResult result) {
        itemSpecialEffectRegistry.execute(
                ItemSpecialEffectTrigger.ON_SELL,
                new ItemSpecialEffectContext(
                        ItemSpecialEffectTrigger.ON_SELL,
                        gameSession,
                        gamePlayer,
                        itemConfig,
                        payload,
                        result,
                        null
                )
        );
    }

    public void executeTurnStart(GameSession gameSession,
                                 GamePlayer gamePlayer,
                                 List<String> logs) {
        List<PlayerItemDetail> items = playerItemMapper.selectDetailsByGameIdAndPlayerId(
                gameSession.getId(),
                gamePlayer.getId()
        );
        for (PlayerItemDetail item : items) {
            if (!ItemConstants.ITEM_LOCATION_EQUIPPED.equals(item.getLocation())) {
                continue;
            }

            ItemConfig itemConfig = itemConfigMapper.selectById(item.getItemId());
            if (itemConfig == null) {
                continue;
            }

            itemSpecialEffectRegistry.execute(
                    ItemSpecialEffectTrigger.ON_TURN_START,
                    new ItemSpecialEffectContext(
                            ItemSpecialEffectTrigger.ON_TURN_START,
                            gameSession,
                            gamePlayer,
                            itemConfig,
                            null,
                            null,
                            logs
                    )
            );
        }
    }
}
