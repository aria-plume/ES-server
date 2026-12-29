package com.ariaplume.es.game.engine.partner;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.team.TeamDecisions;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 只在一次同步计算中传递；不跨请求缓存，写入后必须重新获取。
public record PartnerSnapshot(List<Member> members,List<Map<String,Object>> skills,Map<String,Map<String,Object>> decisions) {
    public PartnerSnapshot(List<Member> members,List<Map<String,Object>> skills){this(members,skills,Map.of());}
    public record Member(long instance,Map<String,Object> owned,Map<String,Object> definition,PartnerIdentity.Identity identity){
        public String code(){return s(definition,"partner_code");}
    }
    public static PartnerSnapshot load(EngineStore store,PartnerIdentity identities,long game,long player,Set<Long> excluded){
        var held=identities.held(game,player);
        var skills=store.configs(game,ResourceKind.PARTNER_SKILL,true);
        if(held.isEmpty() || identities.disabled(game,player))return new PartnerSnapshot(List.of(),skills);
        var definitions=store.configs(game,ResourceKind.PARTNER,true);var members=new ArrayList<Member>();var rules=identities.rulesForRoster(held,definitions);
        for(var p:held)if("ACTIVE".equals(s(p,"status")) && !excluded.contains(n(p,"id"))){var definition=definitions.stream().filter(d->n(d,"id")==n(p,"partner_id")).findFirst().orElseThrow();members.add(new Member(n(p,"id"),p,definition,identities.identity(p,held,excluded,rules)));}
        boolean choices=members.stream().anyMatch(m->Set.of("APPLE_BLOOM","STARLIGHT_GLIMMER","SUNSET_SHIMMER").contains(m.code()));
        return new PartnerSnapshot(List.copyOf(members),skills,choices?TeamDecisions.load(store,game,player):Map.of());
    }
    public Map<String,Object> choice(String effect){
        var row=decisions.get(effect);
        if(row!=null && members.stream().anyMatch(m->m.instance()==n(row,"playerPartnerId") && m.identity().skills()))return row;
        return Map.of();
    }
    public boolean bondMember(String code){
        return members.stream().anyMatch(m->m.identity().bonds() && code.equals(m.code()));
    }
    private boolean hasSkill(Member member,String effect){
        return member.identity().skills() && skills.stream().anyMatch(skill->n(skill,"partner_id")==n(member.owned(),"partner_id")
                && effect.equals(s(skill,"effect_id")) && !Boolean.FALSE.equals(skill.get("runtime_enabled")));
    }
    public boolean substitutes(Member member,String sourceCode,String effect,String targetCode){
        if(!member.identity().bonds() || !member.identity().skills())return false;
        if("PRINCESS_CELESTIA".equals(member.code()))return !"PRINCESS_CELESTIA".equals(sourceCode)
                && hasSkill(member,"BOND_CELESTIA_ANY_BOND_PARTNER");
        var choice=choice(TeamDecisions.REWRITE);
        if(n(choice,"playerPartnerId")!=member.instance() || !targetCode.equals(s(choice,"asPartnerCode")))return false;
        return members.stream().anyMatch(target->target.instance()==n(choice,"targetPlayerPartnerId") && target.identity().bonds()
                && (effect==null?target.code().equals(sourceCode):effect.equals(s(choice,"targetSkillEffectId"))));
    }
    public boolean paired(String source,String target){
        if(!bondMember(source))return false;
        return bondMember(target) || members.stream().anyMatch(m->substitutes(m,source,null,target));
    }
    public boolean sunsetM6(){
        return "JOIN_M6".equals(s(choice(TeamDecisions.MASTER),"choice")) && paired("SUNSET_SHIMMER","TWILIGHT_SPARKLE");
    }
    // 缺项和零含义不同，先在临时成员副本做赋值，再让通用层计算增量及团队极值。
    public void applyTeamAttributes(Map<Long,Map<String,Object>> attributes){
        for(var member:members){
            var row=attributes.get(member.instance());
            if(row==null)continue;
            switch(member.code()){
                case "DOCTOR_HOOVES" -> {
                    if(hasSkill(member,"BOND_DOCTOR_DERPY_SOCIAL_SET_4") && paired(member.code(),"DERPY"))row.put("attr_social",4);
                }
                case "TRIXIE" -> {
                    if(paired("STARLIGHT_GLIMMER",member.code()) && members.stream().anyMatch(m->hasSkill(m,TeamDecisions.REFORM)))row.put("attr_mind","-");
                }
                case "SUNSET_SHIMMER" -> {if(sunsetM6())row.put("attr_mind","-");}
            }
        }
    }
}
