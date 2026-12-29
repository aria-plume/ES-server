package com.ariaplume.es.game.engine.review.performance;

import com.ariaplume.es.game.engine.EngineFacts;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.action.EngineItemActions;
import com.ariaplume.es.game.engine.action.EngineMovementActions;
import com.ariaplume.es.game.engine.map.EngineMapRules;
import com.ariaplume.es.game.engine.partner.PartnerActiveEffect;
import com.ariaplume.es.game.engine.partner.PartnerPassiveEffect;
import com.ariaplume.es.game.engine.partner.PartnerSnapshot;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.engine.reward.RewardSettlementService;
import com.ariaplume.es.game.engine.skill.*;
import com.ariaplume.es.game.vo.CheckLogVO;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.pending.PendingParameters.positive;
import static com.ariaplume.es.game.engine.review.performance.PerformanceReviewService.*;
import static com.ariaplume.es.game.engine.skill.SkillContext.Timing.*;

// 未审核：主动技能沿用费用、实例、次数、待判定和最终续接；被动仅返回同步计算结果。
@Configuration(proxyBeanMethods=false)
public class PerformanceSkills {
    private static final String DJ="DJ_BUILDING_CHARM_CHECK_GAIN_COINS";
    private static final String OCTAVIA="OCTAVIA_BUILDING_MIND_CHECK_GAIN_PRESTIGE";
    private static final String RARITY="RARITY_FASHION_DESIGN_DRAW_FASHION";
    private static final String JUMP="RAINBOW_SONIC_RAINBOOM_GAP_JUMP";
    private static final String CONVERT="BOND_RAINBOW_SCOOTALOO_SPEED_TO_SOCIAL";
    private static final String COCO_BOND="BOND_COCO_RARITY_SKILL_SOCIAL_COST_MINUS_1";
    private static final String RARITY_BOND="BOND_RARITY_SWEETIE_SKILL_DIFFICULTY_MINUS_2";
    private static final String FOREST="ZECORA_NOT_CONSIDERED_PARTNER_IGNORE_EVERFREE";
    private static final String SOLO="BOND_ZECORA_SOLO_SOCIAL_PLUS_2";
    private static final String DJ_BOND="BOND_DJ_OCTAVIA_SOCIAL_PLUS_1";
    private static final String OCTAVIA_BOND="BOND_OCTAVIA_DJ_MIND_PLUS_1";
    private static final Set<String> BUILDINGS=Set.of("BUILDING","PONYVILLE_BUILDING","WORK","SHOP",
            "QUEST_BOARD","PARTNER_SUMMON","EXCHANGE","FASHION_SHOP","OLD_CASTLE","ZECORA_HUT",
            "CRYSTAL_STADIUM","ROYAL_CITY");

    private final EngineStore store;
    private final EngineFacts facts;
    private final EngineMapRules maps;
    private final EngineMovementActions movement;
    private final EngineItemActions items;
    private final RewardSettlementService settlement;
    private final PerformanceReviewService service;
    private final SkillDispatcher skills;
    private final BossReviewService boss;

    public PerformanceSkills(EngineStore store,@Lazy EngineFacts facts,@Lazy EngineMapRules maps,
                             @Lazy EngineMovementActions movement,@Lazy EngineItemActions items,
                             @Lazy RewardSettlementService settlement,@Lazy PerformanceReviewService service,
                             @Lazy SkillDispatcher skills,@Lazy BossReviewService boss){
        this.store=store;
        this.facts=facts;
        this.maps=maps;
        this.movement=movement;
        this.items=items;
        this.settlement=settlement;
        this.service=service;
        this.skills=skills;
        this.boss=boss;
    }

    @Bean PartnerActiveEffect performanceDj(){return new Active(DJ);}
    @Bean PartnerActiveEffect performanceOctavia(){return new Active(OCTAVIA);}
    @Bean PartnerActiveEffect performanceRarity(){return new Active(RARITY);}
    @Bean PartnerActiveEffect performanceRainbow(){return new Active(JUMP);}
    @Bean PartnerActiveEffect performanceConvert(){return new Active(CONVERT);}
    @Bean PartnerActiveEffect performanceCoco(){return new Active(COCO);}

