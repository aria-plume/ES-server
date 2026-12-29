package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService;
import com.ariaplume.es.rule.check.dto.ServerDiceRequest;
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

@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000",
        "es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class PartnerQuestReviewIntegrationTest {
    @TestConfiguration static class Fixture {
        @Bean @Primary DataSource partnerQuestH2() throws Exception {
            if(!Objects.toString(System.getenv("ES_ENGINE_V2_MYSQL_URL"),"").isBlank())throw new IllegalStateException("仅隔离H2");
            var ds=EngineTestDatabase.create();
            try(var c=ds.getConnection()){assertTrue(c.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}
            return ds;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired PartnerQuestReviewService module;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    final PartnerDecouplingTest partners=new PartnerDecouplingTest();
    long game,player;

    @BeforeEach void start() {
        beans.autowireBean(f); f.users=users; f.start();
        beans.autowireBean(partners); partners.f=f;
        game=f.game; player=f.first;
    }
    long cell(String tag) {
        return n(store.configs(game,ResourceKind.CELL,true).stream().filter(c->tag(c,tag)).findFirst().orElseThrow(),"id");
    }
    void arrive(String tag) {
        f.scoped("ISOLATED_MOVE",()->assertTrue(f.facts.position(game,player,cell(tag),"ISOLATED_MOVE",Map.of())));
    }
    long treasure(String code) {
        long quest=f.id(code);
        assertEquals("SPECIAL",s(store.one("SELECT status FROM game_quest_deck WHERE game_id=? AND quest_id=?",game,quest),"status"));
        f.scoped("ISOLATED_TREASURE",()->module.grantTreasureQuest(game,player,quest));
        return quest;
    }
    @Test void hellRequiresStrictThresholdAndSubmissionAndConsumesOnce() {
        long release=f.id("OFFICIAL_QUEST_061");
        f.accept(release);
        store.changed("UPDATE game_player SET prestige=10 WHERE game_id=? AND id=?",game,f.second);
        arrive("HELL");
        assertEquals("IN_PROGRESS",f.view(release).getStatus());
        arrive("START");
        store.jdbc().update("UPDATE game_player SET prestige=11 WHERE game_id=?",game);
        arrive("HELL");
        assertEquals("READY_TO_SUBMIT",f.view(release).getStatus());
        assertFalse(module.hasFreeRelease(game,player));
        var request=f.request("SUBMIT_QUEST",Map.of("playerQuestId",f.instance(release)));
        var result=f.games.submitAction(game,request,"first");
        assertEquals(json(result),json(f.games.submitAction(game,request,"first")));
        assertTrue(module.hasFreeRelease(game,player));
        assertFalse(module.hasFreeRelease(game,f.second));
        var paid=result.getRewardSettlement();
        assertEquals(List.of(Map.of("type","QUEST_RELEASE_GRANTED","text","获得免费释放反派资格")),paid.get("specialRewards"));
        JourneyPackTest.evidence("release",paid);
        assertEquals(true,object(object(f.games.getPlayerView(game,"first").getEngineState().get("partnerReview")).get("partnerQuests")).get("freeRelease"));
        assertEquals(false,object(object(f.games.getPlayerView(game,"second").getEngineState().get("partnerReview")).get("partnerQuests")).get("freeRelease"));
        assertEquals(1,f.count("QUEST_RELEASE_GRANTED"));
        f.at("START");
        assertThrows(BusinessException.class,()->f.scoped("ISOLATED_OPEN",()->module.consumeFreeRelease(game,player)));
        assertTrue(module.hasFreeRelease(game,player));
        f.at("HELL");
        f.scoped("ISOLATED_OPEN",()->module.consumeFreeRelease(game,player));
        assertFalse(module.hasFreeRelease(game,player));
        assertEquals(false,object(object(f.games.getPlayerView(game,"first").getEngineState().get("partnerReview")).get("partnerQuests")).get("freeRelease"));
        assertThrows(BusinessException.class,()->f.scoped("ISOLATED_OPEN",()->module.consumeFreeRelease(game,player)));
        assertEquals(1,f.count("QUEST_RELEASE_USED"));
    }

    @Test void soloOutsideCapacityDoublesTwoSubmissionsAndPartnerChoices() {
        long pay=f.id("OFFICIAL_QUEST_048");
        f.accept(pay); f.accept(f.q42);
        assertFalse(f.quests.hasCapacity(game,player));
        long solo=treasure("OFFICIAL_QUEST_071");
        assertThrows(BusinessException.class,()->f.scoped("ISOLATED_TREASURE",()->module.grantTreasureQuest(game,player,solo)));
        assertThrows(BusinessException.class,()->f.scoped("ISOLATED_TREASURE",()->module.grantTreasureQuest(game,player,pay)));
        f.at("LAS_PEGASUS");
        store.changed("UPDATE game_player SET coins=5 WHERE game_id=? AND id=?",game,player);
        f.act("PAY_QUEST_RESOURCE",Map.of("questId",pay,"playerQuestId",f.instance(pay)));
        assertNull(f.rewards.head(game));
        assertEquals(0,f.view(solo).getProgress());
        var payout=f.claim(pay).getRewardSettlement();
        assertEquals(2,n(payout,"pendingClaimCount"));
        assertEquals(2,((List<?>)payout.get("pendingChoices")).size());
        assertTrue(((List<?>)payout.get("acquiredCards")).isEmpty());
        JourneyPackTest.evidence("contest-submit",payout);
        assertEquals(1,f.view(solo).getProgress());
        for(int i=0;i<2;i++) {
            var head=f.rewards.head(game);
            assertEquals("PARTNER_QUEST_CHOICE",s(head,"source_type"));
            var cards=objects(head.get("candidates_json"));
            assertEquals(2,cards.size());
            var views=beans.getBean(com.ariaplume.es.game.engine.pending.PendingViews.class);
            var pending=views.view(game,player);
            var options=(List<?>)pending.get("candidates");
            var partner=object(options.get(0));var resource=object(options.get(1));
            assertEquals("CARD",partner.get("optionType"));
            assertEquals(n(cards.get(0),"cardId"),n(object(partner.get("card")),"gameCardId"));
            assertEquals("PARTNER",object(partner.get("card")).get("kind"));
            assertFalse(s(object(partner.get("card")),"name").isBlank());
            var config=store.admitted(game,com.ariaplume.es.game.engine.resource.ResourceKind.PARTNER,n(partner,"partnerId"));
            assertEquals(s(config,"description"),s(object(partner.get("card")),"description"));
            assertEquals("RESOURCE",resource.get("optionType"));assertEquals(4,n(resource,"amount"));
            assertEquals(0,n(resource,"cardId"));assertFalse(resource.containsKey("card"));
            assertEquals(List.of(),views.view(game,f.second).get("candidates"));
            JourneyPackTest.evidence("contest-head-"+i,pending);
            long card=n(cards.get(0),"cardId");
            assertEquals("PENDING",s(store.one("SELECT card_status FROM game_partner_card WHERE game_id=? AND id=?",game,card),"card_status"));
            var choose=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",i==0?0L:card));
            var response=f.games.submitAction(game,choose,"first");
            var paid=response.getRewardSettlement();
            assertEquals(f.instance(pay),n(paid,"playerQuestId"));
            assertEquals(n(head,"id"),n(paid,"rewardId"));assertEquals(0,n(paid,"pendingClaimCount"));
            assertEquals(i==0?4:0,n(object(paid.get("prestige")),"systemGranted"));
            assertEquals(i,((List<?>)paid.get("acquiredCards")).size());
            JourneyPackTest.evidence("contest-claim-"+i,paid);
            assertEquals(json(response),json(f.games.submitAction(game,choose,"first")));
            assertEquals(i==0?"DECK":"PLAYER",s(store.one("SELECT card_status FROM game_partner_card WHERE game_id=? AND id=?",game,card),"card_status"));
            if(i==1)assertEquals("PENDING_ACTIVE",s(store.one("SELECT status FROM player_partner WHERE game_id=? AND player_id=? AND partner_card_id=?",game,player,card),"status"));
        }
        assertEquals(4,n(store.player(game,player),"prestige"));
        assertEquals(0,f.count("PARTNER_RECRUITED"));
        assertNull(f.rewards.head(game));
        f.at("TWILIGHT_CASTLE");
        long item=f.give(1017,player);
        f.act("SUBMIT_QUEST_ITEM",Map.of("questId",f.q42,"playerQuestId",f.instance(f.q42),"playerItemId",item));
        assertEquals(6,f.claim(f.q42).getQuestSettlement().coinsGranted());
        assertEquals(2,f.view(solo).getProgress());
        f.claim(solo);
        assertEquals("RETIRED",s(store.one("SELECT status FROM game_quest_deck WHERE game_id=? AND quest_id=?",game,solo),"status"));
    }

    @Test void sixConfirmedChecksShareOnePaymentAndOneOutcome() {
        long ball=f.id("OFFICIAL_QUEST_011");
        f.accept(ball); f.cycle(); f.at("APPLELOOSA");
        long before=f.count("SOCIAL_SPENT");
        assertThrows(BusinessException.class,()->f.act("QUEST_FULL_SOCIAL_CHECK",Map.of("questId",ball,"playerQuestId",f.instance(ball),"attributeType","STRENGTH")));
        for(String attribute:List.of("STRENGTH","SPEED","SOCIAL","MAGIC","CHARM","MIND")) {
            var payload=Map.<String,Object>of("questId",ball,"playerQuestId",f.instance(ball),"attributeType",attribute,"diceProtocol","SERVER_DICE_V1");
            var check=f.act("QUEST_FULL_SOCIAL_CHECK",payload).getPendingCheck();
            var body=new ServerDiceRequest(UUID.randomUUID().toString(),check.getStateVersion(),check.getAuthorizationRound());
            f.checks.confirm(game,check.getCheckId(),body,"first");
            if("STRENGTH".equals(attribute)) {
                assertEquals("IN_PROGRESS",f.view(ball).getStatus());
                assertThrows(BusinessException.class,()->f.act("QUEST_FULL_SOCIAL_CHECK",payload));
            }
        }
        assertEquals(before+1,f.count("SOCIAL_SPENT"));
        assertEquals(1,f.count("QUEST_CONTEST_FINISHED"));
        long sum=n(store.one("SELECT SUM(final_value) AS total FROM pending_game_check WHERE game_id=? AND player_quest_id=? AND status='COMPLETED'",game,f.instance(ball)),"total");
        assertEquals(3,f.claim(ball).getQuestSettlement().coinsGranted());
        assertEquals(sum>=42,f.rewards.head(game)!=null);
    }

    @Test void castleAndAlicornUseActiveMembersAndRealSpecialWin() {
        long castle=f.id("OFFICIAL_QUEST_059");
        f.accept(castle);
        long quest=treasure("OFFICIAL_QUEST_067");
        assertEquals(2,module.recruitPrestige(game,player,partners.id("TWILIGHT_SPARKLE"),5));
        partners.add("TWILIGHT_SPARKLE","PENDING_ACTIVE",player);
        arrive("OLD_CASTLE");
        assertEquals("IN_PROGRESS",f.view(castle).getStatus());
        partners.add("PRINCESS_CELESTIA","ACTIVE",player);
        partners.add("PRINCESS_LUNA","ACTIVE",player);
        assertThrows(BusinessException.class,()->f.act("QUEST_VERIFY_PARTNER_STATE",Map.of("questInstanceId",f.instance(quest))));
        arrive("START"); arrive("OLD_CASTLE");
        assertEquals(0,module.investigationDelta(game,player,cell("OLD_CASTLE")));
        var paid=f.claim(castle).getRewardSettlement();
        long oldCastle=cell("OLD_CASTLE");
        assertEquals(List.of(Map.of("type","INVESTIGATION_DIFFICULTY","text","旧城堡调查难度降低3点",
                "value",-3,"targetCellId",oldCastle)),paid.get("specialRewards"));
        assertEquals(1,f.count("INVESTIGATION_DIFFICULTY"));
        var review=object(json(f.games.getPlayerView(game,"first").getEngineState().get("partnerReview")));
        assertEquals(-3,n(object(object(review.get("journey")).get("investigationDeltas")),Long.toString(oldCastle)));
        assertEquals(0,beans.getBean(com.ariaplume.es.game.engine.review.journey.JourneyQuests.class).investigationDelta(game,player,oldCastle));
        JourneyPackTest.evidence("castle",paid);
        assertEquals(-3,module.investigationDelta(game,player,cell("OLD_CASTLE")));
        f.cycle();
        assertEquals("READY_TO_SUBMIT",f.view(quest).getStatus());
        f.claim(quest);
        assertEquals("SPECIAL",s(store.one("SELECT result_kind FROM game_final_result WHERE game_id=?",game),"result_kind"));
        assertEquals(n(store.player(game,player),"user_id"),n(store.one("SELECT winner_user_id FROM game_session WHERE id=?",game),"winner_user_id"));
    }
}
