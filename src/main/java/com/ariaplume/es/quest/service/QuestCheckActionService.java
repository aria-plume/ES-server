package com.ariaplume.es.quest.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.quest.service.result.QuestCheckActionResult;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.vo.GameCheckResult;

import java.util.Map;

public interface QuestCheckActionService {

    PendingGameCheck createFullSocialCheck(Long gameId,
                                           Long mapId,
                                           GamePlayer gamePlayer,
                                           Long stateVersion,
                                           Map<String, Object> payload);

    PendingGameCheck createSocialCheck(Long gameId,
                                       Long mapId,
                                       GamePlayer gamePlayer,
                                       Long stateVersion,
                                       Map<String, Object> payload);

    QuestCheckActionResult settlePendingCheck(PendingGameCheck pendingCheck,
                                              GamePlayer gamePlayer,
                                              GameCheckResult checkResult);
}
