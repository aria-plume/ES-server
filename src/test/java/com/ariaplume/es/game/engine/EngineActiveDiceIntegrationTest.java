package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.dto.*;
import com.ariaplume.es.game.engine.check.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.service.GameService;
import com.ariaplume.es.rule.check.dto.*;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.check.vo.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 真实事务与 Mapper 路径；同一夹具支持 H2 和白名单隔离 MySQL。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EngineActiveDiceIntegrationTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource activeDiceDataSource() throws Exception{return EngineTestDatabase.create();}}
    @Autowired EngineStore store;@Autowired EngineInitializer initializer;@Autowired GameService games;
    @Autowired EngineCheckFacade checks;@Autowired PendingGameCheckMapper pending;@Autowired EngineDecks decks;
    @Autowired com.ariaplume.es.game.engine.reward.EngineRewards rewards;
    @Autowired com.ariaplume.es.game.engine.turn.EngineMaintenance maintenance;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactions;
    @Autowired com.ariaplume.es.game.idempotency.GameRequestIdempotencyService dedup;
    @Autowired com.ariaplume.es.quest.event.QuestRewardItemEventService events;
    @MockitoBean CurrentUserProvider users;
    long game,first,second;
    @BeforeEach void start() {
        long u=store.insert("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,?,?)","dice"+UUID.randomUUID(),"unused","投骰甲");
        long v=store.insert("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,?,?)","dice"+UUID.randomUUID(),"unused","投骰乙");
        long room=store.insert("INSERT INTO room(room_name,owner_user_id,status,character_selection_deadline) VALUES('主动投骰隔离',?,'CHARACTER_SELECTING',?)",u,LocalDateTime.now().minusSeconds(1));
        store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,1,'OWNER','READY',105)",room,u);
        store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,2,'MEMBER','READY',109)",room,v);
        game=initializer.expiredRoom(room);first=n(store.state(game),"current_player_id");second=n(store.one("SELECT id FROM game_player WHERE game_id=? AND id<>?",game,first),"id");
        when(users.getCurrentUserId("first")).thenReturn(n(store.player(game,first),"user_id"));when(users.getCurrentUserId("second")).thenReturn(n(store.player(game,second),"user_id"));
    }
    @Test void prepareWorkDoesNotRollRewardOrAdvanceTaskAndFinalOnlyOnce() {
        long quest=accept("OFFICIAL_QUEST_050");var c=work();
        assertEquals("WORK",c.getBusinessType());assertNull(c.getQuestId());assertNull(pending.selectById(c.getCheckId()).getPlayerQuestId());
        assertEquals(0,event("WORK_RESOLVED"));assertEquals(0,event("CHECK_RESOLVED"));assertEquals(0,n(store.player(game,first),"coins"));
        assertEquals(0,n(store.one("SELECT progress FROM player_quest WHERE game_id=? AND quest_id=?",game,quest),"progress"));
        var req=rollBody(c,6);var result=checks.roll(game,c.getCheckId(),req,"first");
        assertTrue(result.getCheckResult().getSuccess());assertNotNull(result.getWorkResult());assertEquals(1,event("WORK_RESOLVED"));assertEquals(1,event("CHECK_RESOLVED"));
        assertEquals("READY_TO_SUBMIT",s(store.one("SELECT status FROM player_quest WHERE game_id=? AND quest_id=?",game,quest),"status"));assertFalse(result.getQuestUpdates().isEmpty());
        long coins=n(store.player(game,first),"coins");assertEquals(json(result),json(checks.roll(game,c.getCheckId(),req,"first")));assertEquals(coins,n(store.player(game,first),"coins"));
        req.setRequestId(UUID.randomUUID().toString());assertThrows(BusinessException.class,()->checks.roll(game,c.getCheckId(),req,"first"));
    }
    @Test void recruiterDoesNotDrawBeforeFinalAndUsesRealFinalBand() {
        at("PARTNER_SUMMON",6);long deck=count("game_partner_card");var c=act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck();
        assertEquals("PARTNER_RECRUIT",c.getBusinessType());assertNull(c.getQuestId());assertNull(rewards.head(game));assertEquals(deck,count("game_partner_card"));assertEquals(0,event("PARTNER_OFFER_REVEALED"));
        var settled=finish(c,6);assertNotNull(settled.getPartnerOfferId());
        int finalValue=settled.getCheckResult().getFinalValue();
        int expected=finalValue<=4?1:finalValue<=6?2:finalValue<=8?3:4;
        assertEquals(Math.min(deck,expected),objects(rewards.head(game).get("candidates_json")).size());assertEquals(4,n(store.player(game,first),"current_social_points"));
    }
    @Test void noPartnerAndPendingPartnerCannotRerollOrChangeState() {
        var c=work();long v=version(),events=count("game_event_log");assertFalse(c.getCanReroll());
        assertEquals(ErrorCode.CHECK_REROLL_UNAVAILABLE,assertThrows(BusinessException.class,()->reroll(c)).getErrorCode());assertEquals(v,version());assertEquals(events,count("game_event_log"));
        sweetie(false);assertFalse(checks.get(game,"first").getCanReroll());assertThrows(BusinessException.class,()->reroll(c));
    }
    @Test void chainFreeThenPaidOnlyFinalRollCountsAndOriginalFeeOnlyOnce() {
        sweetie(true);var c=work();long social=n(store.player(game,first),"current_social_points");var expiry=c.getExpiresAt();
        assertTrue(c.getCanReroll());assertEquals(0,c.getNextRerollSocialCost());var free=reroll(c);
        assertEquals(1,free.getAuthorizationRound());assertEquals(social,n(store.player(game,first),"current_social_points"));assertFalse(free.getExpiresAt().isBefore(expiry));
        assertEquals(0,event("CHECK_RESOLVED"));assertEquals(0,event("CHECK_ROLLED"));assertEquals(0,n(store.player(game,first),"coins"));
        var paid=reroll(free);assertEquals(2,paid.getAuthorizationRound());assertEquals(social-1,n(store.player(game,first),"current_social_points"));assertFalse(paid.getCanReroll());assertThrows(BusinessException.class,()->reroll(paid));
        var result=finish(paid,1);assertEquals(1,result.getSubmittedDice());assertEquals(2,event("CHECK_REROLL_AUTHORIZED"));assertEquals(1,event("CHECK_ROLLED"));assertEquals(1,event("WORK_RESOLVED"));
        assertEquals(1,n(store.one("SELECT COUNT(*) c FROM game_event_log WHERE game_id=? AND event_type='SOCIAL_SPENT' AND metadata LIKE '%WORK_COST%'",game),"c"));
    }
    @Test void insufficientPaidSocialDoesNotConsumeAuthorizationOrExtendDeadline() {
        sweetie(true);var c=work();var free=reroll(c);store.jdbc().update("UPDATE game_player SET current_social_points=0 WHERE id=?",first);long version=version();
        assertEquals(ErrorCode.RESOURCE_NOT_ENOUGH,assertThrows(BusinessException.class,()->reroll(free)).getErrorCode());var latest=checks.get(game,"first");assertEquals(free.getExpiresAt(),latest.getExpiresAt());assertEquals(1,latest.getAuthorizationRound());assertEquals(version,version());
    }
    @Test void chainCannotMoveToAnotherCheckAndExtraTurnCreatesNewPersonalQuota() {
        sweetie(true);var firstCheck=reroll(work());finish(firstCheck,6);var next=work();assertEquals("CHAIN_OWNED_BY_OTHER_CHECK",next.getRerollUnavailableReason());assertThrows(BusinessException.class,()->reroll(next));finish(next,6);
        store.jdbc().update("UPDATE game_player SET initial_character_id=109 WHERE id=?",first);act("USE_CHARACTER_SKILL",Map.of());long own=n(store.clock(game,first),"personal_turn_no");act("END_TURN",Map.of());
        assertEquals(first,n(store.state(game),"current_player_id"));assertEquals(own+1,n(store.clock(game,first),"personal_turn_no"));assertTrue(work().getCanReroll());
    }
    @Test void authorizationReplayPreservesOldResponseAndChangedBodyOrCheckConflicts() {
        sweetie(true);var c=work();var body=rerollBody(c);var free=checks.reroll(game,c.getCheckId(),body,"first");var paid=reroll(free);
        assertEquals(json(free),json(checks.reroll(game,c.getCheckId(),body,"first")));assertEquals(2,event("CHECK_REROLL_AUTHORIZED"));
        assertEquals(ErrorCode.REQUEST_ID_CONFLICT,assertThrows(BusinessException.class,()->checks.reroll(game,c.getCheckId(),new RequestCheckReroll(body.requestId(),paid.getStateVersion(),2),"first")).getErrorCode());
        finish(paid,6);var other=work();assertEquals(ErrorCode.REQUEST_ID_CONFLICT,assertThrows(BusinessException.class,()->checks.reroll(game,other.getCheckId(),body,"first")).getErrorCode());
    }
    @Test void staleAuthorizationCannotConfirmEvenWhenVersionIsFresh() {
        sweetie(true);var c=work();var free=reroll(c);var req=rollBody(free,6);req.setAuthorizationRound(0);
        assertEquals(ErrorCode.CHECK_AUTHORIZATION_EXPIRED,assertThrows(BusinessException.class,()->checks.roll(game,c.getCheckId(),req,"first")).getErrorCode());assertEquals(0,event("WORK_RESOLVED"));finish(free,1);
    }
    @Test void fixedSixAndPotionPreparationRemainFrozenThroughReroll() {
        sweetie(true);store.jdbc().update("UPDATE game_player SET initial_character_id=105 WHERE id=?",first);at("WEATHER_FACTORY",9);
        var card=store.one("SELECT id FROM game_item_card WHERE game_id=? AND item_id=1017 AND card_status IN('DECK','SHELF') ORDER BY id LIMIT 1",game);store.jdbc().update("DELETE FROM shop_shelf WHERE game_id=? AND item_card_id=?",game,n(card,"id"));long item=store.insert("INSERT INTO player_item(game_id,player_id,item_id,item_card_id,location) VALUES(?,?,1017,?,'HAND')",game,first,n(card,"id"));store.changed("UPDATE game_item_card SET card_status='HAND',owner_player_id=?,player_item_id=?,shop_shelf_id=NULL WHERE id=?",first,item,n(card,"id"));
        act("USE_ITEM",Map.of("playerItemId",item));act("USE_CHARACTER_SKILL",Map.of());var c=act("WORK",Map.of("attributeType","MAGIC")).getPendingCheck();int value=c.getAttributeValue();assertEquals(6,c.getFixedDice());
        c=reroll(c);assertEquals(value,c.getAttributeValue());assertEquals(6,c.getFixedDice());var result=finish(c,1);assertEquals(1,result.getSubmittedDice());assertEquals(6,result.getEffectiveDice());assertEquals(value+6,result.getCheckResult().getFinalValue());
    }
    @Test void connectionTransitionsSynchronizeWorkAndRecruitWithoutChangingPreparation() {
        for(String type:List.of("WORK","PARTNER_RECRUIT")) {
            var c=type.equals("WORK")?work():recruit();var snapshot=pending.selectById(c.getCheckId());var req=new PlayerConnectionRequest();req.setClientInstanceId(UUID.randomUUID().toString());
            var open=games.updatePlayerConnection(game,second,true,req,"second");var identity=object(open.getEngineState().get("connection"));req.setConnectionId(s(identity,"connectionId"));games.updatePlayerConnection(game,second,false,req,"second");
            var refreshed=checks.get(game,"first");assertEquals(version(),refreshed.getStateVersion());assertEquals(snapshot.getExpiresAt(),refreshed.getExpiresAt());assertEquals(snapshot.getPreparationJson(),pending.selectById(c.getCheckId()).getPreparationJson());finish(refreshed,6);
            if(rewards.head(game)!=null)act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(rewards.head(game),"id"),"abandon",true));
        }
    }
    @Test void timeoutRechecksLatestExtendedDeadlineAndNeverUsesOptionalReroll() {
        sweetie(true);var c=work();var free=reroll(c);checks.maintain(c.getCheckId(),false);assertEquals("WAITING_ROLL",pending.selectById(c.getCheckId()).getStatus());
        store.jdbc().update("UPDATE pending_game_check SET expires_at=? WHERE id=?",LocalDateTime.now().minusSeconds(1),c.getCheckId());checks.maintain(c.getCheckId(),false);checks.maintain(c.getCheckId(),false);
        assertEquals("COMPLETED",pending.selectById(c.getCheckId()).getStatus());assertTrue(pending.selectById(c.getCheckId()).getFallbackUsed());assertEquals(1,event("CHECK_REROLL_AUTHORIZED"));assertEquals(1,event("WORK_RESOLVED"));assertFalse(pending.selectById(c.getCheckId()).getPaidRerollUsed());
    }
    @Test void damageCancellationPreservesFeeTaskAndSynchronizesAnotherValidBusiness() {
        var c=work();var old=pending.selectById(c.getCheckId());old.setId(null);old.setPlayerId(second);old.setUserId(n(store.player(game,second),"user_id"));old.setAttributeValue(null);old.setStateVersion(1L);pending.insert(old);
        long social=n(store.player(game,first),"current_social_points"),version=version();checks.maintain(old.getId(),true);assertEquals(version+1,version());var current=checks.get(game,"first");assertEquals(version(),current.getStateVersion());assertEquals(c.getExpiresAt(),current.getExpiresAt());assertEquals(social,n(store.player(game,first),"current_social_points"));
        checks.maintain(old.getId(),true);assertEquals(version+1,version());assertEquals(1,event("CHECK_CANCELLED"));finish(current,6);
    }
    @Test void cancellationOfDamagedBusinessReleasesSlotWithoutRewardOrRefund() {
        var c=work();long social=n(store.player(game,first),"current_social_points");store.jdbc().update("UPDATE pending_game_check SET preparation_json=NULL WHERE id=?",c.getCheckId());checks.maintain(c.getCheckId(),true);
        assertEquals("CANCELLED",pending.selectById(c.getCheckId()).getStatus());assertNull(checks.get(game,"first"));assertEquals(social,n(store.player(game,first),"current_social_points"));assertEquals(0,event("WORK_RESOLVED"));assertNotNull(act("WORK",Map.of("attributeType","MAGIC")).getPendingCheck());
    }
    @Test void rerollLaterEventFailureRollsBackFeeChainVersionAndLedger() {
        sweetie(true);var c=work();var body=rerollBody(c);long version=version(),social=n(store.player(game,first),"current_social_points");String constraint="fail_auth_"+game;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+game+" OR event_type<>'CHECK_REROLL_AUTHORIZED')");
        try{assertThrows(RuntimeException.class,()->checks.reroll(game,c.getCheckId(),body,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(version,version());assertEquals(social,n(store.player(game,first),"current_social_points"));assertNull(store.clock(game,first).get("sweetie_chain_check_id"));assertEquals(0,pending.selectById(c.getCheckId()).getAuthorizationRound());assertEquals(c.getExpiresAt(),pending.selectById(c.getCheckId()).getExpiresAt());assertTrue(store.rows("SELECT id FROM game_request_dedup WHERE game_id=? AND request_id=?",game,body.requestId()).isEmpty());
        assertEquals(1,checks.reroll(game,c.getCheckId(),body,"first").getAuthorizationRound());
    }
    @Test void finalEventFailureRollsBackWorkTaskRewardCheckVersionAndLedger() {
        long quest=accept("OFFICIAL_QUEST_050");var c=work();var body=rollBody(c,6);long version=version();String constraint="fail_work_"+game;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+game+" OR event_type<>'WORK_RESOLVED')");
        try{assertThrows(RuntimeException.class,()->checks.roll(game,c.getCheckId(),body,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(version,version());assertEquals("WAITING_ROLL",pending.selectById(c.getCheckId()).getStatus());assertEquals(0,n(store.player(game,first),"coins"));assertEquals(0,n(store.player(game,first),"prestige"));assertEquals("IN_PROGRESS",s(store.one("SELECT status FROM player_quest WHERE game_id=? AND quest_id=?",game,quest),"status"));assertTrue(store.rows("SELECT id FROM game_request_dedup WHERE game_id=? AND request_id=?",game,body.getRequestId()).isEmpty());assertEquals(0,event("CHECK_RESOLVED"));
        assertEquals("COMPLETED",checks.roll(game,c.getCheckId(),body,"first").getPendingCheck().getStatus());
    }
    @Test void concurrentSameRerollAndFinalReplayOnlyConsumeOnce() throws Exception {
        sweetie(true);var c=work();var req=rerollBody(c);var pool=Executors.newFixedThreadPool(2);
        try{var a=pool.submit(()->checks.reroll(game,c.getCheckId(),req,"first"));var b=pool.submit(()->checks.reroll(game,c.getCheckId(),req,"first"));assertEquals(json(a.get(20,TimeUnit.SECONDS)),json(b.get(20,TimeUnit.SECONDS)));var latest=checks.get(game,"first");var body=rollBody(latest,6);var x=pool.submit(()->checks.roll(game,c.getCheckId(),body,"first"));var y=pool.submit(()->checks.roll(game,c.getCheckId(),body,"first"));assertEquals(json(x.get(20,TimeUnit.SECONDS)),json(y.get(20,TimeUnit.SECONDS)));}finally{pool.shutdownNow();}
        assertEquals(1,event("CHECK_REROLL_AUTHORIZED"));assertEquals(1,event("WORK_RESOLVED"));
    }
    @Test void confirmAndRerollRaceHasOneLegalOrderAndNoDuplicateBusiness() throws Exception {
        sweetie(true);var c=work();var reroll=rerollBody(c);var body=rollBody(c,6);var go=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try{var a=pool.submit(()->{go.await();try{checks.reroll(game,c.getCheckId(),reroll,"first");}catch(BusinessException e){assertTrue(Set.of(ErrorCode.GAME_STATE_VERSION_EXPIRED,ErrorCode.CHECK_ALREADY_COMPLETED).contains(e.getErrorCode()));}return null;});var b=pool.submit(()->{go.await();try{checks.roll(game,c.getCheckId(),body,"first");}catch(BusinessException e){assertEquals(ErrorCode.GAME_STATE_VERSION_EXPIRED,e.getErrorCode());}return null;});go.countDown();a.get(20,TimeUnit.SECONDS);b.get(20,TimeUnit.SECONDS);}finally{pool.shutdownNow();}
        var latest=checks.get(game,"first");if(latest!=null)finish(latest,1);assertEquals(1,event("WORK_RESOLVED"));assertTrue(event("CHECK_REROLL_AUTHORIZED")<=1);
    }
    @Test void fullSocialQuestLeavesNoPaidRerollResourceAndNeverSettlesOnAuthorization() {
        sweetie(true);long q=accept("OFFICIAL_QUEST_021");at("CITY_HALL",0);store.jdbc().update("UPDATE game_player SET current_cell_id=90000112,current_social_points=? WHERE id=?",n(store.config(game,ResourceKind.CHARACTER,n(store.player(game,first),"initial_character_id")),"attr_social"),first);
        var c=act("QUEST_FULL_SOCIAL_CHECK",Map.of("questId",q,"attributeType","MIND")).getPendingCheck();assertEquals(0,n(store.player(game,first),"current_social_points"));var free=reroll(c);assertFalse(free.getCanReroll());assertEquals("SOCIAL_NOT_ENOUGH",free.getRerollUnavailableReason());assertEquals(0,event("CHECK_RESOLVED"));finish(free,6);
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"CORE_1","CORE_2_QUEST_052","CORE_3_ITEM_1017"})
    void oldBatchesRemainAutoForWorkAndHaveNoSweetieAdmission(String batch) {
        // 在任何行动前构造对应历史批次的隔离夹具，不把新批次货架伪装成旧局。
        EngineTestDatabase.retainQuestBatch(store,game,batch);
        store.jdbc().update("UPDATE game_engine_state SET batch_id=?,admission_json=? WHERE game_id=?",batch,json(EngineAdmission.manifest(batch)),game);
        for(var p:store.configs(game,ResourceKind.PARTNER,false))if(!EngineAdmission.partnersForBatch(batch).contains(s(p,"partner_code"))){
            store.jdbc().update("DELETE FROM game_partner_card WHERE game_id=? AND partner_id=?",game,n(p,"id"));
            store.jdbc().update("UPDATE game_copy_partner SET admitted=0 WHERE game_id=? AND source_id=?",game,n(p,"id"));
        }
        if(!EngineAdmission.CORE_3.equals(batch)) {
            store.jdbc().update("DELETE FROM shop_shelf WHERE game_id=? AND item_id=1017",game);
            store.jdbc().update("DELETE FROM game_item_card WHERE game_id=? AND item_id=1017",game);
            store.jdbc().update("UPDATE game_copy_item SET admitted=0 WHERE game_id=? AND source_id=1017",game);
        }
        at("WEATHER_FACTORY",6);var response=act("WORK",Map.of("attributeType","MAGIC"));assertNull(response.getPendingCheck());assertNotNull(response.getWork());assertThrows(BusinessException.class,()->store.admitted(game,ResourceKind.PARTNER,45));
        assertEquals(2,count("game_partner_card"));
    }
    @Test void copiedSweetieRetainsClosedBowAndBondWithoutOpeningDependencies() {
        var recruit=store.configs(game,ResourceKind.PARTNER_RECRUIT,true).stream().filter(r->n(r,"partner_id")==45).toList();assertEquals(2,recruit.size());var bow=recruit.stream().filter(r->"ITEM_SPEND".equals(s(r,"condition_type"))).findFirst().orElseThrow();assertEquals(1028,n(bow,"required_item_id"));assertEquals(false,bow.get("runtime_enabled"));assertThrows(BusinessException.class,()->store.admitted(game,ResourceKind.ITEM,1028));
        var bond=store.configs(game,ResourceKind.PARTNER_SKILL,false).stream().filter(r->n(r,"partner_id")==45 && "BOND".equals(s(r,"skill_type"))).findFirst().orElseThrow();assertEquals("BOND_CMC_GAIN_PRESTIGE_8",s(bond,"effect_id"));assertEquals(8,n(bond,"reward_prestige"));assertFalse(Boolean.TRUE.equals(bond.get("runtime_enabled")));assertThrows(BusinessException.class,()->store.admitted(game,ResourceKind.PARTNER,43));
        store.jdbc().update("UPDATE partner_skill SET effect_id='BROKEN_PUBLIC' WHERE partner_id=45 AND skill_type='NORMAL'");try{sweetie(true);assertTrue(work().getCanReroll());}finally{store.jdbc().update("UPDATE partner_skill SET effect_id='SWEETIE_BELLE_FREE_REROLL_ON_FAILED_CHECK' WHERE partner_id=45 AND skill_type='NORMAL'");}
    }
    @Test void allOtherActionsAndOtherPlayerAreBlockedDuringWaiting() {
        var c=work();assertEquals(ErrorCode.CHECK_ROLL_PENDING,assertThrows(BusinessException.class,()->act("END_TURN",Map.of())).getErrorCode());assertEquals(ErrorCode.AUTH_PERMISSION_DENIED,assertThrows(BusinessException.class,()->checks.roll(game,c.getCheckId(),rollBody(c,6),"second")).getErrorCode());
        long events=count("game_event_log");checks.get(game,"first");games.getPlayerView(game,"first");assertEquals(events,count("game_event_log"));
    }
    @Test void failedWorkPublishesFinalFailureWithoutCoinsOrQuestCompletion() {
        long quest=accept("OFFICIAL_QUEST_050");at("WEATHER_FACTORY",4);var c=act("WORK",Map.of("attributeType","STRENGTH")).getPendingCheck();var result=finish(c,1);
        assertFalse(result.getCheckResult().getSuccess());assertEquals(0,result.getWorkResult().getRewardCoins());assertEquals(0,n(store.player(game,first),"coins"));assertEquals("IN_PROGRESS",s(store.one("SELECT status FROM player_quest WHERE game_id=? AND quest_id=?",game,quest),"status"));assertEquals(1,event("WORK_RESOLVED"));assertEquals(0,event("QUEST_COMPLETED"));
    }
    @Test void insufficientPreparationFeeLeavesNoCheckEventsVersionOrLedger() {
        at("WEATHER_FACTORY",1);long v=version(),events=count("game_event_log"),ledger=count("game_request_dedup");assertEquals(ErrorCode.PARAM_INVALID,assertThrows(BusinessException.class,()->act("WORK",Map.of("attributeType","MAGIC","dice",6))).getErrorCode());assertEquals(ErrorCode.RESOURCE_NOT_ENOUGH,assertThrows(BusinessException.class,()->act("WORK",Map.of("attributeType","MAGIC"))).getErrorCode());assertEquals(v,version());assertEquals(events,count("game_event_log"));assertEquals(ledger,count("game_request_dedup"));assertNull(checks.get(game,"first"));
    }
    @Test void recruitmentLaterEventFailureRollsBackRealCardsOffersFifoAndFinalCheck() {
        var c=recruit();long version=version();var req=rollBody(c,6);int originalDeck=store.rows("SELECT id FROM game_partner_card WHERE game_id=? AND card_status='DECK'",game).size();String constraint="fail_offer_"+game;store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+game+" OR event_type<>'PARTNER_OFFER_REVEALED')");
        try{assertThrows(RuntimeException.class,()->checks.roll(game,c.getCheckId(),req,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(version,version());assertEquals("WAITING_ROLL",pending.selectById(c.getCheckId()).getStatus());assertNull(rewards.head(game));assertEquals(0,count("player_partner_offer"));assertEquals(originalDeck,store.rows("SELECT id FROM game_partner_card WHERE game_id=? AND card_status='DECK'",game).size());assertEquals(0,event("CHECK_RESOLVED"));assertTrue(store.rows("SELECT id FROM game_request_dedup WHERE game_id=? AND request_id=?",game,req.getRequestId()).isEmpty());
        assertNotNull(checks.roll(game,c.getCheckId(),req,"first").getPartnerOfferId());
    }
    @Test void paidAuthorizationFailureRollsBackActualSocialAndKeepsFreeAuthorization() {
        sweetie(true);var free=reroll(work());long social=n(store.player(game,first),"current_social_points"),version=version();var req=rerollBody(free);String constraint="fail_paid_"+game;store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+game+" OR event_type<>'CHECK_REROLL_AUTHORIZED' OR operation_id<>'"+req.requestId()+"')");
        try{assertThrows(RuntimeException.class,()->checks.reroll(game,free.getCheckId(),req,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(social,n(store.player(game,first),"current_social_points"));assertEquals(version,version());assertEquals(1,pending.selectById(free.getCheckId()).getAuthorizationRound());assertFalse(pending.selectById(free.getCheckId()).getPaidRerollUsed());assertEquals(free.getExpiresAt(),pending.selectById(free.getCheckId()).getExpiresAt());assertEquals(1,event("CHECK_REROLL_AUTHORIZED"));
        assertEquals(2,checks.reroll(game,free.getCheckId(),req,"first").getAuthorizationRound());
    }
    @Test void waitingMaintenanceMustUseExtendedDeadlineAfterAcquiringGameLock() throws Exception {
        sweetie(true);var c=work();store.jdbc().update("UPDATE pending_game_check SET expires_at=? WHERE id=?",LocalDateTime.now().plusSeconds(2),c.getCheckId());var latest=checks.get(game,"first");var pool=Executors.newSingleThreadExecutor();final Future<?>[] work={null};
        try {
            new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(tx->{
                store.one("SELECT * FROM game_session WHERE id=? FOR UPDATE",game);checks.reroll(game,c.getCheckId(),rerollBody(latest),"first");
                work[0]=pool.submit(()->checks.maintain(c.getCheckId(),false));try{Thread.sleep(2200);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new RuntimeException(e);}
            });work[0].get(20,TimeUnit.SECONDS);
        }finally{pool.shutdownNow();}
        assertEquals("WAITING_ROLL",pending.selectById(c.getCheckId()).getStatus());assertEquals(1,pending.selectById(c.getCheckId()).getAuthorizationRound());assertEquals(0,event("WORK_RESOLVED"));
    }
    @Test void deadlineRejectsRerollButStillAllowsUnsettledFinalConfirmation() {
        sweetie(true);var c=work();store.jdbc().update("UPDATE pending_game_check SET expires_at=? WHERE id=?",LocalDateTime.now().minusSeconds(1),c.getCheckId());long version=version();
        var current=checks.get(game,"first");assertTrue(current.getCanConfirm());assertFalse(current.getCanReroll());assertEquals("DEADLINE_EXPIRED",current.getRerollUnavailableReason());
        assertEquals(ErrorCode.CHECK_DEADLINE_EXPIRED,assertThrows(BusinessException.class,()->reroll(c)).getErrorCode());assertEquals(version,version());assertNull(store.clock(game,first).get("sweetie_chain_check_id"));assertEquals(0,event("CHECK_REROLL_AUTHORIZED"));
        var result=finish(c,1);assertFalse(result.getPendingCheck().getFallbackUsed());checks.maintain(c.getCheckId(),false);assertEquals(1,event("WORK_RESOLVED"));assertEquals(1,event("CHECK_RESOLVED"));
    }
    @Test void expiredFinalConfirmationAndSystemFallbackCompeteForOneSettlement() throws Exception {
        var c=work();store.jdbc().update("UPDATE pending_game_check SET expires_at=? WHERE id=?",LocalDateTime.now().minusSeconds(1),c.getCheckId());var body=rollBody(c,1);var pool=Executors.newFixedThreadPool(2);var go=new CountDownLatch(1);
        try{var a=pool.submit(()->{go.await();try{checks.roll(game,c.getCheckId(),body,"first");}catch(BusinessException e){assertTrue(Set.of(ErrorCode.GAME_STATE_VERSION_EXPIRED,ErrorCode.CHECK_ALREADY_COMPLETED).contains(e.getErrorCode()));}return null;});var b=pool.submit(()->{go.await();checks.maintain(c.getCheckId(),false);return null;});go.countDown();a.get(20,TimeUnit.SECONDS);b.get(20,TimeUnit.SECONDS);}finally{pool.shutdownNow();}
        assertEquals("COMPLETED",pending.selectById(c.getCheckId()).getStatus());assertEquals(1,event("WORK_RESOLVED"));assertEquals(1,event("CHECK_RESOLVED"));assertEquals(0,event("CHECK_REROLL_AUTHORIZED"));assertEquals(6,n(store.player(game,first),"current_social_points"));
    }
    @Test void offlineFallbackSettlesOnceWithoutClaimingOptionalSweetieChain() {
        sweetie(true);var c=work();store.jdbc().update("UPDATE game_player SET is_connected=0,disconnected_at=? WHERE id=?",LocalDateTime.now().minusSeconds(11),first);maintenance.advance(game);maintenance.advance(game);
        assertEquals("COMPLETED",pending.selectById(c.getCheckId()).getStatus());assertTrue(pending.selectById(c.getCheckId()).getFallbackUsed());assertEquals(0,event("CHECK_REROLL_AUTHORIZED"));assertEquals(1,event("WORK_RESOLVED"));assertNull(store.clock(game,first).get("sweetie_chain_check_id"));
    }
    @Test void skipCountsAsPersonalTurnAndDoesNotCarryOldChainIntoNextTurn() {
        sweetie(true);finish(reroll(work()),6);long turn=n(store.clock(game,first),"personal_turn_no");store.jdbc().update("UPDATE game_player_runtime SET skip_turns=1 WHERE game_id=? AND player_id=?",game,first);act("END_TURN",Map.of());otherEnd();assertEquals(second,n(store.state(game),"current_player_id"));otherEnd();assertEquals(first,n(store.state(game),"current_player_id"));assertEquals(turn+2,n(store.clock(game,first),"personal_turn_no"));assertTrue(work().getCanReroll());
    }
    @Test void missingAuthorizationAndInvalidDiceDoNotSettleOrWriteEvents() {
        var c=work();var req=rollBody(c,6);req.setRequestId(null);assertEquals(ErrorCode.PARAM_INVALID,assertThrows(BusinessException.class,()->checks.roll(game,c.getCheckId(),req,"first")).getErrorCode());req.setRequestId(UUID.randomUUID().toString());req.setAuthorizationRound(null);assertEquals(ErrorCode.CHECK_AUTHORIZATION_EXPIRED,assertThrows(BusinessException.class,()->checks.roll(game,c.getCheckId(),req,"first")).getErrorCode());req.setAuthorizationRound(0);
        assertEquals(ErrorCode.PARAM_INVALID,assertThrows(BusinessException.class,()->checks.reroll(game,c.getCheckId(),new RequestCheckReroll(null,c.getStateVersion(),0),"first")).getErrorCode());
        for(int dice:List.of(0,7)){req.setDice(dice);assertEquals(ErrorCode.PARAM_INVALID,assertThrows(BusinessException.class,()->checks.roll(game,c.getCheckId(),req,"first")).getErrorCode());}assertEquals(0,event("CHECK_RESOLVED"));assertEquals("WAITING_ROLL",pending.selectById(c.getCheckId()).getStatus());
    }
    @Test void oldRollFingerprintWithAbsentAuthorizationDoesNotChange() {
        var req=new SubmitCheckRollRequest();req.setRequestId("old-request");req.setDice(6);req.setStateVersion(7L);
        assertEquals(dedup.hash(new LegacyRoll("old-request",6,7L)),dedup.hash(req));
        assertFalse(json(new PendingCheckVO()).contains("authorizationRound"));
    }
    @Test void corruptTypedBusinessSnapshotIsCancelledWithoutFakeOutcome() {
        var c=work();var copy=object(pending.selectById(c.getCheckId()).getPreparationJson());copy.put("sourceId","not-a-number");store.jdbc().update("UPDATE pending_game_check SET preparation_json=? WHERE id=?",json(copy),c.getCheckId());checks.maintain(c.getCheckId(),true);
        assertEquals("CANCELLED",pending.selectById(c.getCheckId()).getStatus());assertEquals("BUSINESS_SNAPSHOT_INVALID",pending.selectById(c.getCheckId()).getCancellationReason());assertEquals(0,event("CHECK_RESOLVED"));assertEquals(0,n(store.player(game,first),"coins"));
    }
    @Test void concurrentDifferentAuthorizationIdsCannotSkipFreeStepOrSpendPaidQuota() throws Exception {
        sweetie(true);var c=work();var pool=Executors.newFixedThreadPool(2);var a=rerollBody(c);var b=rerollBody(c);
        try{var x=pool.submit(()->authorizeOrConflict(c,a));var y=pool.submit(()->authorizeOrConflict(c,b));int successes=x.get(20,TimeUnit.SECONDS)+y.get(20,TimeUnit.SECONDS);assertEquals(1,successes);}finally{pool.shutdownNow();}
        assertEquals(1,pending.selectById(c.getCheckId()).getAuthorizationRound());assertFalse(pending.selectById(c.getCheckId()).getPaidRerollUsed());assertEquals(6,n(store.player(game,first),"current_social_points"));assertEquals(1,event("CHECK_REROLL_AUTHORIZED"));
    }
    @Test void reconnectFallbackFinalConfirmationAndAuthorizationRaceNeverDoubleSettlesOrCancels() throws Exception {
        sweetie(true);var c=work();store.jdbc().update("UPDATE game_player SET is_connected=0,disconnected_at=? WHERE id=?",LocalDateTime.now().minusSeconds(11),first);
        var body=rollBody(c,6);var authorization=rerollBody(c);var connection=new PlayerConnectionRequest();connection.setClientInstanceId(UUID.randomUUID().toString());var go=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(4);
        try {
            var tasks=List.<Callable<Void>>of(()->{checks.roll(game,c.getCheckId(),body,"first");return null;},()->{checks.reroll(game,c.getCheckId(),authorization,"first");return null;},()->{games.updatePlayerConnection(game,first,true,connection,"first");return null;},()->{maintenance.advance(game);return null;});
            var futures=new ArrayList<Future<?>>();for(var task:tasks)futures.add(pool.submit(()->{go.await();try{return task.call();}catch(BusinessException conflict){assertTrue(Set.of(ErrorCode.GAME_STATE_VERSION_EXPIRED,ErrorCode.CHECK_ALREADY_COMPLETED,ErrorCode.CHECK_STATE_CONFLICT).contains(conflict.getErrorCode()));return null;}}));go.countDown();for(var f:futures)f.get(25,TimeUnit.SECONDS);
        }finally{pool.shutdownNow();}
        var latest=checks.get(game,"first");if(latest!=null)finish(latest,6);assertEquals("COMPLETED",pending.selectById(c.getCheckId()).getStatus());assertEquals(1,event("WORK_RESOLVED"));assertEquals(1,event("CHECK_RESOLVED"));assertEquals(0,event("CHECK_CANCELLED"));assertTrue(event("CHECK_REROLL_AUTHORIZED")<=1);
    }
    @Test void cancellingPaidDamagedCheckDoesNotRefundOrTransferItsChain() {
        sweetie(true);var paid=reroll(reroll(work()));long social=n(store.player(game,first),"current_social_points");store.jdbc().update("UPDATE pending_game_check SET modifier=NULL WHERE id=?",paid.getCheckId());checks.maintain(paid.getCheckId(),true);assertEquals(social,n(store.player(game,first),"current_social_points"));assertEquals(0,event("WORK_RESOLVED"));assertEquals("CANCELLED",pending.selectById(paid.getCheckId()).getStatus());
        var another=work();assertFalse(another.getCanReroll());assertEquals("CHAIN_OWNED_BY_OTHER_CHECK",another.getRerollUnavailableReason());assertEquals("CLOSED",another.getRerollChain().get("status"));
    }
    @Test void invalidPublicSweetieConfigRejectsNewGameAndRollsBackButDoesNotAlterExistingCopy() {
        long count=countSessions(),u=n(store.player(game,first),"user_id"),v=n(store.player(game,second),"user_id");
        long room=store.insert("INSERT INTO room(room_name,owner_user_id,status,character_selection_deadline) VALUES('错误配置验收',?,'CHARACTER_SELECTING',?)",u,LocalDateTime.now().minusSeconds(1));
        store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,1,'OWNER','READY',105)",room,u);store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,2,'MEMBER','READY',109)",room,v);
        store.jdbc().update("UPDATE partner_recruit_condition SET cost_prestige=99 WHERE partner_id=45 AND condition_type='DEFAULT_PRESTIGE'");
        try{assertEquals(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,assertThrows(BusinessException.class,()->initializer.expiredRoom(room)).getErrorCode());sweetie(true);assertTrue(work().getCanReroll());}finally{store.jdbc().update("UPDATE partner_recruit_condition SET cost_prestige=4 WHERE partner_id=45 AND condition_type='DEFAULT_PRESTIGE'");}
        assertEquals(count,countSessions());assertEquals("CHARACTER_SELECTING",s(store.one("SELECT status FROM room WHERE id=?",room),"status"));assertNull(store.one("SELECT current_game_id FROM room WHERE id=?",room).get("current_game_id"));
    }
    long countSessions(){return n(store.one("SELECT COUNT(*) c FROM game_session"),"c");}
    @Test void missingQuestIdentityIsSafelyCancelledWithoutCancellingTask() {
        long q=accept("OFFICIAL_QUEST_013");at("SUGARCUBE_CORNER",4);var c=act("QUEST_SOCIAL_CHECK",Map.of("questId",q,"attributeType","SOCIAL")).getPendingCheck();long social=n(store.player(game,first),"current_social_points");store.jdbc().update("UPDATE pending_game_check SET quest_id=NULL WHERE id=?",c.getCheckId());
        assertTrue(pending.selectDamagedPage(0,50).stream().anyMatch(row->row.getId().equals(c.getCheckId())));checks.maintain(c.getCheckId(),true);assertEquals("CANCELLED",pending.selectById(c.getCheckId()).getStatus());assertEquals("BUSINESS_SNAPSHOT_MISSING",pending.selectById(c.getCheckId()).getCancellationReason());assertEquals("IN_PROGRESS",s(store.one("SELECT status FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=?",game,first,q),"status"));assertEquals(social,n(store.player(game,first),"current_social_points"));assertEquals(0,event("CHECK_RESOLVED"));assertEquals(0,event("QUEST_COMPLETED"));assertNull(checks.get(game,"first"));
    }
    int authorizeOrConflict(PendingCheckVO c,RequestCheckReroll body){try{checks.reroll(game,c.getCheckId(),body,"first");return 1;}catch(BusinessException conflict){assertEquals(ErrorCode.GAME_STATE_VERSION_EXPIRED,conflict.getErrorCode());return 0;}}
    void otherEnd(){var r=new GameActionRequest();r.setRequestId(UUID.randomUUID().toString());r.setPlayerId(second);r.setStateVersion(version());r.setActionType("END_TURN");r.setPayload(Map.of());games.submitAction(game,r,"second");}
    static class LegacyRoll {
        private final String requestId;private final Integer dice;private final Long stateVersion;
        LegacyRoll(String id,Integer dice,Long version){this.requestId=id;this.dice=dice;this.stateVersion=version;}
        public String getRequestId(){return requestId;}public Integer getDice(){return dice;}public Long getStateVersion(){return stateVersion;}
    }
    void sweetie(boolean active){long id=store.insert("INSERT INTO player_partner(game_id,player_id,partner_id,status) VALUES(?,?,45,?)",game,first,active?"ACTIVE":"PENDING_ACTIVE");store.changed("INSERT INTO game_partner_activation(player_partner_id,game_id,player_id,effective_personal_turn) VALUES(?,?,?,?)",id,game,first,n(store.clock(game,first),"personal_turn_no")+(active?0:1));}
    PendingCheckVO work(){at("WEATHER_FACTORY",8);var result=act("WORK",Map.of("attributeType","MAGIC"));assertNull(result.getWork());assertTrue(result.getPlayerFacingMessage().contains("尚未结算"));return result.getPendingCheck();}
    PendingCheckVO recruit(){at("PARTNER_SUMMON",8);return act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck();}
    void at(String tag,int social){long cell=n(store.configs(game,ResourceKind.CELL,true).stream().filter(c->tag(c,tag)).findFirst().orElseThrow(),"id");store.jdbc().update("UPDATE game_player SET current_cell_id=?,current_social_points=? WHERE id=?",cell,social,first);}
    long accept(String code){long id=n(store.one("SELECT source_id FROM game_copy_quest WHERE game_id=? AND logical_code=?",game,code),"source_id");new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(tx->{try(var scope=com.ariaplume.es.history.service.GameOperationEventScope.open(game,UUID.randomUUID().toString(),"ISOLATED_OFFER","SYSTEM",null)){EngineTestDatabase.offerFixture(store,decks,game,id);events.flush(scope);}});at("START",8);act("ACCEPT_QUEST",Map.of("questId",id));return id;}
    com.ariaplume.es.game.vo.GameActionResponse act(String action,Map<String,Object> payload){var r=new GameActionRequest();r.setRequestId(UUID.randomUUID().toString());r.setPlayerId(first);r.setStateVersion(version());r.setActionType(action);r.setPayload(payload);return games.submitAction(game,r,"first");}
    long version(){return n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version");}
    long event(String name){return n(store.one("SELECT COUNT(*) c FROM game_event_log WHERE game_id=? AND event_type=?",game,name),"c");}
    long count(String table){return n(store.one("SELECT COUNT(*) c FROM "+table+" WHERE game_id=?",game),"c");}
    RequestCheckReroll rerollBody(PendingCheckVO c){return new RequestCheckReroll(UUID.randomUUID().toString(),c.getStateVersion(),c.getAuthorizationRound());}
    PendingCheckVO reroll(PendingCheckVO c){return checks.reroll(game,c.getCheckId(),rerollBody(c),"first");}
    SubmitCheckRollRequest rollBody(PendingCheckVO c,int dice){var r=new SubmitCheckRollRequest();r.setRequestId(UUID.randomUUID().toString());r.setStateVersion(c.getStateVersion());r.setAuthorizationRound(c.getAuthorizationRound());r.setDice(dice);return r;}
    CheckRollResponse finish(PendingCheckVO c,int dice){return checks.roll(game,c.getCheckId(),rollBody(c,dice),"first");}
}
