package com.ariaplume.es.partner.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.item.service.result.ItemCardChange;

import java.util.List;
import java.util.Map;

public interface PartnerItemEffectService {

    com.ariaplume.es.item.service.result.ItemGrantResult grantQuestCompleteItemRewards(GamePlayer gamePlayer);

    List<ItemCardChange> applyRockhoofSwapIfRequested(GamePlayer gamePlayer,
                                      Long discardedCardId,
                                      Map<String, Object> payload,
                                      List<String> messages);
}
