package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.service.GameService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EngineCoreIntegrationTest {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.reward.RewardSettlementService rewardSettlement;

    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.resource.EngineInventory inventory;

    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.reward.ItemRewardService itemRewards;

    @TestConfiguration static class Database {
        @Bean @Primary DataSource engineDataSource() throws Exception{return EngineTestDatabase.create();}
    }
    @Autowired EngineInitializer initializer;
    @Autowired EngineStore store;
    @Autowired GameService games;
    @Autowired EngineQueries queries;
    @Autowired com.ariaplume.es.game.engine.pending.PendingService rewards;
    @Autowired com.ariaplume.es.game.engine.resource.EngineDecks decks;
    @Autowired com.ariaplume.es.game.engine.quest.EngineQuests quests;
    @Autowired com.ariaplume.es.quest.event.QuestRewardItemEventService events;
    @Autowired com.ariaplume.es.game.engine.turn.EnginePhases phases;
    @Autowired com.ariaplume.es.game.engine.turn.EngineMaintenance maintenance;
    @Autowired com.ariaplume.es.game.engine.turn.EngineSettlement settlement;
    @Autowired com.ariaplume.es.game.engine.attribute.EngineAttributes attributes;
    @Autowired com.ariaplume.es.game.engine.EngineFacts facts;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactions;
    @Autowired com.ariaplume.es.rule.check.PendingCheckService checkService;
    @Autowired com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper pending;
    @MockitoBean CurrentUserProvider users;
    long game,first,second;
    @BeforeEach void start() {
        long u=store.insert("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,?,?)","e"+UUID.randomUUID(),"unused","玩家甲");
        long v=store.insert("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,?,?)","e"+UUID.randomUUID(),"unused","玩家乙");
        long room=store.insert("INSERT INTO room(room_name,owner_user_id,status,character_selection_deadline) VALUES('隔离验收',?,'CHARACTER_SELECTING',?)",u,java.time.LocalDateTime.now().minusSeconds(1));
        store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,1,'OWNER','READY',105)",room,u);
        store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,2,'MEMBER','READY',109)",room,v);
        game=initializer.expiredRoom(room);first=n(store.state(game),"current_player_id");second=n(store.one("SELECT id FROM game_player WHERE game_id=? AND id<>?",game,first),"id");
        when(users.getCurrentUserId("first")).thenReturn(n(store.player(game,first),"user_id"));
        when(users.getCurrentUserId("second")).thenReturn(n(store.player(game,second),"user_id"));
    }
    @Test void startsThroughFourPhasesAndQueriesAreReadOnly() {
        assertEquals("MIDDLE",s(store.state(game),"phase"));assertEquals(1,n(store.clock(game,first),"personal_turn_no"));
        long before=n(store.one("SELECT COUNT(*) AS c FROM game_event_log WHERE game_id=?",game),"c");
        var view=games.getPlayerView(game,"first");games.getQuestOffers(game,first,"first");games.getPlayerQuests(game,first,"first");games.getPlayerInventory(game,first,"first");
        assertEquals(2,view.getPlayers().size());assertEquals(before,n(store.one("SELECT COUNT(*) AS c FROM game_event_log WHERE game_id=?",game),"c"));
        assertEquals(3,store.rows("SELECT id FROM shop_shelf WHERE game_id=?",game).size());
        assertEquals(6,store.rows("SELECT id FROM game_partner_card WHERE game_id=?",game).size());
    }
    @Test void copyIsolationMissingSnapshotAndAdmission() {
        var c=store.config(game,ResourceKind.CHARACTER,105);int original=(int)n(c,"attr_magic");
        store.jdbc().update("UPDATE character_config SET attr_magic=99 WHERE id=105");
        try{assertEquals(original,n(store.config(game,ResourceKind.CHARACTER,105),"attr_magic"));}
        finally{store.jdbc().update("UPDATE character_config SET attr_magic=? WHERE id=105",original);}
        assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->store.admitted(game,ResourceKind.CHARACTER,101));
        store.jdbc().update("DELETE FROM game_copy_edge WHERE game_id=?",game);
        assertEquals(90000101,n(store.config(game,ResourceKind.EDGE,90000101),"id"));
        assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->store.config(game,ResourceKind.EDGE,Long.MAX_VALUE));
    }
    @Test void requestReplayPrecedesChangedVersionAndConflictingBodyRejected() {
        var req=request("END_TURN",Map.of());var original=games.submitAction(game,req,"first");
        long events=n(store.one("SELECT COUNT(*) AS c FROM game_event_log WHERE game_id=?",game),"c");
        var replay=games.submitAction(game,req,"first");assertEquals(json(original),json(replay));assertEquals(events,n(store.one("SELECT COUNT(*) AS c FROM game_event_log WHERE game_id=?",game),"c"));
        req.setStateVersion(req.getStateVersion()+1);assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->games.submitAction(game,req,"first"));
    }
    @Test void concurrentRetryOnlyMovesAndSpendsOnce() throws Exception {
        int speed=(int)n(store.player(game,first),"current_speed_points");var r=request("MOVE_ONE_STEP",Map.of("targetCellId",90000102L));
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var a=pool.submit(()->games.submitAction(game,r,"first"));var b=pool.submit(()->games.submitAction(game,r,"first"));
            assertEquals(json(a.get(15,java.util.concurrent.TimeUnit.SECONDS)),json(b.get(15,java.util.concurrent.TimeUnit.SECONDS)));
        }finally{pool.shutdownNow();}
        assertEquals(speed-1,n(store.player(game,first),"current_speed_points"));
        assertEquals(1,n(store.one("SELECT COUNT(*) AS c FROM game_event_log WHERE game_id=? AND operation_id=? AND event_type='ARRIVE_CELL'",game,r.getRequestId()),"c"));
    }
    @Test void laterEventFailureRollsBackMoveVersionAndLedger() {
        long version=n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version");int speed=(int)n(store.player(game,first),"current_speed_points");
        var r=request("MOVE_ONE_STEP",Map.of("targetCellId",90000102L));String constraint="v2_fail_"+game;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK (game_id<>"+game+" OR action_type='INITIALIZE' OR event_type<>'ARRIVE_CELL')");
        try{assertThrows(RuntimeException.class,()->games.submitAction(game,r,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(90000101,n(store.player(game,first),"current_cell_id"));assertEquals(speed,n(store.player(game,first),"current_speed_points"));
        assertEquals(version,n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version"));
        assertTrue(store.rows("SELECT id FROM game_request_dedup WHERE game_id=? AND request_id=?",game,r.getRequestId()).isEmpty());
        assertTrue(store.rows("SELECT id FROM game_event_log WHERE game_id=? AND operation_id=?",game,r.getRequestId()).isEmpty());
    }
    @Test void rewardHeadPrivateBlockedAndSingleCardMustBeConfirmed() {
        inScope(()->rewardSettlement.itemChoice(game,first,1,"TEST",null));var head=rewards.head(game);assertNotNull(head);
        assertTrue(((List<?>)queries.rewardView(game,second).get("candidates")).isEmpty());
        assertThrows(RuntimeException.class,()->games.submitAction(game,request("END_TURN",Map.of()),"first"));
        assertThrows(RuntimeException.class,()->games.submitAction(game,request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id")+1,"abandon",true)),"first"));
        assertEquals(0,inventory.itemCount(game,first));long card=n(objects(head.get("candidates_json")).get(0),"cardId");
        games.submitAction(game,request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",card)),"first");assertEquals(1,inventory.itemCount(game,first));assertNull(rewards.head(game));
    }
    @Test void claimAbandonAndOfflineFallbackRaceOnlyResolvesHeadOnce() throws Exception {
        inScope(()->rewardSettlement.itemChoice(game,first,1,"RACE_TEST",null));
        var head=rewards.head(game);long reward=n(head,"id"),card=n(objects(head.get("candidates_json")).get(0),"cardId");
        var claim=request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",reward,"cardId",card));
        var abandon=request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",reward,"abandon",true));
        store.jdbc().update("UPDATE game_player SET is_connected=0,disconnected_at=? WHERE id=?",java.time.LocalDateTime.now().minusSeconds(11),first);
        var ready=new java.util.concurrent.CountDownLatch(3);var go=new java.util.concurrent.CountDownLatch(1);
        var pool=java.util.concurrent.Executors.newFixedThreadPool(3);
        try {
            var futures=new ArrayList<java.util.concurrent.Future<?>>();
            for(var request:List.of(claim,abandon))futures.add(pool.submit(()->{
                ready.countDown();go.await();
                try{games.submitAction(game,request,"first");}
                catch(com.ariaplume.es.common.exception.BusinessException conflict){
                    assertTrue(Set.of(com.ariaplume.es.common.enums.ErrorCode.GAME_STATE_VERSION_EXPIRED,
                            com.ariaplume.es.common.enums.ErrorCode.GAME_REWARD_NOT_HEAD,
                            com.ariaplume.es.common.enums.ErrorCode.GAME_PHASE_BLOCKED).contains(conflict.getErrorCode()));
                }
                return null;
            }));
            futures.add(pool.submit(()->{ready.countDown();go.await();maintenance.advance(game);return null;}));
            assertTrue(ready.await(5,java.util.concurrent.TimeUnit.SECONDS));go.countDown();
            for(var future:futures)future.get(20,java.util.concurrent.TimeUnit.SECONDS);
        }finally{go.countDown();pool.shutdownNow();}
        var settled=store.one("SELECT status FROM game_pending_reward WHERE id=?",reward);
        boolean claimed="CLAIMED".equals(s(settled,"status"));assertTrue(claimed || "ABANDONED".equals(s(settled,"status")));
        assertEquals(claimed?1:0,inventory.itemCount(game,first));
        assertEquals(claimed?"HAND":"DECK",s(store.one("SELECT card_status FROM game_item_card WHERE id=?",card),"card_status"));
        assertEquals(1,n(store.one("SELECT COUNT(*) AS c FROM game_event_log WHERE game_id=? AND target_type='REWARD' AND target_id=? AND event_type IN('REWARD_CLAIMED','REWARD_ABANDONED')",game,reward),"c"));
        assertNull(rewards.head(game));
    }
    @Test void capacityBlockedRetainsHeadAndAbandonDoesNotClearNextReward() {
        int capacity=inventory.capacity(game,first);
        for(int i=0;i<capacity;i++)store.insert("INSERT INTO player_item(game_id,player_id,item_id,location) VALUES(?,?,1013,'HAND')",game,first);
        inScope(()->{rewardSettlement.itemChoice(game,first,1,"TEST",null);rewardSettlement.itemChoice(game,first,1,"TEST",null);});
        var head=rewards.head(game);assertNotNull(queries.rewardView(game,first).get("unavailableReason"));
        long card=n(objects(head.get("candidates_json")).get(0),"cardId");
        assertThrows(RuntimeException.class,()->games.submitAction(game,request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",card)),"first"));
        assertEquals(n(head,"id"),n(rewards.head(game),"id"));
        games.submitAction(game,request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"abandon",true)),"first");assertNotNull(rewards.head(game));assertNotEquals(n(head,"id"),n(rewards.head(game),"id"));
    }
    @Test void ordinaryVictoryWaitsUntilEndAndDanQingOnlyComparisonIsAdjusted() {
        store.jdbc().update("UPDATE game_player SET prestige=20 WHERE id=?",first);
        games.submitAction(game,request("MOVE_ONE_STEP",Map.of("targetCellId",90000102L)),"first");
        assertEquals("RUNNING",s(store.one("SELECT status FROM game_session WHERE id=?",game),"status"));
        games.submitAction(game,request("END_TURN",Map.of()),"first");
        assertEquals("FINISHED",s(store.one("SELECT status FROM game_session WHERE id=?",game),"status"));assertNotNull(queries.view(game,first).getEngineState().get("finalResult"));
        store.jdbc().update("UPDATE game_player SET initial_character_id=110,prestige=21 WHERE id=?",second);
        assertEquals(19,n(settlement.ranking(game).stream().filter(p->n(p,"playerId")==second).findFirst().orElseThrow(),"comparisonScore"));assertEquals(21,n(store.player(game,second),"prestige"));
    }
    @Test void extraTurnsRefreshAndIncrementOnlyPersonalTurn() {
        store.jdbc().update("UPDATE game_player SET initial_character_id=109 WHERE id=?",first);
        games.submitAction(game,request("USE_CHARACTER_SKILL",Map.of()),"first");games.submitAction(game,request("END_TURN",Map.of()),"first");
        assertEquals(first,n(store.state(game),"current_player_id"));assertEquals(2,n(store.clock(game,first),"personal_turn_no"));assertEquals(1,n(store.state(game),"is_extra"));
        assertEquals(1,n(store.one("SELECT current_round FROM game_session WHERE id=?",game),"current_round"));
        games.submitAction(game,request("END_TURN",Map.of()),"first");assertEquals(second,n(store.state(game),"current_player_id"));assertEquals(0,n(store.state(game),"is_extra"));
    }
    @Test void allOfflineFinishesStartedTurnThenPausesAndReconnectResumes() {
        store.jdbc().update("UPDATE game_player SET is_connected=0,disconnected_at=? WHERE game_id=?",java.time.LocalDateTime.now().minusSeconds(11),game);
        maintenance.advance(game);assertEquals("END",s(store.state(game),"phase"));assertEquals("ALL_OFFLINE",s(store.state(game),"paused_reason"));
        long turn=n(store.clock(game,first),"personal_turn_no");maintenance.advance(game);assertEquals(turn,n(store.clock(game,first),"personal_turn_no"));
        var connection=new com.ariaplume.es.game.dto.PlayerConnectionRequest();connection.setClientInstanceId(UUID.randomUUID().toString());
        games.updatePlayerConnection(game,second,true,connection,"second");maintenance.advance(game);assertNull(s(store.state(game),"paused_reason"));assertEquals(second,n(store.state(game),"current_player_id"));
    }
    @Test void skipStillRunsStartEndAndDurationExpiresAfterOwnSecondEnd() {
        store.jdbc().update("UPDATE game_player_runtime SET skip_turns=1 WHERE player_id=?",second);
        long own=n(store.clock(game,first),"personal_turn_no");
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,expires_personal_turn,status) VALUES(?,?,'TWO_TURNS','TEST_DURATION','PASSIVE',0,'{\"magic\":2}',?,?,'ACTIVE')",game,first,own,own+1);
        int boosted=attributes.calculate(game,first).highest().get("magic");games.submitAction(game,request("END_TURN",Map.of()),"first");
        assertEquals(first,n(store.state(game),"current_player_id"));assertEquals(1,n(store.clock(game,second),"personal_turn_no"));assertEquals(2,n(store.clock(game,first),"personal_turn_no"));assertEquals(boosted,attributes.calculate(game,first).highest().get("magic"));
        games.submitAction(game,request("END_TURN",Map.of()),"first");assertEquals(boosted-2,attributes.calculate(game,first).highest().get("magic"));
    }
    @Test void quest050ActualWorkAnd023SubmissionHaveFinalObjectivesAndUniqueReward() {
        offer("OFFICIAL_QUEST_050");long q=questId("OFFICIAL_QUEST_050");games.submitAction(game,request("ACCEPT_QUEST",Map.of("questId",q)),"first");
        store.jdbc().update("UPDATE game_player SET current_cell_id=90000104,current_social_points=20,initial_character_id=105 WHERE id=?",first);
        var r=request("WORK",Map.of("attributeType","MAGIC"));var prepared=games.submitAction(game,r,"first");
        assertNotNull(prepared.getPendingCheck());assertTrue(prepared.getQuestUpdates().isEmpty());
        var roll=new com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest();roll.setDice(6);roll.setAuthorizationRound(0);roll.setStateVersion(prepared.getNewStateVersion());roll.setRequestId(UUID.randomUUID().toString());
        var response=checkService.submitRoll(game,prepared.getPendingCheck().getCheckId(),roll,"first");
        assertEquals("READY_TO_SUBMIT",response.getQuestUpdates().get(0).getStatus());assertTrue(response.getQuestUpdates().get(0).getObjectives().get(0).completed());claim(q);
        int prestige=(int)n(store.player(game,first),"prestige");games.submitAction(game,r,"first");assertEquals(prestige,n(store.player(game,first),"prestige"));
        store.jdbc().update("UPDATE game_player SET current_cell_id=90000101,current_social_points=20 WHERE id=?",first);offer("OFFICIAL_QUEST_023");long foodQuest=questId("OFFICIAL_QUEST_023");
        games.submitAction(game,request("ACCEPT_QUEST",Map.of("questId",foodQuest)),"first");
        long food=store.insert("INSERT INTO player_item(game_id,player_id,item_id,location) VALUES(?,?,1003,'HAND')",game,first);
        assertThrows(RuntimeException.class,()->games.submitAction(game,request("SUBMIT_QUEST_ITEM",Map.of("questId",foodQuest,"playerItemId",food)),"first"));assertEquals("HAND",s(store.one("SELECT location FROM player_item WHERE id=?",food),"location"));
        store.jdbc().update("UPDATE game_player SET current_cell_id=90000105 WHERE id=?",first);
        var submitted=games.submitAction(game,request("SUBMIT_QUEST_ITEM",Map.of("questId",foodQuest,"playerItemId",food)),"first");assertEquals("READY_TO_SUBMIT",submitted.getQuestUpdates().get(0).getStatus());claim(foodQuest);
        assertEquals("DISCARD",s(store.one("SELECT location FROM player_item WHERE id=?",food),"location"));
    }
    @Test void pendingRollRestoreAndCrossCheckIdConflictAndNoDoubleSettlement() {
        offer("OFFICIAL_QUEST_013");long q=questId("OFFICIAL_QUEST_013");games.submitAction(game,request("ACCEPT_QUEST",Map.of("questId",q)),"first");
        store.jdbc().update("UPDATE game_player SET current_cell_id=90000107,current_social_points=20 WHERE id=?",first);
        var check=games.submitAction(game,request("QUEST_SOCIAL_CHECK",Map.of("questId",q,"attributeType","SOCIAL")),"first").getPendingCheck();assertNotNull(checkService.getPendingCheck(game,"first"));
        var r=new com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest();r.setRequestId(UUID.randomUUID().toString());r.setStateVersion(check.getStateVersion());r.setDice(6);r.setAuthorizationRound(0);
        var completed=checkService.submitRoll(game,check.getCheckId(),r,"first");assertEquals("COMPLETED",completed.getPendingCheck().getStatus());assertEquals(json(completed),json(checkService.submitRoll(game,check.getCheckId(),r,"first")));
        r.setRequestId(UUID.randomUUID().toString());assertThrows(RuntimeException.class,()->checkService.submitRoll(game,check.getCheckId(),r,"first"));
    }
    @Test void specialVictoryStopsLaterIndependentEffect() {
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'SPECIAL_TEST','WIN','END',1,'{\"specialWin\":true}',1,'ACTIVE')",game,first);
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'LATER','LATER','END',2,'{\"resource\":\"COINS\",\"amount\":99}',1,'ACTIVE')",game,first);
        int coins=(int)n(store.player(game,first),"coins");games.submitAction(game,request("END_TURN",Map.of()),"first");assertEquals(coins,n(store.player(game,first),"coins"));assertEquals("SPECIAL",s(store.one("SELECT result_kind FROM game_final_result WHERE game_id=?",game),"result_kind"));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"CORE_1","CORE_2_QUEST_052","CORE_3_ITEM_1017","CORE_4_ACTIVE_DICE_SWEETIE","CORE_5_QUESTS_038_042","CORE_6_QUEST_049","CORE_7_QUEST_014","CORE_8_DECK_LIFECYCLE","UNKNOWN"})
    void unsupportedStoredBatchIsRejectedWithoutRewritingManifestOrData(String batch) {
        var manifest=new LinkedHashMap<String,Object>(EngineAdmission.manifest());manifest.put("batchId",batch);
        store.jdbc().update("UPDATE game_engine_state SET batch_id=?,admission_json=? WHERE game_id=?",batch,json(manifest),game);
        String before=json(store.rows("SELECT * FROM game_engine_state WHERE game_id=?",game));long actions=store.rows("SELECT id FROM game_action_log WHERE game_id=?",game).size();
        assertEquals(com.ariaplume.es.common.enums.ErrorCode.GAME_ENGINE_INCOMPATIBLE,assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->games.getPlayerView(game,"first")).getErrorCode());
        assertEquals(com.ariaplume.es.common.enums.ErrorCode.GAME_ENGINE_INCOMPATIBLE,assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->games.submitAction(game,request("END_TURN",Map.of()),"first")).getErrorCode());
        assertEquals(before,json(store.rows("SELECT * FROM game_engine_state WHERE game_id=?",game)));assertEquals(actions,store.rows("SELECT id FROM game_action_log WHERE game_id=?",game).size());
        store.jdbc().update("UPDATE game_engine_state SET init_complete=0 WHERE game_id=?",game);
        assertEquals(com.ariaplume.es.common.enums.ErrorCode.GAME_ENGINE_INCOMPATIBLE,assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->store.state(game)).getErrorCode());
    }
    @Test void oldRuntimeEntryAndUnadmittedActionAreRejected() {
        assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->games.submitAction(game,request("INVESTIGATE",Map.of()),"first"));
        long oldGame=store.insert("INSERT INTO game_session(map_config_id,status,current_round,current_turn_user_id,current_turn_seq,state_version) VALUES(1,'RUNNING',1,?,1,1)",n(store.player(game,first),"user_id"));
        store.insert("INSERT INTO game_player(game_id,user_id,initial_character_id,turn_order,current_cell_id) VALUES(?,?,105,1,1)",oldGame,n(store.player(game,first),"user_id"));
        var error=assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->games.getPlayerView(oldGame,"first"));assertEquals(com.ariaplume.es.common.enums.ErrorCode.GAME_ENGINE_INCOMPATIBLE,error.getErrorCode());
    }
    @Test void cancelOldDamageSynchronizesOnlyValidPendingAndRollStillWorks() {
        var normal=prepareCheck();var bad=pending.selectById(normal.getCheckId());bad.setId(null);bad.setPlayerId(second);bad.setUserId(n(store.player(game,second),"user_id"));bad.setAttributeValue(null);bad.setStateVersion(1L);pending.insert(bad);
        var originalExpiry=pending.selectById(normal.getCheckId()).getExpiresAt();long version=normal.getStateVersion();checkService.cancelDamagedCheck(bad.getId());
        var synced=checkService.getPendingCheck(game,"first");assertEquals(version+1,synced.getStateVersion());assertEquals("WAITING_ROLL",synced.getStatus());
        assertEquals(originalExpiry,synced.getExpiresAt());assertEquals(normal.getAttributeValue(),synced.getAttributeValue());
        checkService.cancelDamagedCheck(bad.getId());assertEquals(version+1,checkService.getPendingCheck(game,"first").getStateVersion());
        var r=new com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest();r.setRequestId(UUID.randomUUID().toString());r.setStateVersion(synced.getStateVersion());r.setDice(6);r.setAuthorizationRound(0);
        assertEquals("COMPLETED",checkService.submitRoll(game,synced.getCheckId(),r,"first").getPendingCheck().getStatus());
    }
    @Test void pendingTimeoutUsesLatestExpiryAndRacingPlayerOnlySettlesOnce() throws Exception {
        var normal=prepareCheck();checkService.processExpiredCheck(normal.getCheckId());assertEquals("WAITING_ROLL",pending.selectById(normal.getCheckId()).getStatus());
        store.jdbc().update("UPDATE pending_game_check SET expires_at=? WHERE id=?",java.time.LocalDateTime.now().minusSeconds(1),normal.getCheckId());
        var r=new com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest();r.setRequestId(UUID.randomUUID().toString());r.setStateVersion(normal.getStateVersion());r.setDice(6);r.setAuthorizationRound(0);
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var a=pool.submit(()->{try{checkService.submitRoll(game,normal.getCheckId(),r,"first");}catch(com.ariaplume.es.common.exception.BusinessException expected){assertTrue(Set.of(com.ariaplume.es.common.enums.ErrorCode.GAME_STATE_VERSION_EXPIRED,com.ariaplume.es.common.enums.ErrorCode.CHECK_ALREADY_COMPLETED).contains(expected.getErrorCode()));}});
            var b=pool.submit(()->checkService.processExpiredCheck(normal.getCheckId()));a.get(15,java.util.concurrent.TimeUnit.SECONDS);b.get(15,java.util.concurrent.TimeUnit.SECONDS);
        }finally{pool.shutdownNow();}
        assertEquals("COMPLETED",pending.selectById(normal.getCheckId()).getStatus());assertEquals(1,n(store.one("SELECT COUNT(*) AS c FROM game_check_log WHERE game_id=? AND source_type='V2_QUEST'",game),"c"));
    }
    @Test void discardNeverReentersQuestDeckAndVoluntaryCostsOnlyOnePrestige() {
        offer("OFFICIAL_QUEST_050");long q=questId("OFFICIAL_QUEST_050");games.submitAction(game,request("ACCEPT_QUEST",Map.of("questId",q)),"first");
        assertThrows(RuntimeException.class,()->games.submitAction(game,request("ABANDON_QUEST",Map.of("questId",q)),"first"));
        store.jdbc().update("UPDATE game_player SET prestige=3 WHERE id=?",first);games.submitAction(game,request("ABANDON_QUEST",Map.of("questId",q)),"first");assertEquals(2,n(store.player(game,first),"prestige"));
        inScope(()->decks.replenishQuests(game));assertEquals("DISCARD",s(store.one("SELECT status FROM game_quest_deck WHERE game_id=? AND quest_id=?",game,q),"status"));
        assertTrue(store.rows("SELECT id FROM player_quest_offer WHERE game_id=? AND quest_id=?",game,q).isEmpty());
    }
    @Test void eventHistoricalLocationAndAcceptedAfterFactProtection() {
        offer("OFFICIAL_QUEST_050");long q=questId("OFFICIAL_QUEST_050");
        inScope(()->{store.jdbc().update("UPDATE game_player SET current_cell_id=90000104 WHERE id=?",first);facts.event(game,first,"WORK_RESOLVED","WORK",1L,"WORK",1L,"SUCCESS",null,null,Map.of());store.jdbc().update("UPDATE game_player SET current_cell_id=90000101 WHERE id=?",first);quests.accept(game,first,q);});
        assertEquals(0,n(store.one("SELECT progress FROM player_quest WHERE game_id=? AND quest_id=?",game,q),"progress"));
        inScope(()->{store.jdbc().update("UPDATE game_player SET current_cell_id=90000104 WHERE id=?",first);facts.event(game,first,"WORK_RESOLVED","WORK",1L,"WORK",1L,"SUCCESS",null,null,Map.of());store.jdbc().update("UPDATE game_player SET current_cell_id=90000101 WHERE id=?",first);});
        assertEquals("READY_TO_SUBMIT",s(store.one("SELECT status FROM player_quest WHERE game_id=? AND quest_id=?",game,q),"status"));claim(q);
    }
    @Test void questTimerExcludesAcceptingPersonalTurnAndSystemTerminationIsFree() {
        offer("OFFICIAL_QUEST_050");long q=questId("OFFICIAL_QUEST_050");games.submitAction(game,request("ACCEPT_QUEST",Map.of("questId",q)),"first");
        long instance=n(store.one("SELECT id FROM player_quest WHERE game_id=? AND quest_id=?",game,q),"id");
        store.jdbc().update("UPDATE game_quest_runtime SET remaining_turns=1,accepted_phase='START' WHERE player_quest_id=?",instance);
        inScope(()->quests.onPersonalTurnStart(game,first));assertEquals(1,n(store.one("SELECT remaining_turns FROM game_quest_runtime WHERE player_quest_id=?",instance),"remaining_turns"));
        store.jdbc().update("UPDATE game_player_runtime SET personal_turn_no=personal_turn_no+1 WHERE player_id=?",first);inScope(()->quests.onPersonalTurnStart(game,first));
        assertEquals("FAILED",s(store.one("SELECT status FROM player_quest WHERE id=?",instance),"status"));assertEquals(0,n(store.player(game,first),"prestige"));
    }
    @Test void templateCopyFailureRollsBackInitializationAndConcurrentInitializationIsUnique() throws Exception {
        long room=newRoom();long max=n(store.one("SELECT MAX(id) AS c FROM game_session"),"c");String constraint="v2_init_"+room;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<="+max+" OR action_type<>'INITIALIZE')");
        try{assertThrows(RuntimeException.class,()->initializer.expiredRoom(room));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(max,n(store.one("SELECT MAX(id) AS c FROM game_session"),"c"));assertEquals("CHARACTER_SELECTING",s(store.one("SELECT status FROM room WHERE id=?",room),"status"));
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try{var a=pool.submit(()->initializer.expiredRoom(room));var b=pool.submit(()->initializer.expiredRoom(room));Long one=a.get(20,java.util.concurrent.TimeUnit.SECONDS),two=b.get(20,java.util.concurrent.TimeUnit.SECONDS);assertTrue((one==null) != (two==null));long other=one==null?two:one;
            assertEquals(0,store.rows("SELECT id FROM game_copy_cell WHERE game_id=?",other).size());assertNotEquals(game,other);assertEquals(2,store.rows("SELECT id FROM game_player WHERE game_id=?",other).size());
        }finally{pool.shutdownNow();}
    }
    @Test void optionalEffectPersistsQueueAndOfflineFallbackDeclinesIt() {
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'OPTIONAL_TEST','OPTIONAL_TEST','END',1,'{\"category\":\"OPTIONAL\",\"resource\":\"COINS\",\"amount\":7}',1,'ACTIVE')",game,first);
        games.submitAction(game,request("END_TURN",Map.of()),"first");var head=rewards.head(game);assertNotNull(head);assertEquals("END",s(store.state(game),"phase"));
        int coins=(int)n(store.player(game,first),"coins");store.jdbc().update("UPDATE game_player SET is_connected=0,disconnected_at=? WHERE id=?",java.time.LocalDateTime.now().minusSeconds(11),first);
        maintenance.advance(game);assertEquals(coins,n(store.player(game,first),"coins"));assertEquals("ABANDONED",s(store.one("SELECT status FROM game_pending_reward WHERE id=?",n(head,"id")),"status"));assertEquals(second,n(store.state(game),"current_player_id"));
    }
    @Test void organizingAppendsRewardToTailAndChoiceFailureIsAtomic() {
        long old=store.insert("INSERT INTO player_item(game_id,player_id,item_id,location) VALUES(?,?,1013,'HAND')",game,first);
        inScope(()->{rewardSettlement.itemChoice(game,first,1,"HEAD",null);rewardSettlement.itemChoice(game,first,1,"SECOND",null);});
        long head=n(rewards.head(game),"id");
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'SORT_REWARD','SORT_REWARD','EVENT',1,'{\"onEvent\":\"ITEM_DISCARDED\",\"drawItems\":1}',1,'ACTIVE')",game,first);
        games.submitAction(game,request("DISCARD_ITEM",Map.of("playerItemId",old)),"first");
        var queue=store.rows("SELECT * FROM game_pending_reward WHERE game_id=? AND status='PENDING' ORDER BY queue_seq",game);assertEquals(3,queue.size());assertEquals("HEAD",s(queue.get(0),"source_type"));assertEquals("SECOND",s(queue.get(1),"source_type"));assertEquals("SORT_REWARD",s(queue.get(2),"source_type"));assertEquals(head,n(rewards.head(game),"id"));
        var r=request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",head,"cardId",n(objects(queue.get(0).get("candidates_json")).get(0),"cardId")));String constraint="choice_fail_"+game;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+game+" OR event_type<>'REWARD_CLAIMED')");
        try{assertThrows(RuntimeException.class,()->games.submitAction(game,r,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(0,inventory.itemCount(game,first));assertEquals(head,n(rewards.head(game),"id"));assertTrue(store.rows("SELECT id FROM game_request_dedup WHERE game_id=? AND request_id=?",game,r.getRequestId()).isEmpty());
        games.submitAction(game,r,"first");assertEquals(1,inventory.itemCount(game,first));assertNotEquals(head,n(rewards.head(game),"id"));
    }
    @Test void cancellationFailureRollsBackAllVersionsChecksAndEvents() {
        var normal=prepareCheck();var bad=pending.selectById(normal.getCheckId());bad.setId(null);bad.setPlayerId(second);bad.setUserId(n(store.player(game,second),"user_id"));bad.setAttributeValue(null);bad.setStateVersion(1L);pending.insert(bad);
        String constraint="cancel_fail_"+game;store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+game+" OR event_type<>'CHECK_CANCELLED')");
        try{assertThrows(RuntimeException.class,()->checkService.cancelDamagedCheck(bad.getId()));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals("WAITING_ROLL",pending.selectById(bad.getId()).getStatus());assertEquals(normal.getStateVersion(),pending.selectById(normal.getCheckId()).getStateVersion());assertEquals(normal.getStateVersion().longValue(),n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version"));
    }
    @Test void frozenEndRewardDoesNotRereadChangedRewardAndWaitsForItsTurnEnd() {
        offer("OFFICIAL_QUEST_050");long q=questId("OFFICIAL_QUEST_050");var goal=quests.goal(game,q);goal.put("settlement_phase","END");store.jdbc().update("UPDATE game_copy_quest_objective SET config_json=? WHERE game_id=? AND source_id=?",json(goal),game,-q);
        games.submitAction(game,request("ACCEPT_QUEST",Map.of("questId",q)),"first");
        inScope(()->{store.jdbc().update("UPDATE game_player SET current_cell_id=90000104 WHERE id=?",first);facts.event(game,first,"WORK_RESOLVED","WORK",1L,"WORK",1L,"SUCCESS",null,null,Map.of());});
        assertEquals(0,n(store.player(game,first),"prestige"));assertEquals("READY_TO_SUBMIT",s(store.one("SELECT status FROM player_quest WHERE game_id=? AND quest_id=?",game,q),"status"));
        var config=store.config(game,ResourceKind.QUEST,q);config.put("reward_prestige",99);store.jdbc().update("UPDATE game_copy_quest SET config_json=? WHERE game_id=? AND source_id=?",json(config),game,q);
        games.submitAction(game,request("END_TURN",Map.of()),"first");assertEquals(0,n(store.player(game,first),"prestige"));var next=request("END_TURN",Map.of());next.setPlayerId(second);games.submitAction(game,next,"second");var response=claim(q);assertEquals(1,n(store.player(game,first),"prestige"));assertEquals("COMPLETED",response.getQuestUpdates().get(0).getStatus());
    }

    @Test void openingIsLastStartStepAndDoesNotRepeatOnNextOwnTurn() {
        long room=newRoom();store.jdbc().update("UPDATE room_member SET selected_character_id=108 WHERE room_id=? AND seat_no=1",room);long other=initializer.expiredRoom(room);
        if(rewards.head(other)==null)otherAction(other,"END_TURN",Map.of());
        var head=rewards.head(other);assertNotNull(head);assertEquals("OPENING_SKILL",s(head,"source_type"));assertEquals(3,objects(head.get("candidates_json")).size());
        long owner=n(head,"player_id");var executed=store.rows("SELECT effect_code FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=1 AND phase='START' ORDER BY id",other,owner);
        assertEquals("RESOURCE_REFRESH",s(executed.get(0),"effect_code"));assertEquals("OPENING_SKILL",s(executed.get(executed.size()-1),"effect_code"));
        otherAction(other,"RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"abandon",true));otherAction(other,"END_TURN",Map.of());otherAction(other,"END_TURN",Map.of());assertNull(rewards.head(other));assertEquals(1,n(store.clock(other,owner),"opening_processed"));
    }
    @Test void extraQualificationsAreConsumedOneByOneAndOrdinaryOnlyEffectNeverRunsInExtra() {
        store.insert("INSERT INTO game_extra_turn_qualification(game_id,player_id,source_code,source_key,priority,status) VALUES(?,?,'TEST','SECOND',20,'QUEUED')",game,first);
        store.insert("INSERT INTO game_extra_turn_qualification(game_id,player_id,source_code,source_key,priority,status) VALUES(?,?,'TEST','FIRST',10,'QUEUED')",game,first);
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'ETERNAL_NIGHT_TEST','NIGHT','START',1,'{\"category\":\"PARTNER\",\"ordinaryOnly\":true,\"resource\":\"COINS\",\"amount\":9}',1,'ACTIVE')",game,first);
        games.submitAction(game,request("END_TURN",Map.of()),"first");assertEquals(1,store.rows("SELECT id FROM game_extra_turn_qualification WHERE game_id=? AND status='QUEUED'",game).size());assertEquals("CONSUMED",s(store.one("SELECT status FROM game_extra_turn_qualification WHERE game_id=? AND source_key='FIRST'",game),"status"));
        games.submitAction(game,request("END_TURN",Map.of()),"first");assertEquals(first,n(store.state(game),"current_player_id"));assertEquals(3,n(store.clock(game,first),"personal_turn_no"));assertEquals(3,n(store.player(game,first),"coins"));
        games.submitAction(game,request("END_TURN",Map.of()),"first");assertEquals(second,n(store.state(game),"current_player_id"));
    }
    @Test void shopAndItemMutationsKeepActualIdentitiesResourcesAndReplay() {
        store.jdbc().update("UPDATE game_player SET current_cell_id=90000102,coins=30,current_social_points=20 WHERE id=?",first);
        // 通用装备/出售回归固定无出售附加效果的实卡；宝石、奖杯另有专项断言。
        inScope("INITIALIZE",()->EngineTestDatabase.shopFixture(store,game,List.of(1013L,1003L,1005L)));
        var shelfRow=store.one("SELECT * FROM shop_shelf WHERE game_id=? ORDER BY id LIMIT 1",game);long shelf=n(shelfRow,"id");
        store.insert("INSERT INTO player_item(game_id,player_id,item_id,item_card_id,location,source_tag) VALUES(?,?,?,?,'DISCARD','RECYCLING_HISTORY')",game,first,n(shelfRow,"item_id"),n(shelfRow,"item_card_id"));
        var buy=request("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf));var result=games.submitAction(game,buy,"first");assertNotNull(result.getShopBuy());assertEquals(1,inventory.itemCount(game,first));assertEquals(json(result),json(games.submitAction(game,buy,"first")));
        var acquired=store.one("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND location='HAND'",game,first);var c=store.config(game,ResourceKind.ITEM,n(acquired,"item_id"));
        int speed=(int)n(store.player(game,first),"current_speed_points"),social=(int)n(store.player(game,first),"current_social_points");
        var used=games.submitAction(game,request("PLAY_ITEM",Map.of("playerItemId",n(acquired,"id"))),"first");assertNotNull(used.getItemUse());assertEquals(speed,n(store.player(game,first),"current_speed_points"));assertEquals(social,n(store.player(game,first),"current_social_points"));
        if("EQUIPMENT".equals(s(c,"item_type"))){games.submitAction(game,request("UNEQUIP_ITEM",Map.of("playerItemId",n(acquired,"id"))),"first");var sold=games.submitAction(game,request("SHOP_SELL_ITEM",Map.of("playerItemId",n(acquired,"id"))),"first");assertNotNull(sold.getItemSell());}
        var refresh=request("SHOP_REFRESH",Map.of());long count=n(store.one("SELECT COUNT(*) AS c FROM game_event_log WHERE game_id=?",game),"c");var refreshed=games.submitAction(game,refresh,"first");assertNotNull(refreshed.getShopRefresh());assertTrue(n(store.one("SELECT COUNT(*) AS c FROM game_event_log WHERE game_id=?",game),"c")>count);assertEquals(json(refreshed),json(games.submitAction(game,refresh,"first")));
    }
    @Test void forcedRoomFinishUsesNewSettlementAndPreservesHistory() {
        long room=n(store.one("SELECT id FROM room WHERE current_game_id=?",game),"id");long owner=n(store.one("SELECT owner_user_id FROM room WHERE id=?",room),"owner_user_id");String token=owner==n(store.player(game,first),"user_id")?"first":"second";
        roomService.finishRoomGame(room,token);assertEquals("ABORTED",s(store.one("SELECT result_kind FROM game_final_result WHERE game_id=?",game),"result_kind"));assertEquals("WAITING",s(store.one("SELECT status FROM room WHERE id=?",room),"status"));assertFalse(store.rows("SELECT id FROM game_event_log WHERE game_id=?",game).isEmpty());
    }
    @Test void quest021PreservesMarginCoinsFromAuthoritativeFinalValue() {
        offer("OFFICIAL_QUEST_021");long quest=questId("OFFICIAL_QUEST_021");games.submitAction(game,request("ACCEPT_QUEST",Map.of("questId",quest)),"first");
        games.submitAction(game,request("END_TURN",Map.of()),"first");var next=request("END_TURN",Map.of());next.setPlayerId(second);games.submitAction(game,next,"second");
        int full=attributes.resolveBestAttribute(game,first,n(store.player(game,first),"initial_character_id"),"SOCIAL");
        store.jdbc().update("UPDATE game_player SET current_cell_id=90000112,current_social_points=? WHERE id=?",full,first);
        var check=games.submitAction(game,request("QUEST_FULL_SOCIAL_CHECK",Map.of("questId",quest,"attributeType","MIND")),"first").getPendingCheck();
        var roll=new com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest();roll.setDice(6);roll.setAuthorizationRound(0);roll.setStateVersion(check.getStateVersion());roll.setRequestId(UUID.randomUUID().toString());
        var response=checkService.submitRoll(game,check.getCheckId(),roll,"first");int expected=Math.max(0,response.getCheckResult().getFinalValue()-7);
        assertEquals(3,n(store.player(game,first),"coins"));assertEquals(expected,response.getQuestUpdates().get(0).getSubmission().rewardPreview().coins());
        var submitted=claim(quest);assertEquals(3+expected,n(store.player(game,first),"coins"));assertEquals(expected,submitted.getQuestUpdates().get(0).getRewardCoins());assertEquals(2,n(store.player(game,first),"prestige"));
    }
    com.ariaplume.es.game.vo.GameActionResponse claim(long quest){long instance=n(store.one("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=? AND status IN('READY_TO_SUBMIT','READY_TO_SETTLE')",game,first,quest),"id");return games.submitAction(game,request("SUBMIT_QUEST",Map.of("playerQuestId",instance)),"first");}
    @Test void tieVictoryPersistsAllWinnersAndSharedRank() {
        store.jdbc().update("UPDATE game_player SET prestige=20 WHERE game_id=?",game);games.submitAction(game,request("END_TURN",Map.of()),"first");
        var result=store.one("SELECT * FROM game_final_result WHERE game_id=?",game);assertEquals(2,objects(result.get("ranking_json")).size());
        assertTrue(objects(result.get("ranking_json")).stream().allMatch(p->n(p,"rank")==1 && Boolean.TRUE.equals(p.get("winner"))));
    }
    @Test void playerRollAndOldDamageCancellationRaceNeverCancelNormalCheck() throws Exception {
        var normal=prepareCheck();var bad=pending.selectById(normal.getCheckId());bad.setId(null);bad.setPlayerId(second);bad.setUserId(n(store.player(game,second),"user_id"));bad.setAttributeValue(null);bad.setStateVersion(1L);pending.insert(bad);
        var r=new com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest();r.setRequestId(UUID.randomUUID().toString());r.setStateVersion(normal.getStateVersion());r.setDice(6);r.setAuthorizationRound(0);
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try{var a=pool.submit(()->{try{checkService.submitRoll(game,normal.getCheckId(),r,"first");}catch(com.ariaplume.es.common.exception.BusinessException expected){assertEquals(com.ariaplume.es.common.enums.ErrorCode.GAME_STATE_VERSION_EXPIRED,expected.getErrorCode());}});var b=pool.submit(()->checkService.cancelDamagedCheck(bad.getId()));a.get(15,java.util.concurrent.TimeUnit.SECONDS);b.get(15,java.util.concurrent.TimeUnit.SECONDS);}finally{pool.shutdownNow();}
        if("WAITING_ROLL".equals(pending.selectById(normal.getCheckId()).getStatus())){r.setRequestId(UUID.randomUUID().toString());r.setStateVersion(pending.selectById(normal.getCheckId()).getStateVersion());checkService.submitRoll(game,normal.getCheckId(),r,"first");}
        assertEquals("COMPLETED",pending.selectById(normal.getCheckId()).getStatus());assertEquals("CANCELLED",pending.selectById(bad.getId()).getStatus());assertEquals(1,n(store.one("SELECT COUNT(*) AS c FROM game_check_log WHERE game_id=? AND source_type='V2_QUEST'",game),"c"));
    }
    @Test void gameAdmissionSnapshotIsNotReplacedByPublicCurrentManifest() {
        var snapshot=object(store.state(game).get("admission_json"));var allowed=new ArrayList<>((Collection<?>)snapshot.get("actions"));allowed.remove("WORK");snapshot.put("actions",allowed);
        store.jdbc().update("UPDATE game_engine_state SET admission_json=? WHERE game_id=?",json(snapshot),game);
        assertTrue(EngineAdmission.ACTIONS.contains("WORK"));assertTrue(queries.actions(game,first).stream().noneMatch(a->"WORK".equals(a.getActionType())));
        var error=assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->games.submitAction(game,request("WORK",Map.of("attributeType","MAGIC")),"first"));assertEquals(com.ariaplume.es.common.enums.ErrorCode.GAME_RESOURCE_NOT_ADMITTED,error.getErrorCode());
        long other=initializer.expiredRoom(newRoom());assertTrue(((Collection<?>)object(store.state(other).get("admission_json")).get("actions")).contains("WORK"));
    }
    @Autowired com.ariaplume.es.room.service.RoomService roomService;
    void otherAction(long other,String action,Map<String,Object> payload){var state=store.state(other);long player=n(state,"current_player_id");String token=n(store.player(other,player),"user_id")==n(store.player(game,first),"user_id")?"first":"second";var req=new GameActionRequest();req.setPlayerId(player);req.setStateVersion(n(store.one("SELECT state_version FROM game_session WHERE id=?",other),"state_version"));req.setRequestId(UUID.randomUUID().toString());req.setActionType(action);req.setPayload(payload);games.submitAction(other,req,token);}
    long newRoom(){long u=n(store.player(game,first),"user_id"),v=n(store.player(game,second),"user_id");long room=store.insert("INSERT INTO room(room_name,owner_user_id,status,character_selection_deadline) VALUES('第二隔离局',?,'CHARACTER_SELECTING',?)",u,java.time.LocalDateTime.now().minusSeconds(1));store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,1,'OWNER','READY',105)",room,u);store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,2,'MEMBER','READY',109)",room,v);return room;}
    com.ariaplume.es.rule.check.vo.PendingCheckVO prepareCheck(){offer("OFFICIAL_QUEST_013");long q=questId("OFFICIAL_QUEST_013");games.submitAction(game,request("ACCEPT_QUEST",Map.of("questId",q)),"first");store.jdbc().update("UPDATE game_player SET current_cell_id=90000107,current_social_points=20 WHERE id=?",first);return games.submitAction(game,request("QUEST_SOCIAL_CHECK",Map.of("questId",q,"attributeType","SOCIAL")),"first").getPendingCheck();}
    void inScope(Runnable action){inScope("TEST",action);}
    void inScope(String code,Runnable action){new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(tx->{try(var scope=com.ariaplume.es.history.service.GameOperationEventScope.open(game,UUID.randomUUID().toString(),code,"SYSTEM",n(store.player(game,first),"user_id"))){action.run();events.flush(scope);}});}
    long questId(String code){return n(store.one("SELECT source_id FROM game_copy_quest WHERE game_id=? AND logical_code=?",game,code),"source_id");}
    void offer(String code){
        inScope(()->EngineTestDatabase.offerFixture(store,decks,game,questId(code)));
    }
    GameActionRequest request(String action,Map<String,Object> payload){var r=new GameActionRequest();r.setPlayerId(first);r.setStateVersion(n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version"));r.setRequestId(UUID.randomUUID().toString());r.setActionType(action);r.setPayload(payload);return r;}
}
