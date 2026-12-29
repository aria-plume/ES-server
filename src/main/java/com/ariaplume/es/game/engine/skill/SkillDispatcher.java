package com.ariaplume.es.game.engine.skill;
import org.springframework.stereotype.Service;
import java.util.*;
// 同步只读计算；处理器返回调整，不在计算时另发奖励。
@Service
public class SkillDispatcher {
    @org.springframework.beans.factory.annotation.Autowired(required=false) private List<SkillEffectProvider> providers=List.of();
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private CharacterSkillHandler characters;
    private final SkillEligibility eligibility;private final PartnerSkillHandler partners;
    public SkillDispatcher(SkillEligibility e,PartnerSkillHandler p){eligibility=e;partners=p;}
    public List<SkillResult> dispatch(SkillContext c){
        if(!c.data().containsKey("_partnerSnapshot")){var data=new LinkedHashMap<>(c.data());data.put("_partnerSnapshot",eligibility.snapshot(c));c=new SkillContext(c.game(),c.player(),c.timing(),data,c.excludedPartners());}
        final SkillContext context=c;
        var work=new ArrayList<SkillEffectProvider.Invocation>();
        for(var source:eligibility.partners(c))work.add(new SkillEffectProvider.Invocation(com.ariaplume.es.game.engine.EngineStore.s(source.skill(),"effect_id"),"PARTNER",source.instance(),partners.priority(source),()->partners.apply(context,source).orElse(null)));
        for(var provider:providers)work.addAll(provider.registrations(c));
        work.sort(Comparator.comparingInt(SkillEffectProvider.Invocation::priority).thenComparing(SkillEffectProvider.Invocation::effectId).thenComparing(SkillEffectProvider.Invocation::sourceType).thenComparingLong(SkillEffectProvider.Invocation::sourceId));
        var results=new ArrayList<SkillResult>();for(var invocation:work){var result=invocation.handler().get();if(result==null)continue;if(!Objects.equals(result.effectId(),invocation.effectId()) || !Objects.equals(result.sourceType(),invocation.sourceType()) || result.sourceId()!=invocation.sourceId() || result.priority()!=invocation.priority())throw new IllegalStateException("技能实际结果与注册来源不符");results.add(result);}
        var unique=new LinkedHashMap<String,SkillResult>();for(var r:results){String key=r.dedupKey()!=null?"GROUP:"+r.dedupKey():r.sourceType()+":"+r.sourceId()+":"+r.effectId();if(unique.putIfAbsent(key,r)!=null && r.dedupKey()==null)throw new IllegalStateException("技能来源重复："+r.effectId());}return List.copyOf(unique.values());
    }
    public int sum(SkillContext c,String key){return dispatch(c).stream().mapToInt(r->Math.toIntExact(com.ariaplume.es.game.engine.EngineStore.n(r.values(),key))).sum();}
    public String actionReason(long game,long player,String action,Map<String,Object> data){var args=new LinkedHashMap<>(data);args.put("action",action);for(var result:dispatch(SkillContext.of(game,player,SkillContext.Timing.ACTION_ELIGIBILITY,args)))if(result.values().get("reason") instanceof String reason)return reason;return null;}
    public String skillReason(long game,long player){return characters.skillReason(game,player);}
    public boolean questLocationBypass(long game,long player){return characters.questLocationBypass(game,player);}
    public String startChoiceReason(long game,long player){return characters.startChoiceReason(game,player);}
    public int rerollCost(com.ariaplume.es.rule.check.entity.PendingGameCheck c){return partners.rerollCost(c);}
    public String rerollReason(com.ariaplume.es.rule.check.entity.PendingGameCheck c,SkillUsageService.RerollUsage usage,boolean hasSkill){return partners.rerollReason(c,usage.clock(),usage.bound(),usage.claimed(),hasSkill);}
    public Map<String,Object> partnerView(long game,long player,Map<String,Object> owned,Map<String,Object> rule,com.ariaplume.es.rule.check.vo.PendingCheckVO check){return partners.view(game,player,owned,rule,check);}
    public List<Map<String,Object>> partnerViews(long game,long player,Map<String,Object> owned,com.ariaplume.es.rule.check.vo.PendingCheckVO check){
        var rules=new LinkedHashMap<String,Map<String,Object>>();
        // 保留原卡禁用技能的只读说明，再合并执行端认可的复制技能，不按模板ID漏掉动态来源。
        for(var rule:eligibility.originalRules(game,owned))rules.put(com.ariaplume.es.game.engine.EngineStore.s(rule,"effect_id"),rule);
        for(var rule:eligibility.activeRules(game,player,owned))rules.put(com.ariaplume.es.game.engine.EngineStore.s(rule,"effect_id"),rule);
        return rules.values().stream().map(rule->partners.view(game,player,owned,rule,check)).toList();
    }
    public List<Map<String,Object>> borrowedPartnerViews(long game,long player,com.ariaplume.es.rule.check.vo.PendingCheckVO check){
        var result=new LinkedHashMap<String,Map<String,Object>>();
        for(var source:eligibility.activeSources(game,player))if(source.containsKey("_borrowedFor"))for(var rule:eligibility.activeRules(game,player,source))
            result.put(com.ariaplume.es.game.engine.EngineStore.n(source,"id")+":"+com.ariaplume.es.game.engine.EngineStore.s(rule,"effect_id"),partners.view(game,player,source,rule,check));
        return List.copyOf(result.values());
    }
    public List<Map<String,Object>> partnerActions(long game,long player){return partners.activeViews(game,player);}
    public boolean partnerAllowsCheck(long game,long player,Map<String,Object> payload){return partners.allowsCheck(game,player,payload);}
    public Map<String,Object> partnerSkill(long game,long player,Map<String,Object> payload){return partners.active(game,player,payload);}
    public void validateSkillRequest(long game,long player,Map<String,Object> payload){characters.validateSkillRequest(game,player,payload);}
    public Map<String,Object> skill(long game,long player,Map<String,Object> payload){return characters.skill(game,player,payload);}
    public List<Map<String,Object>> capabilities(long game,long player){return characters.capabilities(game,player);}
    public void startChoice(long game,long player){characters.startChoice(game,player);}
    public void resolveStart(long game,long player,Map<String,Object> card){characters.resolveStart(game,player,card);}
    public void ensureOrganization(long game,long player){characters.ensureOrganization(game,player);}
    public void opening(long game,long player){characters.opening(game,player);}
    public void arrived(long game,long player,long from,long target){if(characters.handles(game,player,"ARRIVAL"))characters.arrived(game,player,from,target);}
    public void railwayUsed(long game,long player,long edge,int fare){if(characters.handles(game,player,"RAILWAY"))characters.railwayUsed(game,player,edge,fare);}
    public long comparisonScore(long game,long player,long raw){return characters.handles(game,player,"COMPARISON")?characters.comparisonScore(game,player,raw):raw;}
}
