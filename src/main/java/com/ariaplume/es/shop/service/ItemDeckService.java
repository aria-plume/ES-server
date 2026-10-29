package com.ariaplume.es.shop.service;

import com.ariaplume.es.shop.entity.GameItemCard;

public interface ItemDeckService {

    GameItemCard drawItemCard(Long gameId);
}
