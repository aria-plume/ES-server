package com.ariaplume.es.game.engine.review.team;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.partner.PartnerPassiveEffect;
import com.ariaplume.es.game.engine.reward.RewardPlan;
import com.ariaplume.es.game.engine.skill.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.util.*;
import java.util.function.ToIntFunction;

import static com.ariaplume.es.game.engine.EngineStore.n;
import static com.ariaplume.es.game.engine.review.team.TeamDecisions.*;

// 未审核：先按本人 START 同一快照算追平差额，再加固定奖励。差额为零也消耗这次羁绊。
@Configuration(proxyBeanMethods=false)
class TeamEffects {
    private record Prestige(String effectId,int priority,ToIntFunction<SkillContext> amount) implements PartnerPassiveEffect {
        public Category category(){return Category.EVENT;}
        public Set<SkillContext.Timing> timings(){return Set.of(SkillContext.Timing.BOND_START);}
        public SkillResult apply(SkillContext context,SkillEligibility.Source source){
            if(BondResolver.usageKey(source.skill())==null)throw new IllegalArgumentException("一次性伙伴奖励未冻结次数组");
            return SkillResult.reward(effectId,"PARTNER",source.instance(),priority,
                    List.of(new SkillResult.RewardChange("PRESTIGE","PRESTIGE",RewardPlan.Mode.ADD,amount.applyAsInt(context),0)));
        }
    }
    @Bean PartnerPassiveEffect lunaCelestia(EngineStore store){
        return new Prestige(LUNA,5,c->{
            long highest=n(store.one("SELECT MAX(prestige) AS peak FROM game_player WHERE game_id=?",c.game()),"peak");
            return Math.toIntExact(highest-n(store.player(c.game(),c.player()),"prestige"));
        });
    }
    @Bean PartnerPassiveEffect starlightReform(){return new Prestige(REFORM,30,c->3);}
    @Bean PartnerPassiveEffect cutieMarkCrusaders(){return new Prestige(CMC,30,c->8);}

    // 原卡扩栏已计入冻结身份。仅补小苹花永久学得的扩栏，不让临时借技改变实卡负担。
    private record LearnedSlots(String effectId,int slots) implements PartnerPassiveEffect {
        public Category category(){return Category.NUMERIC;}
        public Set<SkillContext.Timing> timings(){return Set.of(SkillContext.Timing.CAPACITY);}
        public int priority(){return 30;}
        public SkillResult apply(SkillContext context,SkillEligibility.Source source){
            if(!Boolean.FALSE.equals(source.skill().get("bossBorrowed")))return null;
            return new SkillResult(effectId,"PARTNER",source.instance(),priority(),Map.of("partnerCapacity",slots),List.of());
        }
    }
    @Bean PartnerPassiveEffect learnedPinkieSlots(){return new LearnedSlots("PINKIE_PARTNER_SLOT_PLUS_3",3);}
    @Bean PartnerPassiveEffect learnedStarSlots(){return new LearnedSlots("STARLIGHT_PARTNER_SLOT_PLUS_1",1);}
}
