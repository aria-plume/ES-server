package com.ariaplume.es.game.engine.reward;
import com.ariaplume.es.game.engine.skill.*;
import org.springframework.stereotype.Service;
import java.util.*;
@Service
public class RewardAdjuster {
    private final SkillDispatcher skills;
    public RewardAdjuster(SkillDispatcher skills){this.skills=skills;}
    public record Change(String effectId,String sourceType,long sourceId,String resource,String targetResource,RewardPlan.Mode mode,int amount,int priority,String usageKey){
        public Change(String e,String t,long id,String r,RewardPlan.Mode m,int a){this(e,t,id,r,r,m,a,0,null);}
    }
    private static final Set<String> RESOURCES=Set.of("COINS","PRESTIGE","ITEM_COUNT","CANDIDATE_COUNT","PARTNER_COUNT");
    public RewardPlan adjust(long game,long player,String source,Map<String,Integer> base,Map<String,Object> context){
        var changes=new ArrayList<Change>();
        var timing="PARTNER_SKILL_REWARD".equals(source) && Boolean.TRUE.equals(context.get("bondStart"))?SkillContext.Timing.BOND_START:switch(source){case "QUEST_REWARD"->SkillContext.Timing.QUEST_REWARD;case "WORK_REWARD"->SkillContext.Timing.WORK_REWARD;default->SkillContext.Timing.REWARD;};
        var data=new LinkedHashMap<>(context);data.put("rewardSource",source);data.put("originalReward",base);
        for(var result:skills.dispatch(SkillContext.of(game,player,timing,data))){if(result.rewardChanges().isEmpty() && !result.values().isEmpty())throw new IllegalArgumentException("奖励技能必须返回显式调整指令");for(var entry:result.rewardChanges())changes.add(new Change(result.effectId(),result.sourceType(),result.sourceId(),entry.resource(),entry.targetResource(),entry.mode(),entry.amount(),Math.addExact(result.priority(),entry.priority()),result.usageKey()));}
        Long id=null;for(String key:List.of("playerQuestId","playerItemId","sourceId","checkId","theftId","targetCellId"))if(context.get(key) instanceof Number value){id=value.longValue();break;}
        return calculate(base,changes).bindCardSource(source,id);
    }
    public static RewardPlan calculate(Map<String,Integer> base,List<Change> changes){
        var values=new LinkedHashMap<>(base);var audit=new ArrayList<RewardPlan.Adjustment>();
        base.forEach((key,value)->{if(!RESOURCES.contains(key) || value==null || value<0)throw new IllegalArgumentException("奖励类型或数值不支持："+key);});
        // 当前正式修正只有加法；扩展计算固定先乘后加，不作隐式取整。
        var ordered=new ArrayList<>(changes);ordered.sort(Comparator.<Change>comparingInt(c->c.mode()==RewardPlan.Mode.MULTIPLY?0:1).thenComparingInt(Change::priority).thenComparing(Change::effectId).thenComparing(Change::sourceType).thenComparingLong(Change::sourceId));
        for(var c:ordered){
            if(!RESOURCES.contains(c.resource()) || !RESOURCES.contains(c.targetResource()) || c.amount()<0 || (!c.resource().equals(c.targetResource()) && c.mode()!=RewardPlan.Mode.REPLACE))throw new IllegalArgumentException("奖励调整类型不支持");
            int before=values.getOrDefault(c.resource(),0);int after=switch(c.mode()){case MULTIPLY->Math.multiplyExact(before,c.amount());case ADD,APPEND->Math.addExact(before,c.amount());case SUBTRACT->Math.max(0,Math.subtractExact(before,c.amount()));case REPLACE->c.amount();case CANCEL->0;};
            if(!c.resource().equals(c.targetResource()))values.put(c.resource(),0);values.put(c.targetResource(),after);audit.add(new RewardPlan.Adjustment(c.effectId(),c.sourceType(),c.sourceId(),c.resource(),c.targetResource(),c.mode(),c.amount(),c.priority(),before,after,c.usageKey()));
        }
        return new RewardPlan(base,audit,values);
    }
}
