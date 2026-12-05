package com.ariaplume.es.game.engine.quest;

import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.quest.event.QuestGameEventDispatcher;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

@Service
@Primary
public class EngineQuestDispatcher implements QuestGameEventDispatcher {
    private final EngineQuests quests;
    private final com.ariaplume.es.game.engine.EngineEffectReactions reactions;
    public EngineQuestDispatcher(EngineQuests quests,com.ariaplume.es.game.engine.EngineEffectReactions reactions){this.quests=quests;this.reactions=reactions;}
    @Override public QuestTriggerResult dispatch(GameEventLog event){
        // 连接事实仅审计，不因误配目标或效果将高频网络状态转换为游戏奖励。
        if(java.util.Set.of("PLAYER_CONNECTED","PLAYER_DISCONNECTED").contains(event.getEventType()))return new QuestTriggerResult(null,null,java.util.List.of(),java.util.List.of());
        // 伙伴生效只记录状态事实，不运行任务或事件技能；招募事件仍按原路径推进任务。
        if("PARTNER_ACTIVATED".equals(event.getEventType()))return new QuestTriggerResult(null,null,java.util.List.of(),java.util.List.of());
        // 牌堆事件仅审计；业务推进仍由原接取、提交、最终判定等唯一事实负责。
        if(java.util.Set.of("DECK_INITIALIZED","DECK_SHUFFLED","DECK_CARD_DRAWN","DECK_CARD_DISCARDED","DECK_CARD_RETURNED","DECK_DRAW_COMPLETED").contains(event.getEventType()))return new QuestTriggerResult(null,null,java.util.List.of(),java.util.List.of());
        var result=quests.consume(event);
        // 最终计数标记只供任务核验；END的可变效果须在既有TURN_ENDED及待办中先完成。
        if(!"TURN_COMPLETED".equals(event.getEventType()))reactions.consume(event);return result;
    }
}
