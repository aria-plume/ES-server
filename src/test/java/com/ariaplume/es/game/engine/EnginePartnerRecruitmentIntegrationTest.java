package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.resource.DeckKind;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.turn.EngineMaintenance;
import com.ariaplume.es.game.vo.GameActionResponse;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.sql.DataSource;
import java.util.*;
import java.util.concurrent.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EnginePartnerRecruitmentIntegrationTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource partnerRecruitmentSource() throws Exception {return EngineTestDatabase.create();}
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineQueries queries;
    @Autowired EngineAttributes attributes;
    @Autowired EngineMaintenance maintenance;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    EngineStore store;

    @BeforeEach void setup(){beans.autowireBean(f);f.users=users;f.start();store=f.store;}
    @Test void newGameHasSixRealCardsAndIndependentBigMacPricesAndLunaTie(){
        assertEquals(EngineAdmission.PUBLIC_SHOP_PARTNERS,new HashSet<>(store.rows("""
                SELECT p.logical_code FROM game_partner_card c JOIN game_copy_partner p
                ON p.game_id=c.game_id AND p.source_id=c.partner_id WHERE c.game_id=?
                """,f.game).stream().map(c->s(c,"logical_code")).toList()));
        assertEquals(6,store.rows("SELECT id FROM game_partner_card WHERE game_id=?",f.game).size());
        funds(0,5,8);
        draw("BIG_MAC","PRINCESS_LUNA","LYRA");
        var mac=option("BIG_MAC",1);var coin=option("BIG_MAC",2);
        assertFalse(flag(mac,"canExecute"));assertEquals("INSUFFICIENT_PRESTIGE",s(mac,"unavailableReasonCode"));
        assertEquals(3,n(object(mac.get("cost")),"prestige"));assertEquals(5,n(object(coin.get("cost")),"coins"));assertTrue(flag(coin,"canExecute"));
        assertEquals("INSUFFICIENT_PRESTIGE",s(option("PRINCESS_LUNA",2),"unavailableReasonCode"));
        funds(3,5,6);store.changed("UPDATE game_player SET prestige=3 WHERE game_id=? AND id=?",f.game,f.second);
        assertTrue(flag(option("PRINCESS_LUNA",2),"canExecute"));
        assertEquals("DEPENDENCY_NOT_ADMITTED",s(option("LYRA",2),"unavailableReasonCode"));
        assertTrue(views(queries.rewardView(f.game,f.second).get("candidates")).isEmpty());
        funds(4,5,6);
        assertEquals("NOT_LOWEST_EQUIVALENT_PRESTIGE",s(option("PRINCESS_LUNA",2),"unavailableReasonCode"));
        assertError(ErrorCode.ACTION_NOT_AVAILABLE,()->f.act("RECRUIT_PARTNER_FROM_OFFER",payment("PRINCESS_LUNA",2)));
        funds(1,5,6);
        assertError(ErrorCode.RESOURCE_NOT_ENOUGH,()->f.act("RECRUIT_PARTNER_FROM_OFFER",payment("BIG_MAC",1)));
        var macResult=take("BIG_MAC",2);
        assertEquals(5,macResult.getPartnerRecruit().getPayment().cost().coins());
        assertEquals(0,n(player(),"coins"));
    }
    @Test void miscPaymentConsumesOnlyTheChosenInstanceAndNeverCountsAsQuestSubmission(){
        long first=f.give(1005,f.first),selected=f.give(1005,f.first);
        long wrong=f.give(1017,f.second);
        draw("CHEESE_SANDWICH","SCOOTALOO");
        var alt=option("CHEESE_SANDWICH",2);
        assertTrue(flag(alt,"canExecute"));assertEquals(2,views(alt.get("eligibleItems")).size());
        assertEquals("DEPENDENCY_NOT_ADMITTED",s(option("SCOOTALOO",2),"unavailableReasonCode"));
        var params=payment("CHEESE_SANDWICH",2);params.put("playerItemId",wrong);
        assertError(ErrorCode.ACTION_NOT_AVAILABLE,()->f.act("RECRUIT_PARTNER_FROM_OFFER",params));
        assertEquals("HAND",itemLocation(first));assertEquals("HAND",itemLocation(selected));assertEquals("HAND",itemLocation(wrong));
        params.put("playerItemId",selected);
        var request=f.request("RECRUIT_PARTNER_FROM_OFFER",params);
        var response=f.games.submitAction(f.game,request,"first");
        assertEquals(selected,response.getPartnerRecruit().getPayment().playerItemId());
        assertEquals(1,response.getPartnerRecruit().getPayment().cost().itemQuantity());
        assertEquals("DISCARD",itemLocation(selected));assertEquals("HAND",itemLocation(first));
        assertEquals("DISCARD",s(store.one("SELECT card_status FROM game_item_card WHERE id=(SELECT item_card_id FROM player_item WHERE id=?)",selected),"card_status"));
        assertEquals(0,f.count("QUEST_ITEM_SUBMITTED"));
        assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));
        assertEquals(1,f.count("PARTNER_RECRUITED"));assertEquals(1,f.count("ITEM_DISCARDED"));
    }
    @Test void expiredMiscSelectionIsNotReplacedEvenWhenAnotherCopyIsStillEligible(){
        long stale=f.give(1005,f.first),other=f.give(1005,f.first);
        draw("CHEESE_SANDWICH");
        var params=payment("CHEESE_SANDWICH",2);params.put("playerItemId",stale);
        assertEquals(List.of(stale,other),itemIds(option("CHEESE_SANDWICH",2),"eligibleItems"));
        f.act("DISCARD_ITEM",Map.of("playerItemId",stale));
        assertEquals(List.of(other),itemIds(option("CHEESE_SANDWICH",2),"eligibleItems"));
        assertInvalidHandSelection(params);
    }
    @Test void onlyEquippedMiscIsReadOnlyAndDoesNotEnableMiscPayment(){
        long equipped=giveMiscEquipment();
        f.act("EQUIP_ITEM",Map.of("playerItemId",equipped));
        funds(3,5,8);draw("CHEESE_SANDWICH");
        var misc=option("CHEESE_SANDWICH",2);
        assertFalse(flag(misc,"canExecute"));assertFalse(flag(misc,"conditionSatisfied"));
        assertEquals("NO_ELIGIBLE_ITEM",s(misc,"unavailableReasonCode"));
        assertEquals(List.of(),itemIds(misc,"eligibleItems"));assertEquippedReadOnly(misc,equipped);
        assertTrue(flag(option("CHEESE_SANDWICH",1),"canExecute"));
        var params=payment("CHEESE_SANDWICH",2);params.put("playerItemId",equipped);
        assertInvalidHandSelection(params);
    }
    @Test void equippingAnOfferedHandItemMakesItReadOnlyWithoutReplacingItAtSubmit(){
        long hand=f.give(1005,f.first),selected=giveMiscEquipment();
        draw("CHEESE_SANDWICH");
        assertEquals(List.of(hand,selected),itemIds(option("CHEESE_SANDWICH",2),"eligibleItems"));
        var params=payment("CHEESE_SANDWICH",2);params.put("playerItemId",selected);
        f.act("EQUIP_ITEM",Map.of("playerItemId",selected));

        var mixed=option("CHEESE_SANDWICH",2);
        assertTrue(flag(mixed,"canExecute"));assertEquals(List.of(hand),itemIds(mixed,"eligibleItems"));
        assertEquippedReadOnly(mixed,selected);assertInvalidHandSelection(params);

        params.put("playerItemId",hand);
        var request=f.request("RECRUIT_PARTNER_FROM_OFFER",params);
        var receipt=f.games.submitAction(f.game,request,"first");
        assertEquals(hand,receipt.getPartnerRecruit().getPayment().playerItemId());
        assertEquals("DISCARD",itemLocation(hand));assertEquals("DISCARD",s(itemCard(hand),"card_status"));
        assertEquals("EQUIPPED",itemLocation(selected));assertEquals("EQUIPPED",s(itemCard(selected),"card_status"));
        assertEquals(0,f.count("QUEST_ITEM_SUBMITTED"));
        String after=recruitFingerprint();
        assertEquals(json(receipt),json(f.games.submitAction(f.game,request,"first")));
        assertEquals(after,recruitFingerprint());
    }
    @Test void mismatchedRealCardStatusIsNeitherPayableNorAdvertised(){
        long hand=f.give(1005,f.first);
        draw("CHEESE_SANDWICH");
        store.changed("UPDATE game_item_card SET card_status='EQUIPPED' WHERE game_id=? AND id=?",f.game,n(itemCard(hand),"id"));
        var misc=option("CHEESE_SANDWICH",2);
        assertEquals("NO_ELIGIBLE_ITEM",s(misc,"unavailableReasonCode"));
        assertTrue(itemIds(misc,"eligibleItems").isEmpty());assertTrue(itemIds(misc,"ineligibleItems").isEmpty());
        var params=payment("CHEESE_SANDWICH",2);params.put("playerItemId",hand);
        assertInvalidHandSelection(params);
    }
    @Test void dismissalIsIndependentAndReplayableIncludingPendingPartners(){
        funds(9,0,8);draw("BIG_MAC");long pending=take("BIG_MAC",1).getPartnerRecruit().getPlayerPartnerId();
        f.partner("PRINCESS_LUNA");f.partner("SWEETIE_BELLE");
        long active=instance("PRINCESS_LUNA");funds(6,0,4);
        var before=f.games.getPlayerPartners(f.game,f.first,"first");
        assertTrue(before.getDismissal().canExecute());assertEquals(f.version(),before.getStateVersion());
        assertTrue(before.getPartners().stream().allMatch(p->p.getDismissal().canExecute()));
        long speed=n(player(),"current_speed_points");
        var req=f.request("DISMISS_PARTNER",Map.of("playerPartnerId",pending));
        var response=f.games.submitAction(f.game,req,"first");
        assertEquals(2,response.getPartnerDismissal().socialCost());
        assertEquals(2,n(player(),"current_social_points"));
        assertEquals(json(response),json(f.games.submitAction(f.game,req,"first")));
        assertEquals("DISCARD",s(store.one("SELECT card_status FROM game_partner_card WHERE id=(SELECT partner_card_id FROM player_partner WHERE id=?)",pending),"card_status"));
        dismiss(active);
        assertEquals(0,n(player(),"current_social_points"));assertEquals(speed,n(player(),"current_speed_points"));
        assertEquals(2,f.count("PARTNER_DISMISSED"));
        assertEquals("INSUFFICIENT_SOCIAL",f.games.getPlayerPartners(f.game,f.first,"first").getDismissal().unavailableReasonCode());
        assertError(ErrorCode.RESOURCE_NOT_ENOUGH,()->dismiss(instance("SWEETIE_BELLE")));
        assertError(ErrorCode.PARAM_INVALID,()->f.act("DISMISS_PARTNER",Map.of("playerPartnerId",active,"rewardId",1)));
    }
    @Test void fullRosterDistinguishesUnpayableAndPreservesTheQueueAfterStandaloneDismissal(){
        fullRoster();funds(2,0,8);draw("LYRA","SCOOTALOO");
        var head=f.rewards.head(f.game);long reward=n(head,"id");String candidates=text(head.get("candidates_json"));
        assertTrue(flag(option("LYRA",1),"conditionSatisfied"));assertFalse(flag(option("LYRA",1),"canExecute"));
        assertEquals("PARTNER_ROSTER_FULL",s(option("LYRA",1),"unavailableReasonCode"));
        assertEquals("INSUFFICIENT_PRESTIGE",s(option("SCOOTALOO",1),"unavailableReasonCode"));
        var replacement=payment("SCOOTALOO",1);long old=instance("BIG_MAC");replacement.put("dismissPlayerPartnerId",old);
        long version=f.version(),social=n(player(),"current_social_points");
        assertError(ErrorCode.RESOURCE_NOT_ENOUGH,()->f.act("RECRUIT_PARTNER_FROM_OFFER",replacement));
        assertEquals(version,f.version());assertEquals(social,n(player(),"current_social_points"));assertEquals("ACTIVE",status(old));
        assertEquals(0,f.count("PARTNER_DISMISSED"));
        dismiss(old);
        assertEquals(reward,n(f.rewards.head(f.game),"id"));assertEquals(candidates,text(f.rewards.head(f.game).get("candidates_json")));
        assertTrue(flag(option("LYRA",1),"canExecute"));
        assertError(ErrorCode.RESOURCE_NOT_ENOUGH,()->take("SCOOTALOO",1));
        f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",reward,"abandon",true));
        assertEquals("DISMISSED",status(old));assertNull(f.rewards.head(f.game));
        draw("LYRA");assertEquals("PENDING_ACTIVE",take("LYRA",1).getPartnerRecruit().getStatus());
    }
    @Test void dismissalRejectsWrongOwnerPhasePauseAndPendingCheck(){
        f.partner("BIG_MAC");long id=instance("BIG_MAC");
        f.at("PARTNER_SUMMON");var c=f.act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck();
        assertError(ErrorCode.CHECK_ROLL_PENDING,()->dismiss(id));
        f.finish(c,6);abandon();
        var other=f.request("DISMISS_PARTNER",Map.of("playerPartnerId",id));other.setPlayerId(f.second);
        assertError(ErrorCode.GAME_PHASE_BLOCKED,()->f.games.submitAction(f.game,other,"second"));
        store.jdbc().update("UPDATE game_engine_state SET paused_reason='ALL_OFFLINE' WHERE game_id=?",f.game);
        assertError(ErrorCode.GAME_PHASE_BLOCKED,()->dismiss(id));
        store.jdbc().update("UPDATE game_engine_state SET paused_reason=NULL,phase='START' WHERE game_id=?",f.game);
        assertError(ErrorCode.GAME_PHASE_BLOCKED,()->dismiss(id));
        assertEquals("ACTIVE",status(id));assertEquals(0,f.count("PARTNER_DISMISSED"));
    }
    @Test void sameHeadCanStillBeRecruitedAfterDismissalDuringEndOrganization(){
        fullRoster();funds(4,0,8);draw("LYRA");
        var original=payment("LYRA",1);long leaving=instance("BIG_MAC");
        store.jdbc().update("UPDATE game_engine_state SET phase='END',phase_cursor=0 WHERE game_id=?",f.game);
        dismiss(leaving);
        assertEquals("END",s(store.state(f.game),"phase"));
        assertEquals(original,payment("LYRA",1));
        assertNotNull(f.act("RECRUIT_PARTNER_FROM_OFFER",original).getPartnerRecruit().getPlayerPartnerId());
        assertEquals("DISMISSED",status(leaving));
    }
    @Test void offlineAbandonDoesNotUndoAnIndependentDismissal(){
        fullRoster();funds(4,0,8);draw("LYRA");long reward=n(f.rewards.head(f.game),"id");
        long id=instance("BIG_MAC");dismiss(id);
        store.changed("UPDATE game_player SET is_connected=0,disconnected_at=? WHERE game_id=? AND id=?",
                java.time.LocalDateTime.now().minusSeconds(30),f.game,f.first);
        maintenance.advance(f.game);
        assertEquals("ABANDONED",s(store.one("SELECT status FROM game_pending_reward WHERE id=?",reward),"status"));
        assertEquals("DISMISSED",status(id));assertEquals(1,f.count("PARTNER_DISMISSED"));
    }
    @Test void concurrentDismissalReplayAndLateEventFailureLeaveOneRealPayment() throws Exception {
        funds(6,0,8);draw("BIG_MAC");long id=take("BIG_MAC",1).getPartnerRecruit().getPlayerPartnerId();
        var request=f.request("DISMISS_PARTNER",Map.of("playerPartnerId",id));
        long version=f.version(),social=n(player(),"current_social_points");
        String guard="partner_dismiss_event_guard_"+f.game;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+guard+" CHECK(game_id<>"+f.game+" OR event_type<>'PARTNER_DISMISSED')");
        try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,request,"first"));}
        finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+guard);}
        assertEquals("PENDING_ACTIVE",status(id));assertEquals(social,n(player(),"current_social_points"));assertEquals(version,f.version());
        var pool=Executors.newFixedThreadPool(2);
        try{
            var ready=new CountDownLatch(2);var start=new CountDownLatch(1);
            Callable<GameActionResponse> action=()->{ready.countDown();assertTrue(start.await(10,TimeUnit.SECONDS));return f.games.submitAction(f.game,request,"first");};
            var a=pool.submit(action);var b=pool.submit(action);
            assertTrue(ready.await(10,TimeUnit.SECONDS));start.countDown();
            assertEquals(json(a.get(15,TimeUnit.SECONDS)),json(b.get(15,TimeUnit.SECONDS)));
        }finally{pool.shutdownNow();}
        assertEquals("DISMISSED",status(id));assertEquals(social-2,n(player(),"current_social_points"));
        assertEquals(version+1,f.version());assertEquals(1,f.count("PARTNER_DISMISSED"));
    }
    @Test void lyraAddsOneOnlyWhileActiveAndUsesExistingShortageContract(){
        funds(8,0,8);
        var base=draw("LYRA");assertEquals(3,base.getDeckDraws().get(0).requestedCount());
        take("LYRA",1);
        assertEquals(3,draw().getDeckDraws().get(0).requestedCount());abandon();
        f.cycle();funds(6,0,8);
        f.scoped("ISOLATED_DRAW",()->f.decks.lifecycle().draw(f.game,DeckKind.PARTNER,2,f.first,"ISOLATED_FIXTURE"));
        var check=f.act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck();
        var bonus=f.finish(check,8-check.getAttributeValue()-check.getModifier()).getDeckDraws().get(0);
        assertEquals(4,bonus.requestedCount());assertEquals(3,bonus.actualCount());assertTrue(bonus.shortage());
    }
    @Test void cheeseDiscountUsesActiveStateAndPreservesBaseEquivalentPrestige(){
        funds(8,5,8);draw("CHEESE_SANDWICH");take("CHEESE_SANDWICH",1);
        draw("BIG_MAC");
        assertEquals(3,n(object(option("BIG_MAC",1).get("cost")),"prestige"));abandon();
        f.cycle();funds(2,5,8);draw("BIG_MAC");
        assertEquals(2,n(object(option("BIG_MAC",1).get("cost")),"prestige"));
        assertEquals(5,n(object(option("BIG_MAC",2).get("cost")),"coins"));
        assertEquals(2,take("BIG_MAC",1).getPartnerRecruit().getPayment().cost().prestige());
        assertEquals(0,n(player(),"prestige"));
        assertEquals(6,f.rewards.equivalentPrestige(f.game,f.first));
    }
    @Test void scootalooChecksActualPreviousSpendingIndependentlyWithoutAccumulating(){
        var baseline=attributes.calculate(f.game,f.first).highest();
        f.partner("SCOOTALOO");
        var withPartner=attributes.calculate(f.game,f.first).highest();
        f.cycle();
        var both=attributes.calculate(f.game,f.first).highest();
        assertEquals(withPartner.get("speed")+3,both.get("speed"));
        assertEquals(withPartner.get("social")+3,both.get("social"));
        assertEquals(both.get("speed").longValue(),n(player(),"current_speed_points"));
        assertEquals(both.get("social").longValue(),n(player(),"current_social_points"));
        f.cycle();assertEquals(both,attributes.calculate(f.game,f.first).highest());
        f.scoped("ISOLATED_SPEED_SPEND",()->{
            f.facts.resource(f.game,f.first,"SPEED",-1,"MOVE",Map.of());
            f.facts.resource(f.game,f.first,"SPEED",1,"TEST_REFILL",Map.of());
        });
        f.cycle();var socialOnly=attributes.calculate(f.game,f.first).highest();
        assertEquals(withPartner.get("speed"),socialOnly.get("speed"));assertEquals(withPartner.get("social")+3,socialOnly.get("social"));
        long speed=n(player(),"current_speed_points");dismiss(instance("SCOOTALOO"));
        assertEquals(baseline,attributes.calculate(f.game,f.first).highest());assertEquals(speed,n(player(),"current_speed_points"));
    }
    @Test void oldCoreNineCanDismissWithoutAddingCardsOrRewritingItsManifest(){
        var state=store.state(f.game);var manifest=new LinkedHashMap<>(object(state.get("admission_json")));
        manifest.put("partners",EngineAdmission.PARTNERS);
        var actions=new ArrayList<>((Collection<?>)manifest.get("actions"));actions.remove("DISMISS_PARTNER");manifest.put("actions",actions);
        for(String code:List.of("LYRA","CHEESE_SANDWICH","SCOOTALOO")){
            store.jdbc().update("DELETE FROM game_partner_card WHERE game_id=? AND partner_id=?",f.game,partnerId(code));
            store.jdbc().update("UPDATE game_copy_partner SET admitted=0 WHERE game_id=? AND logical_code=?",f.game,code);
        }
        store.jdbc().update("UPDATE game_engine_state SET admission_json=? WHERE game_id=?",json(manifest),f.game);
        String frozen=text(store.state(f.game).get("admission_json"));
        assertThrows(BusinessException.class,()->store.admitted(f.game,ResourceKind.PARTNER,partnerId("LYRA")));
        funds(8,0,8);draw("BIG_MAC");long id=take("BIG_MAC",1).getPartnerRecruit().getPlayerPartnerId();dismiss(id);
        assertEquals(frozen,text(store.state(f.game).get("admission_json")));
        assertEquals(3,store.rows("SELECT id FROM game_partner_card WHERE game_id=?",f.game).size());
    }
    boolean flag(Map<String,Object> m,String key){return Boolean.TRUE.equals(m.get(key));}
    long partnerId(String code){return n(store.one("SELECT source_id FROM game_copy_partner WHERE game_id=? AND logical_code=?",f.game,code),"source_id");}
    long instance(String code){return n(store.one("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND partner_id=?",f.game,f.first,partnerId(code)),"id");}
    Map<String,Object> player(){return store.player(f.game,f.first);}
    void funds(int prestige,int coins,int social){store.changed("UPDATE game_player SET prestige=?,coins=?,current_social_points=? WHERE game_id=? AND id=?",prestige,coins,social,f.game,f.first);}
    com.ariaplume.es.rule.check.vo.CheckRollResponse draw(String... codes){
        EngineTestDatabase.orderPartners(store,f.game,codes);f.at("PARTNER_SUMMON");
        return f.finish(f.act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck(),6);
    }
    Map<String,Object> option(String code,int index){
        var candidate=views(queries.rewardView(f.game,f.first).get("candidates")).stream().filter(c->n(c,"partnerId")==partnerId(code)).findFirst().orElseThrow();
        return views(candidate.get("recruitConditions")).stream().filter(o->n(o,"conditionIndex")==index).findFirst().orElseThrow();
    }
    List<Map<String,Object>> views(Object value){return objects(json(value));}
    Map<String,Object> payment(String code,int index){
        var head=f.rewards.head(f.game);
        var card=objects(head.get("candidates_json")).stream().filter(c->n(c,"partnerId")==partnerId(code)).findFirst().orElseThrow();
        return new LinkedHashMap<>(Map.of("rewardId",n(head,"id"),"cardId",n(card,"cardId"),"conditionIndex",index));
    }
    GameActionResponse take(String code,int index){return f.act("RECRUIT_PARTNER_FROM_OFFER",payment(code,index));}
    void dismiss(long id){f.act("DISMISS_PARTNER",Map.of("playerPartnerId",id));}
    void abandon(){f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"abandon",true));}
    void fullRoster(){for(String code:List.of("BIG_MAC","PRINCESS_LUNA","SWEETIE_BELLE"))f.partner(code);}
    String status(long id){return s(store.one("SELECT status FROM player_partner WHERE id=?",id),"status");}
    String itemLocation(long id){return s(store.one("SELECT location FROM player_item WHERE id=?",id),"location");}
    Map<String,Object> itemCard(long item){return store.one("SELECT * FROM game_item_card WHERE id=(SELECT item_card_id FROM player_item WHERE id=?)",item);}
    long giveMiscEquipment(){
        // 正式花束是消耗品；只改本隔离局的装备副本分类，以真实装备行动构造已装备杂物。
        var copy=store.one("SELECT id,config_json FROM game_copy_item WHERE game_id=? AND source_id=1013",f.game);
        var config=object(copy.get("config_json"));config.put("item_category","杂物");
        store.changed("UPDATE game_copy_item SET config_json=? WHERE game_id=? AND id=?",json(config),f.game,n(copy,"id"));
        return f.give(1013,f.first);
    }
    List<Long> itemIds(Map<String,Object> option,String key){return views(option.get(key)).stream().map(item->n(item,"playerItemId")).toList();}
    void assertEquippedReadOnly(Map<String,Object> option,long item){
        assertEquals(List.of(item),itemIds(option,"ineligibleItems"));
        var row=views(option.get("ineligibleItems")).get(0);
        assertEquals("EQUIPPED",s(row,"location"));assertEquals("ITEM_EQUIPPED",s(row,"unavailableReasonCode"));
        assertEquals("已装备，不能作为招募支付",s(row,"unavailableReason"));
        assertEquals(n(itemCard(item),"id"),n(row,"gameItemCardId"));
    }
    void assertInvalidHandSelection(Map<String,Object> params){
        String before=recruitFingerprint();
        var error=assertThrows(BusinessException.class,()->f.act("RECRUIT_PARTNER_FROM_OFFER",params));
        assertEquals(ErrorCode.ACTION_NOT_AVAILABLE,error.getErrorCode());
        assertEquals("选定杂物已不在可提交的手牌中",error.getMessage());
        assertEquals(before,recruitFingerprint());
    }
    String recruitFingerprint(){
        return json(List.of(f.fingerprint(),
                store.rows("SELECT * FROM game_partner_card WHERE game_id=? ORDER BY id",f.game),
                store.rows("SELECT * FROM player_partner_offer WHERE game_id=? ORDER BY id",f.game),
                store.rows("SELECT * FROM player_partner WHERE game_id=? ORDER BY id",f.game)));
    }
    void assertError(ErrorCode code,org.junit.jupiter.api.function.Executable action){assertEquals(code,assertThrows(BusinessException.class,action).getErrorCode());}
}
