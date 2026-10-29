package com.ariaplume.es.shop.service.impl;

import com.ariaplume.es.shop.entity.GameItemCard;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.service.ItemDeckService;
import org.springframework.stereotype.Service;

@Service
public class ItemDeckServiceImpl implements ItemDeckService {

    private final GameItemCardMapper gameItemCardMapper;

    public ItemDeckServiceImpl(GameItemCardMapper gameItemCardMapper) {
        this.gameItemCardMapper = gameItemCardMapper;
    }

    @Override
    public GameItemCard drawItemCard(Long gameId) {
        GameItemCard itemCard = gameItemCardMapper.selectRandomDeckCard(gameId);
        if (itemCard != null) {
            return itemCard;
        }

        gameItemCardMapper.reshuffleDiscardIntoDeck(gameId);
        return gameItemCardMapper.selectRandomDeckCard(gameId);
    }
}
