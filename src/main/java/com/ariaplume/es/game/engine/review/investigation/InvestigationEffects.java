package com.ariaplume.es.game.engine.review.investigation;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.partner.*;
import com.ariaplume.es.game.engine.reward.RewardPlan;
import com.ariaplume.es.game.engine.skill.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.*;
import java.util.function.BiFunction;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.skill.SkillContext.Timing.*;

// 所有数值、事实奖励及一次羁绊均由原技能分发器调用，无独立次数表。
@Configuration(proxyBeanMethods=false)
class InvestigationEffects {
    private static final Set<String> MAGIC_RACES=Set.of(
            "TWILIGHT_SPARKLE","PRINCESS_CELESTIA","PRINCESS_LUNA","PRINCESS_CADANCE","FLURRY_HEART",
            "RARITY","DJ_PON3","LYRA","TRIXIE","STARLIGHT_GLIMMER","SUNSET_SHIMMER","SWEETIE_BELLE",
            "SHINING_ARMOR","STARSWIRL");
    private static final Set<String> FAMILY=Set.of("PRINCESS_CADANCE","FLURRY_HEART","SHINING_ARMOR");
    private final EngineStore store;

    InvestigationEffects(EngineStore store) {this.store=store;}

    private record Passive(String effectId, SkillContext.Timing timing,
                           BiFunction<SkillContext,SkillEligibility.Source,SkillResult> handler) implements PartnerPassiveEffect {
        public Category category() {return timing==FACT || timing==BOND_START?Category.EVENT:Category.NUMERIC;}
        public Set<SkillContext.Timing> timings() {return Set.of(timing);}
        public int priority() {return 0;}
        public SkillResult apply(SkillContext context,SkillEligibility.Source source) {return handler.apply(context,source);}
    }

    private static PartnerSnapshot snapshot(SkillContext context) {
        return (PartnerSnapshot)context.data().get("_partnerSnapshot");
    }

    private static SkillResult attribute(SkillEligibility.Source source,Map<String,Object> values) {
        String effect=s(source.skill(),"effect_id");
        return new SkillResult(effect,"PARTNER",source.instance(),0,values,List.of(),null,effect);
    }

    private static SkillResult social(SkillEligibility.Source source,int amount) {
        return amount==0?null:attribute(source,Map.of("memberType","PARTNER","memberId",source.instance(),
                "deltas",Map.of("social",amount)));
    }

    @Bean PartnerPassiveEffect autumnOthers() {
        return new Passive("AUTUMN_PARTNER_SLOT_PLUS_2",MEMBER_ATTRIBUTES,(context,source)->{
            // 栏位由 runtimeIdentity.capacityBonus 唯一提供。
            int count=(int)snapshot(context).members().stream()
                    .filter(m->m.instance()!=source.instance() && m.identity().partner()).count();
            return social(source,count);
        });
    }

    @Bean PartnerPassiveEffect autumnFriendship() {
        return new Passive("BOND_AUTUMN_FLUTTERSHY_APPLEJACK_SOCIAL_PLUS_1",MEMBER_ATTRIBUTES,
                (context,source)->social(source,1));
    }

    @Bean PartnerPassiveEffect starswirlMagic() {
        return new Passive("BOND_STARSWIRL_UNICORN_ALICORN_MAGIC_PLUS_2",ATTRIBUTES,(context,source)->{
            int count=(int)snapshot(context).members().stream().filter(m->m.instance()!=source.instance()
                    && m.identity().partner() && m.identity().bonds() && MAGIC_RACES.contains(m.code())).count();
            return count==0?null:attribute(source,Map.of("magic",2*count));
        });
    }

    private static SkillResult reward(SkillEligibility.Source source,String resource,int amount) {
        return SkillResult.reward(s(source.skill(),"effect_id"),"PARTNER",source.instance(),0,
                List.of(new SkillResult.RewardChange(resource,resource,RewardPlan.Mode.ADD,amount,0)));
    }

    @Bean PartnerPassiveEffect shiningTwilight() {
        return new Passive("BOND_SHINING_TWILIGHT_INVESTIGATION_PRESTIGE_PLUS_2",FACT,(context,source)->
                "INVESTIGATION_SUCCESS".equals(context.data().get("eventType"))?reward(source,"PRESTIGE",2):null);
    }

    @Bean PartnerPassiveEffect bonBonLyra() {
        return new Passive("BOND_BON_BON_LYRA_GAIN_COINS_3",BOND_START,(context,source)->reward(source,"COINS",3));
    }

    @Bean PartnerPassiveEffect lyraBonBon() {
        return new Passive("BOND_LYRA_BON_BON_GAIN_PRESTIGE_2",BOND_START,(context,source)->reward(source,"PRESTIGE",2));
    }

    @Bean PartnerPassiveEffect cadanceFamily() {
        return new Passive("BOND_CADANCE_FAMILY_MATCH_HIGHEST_PRESTIGE",BOND_START,this::family);
    }

    @Bean PartnerPassiveEffect flurryFamily() {
        return new Passive("BOND_FLURRY_FAMILY_MATCH_HIGHEST_PRESTIGE",BOND_START,this::family);
    }

    private SkillResult family(SkillContext context,SkillEligibility.Source source) {
        var team=snapshot(context);
        String code=s(source.partner(),"partner_code");
        var missing=new HashSet<>(FAMILY);
        // 来源本身必须真实在场，至多替代另一名；不能用同一实卡同时充当两个角色。
        for (var member:team.members()) if (member.identity().bonds()) missing.remove(member.code());
        if (missing.size()>1) return null;
        if (!missing.isEmpty() && team.members().stream().noneMatch(m->m.instance()!=source.instance()
                && !FAMILY.contains(m.code()) && team.substitutes(m,code,s(source.skill(),"effect_id"),missing.iterator().next())))
            return null;
        var max=store.one("SELECT MAX(prestige) AS highest FROM game_player WHERE game_id=?",context.game());
        int gap=Math.toIntExact(n(max,"highest")-n(store.player(context.game(),context.player()),"prestige"));
        // 已并列最高也消耗同一组合的次数，避免拆散重组或以后分差扩大时重发。
        return reward(source,"PRESTIGE",Math.max(0,gap));
    }
}
