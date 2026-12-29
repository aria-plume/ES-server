package com.ariaplume.es.game.engine.skill;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.partner.PartnerSnapshot;
import com.ariaplume.es.game.engine.review.team.TeamDecisions;
import com.ariaplume.es.game.engine.review.team.TeamBorrowing;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
@Service
public class SkillEligibility {
    private final EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired private BondResolver bonds;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerIdentity identities;
    public SkillEligibility(EngineStore store){this.store=store;}
    public record Source(long instance,Map<String,Object> partner,Map<String,Object> skill){}
    // 只把真实普通技能赋给小苹花，不赋予原卡身份、羁绊、触发记录或第二个次数池。
    public Optional<Map<String,Object>> learnedSkill(PartnerSnapshot snapshot){
        var choice=snapshot.choice(TeamDecisions.COPY);
        if(choice.isEmpty())return Optional.empty();
        String effect=s(choice,"borrowedEffectId");
        if(effect==null || TeamDecisions.COPY.equals(effect))return Optional.empty();
        for(var rule:snapshot.skills()){
            if(!effect.equals(s(rule,"effect_id")) || !TeamBorrowing.allowed(rule,false) || n(rule,"partner_id")!=n(choice,"sourcePartnerId"))continue;
            if(snapshot.members().stream().anyMatch(m->m.identity().skills() && n(m.owned(),"partner_id")==n(rule,"partner_id")))return Optional.empty();
            return Optional.of(TeamBorrowing.project(rule,n(choice,"sourcePlayerPartnerId"),false));
        }
        return Optional.empty();
    }
    public List<Map<String,Object>> activeSources(long game,long player){
        var result=new ArrayList<>(identities.held(game,player));
        result.addAll(identities.borrowed(game,player,Set.of()));
        return List.copyOf(result);
    }
    public List<Map<String,Object>> originalRules(long game,Map<String,Object> owned){
        return store.configs(game,ResourceKind.PARTNER_SKILL,false).stream().filter(rule->n(rule,"partner_id")==n(owned,"partner_id") && n(rule,"enabled")==1).toList();
    }
    public List<Map<String,Object>> activeRules(long game,long player,Map<String,Object> owned){
        long partner=n(owned,"partner_id");
        var result=new ArrayList<Map<String,Object>>();
        boolean temporary=owned.containsKey("_borrowedFor");
        if(n(owned,"game_id")!=game || n(owned,temporary?"_borrowedFor":"player_id")!=player)return List.of();
        for(var rule:store.configs(game,ResourceKind.PARTNER_SKILL,true))if(n(rule,"partner_id")==partner){
            if(!temporary)result.add(rule);
            else if(TeamBorrowing.allowed(rule,true))result.add(TeamBorrowing.project(rule,n(owned,"id"),true));
        }
        if(temporary){
            var snapshot=PartnerSnapshot.load(store,identities,game,player,Set.of());
            learnedSkill(snapshot).ifPresent(copy->
                    result.removeIf(skill->Objects.equals(s(skill,"effect_id"),s(copy,"effect_id"))));
            return List.copyOf(result);
        }
        if("ACTIVE".equals(s(owned,"status")) && result.stream().anyMatch(r->TeamDecisions.COPY.equals(s(r,"effect_id")))){
            var snapshot=PartnerSnapshot.load(store,identities,game,player,Set.of());
            if(n(snapshot.choice(TeamDecisions.COPY),"playerPartnerId")==n(owned,"id"))learnedSkill(snapshot).ifPresent(result::add);
        }
        return List.copyOf(result);
    }
    public PartnerSnapshot snapshot(SkillContext c){return c.data().get("_partnerSnapshot") instanceof PartnerSnapshot s?s:PartnerSnapshot.load(store,identities,c.game(),c.player(),c.excludedPartners());}
    public List<Source> partners(SkillContext c){
        var out=new ArrayList<Source>();
        var snapshot=snapshot(c);
        var data=new LinkedHashMap<>(c.data());
        data.put("_partnerSnapshot",snapshot);
        var context=new SkillContext(c.game(),c.player(),c.timing(),data,c.excludedPartners());
        var groups=new HashMap<String,String>();for(var rule:snapshot.skills())if("BOND".equals(s(rule,"skill_type"))){String effect=s(rule,"effect_id"),group=Objects.toString(BondResolver.usageKey(rule),"CONTINUOUS:"+effect);String previous=groups.putIfAbsent(effect,group);if(previous!=null && !previous.equals(group))throw new IllegalArgumentException("同一羁绊效果登记了冲突的生命周期组");}
        for(var member:snapshot.members()){
            if(!member.identity().skills())continue;
            for(var skill:snapshot.skills())if(n(skill,"partner_id")==n(member.owned(),"partner_id") && (!"BOND".equals(s(skill,"skill_type")) || member.identity().bonds()) && bonds.eligible(context,skill))out.add(new Source(member.instance(),member.definition(),skill));
            if("APPLE_BLOOM".equals(member.code()) && n(snapshot.choice(TeamDecisions.COPY),"playerPartnerId")==member.instance())
                learnedSkill(snapshot).filter(rule->bonds.eligible(context,rule))
                    .ifPresent(rule->out.add(new Source(member.instance(),member.definition(),rule)));
        }
        for(var loan:identities.borrowed(c.game(),c.player(),c.excludedPartners())){
            var partner=store.admitted(c.game(),ResourceKind.PARTNER,n(loan,"partner_id"));
            for(var skill:snapshot.skills()){
                if(n(skill,"partner_id")!=n(loan,"partner_id") || !TeamBorrowing.allowed(skill,true))continue;
                if(out.stream().anyMatch(src->Objects.equals(s(src.skill(),"effect_id"),s(skill,"effect_id"))))continue;
                out.add(new Source(n(loan,"id"),partner,TeamBorrowing.project(skill,n(loan,"id"),true)));
            }
        }
        return out;
    }
}