    static boolean building(Map<String,Object> cell){
        return !tag(cell,"STATION") && BUILDINGS.stream().anyMatch(name->tag(cell,name));
    }

    private final class Active implements PartnerActiveEffect {
        private final String id;
        Active(String id){this.id=id;}
        @Override public String effectId(){return id;}
        @Override public Frequency frequency(){return Frequency.UNLIMITED;}
        @Override public Set<String> parameterKeys(){
            return switch(id){
                case JUMP -> Set.of("targetCellId");
                case COCO -> Set.of("attributeType");
                default -> Set.of();
            };
        }

        @Override public String reason(Context c,Map<String,Object> parameters){
            long game=c.game(), player=c.player();
            if(boss.partnerInstanceDisabled(game,player,c.instance()))return "PARTNER_TEMPORARILY_DISABLED";
            String blocked=boss.actionBlock(game,player,JUMP.equals(id)?"MOVE_ONE_STEP":"USE_PARTNER_SKILL");
            if(blocked!=null)return blocked;
            if(JUMP.equals(id)){
                var targets=maps.gapTargets(game,player);
                if(targets.isEmpty())return "NO_GAP_TARGET";
                if(!parameters.isEmpty() && !targets.contains(positive(parameters,"targetCellId")))return "INVALID_GAP_TARGET";
            }else if(COCO.equals(id)){
                if(service.reserved(game,player))return "COCO_CHECK_ALREADY_RESERVED";
                if(!parameters.isEmpty() && (!(parameters.get("attributeType") instanceof String type) || !CHOICES.contains(type)))
                    return "CHARM_OR_MIND_REQUIRED";
            }else if(!CONVERT.equals(id)){
                var cell=store.config(game,ResourceKind.CELL,n(store.player(game,player),"current_cell_id"));
                if(RARITY.equals(id))return tag(cell,"FASHION_SHOP")?null:"FASHION_SHOP_REQUIRED";
                if(!building(cell))return "NON_STATION_BUILDING_REQUIRED";
            }
            return null;
        }

        @Override public Map<String,Object> options(Context c){
            return switch(id){
                case JUMP -> Map.of("targetCellIds",maps.gapTargets(c.game(),c.player()),"checkAttributeType","SPEED","checkDifficulty",9);
                case COCO -> Map.of("attributeTypes",CHOICES);
                case CONVERT -> Map.of("socialGain",1);
                default -> {
                    var check=check(c,Map.of());
                    yield Map.of("checkAttributeType",check.attribute(),"checkDifficulty",check.difficulty());
                }
            };
        }

        // 费用和难度只读取当前组合。真正扣费由 PartnerSkillHandler 统一执行。
        private int adjustment(Context c,String field){
            return skills.sum(SkillContext.of(c.game(),c.player(),ATTRIBUTES,
                    Map.of("performanceSkill",RARITY,"playerPartnerId",c.instance())),field);
        }

        @Override public Map<String,Integer> cost(Context c){
            return switch(id){
                case COCO -> Map.of("COINS",1);
                case JUMP -> Map.of("SPEED",3);
                case CONVERT -> Map.of("SPEED",1);
                case RARITY -> Map.of("SOCIAL",3-adjustment(c,"rarityDiscount"));
                default -> Map.of("SOCIAL",2);
            };
        }

        @Override public Check check(Context c,Map<String,Object> parameters){
            return switch(id){
                case DJ -> new Check("CHARM",8);
                case OCTAVIA -> new Check("MIND",10);
                case RARITY -> new Check("CHARM",10-adjustment(c,"rarityReduction"));
                case JUMP -> {
                    positive(parameters,"targetCellId");
                    yield new Check("SPEED",9);
                }
                default -> null;
            };
        }

