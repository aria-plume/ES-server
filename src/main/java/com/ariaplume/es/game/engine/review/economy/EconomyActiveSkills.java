package com.ariaplume.es.game.engine.review.economy;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.action.EngineItemActions;
import com.ariaplume.es.game.engine.check.EngineSocialCosts;
import com.ariaplume.es.game.engine.partner.PartnerActiveEffect;
import com.ariaplume.es.game.engine.partner.PartnerIdentity;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.ReviewSupport;
import com.ariaplume.es.game.engine.reward.RewardSettlementService;
import com.ariaplume.es.game.engine.skill.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.pending.PendingParameters.positive;
import static com.ariaplume.es.game.engine.review.economy.EconomyPassives.*;

@Configuration(proxyBeanMethods=false)
class EconomyActiveSkills {
    @Autowired private EngineStore store;
    @Autowired private PartnerIdentity identities;
    @Autowired @Lazy private SkillEligibility eligibility;
    @Autowired @Lazy private EngineQuests quests;
    @Autowired @Lazy private ReviewSupport support;
    @Autowired @Lazy private EngineItemActions items;
    @Autowired @Lazy private EngineItemState itemState;
    @Autowired @Lazy private EngineEquipmentChanges equipment;
    @Autowired @Lazy private RewardSettlementService rewards;

    private boolean bond(PartnerActiveEffect.Context context,String effect){
        var check=SkillContext.of(context.game(),context.player(),SkillContext.Timing.ACTION_ELIGIBILITY,Map.of());
        return eligibility.partners(check).stream().anyMatch(s->s.instance()==context.instance() && effect.equals(s(s.skill(),"effect_id")));
    }

    @Bean PartnerActiveEffect pinkieParty(){
        return new PartnerActiveEffect(){
            public String effectId(){return PINKIE;}
            public Frequency frequency(){return Frequency.GAME_ONCE;}
            public Set<String> parameterKeys(){return Set.of();}
            public Map<String,Integer> cost(Context c){return Map.of("PRESTIGE",3);}
            public Map<String,Object> options(Context c){return Map.of();}
            public String reason(Context c,Map<String,Object> params){
                return store.optional("SELECT id FROM game_partner_card WHERE game_id=? AND card_status IN ('DECK','DISCARD') LIMIT 1",c.game())==null
                        ?"PARTNER_DECK_EMPTY":null;
            }
            public Map<String,Object> execute(Context c,Map<String,Object> params){
                support.randomPartner(c.game(),c.player(),"PINKIE_PARTY");
                return Map.of("source","PINKIE_PARTY");
            }
        };
    }

    @Bean PartnerActiveEffect spikeLetter(){
        return new PartnerActiveEffect(){
            public String effectId(){return SPIKE;}
            public Frequency frequency(){return Frequency.UNLIMITED;}
            public Set<String> parameterKeys(){return Set.of("questId");}
            public Map<String,Integer> cost(Context c){
                int points=Math.toIntExact(n(store.player(c.game(),c.player()),"current_social_points"));
                return Map.of("SOCIAL",bond(c,ASSISTANT)?2:points);
            }
            private List<Long> board(Context c){
                return store.rows("""
                        SELECT o.quest_id FROM player_quest_offer o JOIN game_quest_deck d
                        ON o.game_id=d.game_id AND o.quest_id=d.quest_id AND d.status='OFFER'
                        WHERE o.game_id=? AND o.player_id=0 ORDER BY o.id
                        """,c.game()).stream().map(row->n(row,"quest_id")).toList();
            }
            public Map<String,Object> options(Context c){
                return Map.of("questIds",board(c),"requiresFullSocial",!bond(c,ASSISTANT));
            }
            public String reason(Context c,Map<String,Object> params){
                if(!quests.hasCapacity(c.game(),c.player()))return "QUEST_CAPACITY_EXCEEDED";
                if(!bond(c,ASSISTANT)){
                    try{
                        if(EngineSocialCosts.fullCheckCost(store,c.game(),c.player())<=0)return "FULL_SOCIAL_REQUIRED";
                    }catch(BusinessException ex){
                        if(ex.getErrorCode()!=ErrorCode.RESOURCE_NOT_ENOUGH)throw ex;
                        return "FULL_SOCIAL_REQUIRED";
                    }
                }
                var ids=board(c);
                if(ids.isEmpty())return "QUEST_BOARD_EMPTY";
                return params.isEmpty() || ids.contains(positive(params,"questId"))?null:"QUEST_OFFER_CHANGED";
            }
            public Map<String,Object> execute(Context c,Map<String,Object> params){
                long id=positive(params,"questId");
                quests.acceptFromPartner(c,id);
                return Map.of("questId",id);
            }
        };
    }

