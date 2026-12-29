package com.ariaplume.es.game.engine.skill;
import java.util.*;
public record SkillResult(String effectId,String sourceType,long sourceId,int priority,Map<String,Object> values,List<RewardChange> rewardChanges,String usageKey,String dedupKey){
    public record RewardChange(String resource,String targetResource,com.ariaplume.es.game.engine.reward.RewardPlan.Mode mode,int amount,int priority){}
    public SkillResult{values=Collections.unmodifiableMap(new LinkedHashMap<>(values));rewardChanges=List.copyOf(rewardChanges);}
    public SkillResult(String e,String t,long id,int p,Map<String,Object> v,List<RewardChange> r){this(e,t,id,p,v,r,null,null);}
    public SkillResult(String e,String t,long id,int p,Map<String,Object> v,List<RewardChange> r,String key){this(e,t,id,p,v,r,key,null);}
    public SkillResult(String effectId,long instance,Map<String,Object> values){this(effectId,"PARTNER",instance,0,values,List.of());}
    public long playerPartnerId(){return sourceId;}
    public static SkillResult reward(String effect,String type,long instance,int priority,List<RewardChange> changes){return new SkillResult(effect,type,instance,priority,Map.of(),changes);}
}
