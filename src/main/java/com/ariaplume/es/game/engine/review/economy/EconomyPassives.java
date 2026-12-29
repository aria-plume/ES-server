package com.ariaplume.es.game.engine.review.economy;

import com.ariaplume.es.game.engine.partner.*;
import com.ariaplume.es.game.engine.reward.RewardPlan;
import com.ariaplume.es.game.engine.skill.*;
import com.ariaplume.es.game.engine.skill.SkillContext.Timing;
import com.ariaplume.es.game.engine.skill.SkillEligibility.Source;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.util.*;
import java.util.function.BiFunction;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.skill.SkillContext.Timing.*;

// 未审核：注册只负责计算，不修改持有物、资源或技能次数。
@Configuration(proxyBeanMethods=false)
class EconomyPassives {
    static final String PINKIE="PINKIE_PARTNER_SLOT_PLUS_3";
    static final String SPIKE="SPIKE_ACCEPT_QUEST_ANYWHERE_FULL_SOCIAL";
    static final String DERPY="DERPY_NOT_CONSIDERED_PARTNER_MARKET_SELL_IF_SOLO";
    static final String ASSISTANT="BOND_SPIKE_TWILIGHT_ACCEPT_QUEST_SOCIAL_2_SPEED_4";
    static final String POST="BOND_DERPY_DOCTOR_MARKET_SELL_THRESHOLD_2";
    static final String STONE="LIMESTONE_NOT_CONSIDERED_PARTNER_SOLO_QUEST_RANDOM_ITEM";
    static final String PARTY="BOND_PINKIE_CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1";
    static final String CHEESE="BOND_CHEESE_PINKIE_RECRUIT_PRESTIGE_COST_MINUS_1";
    static final String FARMER="APPLEJACK_RECRUIT_PRESTIGE_COINS_SUBSTITUTE";
    static final String MAYOR="MAYOR_DISMISS_FREE_PRESTIGE_PLUS_1";
    static final String EXCHANGE="GRANNY_QUEST_EXCHANGE_SOCIAL_COST_MINUS_1";

    private record Passive(String effectId,Set<Timing> timings,int priority,
                           BiFunction<SkillContext,Source,Map<String,Object>> values,
                           String resource,int amount) implements PartnerPassiveEffect {
        public Category category(){
            if(timings.contains(BOND_START))return Category.EVENT;
            return timings.contains(ACTION_ELIGIBILITY)?Category.ELIGIBILITY:Category.NUMERIC;
        }
        public SkillResult apply(SkillContext c,Source source){
            var result=values.apply(c,source);
            if(result==null)return null;
            if(resource!=null)return SkillResult.reward(effectId,"PARTNER",source.instance(),priority,
                    List.of(new SkillResult.RewardChange(resource,resource,RewardPlan.Mode.ADD,amount,0)));
            return new SkillResult(effectId,"PARTNER",source.instance(),priority,result,List.of());
        }
    }
    private static Passive numeric(String effect,Timing timing,int priority,Map<String,Object> values){
        return new Passive(effect,Set.of(timing),priority,(c,s)->values,null,0);
    }
    private static Passive grant(String effect,Timing timing,String resource,int amount,boolean solo,PartnerIdentity identities){
        return new Passive(effect,Set.of(timing),60,(c,s)->solo && identities.partnerCount(c.game(),c.player(),c.excludedPartners())!=0?null:Map.of(),resource,amount);
    }
    private static Map<String,Object> setMember(SkillContext context,String target,String key,int value){
        var snapshot=(PartnerSnapshot)context.data().get("_partnerSnapshot");
        for(var member:snapshot.members()){
            if(member.identity().attributes() && target.equals(s(member.definition(),"partner_code")))
                return Map.of("memberId",member.instance(),"deltas",Map.of(),"set",Map.of(key,value));
        }
        return null;
    }

    @Bean PartnerPassiveEffect twilightLimit(){return numeric("TWILIGHT_ACTIVE_QUEST_LIMIT_3",CAPACITY,30,Map.of("questLimit",3));}
    @Bean PartnerPassiveEffect mayorGranny(){
        return new Passive("BOND_MAYOR_GRANNY_SOCIAL_6_SLOT_PLUS_1",Set.of(CAPACITY,MEMBER_ATTRIBUTES),30,
                (c,s)->c.timing()==CAPACITY?Map.of("partnerCapacity",1):setMember(c,"GRANNY_SMITH","social",6),null,0);
    }
    @Bean PartnerPassiveEffect spikeSpeed(){
        return new Passive(ASSISTANT,Set.of(MEMBER_ATTRIBUTES),30,(c,s)->setMember(c,"TWILIGHT_SPARKLE","speed",4),null,0);
    }
    @Bean PartnerPassiveEffect mayorDismissal(){
        return new Passive(MAYOR,Set.of(ACTION_ELIGIBILITY),40,(c,s)->"DISMISS_PARTNER".equals(c.data().get("action"))
                ?Map.of("dismissalSocial",0,"dismissalPrestige",1):null,null,0);
    }
    @Bean PartnerPassiveEffect grannyExchange(){
        return new Passive(EXCHANGE,Set.of(ACTION_ELIGIBILITY),40,(c,s)->"RESOURCE_EXCHANGE".equals(c.data().get("action"))
                ?Map.of("exchangeDiscount",1):null,null,0);
    }
    @Bean PartnerPassiveEffect farmerPayment(){return numeric(FARMER,RECRUIT_COST,100,Map.of("coinsPerPrestige",2));}
    @Bean PartnerPassiveEffect pinkieRebate(){return numeric(PARTY,RECRUIT_COST,50,Map.of("prestige",-1,"discountGroup","PARTY_RIVALRY"));}
    @Bean PartnerPassiveEffect cheeseRebate(){return numeric(CHEESE,RECRUIT_COST,50,Map.of("prestige",-1,"discountGroup","PARTY_RIVALRY"));}
    @Bean PartnerPassiveEffect twilightReward(PartnerIdentity identities){
        return grant("TWILIGHT_QUEST_COMPLETE_PRESTIGE_PLUS_1",QUEST_REWARD,"PRESTIGE",1,false,identities);
    }
    @Bean PartnerPassiveEffect daringReward(PartnerIdentity identities){
        return grant("DARING_NOT_CONSIDERED_PARTNER_SOLO_QUEST_PRESTIGE_PLUS_1",QUEST_REWARD,"PRESTIGE",1,true,identities);
    }
    @Bean PartnerPassiveEffect limestoneReward(PartnerIdentity identities){
        return grant(STONE,QUEST_REWARD,"ITEM_COUNT",1,true,identities);
    }
    @Bean PartnerPassiveEffect limestonePinkie(PartnerIdentity identities){
        return grant("BOND_LIMESTONE_PINKIE_GAIN_PRESTIGE_3",BOND_START,"PRESTIGE",3,false,identities);
    }
}
