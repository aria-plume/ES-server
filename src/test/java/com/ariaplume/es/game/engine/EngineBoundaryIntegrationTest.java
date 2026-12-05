package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.game.dto.*;
import com.ariaplume.es.game.service.GameService;
import com.ariaplume.es.game.engine.reward.EngineRewards;
import com.ariaplume.es.game.engine.turn.EngineMaintenance;
import com.ariaplume.es.game.engine.resource.EngineDecks;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EngineBoundaryIntegrationTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource boundaryDataSource() throws Exception{return EngineTestDatabase.create();}}
    @Autowired EngineStore store;
    @Autowired EngineInitializer initializer;
    @Autowired GameService games;
    @Autowired EngineRewards rewards;
    @Autowired EngineQueries queries;
    @Autowired EngineMaintenance maintenance;
    @Autowired EngineDecks decks;
    @Autowired QuestRewardItemEventService events;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactions;
    @Autowired com.ariaplume.es.rule.check.PendingCheckService checks;
    @Autowired com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper pending;
    @Autowired com.ariaplume.es.game.engine.check.EnginePendingVersions versions;
    @MockitoBean CurrentUserProvider users;
    @MockitoBean(name="engineClock") Clock clock;
    final AtomicReference<Instant> now=new AtomicReference<>();
    long game,first,second;
    @BeforeEach void initialize() {
        now.set(Instant.now());when(clock.getZone()).thenReturn(ZoneId.systemDefault());when(clock.instant()).thenAnswer(call->now.get());
        long a=store.insert("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','心跳甲')","b"+UUID.randomUUID());
        long b=store.insert("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','心跳乙')","b"+UUID.randomUUID());
        long room=store.insert("INSERT INTO room(room_name,owner_user_id,status,character_selection_deadline) VALUES('边界隔离',?,'CHARACTER_SELECTING',?)",a,LocalDateTime.now().minusSeconds(1));
        store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,1,'OWNER','READY',105)",room,a);
        store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,2,'MEMBER','READY',109)",room,b);
        game=initializer.expiredRoom(room);first=n(store.state(game),"current_player_id");second=n(store.one("SELECT id FROM game_player WHERE game_id=? AND id<>?",game,first),"id");
        when(users.getCurrentUserId("first")).thenReturn(n(store.player(game,first),"user_id"));when(users.getCurrentUserId("second")).thenReturn(n(store.player(game,second),"user_id"));
    }
    @Test void forcedAbandonIsRejectedWithoutAnySideEffectsAndCapabilitiesArePrivate() {
        long reward=forced(first,Map.of("resource","COINS","amount",2));
        long version=version(),eventsBefore=countEvents();var r=request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",reward,"abandon",true));
        assertEquals(ErrorCode.GAME_REWARD_ABANDON_FORBIDDEN,assertThrows(BusinessException.class,()->games.submitAction(game,r,"first")).getErrorCode());
        assertEquals(version,version());assertEquals(eventsBefore,countEvents());assertEquals(reward,n(rewards.head(game),"id"));assertEquals(0,n(store.player(game,first),"coins"));
        assertTrue(store.rows("SELECT id FROM game_request_dedup WHERE game_id=? AND request_id=?",game,r.getRequestId()).isEmpty());
        var mine=queries.rewardView(game,first);assertEquals(true,mine.get("hasAuthority"));assertEquals(true,mine.get("canExecute"));assertEquals(false,mine.get("canAbandon"));
        var other=queries.rewardView(game,second);assertEquals(false,other.get("hasAuthority"));assertTrue(((List<?>)other.get("candidates")).isEmpty());
        assertTrue(queries.actions(game,second).stream().noneMatch(a->Boolean.TRUE.equals(a.getAvailable())));
    }
    @Test void staleForcedTargetIsRejectedThenSystemSkipsWithoutFakeAbandon() {
        long reward=forced(second,Map.of("resource","COINS","amount",2,"requiredTag","START"));
        store.jdbc().update("UPDATE game_player SET current_cell_id=90000102 WHERE id=?",second);
        var view=queries.rewardView(game,first);assertEquals(false,view.get("canExecute"));assertEquals(false,view.get("canAbandon"));
        var r=request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",reward,"cardId",second));long old=version();
        assertEquals(ErrorCode.GAME_REWARD_TARGET_INVALID,assertThrows(BusinessException.class,()->games.submitAction(game,r,"first")).getErrorCode());assertEquals(old,version());
        maintenance.advance(game);assertNull(rewards.head(game));assertEquals("SKIPPED",s(store.one("SELECT status FROM game_pending_reward WHERE id=?",reward),"status"));
        assertEquals(1,eventCount("REWARD_EXECUTION_SKIPPED"));assertEquals(0,eventCount("REWARD_ABANDONED"));assertEquals(0,n(store.player(game,second),"coins"));
    }
    @Test void offlineForcedTargetUsesCurrentLegalCandidateAndNotStoredStaleTarget() {
        long reward=forced(first,Map.of("resource","COINS","amount",2,"requiredTag","START"));
        var list=objects(rewards.head(game).get("candidates_json"));list.add(Map.of("cardId",second,"targetPlayerId",second,"effectPayload",Map.of("resource","COINS","amount",2,"requiredTag","START")));
        store.jdbc().update("UPDATE game_pending_reward SET candidates_json=? WHERE id=?",json(list),reward);store.jdbc().update("UPDATE game_player SET current_cell_id=90000102 WHERE id=?",first);
        var c=open(first,"first");close(first,c,"first");advance(10);maintenance.advance(game);
        assertEquals(0,n(store.player(game,first),"coins"));assertEquals(2,n(store.player(game,second),"coins"));assertEquals("CLAIMED",s(store.one("SELECT status FROM game_pending_reward WHERE id=?",reward),"status"));
        maintenance.advance(game);assertEquals(1,eventCount("REWARD_CLAIMED"));
    }
    @Test void abandonQuestDuringStartRewardKeepsHeadAndAppendsReactionToTail() {
        long quest=accept("OFFICIAL_QUEST_050");store.jdbc().update("UPDATE game_player SET prestige=2 WHERE id=?",first);
        long head=itemHead();store.jdbc().update("UPDATE game_engine_state SET phase='START',phase_cursor=6 WHERE game_id=?",game);
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'ABANDON_TEST','ABANDON_TEST','EVENT',1,'{\"onEvent\":\"QUEST_ABANDONED\",\"drawItems\":1}',1,'ACTIVE')",game,first);
        assertTrue(queries.actions(game,first).stream().anyMatch(a->"ABANDON_QUEST".equals(a.getActionType()) && Boolean.TRUE.equals(a.getAvailable())));
        var r=request("ABANDON_QUEST",Map.of("questId",quest));var response=games.submitAction(game,r,"first");
        assertEquals(1,n(store.player(game,first),"prestige"));assertEquals(head,n(rewards.head(game),"id"));assertEquals(2,store.rows("SELECT id FROM game_pending_reward WHERE game_id=? AND status='PENDING'",game).size());
        assertEquals("DISCARD",s(store.one("SELECT status FROM game_quest_deck WHERE game_id=? AND quest_id=?",game,quest),"status"));
        assertEquals(json(response),json(games.submitAction(game,r,"first")));assertEquals(1,eventCount("QUEST_ABANDONED"));
    }
    @Test void invalidOrganizingRequestsRollbackAndDoNotEnableStagesWithoutHead() {
        long quest=accept("OFFICIAL_QUEST_050");long head=itemHead();
        var r=request("ABANDON_QUEST",Map.of("questId",quest));long old=version();
        assertEquals(ErrorCode.RESOURCE_NOT_ENOUGH,assertThrows(BusinessException.class,()->games.submitAction(game,r,"first")).getErrorCode());assertEquals(old,version());assertEquals(head,n(rewards.head(game),"id"));
        store.jdbc().update("UPDATE game_player SET prestige=2 WHERE id=?",first);
        assertThrows(BusinessException.class,()->games.submitAction(game,request("ABANDON_QUEST",Map.of("questId",99999)),"first"));
        store.jdbc().update("UPDATE game_engine_state SET current_player_id=? WHERE game_id=?",second,game);
        assertEquals(ErrorCode.GAME_PHASE_BLOCKED,assertThrows(BusinessException.class,()->games.submitAction(game,request("ABANDON_QUEST",Map.of("questId",quest)),"first")).getErrorCode());
        store.jdbc().update("UPDATE game_engine_state SET current_player_id=?,phase='START' WHERE game_id=?",first,game);
        store.jdbc().update("UPDATE game_pending_reward SET status='ABANDONED' WHERE id=?",head);
        assertEquals(ErrorCode.GAME_PHASE_BLOCKED,assertThrows(BusinessException.class,()->games.submitAction(game,request("ABANDON_QUEST",Map.of("questId",quest)),"first")).getErrorCode());
    }
    @Test void heartbeatRenewsWithoutVersionsOrQueryWritesAndClosesOnlyOnce() {
        long old=version();var c=open(first,"first");assertEquals(old,version());advance(5);var renewed=beat(first,c,"first");assertEquals(old,version());assertNotEquals(c.get("expiresAt"),renewed.get("expiresAt"));
        long events=countEvents();String leases=json(store.rows("SELECT * FROM game_player_connection WHERE game_id=?",game));games.getPlayerView(game,"first");queries.actions(game,first);assertEquals(leases,json(store.rows("SELECT * FROM game_player_connection WHERE game_id=?",game)));assertEquals(events,countEvents());
        close(first,c,"first");Object disconnected=store.player(game,first).get("disconnected_at");assertEquals(old+1,version());advance(3);close(first,c,"first");assertEquals(disconnected,store.player(game,first).get("disconnected_at"));assertEquals(old+1,version());
    }
    @Test void expiryUsesPersistedBoundaryAndSeparateGraceWhileScanningAllPlayers() {
        var c=open(second,"second");advance(15);maintenance.advance(game);assertEquals(0,n(store.player(game,second),"is_connected"));assertEquals(1,n(store.player(game,first),"is_connected"));
        assertEquals(LocalDateTime.parse((String)c.get("expiresAt")),time(store.player(game,second).get("disconnected_at")));
        long old=version();advance(5);maintenance.advance(game);assertEquals(old,version());assertEquals(first,n(store.state(game),"current_player_id"));
        // 扫描延迟不延长等待：超过初始45秒宽限和10秒等待，完成已开始回合并暂停。
        advance(40);maintenance.advance(game);assertEquals("ALL_OFFLINE",s(store.state(game),"paused_reason"));long settled=version();maintenance.advance(game);assertEquals(settled,version());
    }
    @Test void reconnectInWaitPreservesRewardAndRejectsOldClosureWithoutKickingNewWindow() {
        long head=itemHead();var old=open(first,"first");advance(15);maintenance.advance(game);assertEquals(0,n(store.player(game,first),"is_connected"));advance(9);
        var fresh=open(first,"first");long version=version();close(first,old,"first");assertEquals(version,version());assertEquals(1,n(store.player(game,first),"is_connected"));
        advance(2);maintenance.advance(game);assertEquals(head,n(rewards.head(game),"id"));assertEquals(0,eventCount("REWARD_ABANDONED"));
        assertThrows(BusinessException.class,()->beat(first,old,"first"));beat(first,fresh,"first");
    }
    @Test void multipleWindowsAggregateAndExpiredIdentityCannotBeRenewed() {
        var a=open(first,"first");var b=open(first,"first");long version=version();close(first,a,"first");assertEquals(version,version());assertEquals(1,n(store.player(game,first),"is_connected"));
        advance(15);assertEquals(ErrorCode.CONNECTION_EXPIRED,assertThrows(BusinessException.class,()->beat(first,b,"first")).getErrorCode());maintenance.advance(game);assertEquals(0,n(store.player(game,first),"is_connected"));
        var c=open(first,"first");assertEquals(1,n(store.player(game,first),"is_connected"));close(first,b,"first");assertEquals(1,n(store.player(game,first),"is_connected"));assertNotEquals(c.get("connectionId"),b.get("connectionId"));
    }
    @Test void connectionChangesPreserveNormalPendingCheckAndOriginalActionReplay() {
        long quest=accept("OFFICIAL_QUEST_013");store.jdbc().update("UPDATE game_player SET current_cell_id=90000107,current_social_points=20 WHERE id=?",first);
        var action=request("QUEST_SOCIAL_CHECK",Map.of("questId",quest,"attributeType","SOCIAL"));var firstResponse=games.submitAction(game,action,"first");var check=firstResponse.getPendingCheck();
        var c=open(second,"second");close(second,c,"second");assertEquals(version(),pending.selectById(check.getCheckId()).getStateVersion());
        assertEquals(json(firstResponse),json(games.submitAction(game,action,"first")));var roll=new com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest();roll.setDice(6);roll.setAuthorizationRound(0);roll.setStateVersion(version());roll.setRequestId(UUID.randomUUID().toString());
        var result=checks.submitRoll(game,check.getCheckId(),roll,"first");assertEquals(json(result),json(checks.submitRoll(game,check.getCheckId(),roll,"first")));assertEquals(1,n(store.one("SELECT COUNT(*) AS c FROM game_check_log WHERE game_id=? AND source_type='V2_QUEST'",game),"c"));
    }
    @Test void connectionEventFailureRollsBackLeaseStateVersionsAndPendingSynchronization() {
        long q=accept("OFFICIAL_QUEST_013");store.jdbc().update("UPDATE game_player SET current_cell_id=90000107,current_social_points=20 WHERE id=?",first);
        var prepared=games.submitAction(game,request("QUEST_SOCIAL_CHECK",Map.of("questId",q,"attributeType","SOCIAL")),"first").getPendingCheck();
        var savedExpiry=pending.selectById(prepared.getCheckId()).getExpiresAt();
        var c=open(first,"first");long old=version(),events=countEvents();String constraint="heartbeat_fail_"+game;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+game+" OR event_type<>'PLAYER_DISCONNECTED')");
        try{assertThrows(RuntimeException.class,()->close(first,c,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(old,version());assertEquals(events,countEvents());assertEquals(1,n(store.player(game,first),"is_connected"));assertNull(store.one("SELECT closed_at FROM game_player_connection WHERE connection_id=?",c.get("connectionId")).get("closed_at"));
        assertEquals(prepared.getStateVersion(),pending.selectById(prepared.getCheckId()).getStateVersion());assertEquals(savedExpiry,pending.selectById(prepared.getCheckId()).getExpiresAt());assertEquals("WAITING_ROLL",pending.selectById(prepared.getCheckId()).getStatus());
    }
    @Test void reconnectTimeoutAndClaimRaceProducesOnlyLegalSingleRewardOutcome() throws Exception {
        long head=itemHead();var c=open(first,"first");close(first,c,"first");advance(10);
        long card=n(objects(rewards.head(game).get("candidates_json")).get(0),"cardId");var claim=request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",head,"cardId",card));
        var go=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(3);
        try {
            var a=pool.submit(()->{go.await();open(first,"first");return null;});var b=pool.submit(()->{go.await();maintenance.advance(game);return null;});
            var d=pool.submit(()->{go.await();try{games.submitAction(game,claim,"first");}catch(BusinessException e){assertTrue(Set.of(ErrorCode.GAME_STATE_VERSION_EXPIRED,ErrorCode.GAME_REWARD_NOT_HEAD,ErrorCode.GAME_PHASE_BLOCKED).contains(e.getErrorCode()));}return null;});
            go.countDown();a.get(20,TimeUnit.SECONDS);b.get(20,TimeUnit.SECONDS);d.get(20,TimeUnit.SECONDS);
        }finally{pool.shutdownNow();}
        var status=s(store.one("SELECT status FROM game_pending_reward WHERE id=?",head),"status");
        assertTrue(Set.of("PENDING","CLAIMED","ABANDONED").contains(status));assertTrue(eventCount("REWARD_CLAIMED")+eventCount("REWARD_ABANDONED")<=1);
        assertEquals("CLAIMED".equals(status)?1:0,rewards.itemCount(game,first));assertEquals(1,n(store.player(game,first),"is_connected"));
    }
    @Test void finishedGameRejectsHeartbeatAndOldProtocolFailsClearly() {
        assertEquals(ErrorCode.CONNECTION_ID_REQUIRED,assertThrows(BusinessException.class,()->games.updatePlayerConnection(game,first,true,"first")).getErrorCode());
        store.jdbc().update("UPDATE game_session SET status='FINISHED' WHERE id=?",game);long old=version();
        assertEquals(ErrorCode.ACTION_NOT_AVAILABLE,assertThrows(BusinessException.class,()->open(first,"first")).getErrorCode());assertEquals(old,version());assertTrue(store.rows("SELECT id FROM game_player_connection WHERE game_id=?",game).isEmpty());
    }
    @Test void abandoningOtherOrTerminalQuestOrWhileCheckingIsRejected() {
        long q=accept("OFFICIAL_QUEST_050");long head=itemHead();store.jdbc().update("UPDATE game_player SET prestige=3 WHERE id=?",first);
        store.jdbc().update("UPDATE player_quest SET player_id=? WHERE game_id=? AND quest_id=?",second,game,q);
        assertThrows(BusinessException.class,()->games.submitAction(game,request("ABANDON_QUEST",Map.of("questId",q)),"first"));
        store.jdbc().update("UPDATE player_quest SET player_id=?,status='FAILED' WHERE game_id=? AND quest_id=?",first,game,q);
        assertThrows(BusinessException.class,()->games.submitAction(game,request("ABANDON_QUEST",Map.of("questId",q)),"first"));assertEquals(3,n(store.player(game,first),"prestige"));assertEquals(head,n(rewards.head(game),"id"));
        store.jdbc().update("UPDATE game_pending_reward SET status='ABANDONED' WHERE id=?",head);long checkQuest=accept("OFFICIAL_QUEST_013");
        store.jdbc().update("UPDATE game_player SET current_cell_id=90000107,current_social_points=20 WHERE id=?",first);
        games.submitAction(game,request("QUEST_SOCIAL_CHECK",Map.of("questId",checkQuest,"attributeType","SOCIAL")),"first");itemHead();
        assertEquals(ErrorCode.CHECK_ROLL_PENDING,assertThrows(BusinessException.class,()->games.submitAction(game,request("ABANDON_QUEST",Map.of("questId",checkQuest)),"first")).getErrorCode());
    }
    @Test void fullCapacityStillAllowsAbandonButNotClaimAndDoesNotExposeOtherCandidates() {
        for(int i=0;i<rewards.capacity(game,first);i++)store.insert("INSERT INTO player_item(game_id,player_id,item_id,location) VALUES(?,?,1013,'HAND')",game,first);
        long head=itemHead();var capability=queries.rewardView(game,first);
        assertEquals(true,capability.get("hasAuthority"));assertEquals(false,capability.get("capacitySatisfied"));assertEquals(false,capability.get("canExecute"));assertEquals(true,capability.get("canAbandon"));
        assertTrue(queries.actions(game,first).stream().anyMatch(a->"RESOLVE_TURN_START_EFFECT".equals(a.getActionType()) && Boolean.TRUE.equals(a.getAvailable())));
        games.submitAction(game,request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",head,"abandon",true)),"first");assertNull(rewards.head(game));
    }
    @Test void fallbackEventFailureRollsBackExpiryRewardVersionAndRetriesOriginalBoundary() {
        long head=itemHead();var lease=open(first,"first");advance(25);long old=version(),events=countEvents();String constraint="fallback_fail_"+game;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+game+" OR event_type<>'REWARD_ABANDONED')");
        try{assertThrows(RuntimeException.class,()->maintenance.advance(game));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(old,version());assertEquals(events,countEvents());assertEquals(1,n(store.player(game,first),"is_connected"));assertEquals(head,n(rewards.head(game),"id"));
        maintenance.advance(game);assertEquals(LocalDateTime.parse((String)lease.get("expiresAt")),time(store.player(game,first).get("disconnected_at")));assertEquals(1,eventCount("REWARD_ABANDONED"));
    }
    @Test void connectionFactsCannotTriggerMisconfiguredRewardsAndLostOpenResponseRetryRenews() {
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'BAD_CONNECTION_REACTION','BAD_CONNECTION_REACTION','EVENT',1,'{\"onEvent\":\"PLAYER_DISCONNECTED\",\"resource\":\"COINS\",\"amount\":9}',1,'ACTIVE')",game,first);
        var c=open(first,"first");advance(2);var retry=new PlayerConnectionRequest();retry.setClientInstanceId((String)c.get("clientInstanceId"));var renewed=receipt(games.updatePlayerConnection(game,first,true,retry,"first"));assertEquals(c.get("connectionId"),renewed.get("connectionId"));assertNotEquals(c.get("expiresAt"),renewed.get("expiresAt"));
        long old=version();close(first,c,"first");assertEquals(old+1,version());assertEquals(0,n(store.player(game,first),"coins"));assertEquals(0,eventCount("COINS_GAINED"));
    }
    @Test void mandatoryOfflineCheckFallbackAndLaterFailureAreAtomic() {
        long q=accept("OFFICIAL_QUEST_013");store.jdbc().update("UPDATE game_player SET current_cell_id=90000107,current_social_points=20 WHERE id=?",first);
        var prepared=games.submitAction(game,request("QUEST_SOCIAL_CHECK",Map.of("questId",q,"attributeType","SOCIAL")),"first").getPendingCheck();
        var c=open(first,"first");advance(25);long old=version(),events=countEvents();String constraint="check_fallback_fail_"+game;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+game+" OR event_type<>'CHECK_RESOLVED')");
        try{assertThrows(RuntimeException.class,()->maintenance.advance(game));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(old,version());assertEquals(events,countEvents());assertEquals("WAITING_ROLL",pending.selectById(prepared.getCheckId()).getStatus());assertEquals(prepared.getStateVersion(),pending.selectById(prepared.getCheckId()).getStateVersion());
        maintenance.advance(game);assertEquals("COMPLETED",pending.selectById(prepared.getCheckId()).getStatus());assertTrue(pending.selectById(prepared.getCheckId()).getFallbackUsed());
        maintenance.advance(game);assertEquals(1,n(store.one("SELECT COUNT(*) AS c FROM game_check_log WHERE game_id=? AND source_type='V2_QUEST'",game),"c"));
    }
    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
    void pendingSynchronizationUsesCurrentReadsEvenAfterEarlierRepeatableReadSnapshot() throws Exception {
        long q=accept("OFFICIAL_QUEST_013");store.jdbc().update("UPDATE game_player SET current_cell_id=90000107,current_social_points=20 WHERE id=?",first);
        var check=games.submitAction(game,request("QUEST_SOCIAL_CHECK",Map.of("questId",q,"attributeType","SOCIAL")),"first").getPendingCheck();var lease=open(second,"second");long old=version();
        var savedExpiry=pending.selectById(check.getCheckId()).getExpiresAt();
        var ready=new CountDownLatch(1);var proceed=new CountDownLatch(1);var pool=Executors.newSingleThreadExecutor();
        try {
            var future=pool.submit(()->{
                var tx=new org.springframework.transaction.support.TransactionTemplate(transactions);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_REPEATABLE_READ);
                tx.executeWithoutResult(status->{store.one("SELECT state_version FROM game_session WHERE id=?",game);ready.countDown();
                    try{assertTrue(proceed.await(10,TimeUnit.SECONDS));}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}
                    store.one("SELECT * FROM game_session WHERE id=? FOR UPDATE",game);versions.increment(game,-1);
                });
            });
            assertTrue(ready.await(5,TimeUnit.SECONDS));close(second,lease,"second");proceed.countDown();future.get(15,TimeUnit.SECONDS);
        }finally{proceed.countDown();pool.shutdownNow();}
        assertEquals(old+2,version());var latest=pending.selectById(check.getCheckId());assertEquals(version(),latest.getStateVersion());assertEquals(savedExpiry,latest.getExpiresAt());assertEquals(check.getAttributeValue(),latest.getAttributeValue());
    }
    @Test void partnerExecutionCapabilityRequiresAnAffordableRealOffer() {
        long point=n(store.configs(game,com.ariaplume.es.game.engine.resource.ResourceKind.CELL,true).stream().filter(c->tag(c,"PARTNER_SUMMON")).findFirst().orElseThrow(),"id");
        store.jdbc().update("UPDATE game_player SET current_cell_id=?,current_social_points=20 WHERE id=?",point,first);var prepared=games.submitAction(game,request("DRAW_PARTNER_OFFER",Map.of()),"first").getPendingCheck();
        var roll=new com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest();roll.setDice(6);roll.setAuthorizationRound(0);roll.setStateVersion(prepared.getStateVersion());roll.setRequestId(UUID.randomUUID().toString());checks.submitRoll(game,prepared.getCheckId(),roll,"first");
        var blocked=queries.rewardView(game,first);assertEquals(false,blocked.get("canExecute"));assertEquals(true,blocked.get("canAbandon"));
        store.jdbc().update("UPDATE game_player SET coins=5,prestige=6 WHERE id=?",first);var available=queries.rewardView(game,first);assertEquals(true,available.get("canExecute"));assertEquals(5,n(store.player(game,first),"coins"));assertEquals(6,n(store.player(game,first),"prestige"));
    }
    @Test void treasureItemCapabilityUsesActualItemCapacityWithoutOpeningFormalInvestigation() {
        var config=store.configs(game,com.ariaplume.es.game.engine.resource.ResourceKind.TREASURE,false).get(0);config.put("target_type","ITEM");config.put("target_id",1003);
        store.jdbc().update("UPDATE game_copy_treasure SET admitted=1,config_json=? WHERE game_id=? AND source_id=?",json(config),game,n(config,"id"));store.insert("INSERT INTO game_investigation_card(game_id,investigation_card_id,card_status,deck_position) VALUES(?,?,'DECK',0)",game,n(config,"id"));
        for(int i=0;i<rewards.capacity(game,first);i++)store.insert("INSERT INTO player_item(game_id,player_id,item_id,location) VALUES(?,?,1013,'HAND')",game,first);
        scope(()->rewards.treasureChoice(game,first,90000101,1));var blocked=queries.rewardView(game,first);assertEquals(false,blocked.get("capacitySatisfied"));assertEquals(false,blocked.get("canExecute"));assertEquals(true,blocked.get("canAbandon"));
        assertFalse(EngineAdmission.ACTIONS.contains("INVESTIGATE"));
    }
    long forced(long target,Map<String,Object> payload){final long[] id={0};scope(()->id[0]=rewards.enqueue(game,first,"FORCED_TARGET","BOUNDARY_TEST",1L,List.of(Map.of("cardId",target,"targetPlayerId",target,"effectPayload",payload))));return id[0];}
    long itemHead(){scope(()->rewards.itemChoice(game,first,1,"BOUNDARY_TEST",null));return n(rewards.head(game),"id");}
    void scope(Runnable work){new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(tx->{try(var s=GameOperationEventScope.open(game,UUID.randomUUID().toString(),"TEST","SYSTEM",null)){work.run();events.flush(s);}});}
    long accept(String code){long q=n(store.one("SELECT id FROM quest_config WHERE quest_code=?",code),"id");new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(tx->{try(var scope=com.ariaplume.es.history.service.GameOperationEventScope.open(game,UUID.randomUUID().toString(),"ISOLATED_OFFER","SYSTEM",null)){EngineTestDatabase.offerFixture(store,decks,game,q);events.flush(scope);}});games.submitAction(game,request("ACCEPT_QUEST",Map.of("questId",q)),"first");return q;}
    GameActionRequest request(String action,Map<String,Object> payload){var r=new GameActionRequest();r.setPlayerId(first);r.setStateVersion(version());r.setRequestId(UUID.randomUUID().toString());r.setActionType(action);r.setPayload(payload);return r;}
    Map<String,Object> open(long player,String token){var r=new PlayerConnectionRequest();r.setClientInstanceId(UUID.randomUUID().toString());return receipt(games.updatePlayerConnection(game,player,true,r,token));}
    Map<String,Object> beat(long player,Map<String,Object> c,String token){return receipt(games.updatePlayerConnection(game,player,true,identity(c),token));}
    void close(long player,Map<String,Object> c,String token){games.updatePlayerConnection(game,player,false,identity(c),token);}
    PlayerConnectionRequest identity(Map<String,Object> c){var r=new PlayerConnectionRequest();r.setClientInstanceId((String)c.get("clientInstanceId"));r.setConnectionId((String)c.get("connectionId"));return r;}
    @SuppressWarnings("unchecked") Map<String,Object> receipt(com.ariaplume.es.game.vo.PlayerViewResponse response){return (Map<String,Object>)response.getEngineState().get("connection");}
    void advance(int seconds){now.updateAndGet(t->t.plusSeconds(seconds));}
    long version(){return n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version");}
    long countEvents(){return n(store.one("SELECT COUNT(*) AS c FROM game_event_log WHERE game_id=?",game),"c");}
    long eventCount(String type){return n(store.one("SELECT COUNT(*) AS c FROM game_event_log WHERE game_id=? AND event_type=?",game,type),"c");}
}
