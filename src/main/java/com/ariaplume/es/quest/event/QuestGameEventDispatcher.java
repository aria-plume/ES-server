package com.ariaplume.es.quest.event;

import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.quest.vo.QuestTriggerResult;

public interface QuestGameEventDispatcher {
    QuestTriggerResult dispatch(GameEventLog event);
}
