package com.ariaplume.es.quest.event;

import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.history.service.StructuredGameEventService;
import org.springframework.stereotype.Service;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.settlement.GameSettlementService;

@Service
public class QuestRewardItemEventService {
    // 保留已有注入契约，扩展为任务生命周期及奖励缓冲的唯一同步发布入口。
    private final StructuredGameEventService events;
    private final GamePlayerMapper players;
    private final GameSettlementService settlement;

    public QuestRewardItemEventService(StructuredGameEventService events, GamePlayerMapper players,
                                       GameSettlementService settlement) {
        this.events = events;
        this.players = players;
        this.settlement = settlement;
    }

    public void flush(GameOperationEventScope scope) {
        GameOperationEventScope.DeferredEvent reward;
        // 分发可能产生另一张任务的奖励；继续处理队列，但不重新结算已完成任务。
        while ((reward = scope.pollEvent()) != null) {
            var current = reward;
            scope.dispatch(current, () -> events.publish(current.session(), current.player(), current.draft()));
            if (!"QUEST_ACCEPTED".equals(reward.draft().eventType())) {
                var latest = players.selectById(reward.player().getId());
                String message = settlement.finishGameIfPrestigeReached(reward.session().getId(), latest,
                        latest.getPrestige(), reward.draft().stateVersion());
                if (message != null) scope.collect(new com.ariaplume.es.quest.vo.QuestTriggerResult(
                        latest.getCoins(), latest.getPrestige(), java.util.List.of(), java.util.List.of(message)));
            }
        }
    }
}
