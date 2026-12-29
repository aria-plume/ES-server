package com.ariaplume.es.game.engine.attribute;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.contracts.ContractQuests;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
@Primary
public class EngineAttributes implements TeamAttributeService {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private ContractQuests contracts;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.boss.BossReviewService boss;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService reviewQuests;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.skill.SkillDispatcher skills;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerIdentity identities;
    private final EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.resource.EngineItemState items;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.resource.EngineEquipmentEligibility equipmentEligibility;
    private final AttributeCalculator calculator=new AttributeCalculator();
    public EngineAttributes(EngineStore store){this.store=store;}
    public AttributeCalculator.Result calculate(long gameId,long playerId) {
        return calculate(gameId,playerId,Set.of(),Set.of());
    }
    public AttributeCalculator.Result calculate(long gameId,long playerId,Set<Long> excludedItems,Set<Long> excludedPartners) {
        return detail(gameId,playerId,excludedItems,excludedPartners).attributes();
    }
    public record Detail(AttributeCalculator.Result attributes,List<com.ariaplume.es.game.engine.skill.SkillResult> teamEffects){}
    public Detail detail(long gameId,long playerId,Set<Long> excludedItems,Set<Long> excludedPartners) {
        var state=store.state(gameId);
        var p=store.player(gameId,playerId);
        var character=new LinkedHashMap<String,Object>(store.admitted(gameId,ResourceKind.CHARACTER,n(p,"initial_character_id")));
        for(String key:AttributeCalculator.KEYS)character.put("attr_"+key,n(character,"attr_"+key)+com.ariaplume.es.game.engine.skill.CharacterSkillHandler.ownBonus(store,gameId,playerId,key));
        var partners=new ArrayList<Map<String,Object>>();
        var snapshot=com.ariaplume.es.game.engine.partner.PartnerSnapshot.load(store,identities,gameId,playerId,excludedPartners);
        var members=new LinkedHashMap<Long,Map<String,Object>>();
        for(var member:snapshot.members()) {
            if(!member.identity().attributes())continue;
            members.put(member.instance(),new LinkedHashMap<>(store.config(gameId,ResourceKind.PARTNER_ATTRIBUTE,n(member.owned(),"partner_id"))));
        }
        long turn=n(store.clock(gameId,playerId),"personal_turn_no");
        snapshot.applyTeamAttributes(members);
        var calculationData=Map.<String,Object>of("turn",turn,"_partnerSnapshot",snapshot);
        for(var correction:skills.dispatch(new com.ariaplume.es.game.engine.skill.SkillContext(gameId,playerId,com.ariaplume.es.game.engine.skill.SkillContext.Timing.MEMBER_ATTRIBUTES,calculationData,excludedPartners))){
            var values=correction.values();var target="CHARACTER".equals(s(values,"memberType"))?character:members.get(n(values,"memberId"));
            if(target==null)throw new IllegalArgumentException("自身属性修正指向非生效成员");
            if(values.get("deltas")!=null)for(var delta:object(values.get("deltas")).entrySet()){if(!AttributeCalculator.KEYS.contains(delta.getKey()))throw new IllegalArgumentException("未知自身属性");String key="attr_"+delta.getKey();if(AttributeCalculator.provides(target.get(key)))target.put(key,Integer.parseInt(target.get(key).toString())+Math.toIntExact(((Number)delta.getValue()).longValue()));}
            if(values.get("set")!=null)for(var set:object(values.get("set")).entrySet()){if(!AttributeCalculator.KEYS.contains(set.getKey()) || !(set.getValue() instanceof Number))throw new IllegalArgumentException("自身定值属性损坏");target.put("attr_"+set.getKey(),((Number)set.getValue()).intValue());}
        }
        reviewQuests.applyMagic(gameId,playerId,members);
        partners.addAll(members.values());
        var villain=new LinkedHashMap<String,Object>();boss.panel(gameId,playerId).forEach((key,value)->villain.put("attr_"+key,value));if(!villain.isEmpty())partners.add(villain);
        var equipment=new ArrayList<Map<String,Object>>();
        int conversion=0;
        for(var owned:equipmentEligibility.effective(gameId,playerId,excludedItems,excludedPartners)){
            var item=new LinkedHashMap<>(store.admitted(gameId,ResourceKind.ITEM,n(owned,"item_id")));
            if(n(item,"id")==1007 && identities.partnerCount(gameId,playerId,excludedPartners)==0)for(String key:AttributeCalculator.KEYS)item.put("attr_"+key+"_delta",1);
            if(n(item,"id")==1015)conversion+=items.trailerSpeed(gameId,playerId,n(owned,"id"));
            equipment.add(item);
        }
        var effects=new ArrayList<Map<String,Object>>();
        // 拖车兑换是独立1↔1面板转换，不受耳机翻倍，也不修改已发资源。
        if(conversion!=0)effects.add(Map.of("speed",conversion));
        var teamEffects=skills.dispatch(new com.ariaplume.es.game.engine.skill.SkillContext(gameId,playerId,com.ariaplume.es.game.engine.skill.SkillContext.Timing.ATTRIBUTES,calculationData,excludedPartners));
        for(var result:teamEffects)effects.add(result.values());
        int mind=contracts.mindDelta(gameId,playerId);
        if(mind!=0)effects.add(Map.of("mind",mind));
        effects.addAll(store.rows("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND player_id=? AND status='ACTIVE' "
                +"AND starts_personal_turn<=? AND (expires_personal_turn IS NULL OR expires_personal_turn>=?) ORDER BY priority,id",gameId,playerId,turn,turn)
                .stream().map(e->object(e.get("payload_json"))).toList());
        var calculated=calculator.calculate(character,partners,equipment,effects);var highest=new LinkedHashMap<String,Integer>();calculated.highest().forEach((key,value)->highest.put(key,boss.adjustAttribute(gameId,playerId,key,value)));
        return new Detail(new AttributeCalculator.Result(Collections.unmodifiableMap(highest),boss.adjustAttribute(gameId,playerId,"mind",calculated.lowestMind())),teamEffects);
    }
    @Override public int resolveBestAttribute(Long gameId,Long playerId,Long characterId,String attributeType) {
        var value=calculate(gameId,playerId).highest().get(attributeType.toLowerCase(Locale.ROOT));
        if(value==null)throw new IllegalArgumentException("未知六维");return value;
    }
    @Override public int resolveLowestMind(Long gameId,Long playerId,Long characterId){return calculate(gameId,playerId).lowestMind();}
}
