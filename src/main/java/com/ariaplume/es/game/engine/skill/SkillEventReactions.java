package com.ariaplume.es.game.engine.skill;
import com.ariaplume.es.game.engine.reward.*;
import org.springframework.stereotype.Service;
import java.util.*;

// 同步事实接点不是第二条事件总线；同一来源递归发奖明确拒绝。
@Service
public class SkillEventReactions {
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.EngineStore store;
    private final SkillDispatcher skills;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private RewardSettlementService settlement;
    private final ThreadLocal<Set<String>> executing=ThreadLocal.withInitial(HashSet::new);
    public SkillEventReactions(SkillDispatcher skills){this.skills=skills;}
    public void fact(long game,long player,String type,Map<String,Object> data){
        if(!"RUNNING".equals(com.ariaplume.es.game.engine.EngineStore.s(store.one("SELECT status FROM game_session WHERE id=?",game),"status")))return;
        var context=new LinkedHashMap<>(data);context.put("eventType",type);
        for(var result:skills.dispatch(SkillContext.of(game,player,SkillContext.Timing.FACT,context))){
            if(result.rewardChanges().isEmpty())continue;
            String key=game+":"+player+":"+result.sourceType()+":"+result.sourceId()+":"+result.effectId();if(!executing.get().add(key))throw new IllegalStateException("技能奖励递归触发："+result.effectId());
            try{var changes=new ArrayList<RewardAdjuster.Change>();for(var r:result.rewardChanges())changes.add(new RewardAdjuster.Change(result.effectId(),result.sourceType(),result.sourceId(),r.resource(),r.targetResource(),r.mode(),r.amount(),result.priority()+r.priority(),result.usageKey()));
                var reward=RewardAdjuster.calculate(Map.of(),changes);
                var origin=Map.<String,Object>of("sourceId",result.sourceId(),"triggerEventType",type,"effectId",result.effectId(),"originalSkillReward",reward);
                var plan=settlement.prepare(game,player,"PARTNER_SKILL_REWARD",reward.adjusted(),origin);
                settlement.pay(game,player,"PARTNER_SKILL_REWARD",plan,origin);
            }finally{executing.get().remove(key);if(executing.get().isEmpty())executing.remove();}
        }
    }
}