        @Override public Map<String,Object> execute(Context c,Map<String,Object> parameters){
            if(COCO.equals(id))return service.reserve(c.game(),c.player(),c.instance(),s(parameters,"attributeType"));
            if(!CONVERT.equals(id))throw new IllegalStateException("判定技能不可跳过投骰");
            facts.resource(c.game(),c.player(),"SOCIAL",1,"PARTNER_SPEED_CONVERSION",
                    Map.of("playerPartnerId",c.instance(),"skillEffectId",id));
            return Map.of("socialGain",1,"remainingSocial",n(store.player(c.game(),c.player()),"current_social_points"));
        }

        @Override public Map<String,Object> complete(Context c,Map<String,Object> parameters,CheckLogVO result){
            if(!Boolean.TRUE.equals(result.getSuccess()))return Map.of("success",false);
            long game=c.game(),player=c.player();
            var out=new LinkedHashMap<String,Object>();
            out.put("success",true);
            switch(id){
                case DJ,OCTAVIA -> {
                    var source=Map.<String,Object>of("sourceId",c.instance(),"playerPartnerId",c.instance(),
                            "effectId",id,"checkId",c.checkId());
                    var plan=settlement.grant(game,player,DJ.equals(id)?"COINS":"PRESTIGE",DJ.equals(id)?2:1,
                            "PARTNER_SKILL_REWARD",source);
                    out.put("rewards",plan.adjusted());
                }
                case RARITY -> out.putAll(items.placeFashion(game,player,c.instance(),c.checkId()));
                case JUMP -> out.putAll(movement.rainbowJump(game,player,positive(parameters,"targetCellId"),c.instance(),c.checkId()));
                default -> throw new IllegalStateException("非判定技能没有续接");
            }
            return out;
        }
    }

    @Bean PartnerPassiveEffect performanceDjBond(){return new Passive(DJ_BOND,MEMBER_ATTRIBUTES);}
    @Bean PartnerPassiveEffect performanceOctaviaBond(){return new Passive(OCTAVIA_BOND,MEMBER_ATTRIBUTES);}
    @Bean PartnerPassiveEffect performanceForest(){return new Passive(FOREST,ACTION_ELIGIBILITY);}
    @Bean PartnerPassiveEffect performanceZecoraBond(){return new Passive(SOLO,MEMBER_ATTRIBUTES);}
    @Bean PartnerPassiveEffect performanceRarityBond(){return new Passive(RARITY_BOND,ATTRIBUTES);}
    @Bean PartnerPassiveEffect performanceCocoBond(){return new Passive(COCO_BOND,ATTRIBUTES);}

    private record Passive(String effectId,SkillContext.Timing timing) implements PartnerPassiveEffect {
        @Override public Category category(){return timing==ACTION_ELIGIBILITY?Category.ELIGIBILITY:Category.NUMERIC;}
        @Override public Set<SkillContext.Timing> timings(){return Set.of(timing);}
        @Override public int priority(){return 0;}

        @Override public SkillResult apply(SkillContext c,SkillEligibility.Source source){
            var snapshot=(PartnerSnapshot)c.data().get("_partnerSnapshot");
            boolean design=RARITY.equals(c.data().get("performanceSkill"));
            Map<String,Object> values=switch(effectId){
                case FOREST -> "MOVE_ONE_STEP".equals(c.data().get("action"))?Map.of("ignoreForest",1):null;
                case COCO_BOND -> design?Map.of("rarityDiscount",1):Map.of("strength",2);
                case RARITY_BOND -> design && n(c.data(),"playerPartnerId")==source.instance()?Map.of("rarityReduction",2):null;
                case SOLO,DJ_BOND,OCTAVIA_BOND -> {
                    if(snapshot.members().stream().noneMatch(m->m.instance()==source.instance() && m.identity().attributes()))yield null;
                    if(SOLO.equals(effectId) && snapshot.members().stream().anyMatch(m->m.instance()!=source.instance() && m.identity().partner()))yield null;
                    String key=OCTAVIA_BOND.equals(effectId)?"mind":"social";
                    yield Map.of("memberId",source.instance(),"deltas",Map.of(key,SOLO.equals(effectId)?2:1));
                }
                default -> throw new IllegalStateException("未登记的判定组被动");
            };
            return values==null?null:new SkillResult(effectId,source.instance(),values);
        }
    }
}
