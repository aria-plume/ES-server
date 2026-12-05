package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.vo.GameActionResponse;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.util.*;
import java.util.concurrent.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 位置、道具准备仅限隔离夹具；达成、提交、并发和故障均走真实服务及数据库事务。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EngineQuestSubmissionIntegrationTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource submissionSource()throws Exception{return EngineTestDatabase.create();}}
    @Autowired AutowireCapableBeanFactory beans;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();}
    GameActionResponse ready42(){f.accept(f.q42);f.at("TWILIGHT_CASTLE");long item=f.give(1017,f.first);return f.act("SUBMIT_QUEST_ITEM",Map.of("questId",f.q42,"playerQuestId",f.instance(f.q42),"playerItemId",item));}
    GameActionResponse submit(long q){return f.act("SUBMIT_QUEST",Map.of("playerQuestId",f.instance(q)));}
    long coins(){return n(f.store.player(f.game,f.first),"coins");}long prestige(){return n(f.store.player(f.game,f.first),"prestige");}
    @Test void achievedLocksTargetsButDoesNotPayDiscardOrCreateReward(){
        var r=ready42();var q=f.view(f.q42);assertEquals("READY_TO_SUBMIT",q.getStatus());assertTrue(q.getObjectives().get(0).completed());
        assertTrue(q.getSubmission().canSubmit());assertEquals(3,q.getSubmission().rewardPreview().coins());assertNull(q.getSubmission().rewardPaid());
        assertEquals(0,coins());assertEquals(0,prestige());assertEquals(0,q.getRewardCoins());assertEquals(0,f.count("QUEST_COMPLETED"));assertNull(f.rewards.head(f.game));
        assertEquals("HELD",s(f.store.one("SELECT status FROM game_quest_deck WHERE game_id=? AND quest_id=?",f.game,f.q42),"status"));
        assertEquals("READY_TO_SUBMIT",r.getQuestUpdates().get(0).getStatus());assertNull(r.getQuestSettlement());
    }
    @Test void submitUsesFrozenPartnerAndLocationIndependentRewardAndReturnsActualReceipt(){
        f.partner("BIG_MAC");ready42();f.at("START");f.store.jdbc().update("UPDATE player_partner SET status='LOST' WHERE game_id=?",f.game);
        var r=submit(f.q42);var paid=r.getQuestSettlement();assertEquals(5,paid.coinsGranted());assertEquals(2,paid.partnerBonusCoins());assertEquals(2,paid.prestigeGranted());assertEquals(5,paid.coinsAfter());
        assertEquals("COMPLETED",f.view(f.q42).getStatus());assertEquals(1,f.count("QUEST_COMPLETED"));assertEquals(2,f.count("COINS_GAINED"));
        assertFalse(f.view(f.q42).getConditions().get(0).satisfied());assertEquals(1,f.games.getPlayerQuests(f.game,f.first,"first").getCompletedQuests().size());
    }
    @Test void partnerAcquiredAfterAchievementDoesNotIncreaseFrozenReward(){ready42();f.partner("BIG_MAC");assertEquals(3,submit(f.q42).getQuestSettlement().coinsGranted());}
    @Test void sameIdReplayIgnoresChangedVersionButChangedBodyConflicts(){
        ready42();var req=f.request("SUBMIT_QUEST",Map.of("playerQuestId",f.instance(f.q42)));var first=f.games.submitAction(f.game,req,"first");
        assertEquals(json(first),json(f.games.submitAction(f.game,req,"first")));assertEquals(3,coins());
        req.setStateVersion(req.getStateVersion()+1);assertEquals(ErrorCode.REQUEST_ID_CONFLICT,assertThrows(BusinessException.class,()->f.games.submitAction(f.game,req,"first")).getErrorCode());
        assertThrows(BusinessException.class,()->submit(f.q42));assertEquals(1,f.count("QUEST_COMPLETED"));
    }
    @Test void concurrentSameRequestPaysOnce()throws Exception{
        ready42();var r=f.request("SUBMIT_QUEST",Map.of("playerQuestId",f.instance(f.q42)));var pool=Executors.newFixedThreadPool(2);var gate=new CountDownLatch(1);
        try{var a=pool.submit(()->{gate.await();return json(f.games.submitAction(f.game,r,"first"));});var b=pool.submit(()->{gate.await();return json(f.games.submitAction(f.game,r,"first"));});gate.countDown();assertEquals(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS));}finally{pool.shutdownNow();}
        assertEquals(3,coins());assertEquals(1,f.count("QUEST_COMPLETED"));
    }
    @Test void subsequentEventFailureRollsBackRewardDiscardStatusVersionAndIdempotencyThenSameIdRetries(){
        ready42();var req=f.request("SUBMIT_QUEST",Map.of("playerQuestId",f.instance(f.q42)));String before=f.fingerprint(),constraint="submit_fault_"+f.game;
        f.store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+f.game+" OR event_type<>'QUEST_COMPLETED')");
        try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,req,"first"));assertEquals(before,f.fingerprint());}finally{f.store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(3,f.games.submitAction(f.game,req,"first").getQuestSettlement().coinsGranted());assertEquals(1,f.count("QUEST_COMPLETED"));
    }
    @Test void readyQuestCanBeAbandonedButNoRewardsAndCardRemainsDiscarded(){
        ready42();f.store.jdbc().update("UPDATE game_player SET prestige=1 WHERE id=?",f.first);
        var r=f.act("ABANDON_QUEST",Map.of("questId",f.q42,"playerQuestId",f.instance(f.q42)));assertEquals(0,prestige());assertEquals(0,coins());assertEquals("FAILED",r.getQuestUpdates().get(0).getStatus());assertEquals(0,f.count("QUEST_COMPLETED"));assertEquals(1,f.count("PRESTIGE_SPENT"));
    }
    @Test void cannotAbandonWithoutPrestigeOrSubmitWrongInstanceOrUnfinishedTask(){
        f.accept(f.q42);String before=f.fingerprint();assertThrows(BusinessException.class,()->submit(f.q42));assertEquals(before,f.fingerprint());
        assertThrows(BusinessException.class,()->f.act("SUBMIT_QUEST",Map.of("playerQuestId",Long.MAX_VALUE)));assertEquals(before,f.fingerprint());
        readyAfterAccept();before=f.fingerprint();assertThrows(BusinessException.class,()->f.act("ABANDON_QUEST",Map.of("questId",f.q42,"playerQuestId",f.instance(f.q42))));assertEquals(before,f.fingerprint());
    }
    void readyAfterAccept(){f.at("TWILIGHT_CASTLE");f.act("SUBMIT_QUEST_ITEM",Map.of("questId",f.q42,"playerItemId",f.give(1017,f.first)));}
    @Test void noClientRewardFieldsAndNoQuestIdAlias(){ready42();for(var bad:List.of(Map.<String,Object>of("questId",f.q42),Map.<String,Object>of("playerQuestId",f.instance(f.q42),"coins",99),Map.<String,Object>of("playerQuestId",1.5))){String before=f.fingerprint();assertEquals(ErrorCode.PARAM_INVALID,assertThrows(BusinessException.class,()->f.act("SUBMIT_QUEST",bad)).getErrorCode());assertEquals(before,f.fingerprint());}}
    @Test void ownTurnAndRewardHeadAndPendingCheckRemainRequired(){
        ready42();f.scoped("TEST_REWARD",()->f.rewards.itemChoice(f.game,f.first,1,"ISOLATED",1L));String before=f.fingerprint();assertThrows(BusinessException.class,()->submit(f.q42));assertEquals(before,f.fingerprint());
        f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"abandon",true));f.act("END_TURN",Map.of());assertEquals("NOT_OWN_TURN",f.view(f.q42).getSubmission().unavailableReason());assertThrows(BusinessException.class,()->submit(f.q42));
    }
    @Test void readyStateCountsTowardThreeSlotLimitAndSameQuestUniqueIndex(){
        ready42();f.accept(f.q38);long other=f.id("OFFICIAL_QUEST_014");f.accept(other);long q=f.id("OFFICIAL_QUEST_006");
        f.scoped("FIXTURE",()->EngineTestDatabase.offerFixture(f.store,f.decks,f.game,q));String before=f.fingerprint();assertThrows(BusinessException.class,()->f.act("ACCEPT_QUEST",Map.of("questId",q)));assertEquals(before,f.fingerprint());
        assertThrows(RuntimeException.class,()->f.store.insert("INSERT INTO player_quest(game_id,player_id,quest_id,progress,status) VALUES(?,?,?,0,'IN_PROGRESS')",f.game,f.first,f.q42));
    }
    @Test void fourteenEndAchievementWaitsNextPersonalTurnAndDepartureNoLongerResets(){
        long q=f.id("OFFICIAL_QUEST_014");f.accept(q);f.cycle();f.cycle();assertEquals(1,f.view(q).getProgress());
        var r=f.act("END_TURN",Map.of());assertEquals("READY_TO_SUBMIT",f.view(q).getStatus());assertEquals(0,prestige());assertEquals(4,f.view(q).getSubmission().earliestSubmitPersonalTurn());assertNull(f.rewards.head(f.game));
        assertTrue(r.getQuestUpdates().stream().anyMatch(u->"READY_TO_SUBMIT".equals(u.getStatus())));
        var end=f.request("END_TURN",Map.of());end.setPlayerId(f.second);f.games.submitAction(f.game,end,"second");
        long shop=n(f.store.configs(f.game,com.ariaplume.es.game.engine.resource.ResourceKind.CELL,true).stream().filter(c->tag(c,"SHOP")).findFirst().orElseThrow(),"id");
        f.scoped("ISOLATED_FORCED_MOVE",()->f.facts.position(f.game,f.first,shop,"ISOLATED_EFFECT",Map.of()));assertEquals(2,f.view(q).getProgress());assertFalse(f.view(q).getConditions().get(0).satisfied());assertTrue(f.view(q).getSubmission().canSubmit());assertEquals(2,submit(q).getQuestSettlement().prestigeGranted());
    }
    @Test void timerCannotTerminateLockedAchievementAndQueriesHaveNoWrites(){
        ready42();f.store.jdbc().update("UPDATE game_quest_runtime SET remaining_turns=1 WHERE player_quest_id=?",f.instance(f.q42));f.cycle();
        assertEquals("READY_TO_SUBMIT",f.view(f.q42).getStatus());String before=f.fingerprint();f.games.getPlayerQuests(f.game,f.first,"first");f.view(f.q42);assertEquals(before,f.fingerprint());assertEquals(0,f.count("QUEST_TERMINATED"));
    }
    @Test void oldManifestAllowsSubmitWithoutMutationAndHistoryReplayStaysOriginal(){
        ready42();var state=f.store.state(f.game);var manifest=new LinkedHashMap<>(object(state.get("admission_json")));var actions=new ArrayList<>((Collection<?>)manifest.get("actions"));actions.remove("SUBMIT_QUEST");manifest.put("actions",actions);f.store.jdbc().update("UPDATE game_engine_state SET admission_json=? WHERE game_id=?",json(manifest),f.game);
        String original=text(f.store.state(f.game).get("admission_json"));assertEquals("COMPLETED",submit(f.q42).getQuestUpdates().get(0).getStatus());assertEquals(original,text(f.store.state(f.game).get("admission_json")));
    }
    @Test void legacyUnpaidEndEffectCannotPayAutomatically(){
        ready42();long instance=f.instance(f.q42);var frozen=object(f.store.one("SELECT settlement_json FROM game_quest_runtime WHERE player_quest_id=?",instance).get("settlement_json"));
        for(String key:List.of("submissionProtocolVersion","achievedPersonalTurn","achievedPhase","earliestSubmitPersonalTurn","evidenceEventId"))frozen.remove(key);
        f.store.jdbc().update("UPDATE player_quest SET status='READY_TO_SETTLE' WHERE id=?",instance);f.store.jdbc().update("UPDATE game_quest_runtime SET settlement_json=? WHERE player_quest_id=?",json(frozen),instance);
        f.store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'QUEST_FIXED_REWARD',?,'END',100,?,1,'ACTIVE')",f.game,f.first,"LEGACY:"+instance,json(Map.of("frozenQuestReward",frozen)));
        assertEquals("READY_TO_SUBMIT",f.view(f.q42).getStatus());f.cycle();assertEquals(0,coins());assertEquals(0,prestige());assertEquals(0,f.count("QUEST_COMPLETED"));assertEquals(3,submit(f.q42).getQuestSettlement().coinsGranted());
    }
    @Test void waitingDiceBlocksSubmitWithoutAlteration(){ready42();f.accept(f.q38);f.at("SUGARCUBE_CORNER");f.prepare(f.q38,"SPEED");String before=f.fingerprint();assertEquals(ErrorCode.CHECK_ROLL_PENDING,assertThrows(BusinessException.class,()->submit(f.q42)).getErrorCode());assertEquals(before,f.fingerprint());}
    @Test void rewardThresholdDoesNotWinUntilEnd(){ready42();f.store.jdbc().update("UPDATE game_player SET prestige=18 WHERE id=?",f.first);submit(f.q42);assertEquals("RUNNING",s(f.store.one("SELECT status FROM game_session WHERE id=?",f.game),"status"));f.act("END_TURN",Map.of());assertEquals("FINISHED",s(f.store.one("SELECT status FROM game_session WHERE id=?",f.game),"status"));}
    @Test void readyAbandonDuringStartRewardKeepsExistingQueueHead(){ready42();f.store.jdbc().update("UPDATE game_player SET prestige=1 WHERE id=?",f.first);f.scoped("TEST_QUEUE",()->f.rewards.itemChoice(f.game,f.first,1,"ISOLATED",1L));long head=n(f.rewards.head(f.game),"id");f.store.jdbc().update("UPDATE game_engine_state SET phase='START' WHERE game_id=?",f.game);f.act("ABANDON_QUEST",Map.of("questId",f.q42,"playerQuestId",f.instance(f.q42)));assertEquals(head,n(f.rewards.head(f.game),"id"));assertEquals(0,prestige());assertEquals(0,coins());assertEquals(0,f.count("QUEST_COMPLETED"));}
    @Test void differentConcurrentRequestsCannotClaimSameInstanceTwice()throws Exception{
        ready42();var a=f.request("SUBMIT_QUEST",Map.of("playerQuestId",f.instance(f.q42)));var b=f.request("SUBMIT_QUEST",a.getPayload());var pool=Executors.newFixedThreadPool(2);
        try{var results=pool.invokeAll(List.<Callable<Boolean>>of(()->trySubmit(a),()->trySubmit(b)));assertEquals(1,(results.get(0).get()?1:0)+(results.get(1).get()?1:0));}finally{pool.shutdownNow();}assertEquals(3,coins());assertEquals(1,f.count("QUEST_COMPLETED"));
    }
    boolean trySubmit(com.ariaplume.es.game.dto.GameActionRequest request){try{f.games.submitAction(f.game,request,"first");return true;}catch(BusinessException error){assertEquals(ErrorCode.GAME_STATE_VERSION_EXPIRED,error.getErrorCode());return false;}}
    @Test void itemRewardDrawQueueAndFullBagRollbackTogetherThenOriginalSubmitRetries(){
        var q=new EngineQuest052IntegrationTest();beans.autowireBean(q);q.users=users;q.start();q.accept();q.market();q.prepareShelf(2,2,1);q.buy(2);q.buy(2);q.buy(1);
        assertEquals("READY_TO_SUBMIT",q.snapshot().getStatus());assertNull(q.rewards.head(q.game));
        var request=q.request("SUBMIT_QUEST",Map.of("playerQuestId",q.instance));String before=q.databaseSnapshot(),name="submission_choice_failure_"+q.game;
        q.store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+name+" CHECK(game_id<>"+q.game+" OR event_type<>'ITEM_REWARD_PENDING')");
        try{assertThrows(RuntimeException.class,()->q.games.submitAction(q.game,request,"first"));assertEquals(before,q.databaseSnapshot());assertTrue(q.store.rows("SELECT id FROM game_request_dedup WHERE game_id=? AND request_id=?",q.game,request.getRequestId()).isEmpty());}finally{q.store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+name);}
        var result=q.games.submitAction(q.game,request,"first");assertEquals(3,result.getQuestSettlement().prestigeGranted());assertNotNull(q.rewards.head(q.game));assertFalse((Boolean)q.queries.rewardView(q.game,q.first).get("canExecute"));assertEquals(json(result),json(q.games.submitAction(q.game,request,"first")));
        assertTrue(result.getPlayerFacingMessage().contains("待选择"));assertFalse(result.getPlayerFacingMessage().contains("获得1件道具"));
    }
    @Test void legacyDeckZeroRewardDrawIsExplicitAndDoesNotCreateEmptyWindow(){
        var q=new EngineQuest052IntegrationTest();beans.autowireBean(q);q.users=users;q.start();q.accept();q.market();q.prepareShelf(2,2,1);q.buy(2);q.buy(2);q.buy(1);
        q.store.jdbc().update("UPDATE game_engine_state SET batch_id=?,admission_json=? WHERE game_id=?",EngineAdmission.CORE_7,json(EngineAdmission.manifest(EngineAdmission.CORE_7)),q.game);
        q.store.jdbc().update("UPDATE game_item_card SET card_status='PENDING' WHERE game_id=? AND card_status='DECK'",q.game);
        var result=q.claim();assertNull(q.rewards.head(q.game));assertEquals(0,result.getQuestSettlement().pendingItemRewardCount());assertEquals(1,result.getDeckDraws().size());
        assertEquals(1,result.getDeckDraws().get(0).requestedCount());assertEquals(0,result.getDeckDraws().get(0).actualCount());assertTrue(result.getDeckDraws().get(0).shortage());assertTrue(result.getLogs().stream().anyMatch(l->l.contains("不足")));
    }
}
