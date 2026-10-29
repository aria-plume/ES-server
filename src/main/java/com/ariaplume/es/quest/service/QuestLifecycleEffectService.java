package com.ariaplume.es.quest.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.quest.entity.QuestConfig;

import java.util.List;

public interface QuestLifecycleEffectService {

    List<String> applyOnAccept(GameSession gameSession,
                               GamePlayer gamePlayer,
                               QuestConfig questConfig);

    List<String> clearOnComplete(GamePlayer gamePlayer,
                                 QuestConfig questConfig);
}
