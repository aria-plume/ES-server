package com.ariaplume.es.quest.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.quest.service.result.QuestRewardContext;
import com.ariaplume.es.quest.vo.QuestTriggerResult;

public interface QuestTriggerService {

    QuestTriggerResult triggerQuests(Long gameId,
                                     GamePlayer gamePlayer,
                                     String triggerType,
                                     Integer coinsAfter,
                                     Integer prestigeAfter,
                                     Integer currentSocialPoints,
                                     Long stateVersion);

    QuestTriggerResult triggerQuests(Long gameId,
                                     GamePlayer gamePlayer,
                                     String triggerType,
                                     Integer coinsAfter,
                                     Integer prestigeAfter,
                                     Integer currentSocialPoints,
                                     Long stateVersion,
                                     QuestRewardContext rewardContext);

    QuestTriggerResult triggerQuest(Long gameId,
                                    GamePlayer gamePlayer,
                                    Long questId,
                                    String triggerType,
                                    Integer coinsAfter,
                                    Integer prestigeAfter,
                                    Integer currentSocialPoints,
                                    Long stateVersion);

    QuestTriggerResult triggerQuest(Long gameId,
                                    GamePlayer gamePlayer,
                                    Long questId,
                                    String triggerType,
                                    Integer coinsAfter,
                                    Integer prestigeAfter,
                                    Integer currentSocialPoints,
                                    Long stateVersion,
                                    QuestRewardContext rewardContext);

    QuestTriggerResult triggerArrivalQuestPoint(GameSession gameSession,
                                                GamePlayer gamePlayer,
                                                Long targetCellId,
                                                Long stateVersion);
}
