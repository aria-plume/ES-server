package com.ariaplume.es.game.engine;
import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.game.engine.attribute.*;
import com.ariaplume.es.game.engine.partner.*;
import com.ariaplume.es.game.engine.skill.*;
import com.ariaplume.es.game.engine.reward.RewardPlan;
import com.ariaplume.es.game.engine.resource.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 仅夹具登记机制，不改正式准入或种子；所有执行使用生产分发和原事务。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class PartnerFoundationTest {
    @TestConfiguration static class Fixture {
        @Bean @Primary DataSource source()throws Exception{if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null && !System.getenv("ES_ENGINE_V2_MYSQL_URL").isBlank())throw new IllegalStateException("仅隔离H2");var ds=EngineTestDatabase.create();try(var c=ds.getConnection()){assertTrue(c.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}return ds;}
        @Bean PartnerExtensions identities(){return new PartnerExtensions(){public Set<String> identityCodes(){return Set.of("BIG_MAC","LYRA");}};}
        @Bean PartnerPassiveEffect member(){return effect("TEST_MEMBER",PartnerPassiveEffect.Category.NUMERIC,Set.of(SkillContext.Timing.MEMBER_ATTRIBUTES,SkillContext.Timing.CAPACITY));}
        @Bean PartnerPassiveEffect bond(){return effect("TEST_BOND",PartnerPassiveEffect.Category.EVENT,Set.of(SkillContext.Timing.BOND_START));}
        @Bean PartnerPassiveEffect guard(){return effect("TEST_GUARD",PartnerPassiveEffect.Category.ELIGIBILITY,Set.of(SkillContext.Timing.ACTION_ELIGIBILITY));}
        @Bean PartnerPassiveEffect fact(){return effect("TEST_FACT",PartnerPassiveEffect.Category.EVENT,Set.of(SkillContext.Timing.FACT));}
        private PartnerPassiveEffect effect(String id,PartnerPassiveEffect.Category category,Set<SkillContext.Timing> timings){return new PartnerPassiveEffect(){
            public String effectId(){return id;}public Category category(){return category;}public Set<SkillContext.Timing> timings(){return timings;}public int priority(){return 15;}
            public SkillResult apply(SkillContext c,SkillEligibility.Source s){
                if(c.timing()==SkillContext.Timing.MEMBER_ATTRIBUTES)return new SkillResult(id,"PARTNER",s.instance(),15,Map.of("memberType","PARTNER","memberId",s.instance(),"deltas",Map.of("magic",1)),List.of());
                if(c.timing()==SkillContext.Timing.CAPACITY)return new SkillResult(id,"PARTNER",s.instance(),15,Map.of("partnerCapacity",1),List.of());
                if(c.timing()==SkillContext.Timing.ACTION_ELIGIBILITY)return new SkillResult(id,"PARTNER",s.instance(),15,Map.of("reason","TEST_TARGET_BLOCKED"),List.of());
                if(c.timing()==SkillContext.Timing.FACT && !"ITEM_DISCARDED".equals(s(c.data(),"eventType")))return null;
                return SkillResult.reward(id,"PARTNER",s.instance(),15,List.of(new SkillResult.RewardChange("COINS","COINS",RewardPlan.Mode.ADD,c.timing()==SkillContext.Timing.BOND_START?2:1,0)));
            }
        };}
    }
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineAttributes attributes;@Autowired BondLifecycleService bonds;@Autowired EngineItemState itemState;@Autowired com.ariaplume.es.game.engine.action.EngineOpponentTargets targets;
    @MockitoBean CurrentUserProvider users;
    final PartnerDecouplingTest h=new PartnerDecouplingTest();EngineQuests038042IntegrationTest f;EngineStore store;
    @BeforeEach void init(){beans.autowireBean(h);h.users=users;h.init();f=h.f;store=f.store;}
    void skill(String code,String type,String effect,Map<String,Object> bond){var row=store.rows("SELECT id,config_json FROM game_copy_partner_skill WHERE game_id=?",f.game).stream().filter(r->{var s=object(r.get("config_json"));return n(s,"partner_id")==h.id(code) && type.equals(s(s,"skill_type"));}).findFirst().orElseThrow();var config=new LinkedHashMap<>(object(row.get("config_json")));config.put("effect_id",effect);config.put("runtime_enabled",true);config.put("rules",bond.isEmpty()?Map.of():Map.of("bond",bond));store.changed("UPDATE game_copy_partner_skill SET admitted=1,config_json=? WHERE id=?",json(config),n(row,"id"));}
    @Test void missingAttributesNeverBecomeZeroAndCombinationsUseDistinctMembers(){
        var character=new LinkedHashMap<String,Object>();for(String key:AttributeCalculator.KEYS)character.put("attr_"+key,-2);
        var calculator=new AttributeCalculator();assertEquals(-2,calculator.calculate(character,List.of(Map.of("attr_mind","-"),Map.of()),List.of(),List.of()).highest().get("mind"));
        assertEquals(-2,calculator.calculate(character,List.of(Map.of("attr_mind","0")),List.of(),List.of()).lowestMind());assertEquals(0,calculator.calculate(character,List.of(Map.of("attr_mind",0)),List.of(),List.of()).highest().get("mind"));
        character.put("attr_mind",2);assertEquals(2,calculator.calculate(character,List.of(Map.of("attr_mind","-"),Map.of()),List.of(),List.of()).lowestMind());assertEquals(0,calculator.calculate(character,List.of(Map.of("attr_mind","0")),List.of(),List.of()).lowestMind());
        assertFalse(BondResolver.distinctMatch(List.of(Set.of("A","FAMILY")),List.of(Set.of("A"),Set.of("FAMILY")),0,new HashSet<>()));
        assertTrue(BondResolver.distinctMatch(List.of(Set.of("A","FAMILY"),Set.of("FAMILY")),List.of(Set.of("A"),Set.of("FAMILY")),0,new HashSet<>()));
        assertEquals(EngineAdmission.PARTNERS,PartnerAdmissionRules.DEFINITIONS.keySet());
    }
    @Test void memberLayerBondStartAtomicOnceAndFactEligibilityUseRealDispatcher(){
        long mac=h.add("BIG_MAC","ACTIVE",f.first),lyra=h.add("LYRA","ACTIVE",f.first);
        var family=store.configs(f.game,ResourceKind.PARTNER_SKILL,true).stream().filter(s->"APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1".equals(s(s,"effect_id"))).findFirst().orElseThrow();
        assertEquals(PartnerAdmissionRules.DEFINITIONS.get("BIG_MAC").bonds().get("APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1"),object(object(family.get("rules")).get("bond")));
        f.accept(f.q42);long potion=f.give(1017,f.first);f.at("TWILIGHT_CASTLE");f.act("SUBMIT_QUEST_ITEM",Map.of("questId",f.q42,"playerItemId",potion));
        var frozen=object(store.one("SELECT settlement_json FROM game_quest_runtime WHERE player_quest_id=?",f.instance(f.q42)).get("settlement_json"));
        assertEquals(2,n(frozen,"partnerCoins"));assertEquals(mac,n(PartnerPresentations.frozenRewards(frozen).get(0),"playerPartnerId"));
        long beforeQuest=n(store.player(f.game,f.first),"coins");var questRequest=f.request("SUBMIT_QUEST",Map.of("playerQuestId",f.instance(f.q42)));var questPaid=f.games.submitAction(f.game,questRequest,"first");
        assertEquals(beforeQuest+5,n(store.player(f.game,f.first),"coins"));assertEquals(2,questPaid.getQuestSettlement().partnerBonusCoins());assertEquals(json(questPaid),json(f.games.submitAction(f.game,questRequest,"first")));
        // 同一替代身份实例匹配两个家族名称仍只加一次，真实打工结算走生产分发。
        h.identity("LYRA",Map.of("families",List.of("APPLEJACK","GRANNY_SMITH")));f.at("SWEET_APPLE_ACRES");h.h.h.randomPoint.set(6);
        long beforeWork=n(store.player(f.game,f.first),"coins");f.act("WORK",Map.of("attributeType","STRENGTH","diceProtocol","SERVER_DICE_V1"));var paidWork=object(json(h.h.confirm(f.first)));
        var workData=object(store.one("SELECT metadata FROM game_event_log WHERE game_id=? AND event_type='WORK_RESOLVED' ORDER BY id DESC LIMIT 1",f.game).get("metadata"));long workCoins=n(workData,"originalRewardCoins")+2;
        assertEquals(workCoins,n(workData,"rewardCoins"));assertEquals(workCoins,n(object(paidWork.get("workResult")),"rewardCoins"));assertEquals(beforeWork+workCoins,n(store.player(f.game,f.first),"coins"));h.identity("LYRA",Map.of());
        skill("BIG_MAC","NORMAL","TEST_MEMBER",Map.of());
        for(var row:store.rows("SELECT id,source_id,config_json FROM game_copy_partner_attribute WHERE game_id=?",f.game)){var config=new LinkedHashMap<>(object(row.get("config_json")));config.put("attr_magic",n(row,"source_id")==h.id("BIG_MAC")?2:5);store.changed("UPDATE game_copy_partner_attribute SET config_json=? WHERE id=?",json(config),n(row,"id"));}
        var character=store.one("SELECT id,config_json FROM game_copy_character WHERE game_id=? AND source_id=105",f.game);var c=new LinkedHashMap<>(object(character.get("config_json")));c.put("attr_magic",1);store.changed("UPDATE game_copy_character SET config_json=? WHERE id=?",json(c),n(character,"id"));
        assertEquals(5,attributes.calculate(f.game,f.first).highest().get("magic"));assertEquals(4,h.team.current(f.game,f.first).capacity());
        var rule=Map.<String,Object>of("allOf",List.of("BIG_MAC","LYRA"),"mode","ONCE","onceKey","SHARED_GROUP");skill("BIG_MAC","BOND","TEST_BOND",rule);skill("LYRA","BOND","TEST_BOND",rule);
        store.changed("UPDATE game_engine_state SET phase='START' WHERE game_id=?",f.game);long coins=n(store.player(f.game,f.first),"coins");
        long eventWatermark=n(store.one("SELECT COALESCE(MAX(id),0) id FROM game_event_log"),"id");String guard="bond_failure_"+f.game;store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+guard+" CHECK(game_id<>"+f.game+" OR id<="+eventWatermark+" OR event_type<>'COINS_GAINED')");
        try{assertThrows(RuntimeException.class,()->f.scoped("BOND_TEST",()->bonds.start(f.game,f.first)));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+guard);}
        assertFalse(SkillUsageService.triggered(store,f.game,f.first,"BOND:SHARED_GROUP"));assertEquals(coins,n(store.player(f.game,f.first),"coins"));
        f.scoped("BOND_TEST",()->{bonds.start(f.game,f.first);bonds.start(f.game,f.first);});assertEquals(coins+2,n(store.player(f.game,f.first),"coins"));
        store.changed("UPDATE player_partner SET status='PENDING_ACTIVE' WHERE id=?",lyra);f.scoped("BOND_TEST",()->bonds.start(f.game,f.first));store.changed("UPDATE player_partner SET status='ACTIVE' WHERE id=?",lyra);f.scoped("BOND_TEST",()->bonds.start(f.game,f.first));assertEquals(coins+2,n(store.player(f.game,f.first),"coins"));
        skill("LYRA","NORMAL","TEST_GUARD",Map.of());assertEquals("TEST_TARGET_BLOCKED",targets.reason(f.game,f.second,f.first));
        skill("BIG_MAC","NORMAL","TEST_FACT",Map.of());store.changed("UPDATE game_engine_state SET phase='MIDDLE' WHERE game_id=?",f.game);long item=f.give(1003,f.first);coins=n(store.player(f.game,f.first),"coins");var request=f.request("DISCARD_ITEM",Map.of("playerItemId",item));var first=f.games.submitAction(f.game,request,"first");assertEquals(coins+1,n(store.player(f.game,f.first),"coins"));assertEquals(json(first),json(f.games.submitAction(f.game,request,"first")));assertEquals(coins+1,n(store.player(f.game,f.first),"coins"));
    }
    @Test void handEquipmentReceivePreviewAndActivationLossKeepFinalCapacity(){
        long machine=f.give(1006,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",machine));
        h.identity("BIG_MAC",Map.of("countsAsPartner",false,"slots",3));h.add("BIG_MAC","PENDING_ACTIVE",f.first);
        assertEquals("PARTNER_CAPACITY_EXCEEDED",itemState.receiveReason(f.game,f.first,1007));
        assertEquals(3,h.team.current(f.game,f.first).used());
        long pending=h.add("LYRA","PENDING_ACTIVE",f.second);h.identity("LYRA",Map.of("overrides",List.of(Map.of("partnerId",h.id("BIG_MAC"),"identity",Map.of("countsAsPartner",false)))));
        assertEquals(3,h.team.current(f.game,f.first).capacity());assertNotEquals(0,pending);
        long telescope=f.give(1031,f.first);f.act("USE_ITEM",Map.of("playerItemId",telescope));var head=f.rewards.head(f.game);
        var choice=objects(head.get("candidates_json")).stream().filter(row->n(row,"itemId")!=1007).findFirst().orElseThrow();
        f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",n(choice,"cardId")));
        var reservation=store.one("SELECT * FROM player_reserved_shop_item WHERE game_id=? AND player_id=? AND status='ACTIVE'",f.game,f.first);
        f.scoped("ISOLATED_EMPTY_SHELF",()->{for(var shelf:f.decks.shopRows(f.game,null)){f.decks.lifecycle().discard(f.game,DeckKind.ITEM,n(shelf,"item_card_id"),"SHELF",f.first,"ISOLATED_EMPTY_SHELF",Map.of());store.changed("DELETE FROM shop_shelf WHERE game_id=? AND id=?",f.game,n(shelf,"id"));}});
        f.at("SHOP");assertTrue(h.queries.actions(f.game,f.first).stream().filter(a->"SHOP_BUY_ITEM".equals(a.getActionType())).findFirst().orElseThrow().getAvailable());
        assertFalse(f.inventory.hasReceivableShopItem(f.game,f.second));assertNull(itemState.reservedReceiveReason(f.game,f.first,reservation));
        long coins=n(store.player(f.game,f.first),"coins"),social=n(store.player(f.game,f.first),"current_social_points");
        f.act("SHOP_BUY_ITEM",Map.of("reservedItemId",n(reservation,"id")));
        assertEquals(coins-n(reservation,"buy_price"),n(store.player(f.game,f.first),"coins"));assertEquals(social-1,n(store.player(f.game,f.first),"current_social_points"));
        assertEquals("PURCHASED",s(store.one("SELECT status FROM player_reserved_shop_item WHERE id=?",n(reservation,"id")),"status"));
    }
}
