package com.ariaplume.es.quest.event;

import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.history.service.StructuredGameEventService;
import org.springframework.stereotype.Service;

@Service
public class QuestRewardItemEventService {
    private final StructuredGameEventService events;
    public QuestRewardItemEventService(StructuredGameEventService events){this.events=events;}
    public void flush(GameOperationEventScope scope) {
        GameOperationEventScope.DeferredEvent event;
        // 同步排空真实事实；普通胜利只由正式END阶段检查，不能在奖励事件中提前结算。
        while((event=scope.pollEvent())!=null) {
            var current=event;
            scope.dispatch(current,()->events.publish(current.session(),current.player(),current.draft()));
        }
    }
}
