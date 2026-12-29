package com.ariaplume.es.game.engine.skill;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.function.BiFunction;
import static com.ariaplume.es.game.engine.EngineStore.*;
@Service
public class PartnerSkillHandler {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.ReviewRuntime modules;
    @org.springframework.beans.factory.annotation.Autowired private SkillEligibility eligibility;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PartnerPresentations presentations;
    @org.springframework.beans.factory.annotation.Autowired private org.springframework.beans.factory.ObjectProvider<com.ariaplume.es.game.engine.partner.PartnerPassiveEffect> passiveEffects;
    @org.springframework.beans.factory.annotation.Autowired private org.springframework.beans.factory.ObjectProvider<com.ariaplume.es.game.engine.partner.PartnerActiveEffect> activeEffects;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerIdentity identities;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.pending.PendingQueue pendingQueue;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper pendingChecks;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.check.EngineChecks checks;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.EngineFacts facts;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    private final EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired private BondResolver bonds;
    private static final Map<String,Integer> PRIORITIES=Map.of("PARTNER_NO_EFFECT",0,"BIG_MAC_QUEST_COMPLETE_COINS_PLUS_2",10,"APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1",20,"LYRA_PARTNER_OFFER_CARD_PLUS_1",30,"CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1",40,"SCOOTALOO_UNUSED_RESOURCE_NEXT_TURN_BONUS",50,EngineAdmission.SWEETIE_REROLL,60);
    private final Map<String,BiFunction<SkillContext,SkillEligibility.Source,Map<String,Object>>> handlers;
    public PartnerSkillHandler(EngineStore store){this.store=store;handlers=Map.of("PARTNER_NO_EFFECT",this::luna,"BIG_MAC_QUEST_COMPLETE_COINS_PLUS_2",this::bigMac,"APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1",this::appleFamily,"LYRA_PARTNER_OFFER_CARD_PLUS_1",this::lyra,"CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1",this::cheese,"SCOOTALOO_UNUSED_RESOURCE_NEXT_TURN_BONUS",this::scootaloo,EngineAdmission.SWEETIE_REROLL,this::sweetie);}
    private com.ariaplume.es.game.engine.partner.PartnerPassiveEffect passive(String effect){var found=passiveEffects.orderedStream().filter(e->e.effectId().equals(effect)).toList();if(found.size()>1 || !found.isEmpty() && handlers.containsKey(effect))throw new IllegalStateException("伙伴被动重复登记");return found.isEmpty()?null:found.get(0);}
    public int priority(SkillEligibility.Source source){var registered=passive(s(source.skill(),"effect_id"));return registered!=null?registered.priority():source.skill().get("priority") instanceof Number value?value.intValue():PRIORITIES.getOrDefault(s(source.skill(),"effect_id"),0);}
    public Optional<SkillResult> apply(SkillContext c,SkillEligibility.Source source){
        String effect=s(source.skill(),"effect_id");var registered=passive(effect);
        if(registered!=null){if(!registered.timings().contains(c.timing()))return Optional.empty();
            boolean valid=switch(registered.category()){case NUMERIC->Set.of(SkillContext.Timing.ATTRIBUTES,SkillContext.Timing.MEMBER_ATTRIBUTES,SkillContext.Timing.CAPACITY,SkillContext.Timing.RECRUIT_COST,SkillContext.Timing.RECRUIT_COUNT,SkillContext.Timing.REWARD,SkillContext.Timing.QUEST_REWARD,SkillContext.Timing.WORK_REWARD).contains(c.timing());case ELIGIBILITY->c.timing()==SkillContext.Timing.ACTION_ELIGIBILITY;case EVENT->Set.of(SkillContext.Timing.FACT,SkillContext.Timing.BOND_START).contains(c.timing());};if(!valid)throw new IllegalStateException("伙伴被动类别和时机登记冲突");
            var result=registered.apply(c,source);if(result==null)return Optional.empty();return Optional.of(new SkillResult(result.effectId(),result.sourceType(),result.sourceId(),result.priority(),result.values(),result.rewardChanges(),BondResolver.usageKey(source.skill()),"BOND".equals(s(source.skill(),"skill_type"))?bonds.effectKey(source.skill(),source.instance()):result.dedupKey()));}
        var handler=handlers.get(effect);if(handler==null)return Optional.empty();var v=handler.apply(c,source);if(v.isEmpty())return Optional.empty();int priority=priority(source);
        if(Set.of("BIG_MAC_QUEST_COMPLETE_COINS_PLUS_2","APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1").contains(effect))return Optional.of(new SkillResult(effect,"PARTNER",source.instance(),priority,Map.of(),List.of(new SkillResult.RewardChange("COINS","COINS",com.ariaplume.es.game.engine.reward.RewardPlan.Mode.ADD,(int)n(v,"coins"),0)),BondResolver.usageKey(source.skill()),"BOND".equals(s(source.skill(),"skill_type"))?bonds.effectKey(source.skill(),source.instance()):null));
        return Optional.of(new SkillResult(effect,"PARTNER",source.instance(),priority,v,List.of()));
    }
    private Map<String,Object> luna(SkillContext c,SkillEligibility.Source s){return Map.of();}
    private Map<String,Object> bigMac(SkillContext c,SkillEligibility.Source s){return c.timing()==SkillContext.Timing.QUEST_REWARD?Map.of("coins",2):Map.of();}
    private Map<String,Object> lyra(SkillContext c,SkillEligibility.Source s){return c.timing()==SkillContext.Timing.RECRUIT_COUNT?Map.of("count",1):Map.of();}
    private Map<String,Object> cheese(SkillContext c,SkillEligibility.Source s){return c.timing()==SkillContext.Timing.RECRUIT_COST && n(c.data(),"prestige")>0?Map.of("prestige",-1):Map.of();}
    private Map<String,Object> appleFamily(SkillContext c,SkillEligibility.Source source){
        if(c.timing()!=SkillContext.Timing.WORK_REWARD || !Boolean.TRUE.equals(c.data().get("success")) || !tag(store.config(c.game(),ResourceKind.CELL,n(c.data(),"cellId")),"SWEET_APPLE_ACRES"))return Map.of();
        int bonus=bonds.matchingMembers(c,source.skill());
        return bonus==0?Map.of():Map.of("coins",bonus);
    }
    private Map<String,Object> scootaloo(SkillContext c,SkillEligibility.Source source){
        if(c.timing()!=SkillContext.Timing.ATTRIBUTES || n(store.state(c.game()),"current_player_id")!=c.player())return Map.of();long turn=n(c.data(),"turn");
        if(turn<=1 || !Boolean.TRUE.equals(source.skill().get("bossBorrowed")) && store.optional("SELECT player_partner_id FROM game_partner_activation WHERE game_id=? AND player_partner_id=? AND player_id=? AND effective_personal_turn<=?",c.game(),source.instance(),c.player(),turn)==null)return Map.of();
        if(store.optional("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND phase='END' AND effect_code='TURN_COMPLETION' AND status='DONE'",c.game(),c.player(),turn)!=null)return Map.of();
        var prev=store.optional("SELECT result_json FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND phase='END' AND effect_code='TURN_COMPLETION' AND status='DONE'",c.game(),c.player(),turn-1);if(prev==null)return Map.of();
        var bonus=new LinkedHashMap<String,Object>(Map.of("speed",3,"social",3));long seq=n(object(prev.get("result_json")),"turnSeq");
        for(var e:store.rows("SELECT event_type,metadata FROM game_event_log WHERE game_id=? AND player_id=? AND turn_seq=? AND event_type IN('SPEED_SPENT','SOCIAL_SPENT') AND change_amount<0",c.game(),c.player(),seq))if(!"TURN_REFRESH".equals(s(object(e.get("metadata")),"source")))bonus.remove("SPEED_SPENT".equals(s(e,"event_type"))?"speed":"social");return bonus;
    }
    private Map<String,Object> sweetie(SkillContext c,SkillEligibility.Source source){
        if(c.timing()!=SkillContext.Timing.REROLL)return Map.of();
        if(!Boolean.TRUE.equals(source.skill().get("bossBorrowed")) && store.optional("SELECT player_partner_id FROM game_partner_activation WHERE game_id=? AND player_id=? AND player_partner_id=? AND effective_personal_turn<=?",c.game(),c.player(),source.instance(),n(store.clock(c.game(),c.player()),"personal_turn_no"))==null)return Map.of();
        if(!Objects.equals(object(source.skill().get("rules")),Map.of("chainPerPersonalTurn",1,"freeRerolls",1,"paidRerolls",1,"paidSocialCost",1,"successRestriction",false,"timeoutSeconds",120)))throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_SNAPSHOT_MISSING,"甜贝儿重投规则副本缺失或损坏");
        return source.skill();
    }
    public int rerollCost(com.ariaplume.es.rule.check.entity.PendingGameCheck check){return Boolean.TRUE.equals(check.getFreeRerollUsed())?1:0;}
    public Map<String,Object> view(long game,long player,Map<String,Object> owned,Map<String,Object> rule,com.ariaplume.es.rule.check.vo.PendingCheckVO check){
        if(activeEffects.orderedStream().anyMatch(e->e.effectId().equals(s(rule,"effect_id"))))return activeView(game,player,owned,rule);
        var skill=new LinkedHashMap<String,Object>();String effect=s(rule,"effect_id");boolean reroll=EngineAdmission.SWEETIE_REROLL.equals(effect);boolean admitted=!Boolean.FALSE.equals(rule.get("runtime_enabled")) && !Boolean.FALSE.equals(rule.get("admitted"));
        String reason=!"ACTIVE".equals(s(owned,"status"))?"PARTNER_PENDING_ACTIVE":!admitted || !identities.identity(game,owned).skills()?"SKILL_NOT_ADMITTED":!reroll?"PASSIVE_SKILL":check==null?"CHECK_REQUIRED":check.getRerollUnavailableReason();
        skill.put("skillEffectId",effect);skill.put("skillName",rule.get("skill_name"));skill.put("skillText",rule.get("skill_text"));skill.put("sourceType","PARTNER");skill.put("playerPartnerId",n(owned,"id"));skill.put("activationType",reroll?"REROLL":"PASSIVE");skill.put("canExecute",reason==null);skill.put("unavailableReasonCode",reason);skill.put("actionType",null);
        if(reroll){skill.put("checkId",check==null?null:check.getCheckId());skill.put("authorizationRound",check==null?null:check.getAuthorizationRound());skill.put("nextSocialCost",check==null?null:check.getNextRerollSocialCost());skill.put("chain",check==null?null:check.getRerollChain());}return describeSource(game,player,owned,rule,skill);
    }
    private Map<String,Object> describeSource(long game,long player,Map<String,Object> owned,Map<String,Object> rule,Map<String,Object> view){
        if(!(rule.get("borrowedFromPlayerPartnerId") instanceof Number id))return view;
        var template=store.admitted(game,ResourceKind.PARTNER,n(rule,"partner_id"));
        var origin=store.optional("SELECT player_id FROM player_partner WHERE game_id=? AND id=?",game,id.longValue());
        var source=new LinkedHashMap<String,Object>();source.put("mode",Boolean.TRUE.equals(rule.get("bossBorrowed"))?"BORROWED":"COPIED");source.put("actorPlayerId",player);source.put("sourcePlayerPartnerId",id.longValue());source.put("sourcePlayerId",origin==null?null:n(origin,"player_id"));source.put("sourcePartnerId",n(template,"id"));source.put("sourcePartnerCode",s(template,"partner_code"));source.put("sourcePartnerName",s(template,"partner_name"));
        view.put("skillSource",source);return view;
    }
    private com.ariaplume.es.game.engine.partner.PartnerActiveEffect handler(String effect){var matches=activeEffects.orderedStream().filter(e->effect.equals(e.effectId())).toList();if(matches.size()!=1 || matches.get(0).frequency()==null)throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"伙伴主动技能与频率未唯一登记");return matches.get(0);}
    private com.ariaplume.es.game.engine.partner.PartnerActiveEffect.Context source(long game,long player,long instance,String effect){
        if(EngineAdmission.SWEETIE_REROLL.equals(effect))throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.ACTION_NOT_AVAILABLE,"甜贝儿仅通过现有reroll链发动");
        var owned=eligibility.activeSources(game,player).stream().filter(row->n(row,"id")==instance && "ACTIVE".equals(s(row,"status"))).findFirst().orElse(null);
        if(owned==null || !identities.identity(game,owned).skills())throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.ACTION_NOT_AVAILABLE,"伙伴未生效或技能身份不可用");
        var rule=eligibility.activeRules(game,player,owned).stream().filter(s->effect.equals(s(s,"effect_id")) && bonds.eligible(SkillContext.of(game,player,SkillContext.Timing.ATTRIBUTES,Map.of()),s)).findFirst().orElseThrow(()->new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_RESOURCE_NOT_ADMITTED));
        return new com.ariaplume.es.game.engine.partner.PartnerActiveEffect.Context(game,player,instance,owned,rule);
    }
    private String activeReason(com.ariaplume.es.game.engine.partner.PartnerActiveEffect.Context c,com.ariaplume.es.game.engine.partner.PartnerActiveEffect h,Map<String,Object> parameters,boolean selected){
        String blocked=modules.actionBlock(c.game(),c.player(),"USE_PARTNER_SKILL");if(blocked!=null)return blocked;
        var state=store.state(c.game());if(!"RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",c.game()),"status")))return "GAME_FINISHED";
        if(n(state,"current_player_id")!=c.player())return "NOT_YOUR_TURN";if(!"MIDDLE".equals(s(state,"phase")))return "MIDDLE_REQUIRED";if(s(state,"paused_reason")!=null)return "GAME_PAUSED";
        var check=pendingChecks.selectActiveByGameAndPlayer(c.game(),c.player());
        if(check!=null && com.ariaplume.es.game.engine.theft.EngineTheftEquipment.excluded(object(check.getPreparationJson()),"PARTNER").contains(c.instance()))return "PARTNER_TEMPORARILY_DISABLED";
        if(check!=null && !h.allowDuringCheck())return "CHECK_PENDING";
        if(check!=null && (com.ariaplume.es.game.engine.check.EngineServerDice.current(check).isEmpty() || !"ROLLED".equals(s(com.ariaplume.es.game.engine.check.EngineServerDice.state(check),"phase"))))return "ROLLED_CHECK_REQUIRED";
        if(check!=null && selected && (n(parameters,"checkId")!=check.getId() || n(parameters,"authorizationRound")!=check.getAuthorizationRound()))return "CHECK_AUTHORIZATION_EXPIRED";
        if(pendingQueue.head(c.game())!=null && !(check!=null && h.allowDuringCheck() && n(pendingQueue.head(c.game()),"player_id")==c.player()))return "REWARD_PENDING";
        if(h.frequency()==com.ariaplume.es.game.engine.partner.PartnerActiveEffect.Frequency.GAME_ONCE && SkillUsageService.triggered(store,c.game(),c.player(),"PARTNER_ACTIVE:"+h.effectId()))return "SKILL_USES_EXHAUSTED";
        var p=store.player(c.game(),c.player());for(var cost:h.cost(c).entrySet()){String col=switch(cost.getKey()){case "COINS"->"coins";case "PRESTIGE"->"prestige";case "SOCIAL"->"current_social_points";case "SPEED"->"current_speed_points";default->throw new IllegalArgumentException("技能费用资源不支持");};if(cost.getValue()<0)throw new IllegalArgumentException("技能费用不能为负");if(n(p,col)<cost.getValue())return "RESOURCE_NOT_ENOUGH";}
        return h.reason(c,parameters);
    }
    public Map<String,Object> activeView(long game,long player,Map<String,Object> owned,Map<String,Object> rule){
        var out=new LinkedHashMap<String,Object>();String effect=s(rule,"effect_id"),reason=null;var h=handler(effect);var c=new com.ariaplume.es.game.engine.partner.PartnerActiveEffect.Context(game,player,n(owned,"id"),owned,rule);
        if(!"ACTIVE".equals(s(owned,"status")))reason="PARTNER_PENDING_ACTIVE";else if(Boolean.FALSE.equals(rule.get("runtime_enabled")) || Boolean.FALSE.equals(rule.get("admitted")) || !identities.identity(game,owned).skills())reason="SKILL_NOT_ADMITTED";else if(eligibility.activeRules(game,player,owned).stream().noneMatch(r->effect.equals(s(r,"effect_id"))))reason="SKILL_SOURCE_NOT_AVAILABLE";else reason=activeReason(c,h,Map.of(),false);
        if(reason==null && !bonds.eligible(SkillContext.of(game,player,SkillContext.Timing.ATTRIBUTES,Map.of()),rule))reason="SKILL_NOT_ADMITTED";
        out.put("skillEffectId",effect);out.put("skillName",rule.get("skill_name"));out.put("skillText",rule.get("skill_text"));out.put("sourceType","PARTNER");out.put("playerPartnerId",n(owned,"id"));out.put("activationType","ACTIVE");out.put("actionType","USE_PARTNER_SKILL");out.put("canExecute",reason==null);out.put("unavailableReasonCode",reason);out.put("unavailableReason",reason==null?null:"当前不可发动："+reason);out.put("cost",h.cost(c));out.put("frequency",h.frequency().name());out.put("maxUses",h.frequency()==com.ariaplume.es.game.engine.partner.PartnerActiveEffect.Frequency.GAME_ONCE?1:null);out.put("used",uses(game,player,effect));out.put("parameters",h.options(c));var current=pendingChecks.selectActiveByGameAndPlayer(game,player);if(current!=null)out.put("check",Map.of("checkId",current.getId(),"authorizationRound",current.getAuthorizationRound(),"stateVersion",current.getStateVersion()));return describeSource(game,player,owned,rule,out);
    }
    public List<Map<String,Object>> activeViews(long game,long player){var result=new ArrayList<Map<String,Object>>();for(var owned:eligibility.activeSources(game,player))for(var rule:eligibility.activeRules(game,player,owned))if(activeEffects.orderedStream().anyMatch(h->h.effectId().equals(s(rule,"effect_id"))))result.add(activeView(game,player,owned,rule));return result;}
    public boolean allowsCheck(long game,long player,Map<String,Object> payload){if(!(payload.get("playerPartnerId") instanceof Number n) || !(payload.get("skillEffectId") instanceof String id))return false;var h=handler(id);var c=source(game,player,n.longValue(),id);return h.allowDuringCheck() && activeReason(c,h,parameters(payload),true)==null;}
    private Map<String,Object> parameters(Map<String,Object> payload){if(!(payload.get("parameters") instanceof Map<?,?>))throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.PARAM_INVALID,"缺少parameters对象");return object(payload.get("parameters"));}
    public Map<String,Object> active(long game,long player,Map<String,Object> payload){
        if(!payload.keySet().equals(Set.of("playerPartnerId","skillEffectId","parameters")) || !(payload.get("skillEffectId") instanceof String effect))throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.PARAM_INVALID);
        var c=source(game,player,com.ariaplume.es.game.engine.pending.PendingParameters.positive(payload,"playerPartnerId"),effect);var h=handler(effect);var parameters=parameters(payload);if(!h.parameterKeys().containsAll(parameters.keySet()))throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.PARAM_INVALID,"技能参数不属于服务端登记的选择");String reason=activeReason(c,h,parameters,true);if(reason!=null)throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.ACTION_NOT_AVAILABLE,reason);
        var charged=Map.copyOf(h.cost(c));for(var cost:charged.entrySet())facts.resource(game,player,cost.getKey(),-cost.getValue(),"PARTNER_SKILL_COST",Map.of("playerPartnerId",c.instance(),"skillEffectId",effect));if(h.frequency()==com.ariaplume.es.game.engine.partner.PartnerActiveEffect.Frequency.GAME_ONCE)SkillUsageService.claimOnce(store,game,player,"PARTNER_ACTIVE:"+effect);
        var result=new LinkedHashMap<String,Object>();var check=h.check(c,parameters);
        if(check==null)result.putAll(h.execute(c,parameters));else{var data=Map.<String,Object>of("playerPartnerId",c.instance(),"skillEffectId",effect,"parameters",parameters,"checkAttributeType",check.attribute(),"checkDifficulty",check.difficulty());long source=store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'PARTNER_ACTIVE_CHECK',?,'STATE',0,?,?,'ACTIVE')",game,player,"ACTIVE:"+UUID.randomUUID(),json(data),n(store.clock(game,player),"personal_turn_no"));var pending=checks.createPartnerSkill(game,player,source,check.attribute(),check.difficulty());var proof=new LinkedHashMap<>(data);proof.put("checkId",pending.getId());store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=? AND game_id=?",json(proof),source,game);result.put("pendingCheck",new com.ariaplume.es.rule.check.vo.PendingCheckVO(pending));}
        result.put("cost",charged);result.put("skillName",Objects.toString(c.skill().get("skill_name"),effect));result.put("playerPartnerId",c.instance());result.put("skillEffectId",effect);result.put("used",uses(game,player,effect)+1);facts.event(game,player,"PARTNER_SKILL_USED","PLAYER_PARTNER",c.instance(),"PARTNER",n(c.owned(),"partner_id"),"SUCCESS",null,null,result);presentations.effect(game,player,c.instance(),effect,result);return result;
    }
    private int uses(long game,long player,String effect){return (int)store.rows("SELECT metadata FROM game_event_log WHERE game_id=? AND player_id=? AND event_type='PARTNER_SKILL_USED'",game,player).stream().filter(r->effect.equals(s(object(r.get("metadata")),"skillEffectId"))).count();}
    public boolean activeCheckValid(com.ariaplume.es.rule.check.entity.PendingGameCheck c){var row=store.optional("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND player_id=? AND id=? AND source_code='PARTNER_ACTIVE_CHECK' AND status='ACTIVE'",c.getGameId(),c.getPlayerId(),c.getBusinessSourceId());if(row==null)return false;var proof=object(row.get("payload_json"));var context=source(c.getGameId(),c.getPlayerId(),n(proof,"playerPartnerId"),s(proof,"skillEffectId"));handler(s(proof,"skillEffectId"));return n(proof,"checkId")==c.getId() && Objects.equals(s(proof,"checkAttributeType"),c.getAttributeType()) && c.getDifficulty()==n(proof,"checkDifficulty")-n(object(c.getPreparationJson()),"difficultyReduction")+n(object(c.getPreparationJson()),"cloudDifficultyModifier")+n(object(c.getPreparationJson()),"reviewDifficultyModifier");}
    public Map<String,Object> activeCheckFinished(com.ariaplume.es.rule.check.entity.PendingGameCheck c,com.ariaplume.es.game.vo.CheckLogVO result){var row=store.one("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND id=? AND status='ACTIVE'",c.getGameId(),c.getBusinessSourceId());var proof=object(row.get("payload_json"));var context=source(c.getGameId(),c.getPlayerId(),n(proof,"playerPartnerId"),s(proof,"skillEffectId"));var continuation=new com.ariaplume.es.game.engine.partner.PartnerActiveEffect.Context(context.game(),context.player(),context.instance(),context.owned(),context.skill(),c.getId());var outcome=new LinkedHashMap<>(Objects.requireNonNull(handler(s(proof,"skillEffectId")).complete(continuation,object(proof.get("parameters")),result)));outcome.put("businessType","PARTNER_SKILL");outcome.put("playerPartnerId",context.instance());outcome.put("skillEffectId",s(proof,"skillEffectId"));proof.put("outcome",outcome);store.changed("UPDATE game_runtime_effect SET status='RESOLVED',payload_json=? WHERE game_id=? AND id=? AND status='ACTIVE'",json(proof),c.getGameId(),c.getBusinessSourceId());return outcome;}
    public String rerollReason(com.ariaplume.es.rule.check.entity.PendingGameCheck check,Map<String,Object> clock,Map<String,Object> bound,boolean claimed,boolean hasSkill){
        if(!hasSkill)return "NO_ACTIVE_SWEETIE_BELLE";
        if(claimed && n(clock,"sweetie_chain_check_id")!=check.getId())return "CHAIN_OWNED_BY_OTHER_CHECK";
        if(claimed && (!Boolean.TRUE.equals(check.getFreeRerollUsed()) || bound==null))return "CHAIN_STATE_INVALID";
        if(Boolean.TRUE.equals(check.getPaidRerollUsed()))return "CHAIN_EXHAUSTED";
        if(Boolean.TRUE.equals(check.getFreeRerollUsed()) && (!claimed || n(clock,"sweetie_chain_check_id")!=check.getId()))return "CHAIN_STATE_INVALID";
        return rerollCost(check)>n(store.player(check.getGameId(),check.getPlayerId()),"current_social_points")?"SOCIAL_NOT_ENOUGH":null;
    }
}