    @Bean PartnerActiveEffect derpyDelivery(){
        return new PartnerActiveEffect(){
            public String effectId(){return DERPY;}
            public Frequency frequency(){return Frequency.UNLIMITED;}
            public Set<String> parameterKeys(){return Set.of("playerItemId");}
            public Map<String,Integer> cost(Context c){return Map.of();}
            private int threshold(Context c){return bond(c,POST)?2:3;}
            private List<Map<String,Object>> eligible(Context c){
                int min=threshold(c);
                var list=new ArrayList<Map<String,Object>>();
                for(var row:store.rows("""
                        SELECT p.id,p.item_id,p.item_card_id FROM player_item p JOIN game_item_card i
                        ON i.game_id=p.game_id AND i.owner_player_id=p.player_id AND i.player_item_id=p.id
                        AND i.id=p.item_card_id AND i.item_id=p.item_id AND i.card_status='HAND'
                        WHERE p.game_id=? AND p.player_id=? AND p.location='HAND' ORDER BY p.id
                        """,c.game(),c.player())){
                    long instance=n(row,"id"),item=n(row,"item_id");
                    var config=store.admitted(c.game(),ResourceKind.ITEM,item);
                    if(n(config,"buy_price")<min || itemState.rosterChangeReason(c.game(),c.player(),null,null,Set.of(instance))!=null)continue;
                    list.add(Map.of("playerItemId",instance,"itemId",item,"gameItemCardId",n(row,"item_card_id"),"buyPrice",n(config,"buy_price")));
                }
                return list;
            }
            public Map<String,Object> options(Context c){
                return Map.of("minimumBuyPrice",threshold(c),"eligibleItems",eligible(c));
            }
            public String reason(Context c,Map<String,Object> params){
                if(identities.partnerCount(c.game(),c.player())!=0)return "PARTNER_PRESENT";
                long cell=n(store.player(c.game(),c.player()),"current_cell_id");
                if(!tag(store.config(c.game(),ResourceKind.CELL,cell),"PONYVILLE_SHOP"))return "PONYVILLE_SHOP_REQUIRED";
                var cards=eligible(c);
                if(cards.isEmpty())return "NO_ELIGIBLE_ITEM";
                if(params.isEmpty())return null;
                long id=positive(params,"playerItemId");
                return cards.stream().anyMatch(row->n(row,"playerItemId")==id)?null:"ITEM_NOT_ELIGIBLE";
            }
            public Map<String,Object> execute(Context c,Map<String,Object> params){
                long id=positive(params,"playerItemId");
                var owned=items.owned(c.game(),c.player(),id);
                var before=equipment.snapshot(c.game(),c.player());
                items.change(c.game(),c.player(),owned,"DISCARD","ITEM_DISCARDED");
                equipment.reconcile(c.game(),c.player(),before,false);
                var plan=rewards.grant(c.game(),c.player(),"PRESTIGE",1,"PARTNER_SKILL_REWARD",
                        Map.of("playerItemId",id,"playerPartnerId",c.instance(),"skillEffectId",effectId()));
                return Map.of("playerItemId",id,"itemId",n(owned,"item_id"),"prestigeGranted",plan.adjusted().getOrDefault("PRESTIGE",0));
            }
        };
    }
}
