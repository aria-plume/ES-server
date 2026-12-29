package com.ariaplume.es.game.engine.review.steal;

import com.ariaplume.es.game.engine.EngineFacts;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.partner.PartnerPassiveEffect;
import com.ariaplume.es.game.engine.review.ReviewModule;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.engine.reward.RewardSettlementService;
import com.ariaplume.es.game.engine.skill.*;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 未审核。偷窃仍只有原 STEAL 入口；同一次裁决的资格来自本局生效实例和持续羁绊。
@Service
public class StealReviewService implements ReviewModule, PartnerPassiveEffect {
    public static final String ESCAPE="TRIXIE_STEAL_FAIL_SPEED_CHECK_CANCEL_PENALTY";
    private static final String GUARD="FLASH_SENTRY_UNTARGETABLE_BY_STEAL";
    private static final String DIAMOND="DIAMOND_MIND_0_STEAL_QUEST";
    private static final String SUNSET="SUNSET_STEAL_SUCCESS_PRESTIGE_PLUS_1";
    private static final String ALLIANCE="BOND_TRIXIE_SUNSET_STEAL_SOCIAL_COST_2";
    private final EngineStore store;
    private final SkillEligibility eligibility;
    private final BossReviewService boss;
    private final EngineFacts facts;
    private final RewardSettlementService rewards;
    private final PartnerPresentations presentations;

    public StealReviewService(EngineStore store,@Lazy SkillEligibility eligibility,@Lazy BossReviewService boss,
                              @Lazy EngineFacts facts,@Lazy RewardSettlementService rewards,@Lazy PartnerPresentations presentations){
        this.store=store;this.eligibility=eligibility;this.boss=boss;
        this.facts=facts;this.rewards=rewards;this.presentations=presentations;
    }
    @Override public String key(){return "steal";}
    @Override public String effectId(){return "BOND_DIAMOND_CMC_MIND_MINUS_1";}
    @Override public Category category(){return Category.NUMERIC;}
    @Override public Set<SkillContext.Timing> timings(){return Set.of(SkillContext.Timing.ATTRIBUTES);}
    @Override public int priority(){return 25;}
    @Override public SkillResult apply(SkillContext context,SkillEligibility.Source source){
        return new SkillResult(effectId(),"PARTNER",source.instance(),priority(),Map.of("mind",-1),List.of());
    }

    public record Skills(long guard,long diamond,long sunset,long alliance,long escape,boolean shadowLock){
        public boolean canStealQuest(int mind){return diamond>0 && mind==0;}
        public int cost(int remaining){return alliance>0?2:remaining;}
    }

    private Map<String,Long> sources(long game,long player){
        var sources=new LinkedHashMap<String,Long>();
        var context=SkillContext.of(game,player,SkillContext.Timing.ACTION_ELIGIBILITY,Map.of("action","STEAL"));
        for(var source:eligibility.partners(context)){
            sources.merge(s(source.skill(),"effect_id"),source.instance(),Math::min);
        }
        return sources;
    }
    public Skills skills(long game,long player){
        var ids=sources(game,player);
        return new Skills(ids.getOrDefault(GUARD,0L),ids.getOrDefault(DIAMOND,0L),ids.getOrDefault(SUNSET,0L),
                ids.getOrDefault(ALLIANCE,0L),ids.getOrDefault(ESCAPE,0L),boss.owns(game,player,"SHADOW_LOCK"));
    }
    public boolean guarded(long game,long target){return sources(game,target).containsKey(GUARD);}
    public boolean ignoresBow(long game,long actor){return boss.hasVillain(game,actor);}
    public boolean forbiddenItem(long game,long actor,long card){return boss.forbiddenShopCard(game,actor,card);}
    @Override public Map<String,Object> view(long game,long player){
        var available=skills(game,player);
        return Map.of("reviewStatus","未审核","guarded",available.guard()>0,"shadowLock",available.shadowLock(),
                "diamondPlayerPartnerId",available.diamond(),"sunsetPlayerPartnerId",available.sunset(),
                "alliancePlayerPartnerId",available.alliance(),"escapePlayerPartnerId",available.escape());
    }
    public void started(long game,long player,long theft,String target,Skills skills){
        var context=Map.<String,Object>of("theftId",theft);
        if(skills.alliance()>0)presentations.effect(game,player,skills.alliance(),ALLIANCE,context);
        if("PLAYER_QUEST".equals(target))presentations.effect(game,player,skills.diamond(),DIAMOND,context);
    }

    // 冥影的转移不属于额外奖励，不能被奖励倍率放大；余晖的奖励单独按原奖励计划结算。
    public void settle(long game,long actor,Map<String,Object> theft,boolean won,Skills skills,Map<String,Object> result){
        if(skills.shadowLock())result.put("shadowLock",true);
        if(!won)return;
        long id=n(theft,"id");
        int stolen=0,bonus=0;
        if("PLAYER_PRESTIGE".equals(s(theft,"target_type"))){
            long victim=n(theft,"defender_player_id");
            stolen=Math.min(2,Math.toIntExact(n(store.player(game,victim),"prestige")));
            facts.resource(game,victim,"PRESTIGE",-stolen,"THEFT_TRANSFER",Map.of("theftId",id,"toPlayerId",actor));
            facts.resource(game,actor,"PRESTIGE",stolen,"THEFT_TRANSFER",Map.of("theftId",id,"fromPlayerId",victim));
            result.put("prestigeTransferred",stolen);
        }
        if(skills.sunset()>0){
            var context=new LinkedHashMap<String,Object>();
            context.put("theftId",id);
            context.put("playerPartnerId",skills.sunset());
            context.put("effectId",SUNSET);
            if(skills.alliance()>0)context.put("alliancePlayerPartnerId",skills.alliance());
            var plan=rewards.grant(game,actor,"PRESTIGE",skills.alliance()>0?2:1,"PARTNER_SKILL_REWARD",context);
            bonus=plan.adjusted().getOrDefault("PRESTIGE",0);
            context.put("prestigeGranted",bonus);
            result.put("sunset",context);
            presentations.effect(game,actor,skills.sunset(),SUNSET,context);
        }
        if(result.containsKey("prestigeTransferred") || skills.sunset()>0){
            var gains=new LinkedHashMap<>(object(result.get("actualGains")));
            gains.put("prestige",Math.addExact(stolen,bonus));
            result.put("actualGains",gains);
            result.put("prestigeAfter",n(store.player(game,actor),"prestige"));
        }
    }
}
