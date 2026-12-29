package com.ariaplume.es.game.engine.review.team;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.action.PartnerRosterService;
import com.ariaplume.es.game.engine.partner.*;
import com.ariaplume.es.game.engine.partner.PartnerActiveEffect.Context;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.ReviewModule;
import com.ariaplume.es.game.engine.reward.RewardSettlementService;
import com.ariaplume.es.game.engine.skill.*;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.review.team.TeamDecisions.*;

// 本地未审核。三个选择均由原 USE_PARTNER_SKILL 分发，不另开动作入口。
@Service
public class TeamReviewService implements ReviewModule {
    private static final Set<String> M6=Set.of("TWILIGHT_SPARKLE","PINKIE_PIE","RAINBOW_DASH","APPLEJACK","RARITY","FLUTTERSHY");
    private final EngineStore store;
    private final PartnerIdentity identities;
    private final BondResolver bonds;
    private final SkillEligibility eligibility;
    private final EngineItemState items;
    private final EngineEquipmentChanges changes;
    private final PartnerRosterService roster;
    private final RewardSettlementService rewards;

    public TeamReviewService(EngineStore store,PartnerIdentity identities,BondResolver bonds,SkillEligibility eligibility,
                             @Lazy EngineItemState items,
                             @Lazy EngineEquipmentChanges changes,@Lazy PartnerRosterService roster,
                             @Lazy RewardSettlementService rewards){
        this.store=store;this.identities=identities;this.bonds=bonds;this.eligibility=eligibility;
        this.items=items;this.changes=changes;this.roster=roster;this.rewards=rewards;
    }
    @Override public String key(){return "team";}

