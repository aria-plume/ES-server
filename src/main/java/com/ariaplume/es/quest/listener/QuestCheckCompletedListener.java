package com.ariaplume.es.quest.listener;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.service.result.QuestRewardContext;
import com.ariaplume.es.rule.check.event.GameCheckCompletedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class QuestCheckCompletedListener {

    private final GamePlayerMapper gamePlayerMapper;
    private final QuestTriggerService questTriggerService;

    public QuestCheckCompletedListener(GamePlayerMapper gamePlayerMapper,
                                       QuestTriggerService questTriggerService) {
        this.gamePlayerMapper = gamePlayerMapper;
        this.questTriggerService = questTriggerService;
    }

    @EventListener
    public void onGameCheckCompleted(GameCheckCompletedEvent event) {
        if (event == null || event.gameId() == null || event.playerId() == null || event.checkLog() == null) {
            return;
        }
        GamePlayer latestPlayer = gamePlayerMapper.selectById(event.playerId());
        if (latestPlayer == null) {
            return;
        }
        var result = questTriggerService.triggerQuests(
                event.gameId(),
                latestPlayer,
                QuestTriggerTypes.ANY_CHECK,
                safeInt(latestPlayer.getCoins()),
                safeInt(latestPlayer.getPrestige()),
                safeInt(latestPlayer.getCurrentSocialPoints()),
                event.stateVersion(),
                QuestRewardContext.fromCheckLog(event.checkLog())
        );
        var scope = com.ariaplume.es.history.service.GameOperationEventScope.current();
        if (scope != null) scope.collect(latestPlayer, result);
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
