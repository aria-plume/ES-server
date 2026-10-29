package com.ariaplume.es.quest.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.service.result.QuestRewardContext;
import com.ariaplume.es.quest.service.result.QuestSpecialRewardResult;

import java.util.List;

public interface QuestRewardService {

    com.ariaplume.es.item.service.result.ItemGrantResult grantRandomItems(GamePlayer gamePlayer, int itemCount);

    QuestSpecialRewardResult applySpecialRewards(GameSession gameSession,
                                                 GamePlayer gamePlayer,
                                                 QuestConfig questConfig,
                                                 QuestRewardContext rewardContext);
}