    private PartnerSnapshot snapshot(long game,long player){return PartnerSnapshot.load(store,identities,game,player,Set.of());}
    private List<Long> owners(long game){
        return store.rows("SELECT DISTINCT player_id FROM player_partner WHERE game_id=? AND status='ACTIVE' ORDER BY player_id",game)
                .stream().map(row->n(row,"player_id")).toList();
    }
    public boolean m6Present(long game){
        var missing=new HashSet<>(M6);
        boolean sunset=false;
        for(long player:owners(game)){
            var current=snapshot(game,player);
            for(var member:current.members())if(member.identity().bonds())missing.remove(member.code());
            sunset|=current.sunsetM6();
        }
        return missing.isEmpty() || sunset && missing.size()==1;
    }
    @Override public Map<String,Object> view(long game,long player){
        var current=snapshot(game,player);
        var view=new LinkedHashMap<String,Object>();
        view.put("reviewStatus","UNREVIEWED_LOCAL");
        view.put("rewrite",current.choice(REWRITE));
        view.put("copy",current.choice(COPY));
        view.put("copyEffective",eligibility.learnedSkill(current).isPresent());
        view.put("master",current.choice(MASTER));
        view.put("sunsetM6",current.sunsetM6());
        view.put("temporarySkills",identities.borrowed(game,player,Set.of()).stream().map(row->Map.of(
                "playerPartnerId",n(row,"id"),"ownerPlayerId",n(row,"player_id"),
                "effectIds",eligibility.activeRules(game,player,row).stream()
                        .map(r->s(r,"effect_id")).toList())).toList());
        view.put("members",current.members().stream().map(m->Map.of("playerPartnerId",m.instance(),"partnerCode",m.code(),
                "countsAsPartner",m.identity().partner(),"slots",m.identity().slots(),"families",new TreeSet<>(m.identity().families()))).toList());
        return view;
    }
    List<Map<String,Object>> choices(Context c){
        if(!"ACTIVE".equals(s(c.owned(),"status")))return List.of();
        var current=snapshot(c.game(),c.player());
        if(current.members().stream().noneMatch(m->m.instance()==c.instance() && m.identity().skills()))return List.of();
        return switch(s(c.skill(),"effect_id")){
            case REWRITE -> rewrites(c,current);
            case MASTER -> master(c,current);
            case COPY -> copies(c,current);
            default -> throw new IllegalArgumentException("未登记的伙伴选择");
        };
    }
    private List<Map<String,Object>> rewrites(Context c,PartnerSnapshot current){
        var choices=new ArrayList<Map<String,Object>>();
        var codes=new HashSet<String>();
        for(var card:store.configs(c.game(),ResourceKind.PARTNER,true))codes.add(s(card,"partner_code"));
        for(var target:current.members()){
            if(target.instance()==c.instance() || !target.identity().bonds() || !target.identity().skills())continue;
            for(var skill:current.skills()){
                if(!"BOND".equals(s(skill,"skill_type")) || n(skill,"partner_id")!=n(target.owned(),"partner_id")
                        || Boolean.FALSE.equals(skill.get("runtime_enabled")))continue;
                var once=BondResolver.usageKey(skill);
                if(once!=null && SkillUsageService.triggered(store,c.game(),c.player(),once))continue;
                for(String code:bonds.targets(skill)){
                    if(!codes.contains(code) || current.bondMember(code))continue;
                    choices.add(Map.of("targetPlayerPartnerId",target.instance(),"targetSkillEffectId",s(skill,"effect_id"),"asPartnerCode",code));
                }
            }
        }
        return choices;
    }
    private List<Map<String,Object>> master(Context c,PartnerSnapshot current){
        if(!current.paired("SUNSET_SHIMMER","TWILIGHT_SPARKLE"))return List.of();
        var choices=new ArrayList<Map<String,Object>>();
        choices.add(Map.of("choice","JOIN_M6"));
        for(var member:current.members())if("TWILIGHT_SPARKLE".equals(member.code()) && member.identity().bonds()
                && items.rosterChangeReason(c.game(),c.player(),null,member.instance(),Set.of())==null)
            choices.add(Map.of("choice","DISMISS_TWILIGHT","targetPlayerPartnerId",member.instance()));
        return choices;
    }
    private List<Map<String,Object>> copies(Context c,PartnerSnapshot current){
        var choices=new ArrayList<Map<String,Object>>();
        for(long player:owners(c.game())){
            var sourceTeam=player==c.player()?current:snapshot(c.game(),player);
            for(var source:sourceTeam.members()){
                if(source.instance()==c.instance() || !source.identity().skills() || !"NORMAL".equals(s(source.definition(),"partner_type")))continue;
                for(var skill:current.skills()){
                    if(n(source.owned(),"partner_id")!=n(skill,"partner_id") || !TeamBorrowing.allowed(skill,false))continue;
                    choices.add(Map.of("sourcePlayerPartnerId",source.instance(),"borrowedEffectId",s(skill,"effect_id")));
                }
            }
        }
        return choices;
    }
    private boolean matches(Map<String,Object> option,Map<String,Object> params){
        if(!option.keySet().equals(params.keySet()))return false;
        for(var entry:option.entrySet()){
            var value=params.get(entry.getKey());
            if(entry.getValue() instanceof Number number){
                if(!(value instanceof Integer || value instanceof Long) || number.longValue()!=((Number)value).longValue())return false;
            }else if(!entry.getValue().equals(value))return false;
        }
        return true;
    }
    String unavailable(Context c,Map<String,Object> params){
        var options=choices(c);
        if(options.isEmpty())return "NO_ELIGIBLE_TEAM_CHOICE";
        return params.isEmpty() || options.stream().anyMatch(option->matches(option,params))?null:"INVALID_TEAM_CHOICE";
    }
    Map<String,Object> choose(Context c,Map<String,Object> params){
        var choice=new LinkedHashMap<>(choices(c).stream().filter(option->matches(option,params)).findFirst()
                .orElseThrow(()->new BusinessException(ErrorCode.PARAM_INVALID,"请选择当前有效的伙伴技能候选")));
        long game=c.game(),player=c.player();
        if(COPY.equals(s(c.skill(),"effect_id"))){
            var source=store.one("SELECT partner_id,player_id FROM player_partner WHERE game_id=? AND id=? AND status='ACTIVE'",
                    game,n(choice,"sourcePlayerPartnerId"));
            choice.put("sourcePartnerId",n(source,"partner_id"));
            choice.put("sourcePlayerId",n(source,"player_id"));
        }
        var before=changes.snapshot(game,player);
        TeamDecisions.record(store,c,choice);
        if("DISMISS_TWILIGHT".equals(s(choice,"choice"))){
            roster.dismissForSkill(game,player,n(choice,"targetPlayerPartnerId"),MASTER);
            var plan=rewards.grant(game,player,"PRESTIGE",8,"PARTNER_SKILL_REWARD",Map.of("sourceId",c.instance(),"effectId",MASTER));
            choice.put("prestigeGranted",plan.adjusted().getOrDefault("PRESTIGE",0));
        }
        changes.reconcile(game,player,before,false);
        items.validateHoldings(game,player);
        return choice;
    }
}
