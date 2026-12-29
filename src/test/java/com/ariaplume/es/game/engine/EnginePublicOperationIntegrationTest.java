package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.publicoperation.*;
import com.ariaplume.es.rule.check.dto.*;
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
import static com.ariaplume.es.game.publicoperation.PublicOperationDTO.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EnginePublicOperationIntegrationTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource publicSource()throws Exception{return EngineTestDatabase.create();}}
    @Autowired AutowireCapableBeanFactory beans;@Autowired GamePublicOperations operations;@Autowired EngineQueries queries;
    @Autowired PublicOperationProjector projector;
    @MockitoBean CurrentUserProvider users;
    final EngineActiveDiceIntegrationTest f=new EngineActiveDiceIntegrationTest();
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();f.at("WEATHER_FACTORY",8);}
    PreviewRequest request(String id){return new PreviewRequest(id,"WORK",null,null,null,"MAGIC");}
    PreviewReceipt open(){return operations.open(f.game,request(UUID.randomUUID().toString()),"first");}
    long seq(){return operations.snapshot(f.game,"first").operationSeq();}
    Map<String,Object> flow(){return object(object(operations.snapshot(f.game,"first").view().get("flows")).get(Long.toString(f.first)));}
    com.ariaplume.es.rule.check.vo.PendingCheckVO prepare(){return f.act("WORK",Map.of("attributeType","MAGIC","diceProtocol","SERVER_DICE_V1")).getPendingCheck();}
    String businessFingerprint(){
        var data=new LinkedHashMap<String,Object>();data.put("version",f.version());data.put("player",f.store.player(f.game,f.first));
        for(String table:List.of("pending_game_check","game_runtime_effect","game_check_log","game_event_log","game_action_log","game_request_dedup","game_pending_reward","player_quest"))data.put(table,f.store.rows("SELECT * FROM "+table+" WHERE game_id=? ORDER BY id",f.game));
        return json(data);
    }
    void assertFreshPreview(){
        var current=flow();assertEquals("PREVIEW",current.get("phase"));assertNotNull(current.get("preview"));
        for(String key:List.of("checkId","check","currentRoll","result","rewardOutcomes"))assertFalse(current.containsKey(key),key);
        assertTrue(((List<?>)current.get("rewards")).isEmpty());
    }
    @Test void previewOpenCloseHaveNoBusinessEffectsAndStaleCloseCannotHideNewFlow(){
        var player=json(f.store.player(f.game,f.first));long v=f.version(),events=f.count("game_event_log");var one=open();var two=open();assertNotEquals(one.flowId(),two.flowId());
        var ignored=operations.close(f.game,new CloseRequest(UUID.randomUUID().toString(),one.flowId()),"first");assertFalse(ignored.changed());assertEquals(two.flowId(),flow().get("flowId"));assertEquals(true,flow().get("displayOpen"));
        operations.close(f.game,new CloseRequest(UUID.randomUUID().toString(),two.flowId()),"first");assertEquals(false,flow().get("displayOpen"));assertEquals(player,json(f.store.player(f.game,f.first)));assertEquals(v,f.version());assertEquals(events,f.count("game_event_log"));assertNull(f.checks.get(f.game,"first"));
    }
    @Test void openAndIgnoredCloseReplayExactReceiptAndConflictIsRejected(){
        var req=request(UUID.randomUUID().toString());var one=operations.open(f.game,req,"first");open();long before=seq();assertEquals(json(one),json(operations.open(f.game,req,"first")));assertEquals(before,seq());
        assertEquals(ErrorCode.REQUEST_ID_CONFLICT,assertThrows(BusinessException.class,()->operations.open(f.game,new PreviewRequest(req.requestId(),"WORK",null,null,null,"MIND"),"first")).getErrorCode());
        var close=new CloseRequest(UUID.randomUUID().toString(),one.flowId());var result=operations.close(f.game,close,"first");open();before=seq();assertEquals(json(result),json(operations.close(f.game,close,"first")));assertEquals(before,seq());
    }
    @Test void legacyActionWithoutOpenLinksFlowAndNetworkReplayDoesNotAppend(){
        var req=new com.ariaplume.es.game.dto.GameActionRequest();req.setPlayerId(f.first);req.setStateVersion(f.version());req.setActionType("WORK");req.setRequestId(UUID.randomUUID().toString());req.setPayload(Map.of("attributeType","MAGIC"));
        var action=f.games.submitAction(f.game,req,"first");long before=seq();assertEquals(json(action),json(f.games.submitAction(f.game,req,"first")));assertEquals(before,seq());assertNotNull(flow().get("flowId"));assertEquals(action.getPendingCheck().getCheckId(),n(flow(),"checkId"));
        var snap=action.getPlayerViewState().getEngineState().get("publicOperation");assertEquals(json(operations.marker(f.game)),json(snap));
    }
    @Test void pagesAndPlayerViewUseSamePersistedSnapshotAndNoReadsBroadcast(){
        for(int i=0;i<5;i++)open();long top=seq();var page=operations.page(f.game,null,2,"second");assertEquals(2,page.operations().size());assertTrue(page.hasMore());assertEquals(f.game+":2",page.nextCursor());assertFalse(json(page).contains("snapshot"));assertFalse(json(page).contains("viewAfter"));
        var latest=operations.snapshot(f.game,"second");assertEquals(json(operations.marker(f.game)),json(queries.view(f.game,f.second).getEngineState().get("publicOperation")));assertFalse(latest.view().containsKey("players"));f.checks.preview(f.game,"WORK",null,null,null,null,"first");f.checks.get(f.game,"first");queries.partners(f.game,f.first);assertEquals(top,seq());
    }
    @Test void cursorAndMembershipGuardsRejectWrongGameFutureAndExpiredCursor(){
        assertEquals(ErrorCode.PUBLIC_CURSOR_INVALID,assertThrows(BusinessException.class,()->operations.page(f.game,(f.game+1)+":0",2,"first")).getErrorCode());
        assertEquals(ErrorCode.PUBLIC_CURSOR_INVALID,assertThrows(BusinessException.class,()->operations.page(f.game,f.game+":9999",2,"first")).getErrorCode());
        for(int i=0;i<3;i++)open();f.store.jdbc().update("DELETE FROM game_public_operation WHERE game_id=? AND operation_seq=1",f.game);
        assertEquals(ErrorCode.PUBLIC_CURSOR_EXPIRED,assertThrows(BusinessException.class,()->operations.page(f.game,f.game+":0",2,"first")).getErrorCode());
        f.store.jdbc().update("UPDATE room_member SET left_at=NOW() WHERE user_id=?",n(f.store.player(f.game,f.second),"user_id"));assertEquals(ErrorCode.AUTH_PERMISSION_DENIED,assertThrows(BusinessException.class,()->operations.snapshot(f.game,"second")).getErrorCode());
    }
    @Test void concurrentOpenAllocatesContinuousCommitOrderEvenWithinSameTimestamp()throws Exception{
        long base=seq();var pool=Executors.newFixedThreadPool(4);
        try{var jobs=new ArrayList<Future<?>>();for(int i=0;i<12;i++)jobs.add(pool.submit(this::open));for(var job:jobs)job.get(40,TimeUnit.SECONDS);}finally{pool.shutdownNow();}
        var page=operations.page(f.game,f.game+":"+base,100,"first");assertEquals(12,page.operations().size());for(int i=0;i<12;i++)assertEquals(base+i+1,page.operations().get(i).operationSeq());
    }
    @Test void publicInsertFailureRollsBackOriginalCostCheckEventsVersionAndLedger(){
        long before=seq(),v=f.version(),social=n(f.store.player(f.game,f.first),"current_social_points"),events=f.count("game_event_log");String name="public_deny_"+f.game;
        f.store.jdbc().execute("ALTER TABLE game_public_operation ADD CONSTRAINT "+name+" CHECK(game_id<>"+f.game+" OR operation_type<>'CHECK_PREPARED')");
        try{assertThrows(RuntimeException.class,this::prepare);}finally{f.store.jdbc().execute("ALTER TABLE game_public_operation DROP CONSTRAINT "+name);}
        assertEquals(before,seq());assertEquals(v,f.version());assertEquals(social,n(f.store.player(f.game,f.first),"current_social_points"));assertEquals(events,f.count("game_event_log"));assertNull(f.checks.get(f.game,"first"));
    }
    @Test void flowStateWriteFailureRollsBackEventBusinessAndCounter(){
        long version=f.version(),social=n(f.store.player(f.game,f.first),"current_social_points"),events=f.count("game_event_log");String constraint="public_state_"+f.game;
        f.store.jdbc().execute("ALTER TABLE game_public_state ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+f.game+" OR operation_seq=0)");
        try{assertThrows(RuntimeException.class,this::prepare);}finally{f.store.jdbc().execute("ALTER TABLE game_public_state DROP CONSTRAINT "+constraint);}
        assertEquals(0,seq());assertEquals(version,f.version());assertEquals(social,n(f.store.player(f.game,f.first),"current_social_points"));assertEquals(events,f.count("game_event_log"));assertNull(f.checks.get(f.game,"first"));assertEquals(0,f.count("game_public_operation"));assertEquals(0,f.count("game_public_state"));
        assertNotNull(prepare());assertEquals(1,seq());
    }
    @Test void rollFailureIsPublicNormalResultAndPrivateFieldsNeverEscape(){
        var c=prepare();var result=f.checks.confirm(f.game,c.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),c.getStateVersion(),0),"first");
        var page=operations.page(f.game,null,100,"second");var terminal=page.operations().stream().filter(o->"CHECK_RESOLVED".equals(o.operationType())).findFirst().orElseThrow();
        assertEquals(result.getCheckResult().getSuccess(),object(terminal.payload().get("checkResult")).get("success"));String text=json(page);
        for(String forbidden:List.of("requestId","request_hash","dedup_key","password","accessToken","preparation_json","deck_position","pendingFixedDice","eligibleItems"))assertFalse(text.contains("\""+forbidden+"\""),forbidden);
    }
    @Test void rejectingActionOrOtherPlayersConfirmNeverPublishesSuccess(){
        long before=seq();assertThrows(BusinessException.class,()->f.act("WORK",Map.of("attributeType","ALIEN")));assertEquals(before,seq());var c=prepare();before=seq();assertThrows(BusinessException.class,()->f.checks.confirm(f.game,c.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),c.getStateVersion(),0),"second"));assertEquals(before,seq());
    }
    @Test void reopeningPreparedCheckRestoresSavedPointAndRejectsLateCloseWithoutBusinessEffects(){
        var original=open();var check=prepare();var saved=json(f.pending.selectById(check.getCheckId()));var player=json(f.store.player(f.game,f.first));long version=f.version(),events=f.count("game_event_log");
        var request=request(UUID.randomUUID().toString());var resumed=operations.open(f.game,request,"first");assertNotEquals(original.flowId(),resumed.flowId());
        assertEquals(check.getCheckId(),n(flow(),"checkId"));assertEquals(json(check.getCurrentRoll().get("effectiveDice")),json(object(object(flow().get("check")).get("currentRoll")).get("effectiveDice")));
        assertFalse(operations.close(f.game,new CloseRequest(UUID.randomUUID().toString(),original.flowId()),"first").changed());assertEquals(true,flow().get("displayOpen"));
        long before=seq();assertEquals(json(resumed),json(operations.open(f.game,request,"first")));assertEquals(before,seq());
        assertEquals(saved,json(f.pending.selectById(check.getCheckId())));assertEquals(player,json(f.store.player(f.game,f.first)));assertEquals(version,f.version());assertEquals(events,f.count("game_event_log"));
    }
    @Test void reopeningAfterRerollDoesNotRestoreInvalidatedDiceOrExtendDeadline(){
        f.sweetie(true);var next=f.reroll(prepare());var saved=json(f.pending.selectById(next.getCheckId()));
        operations.open(f.game,request(UUID.randomUUID().toString()),"first");var check=object(flow().get("check"));assertEquals("WAITING_DRAW",check.get("diceState"));assertFalse(check.containsKey("currentRoll"));assertEquals(saved,json(f.pending.selectById(next.getCheckId())));
    }
    List<Operation> rerollEvents(){return operations.page(f.game,null,100,"second").operations().stream().filter(o->"REROLL_AUTHORIZED".equals(o.operationType())).toList();}
    @Test void rerollPublishesFrozenSkillForFreeAndPaidAndReplayDoesNotAppend(){
        f.sweetie(true);var check=prepare();
        var original=f.store.one("SELECT skill_text,effect_id FROM partner_skill WHERE partner_id=45 AND skill_type='NORMAL'");
        f.store.jdbc().update("UPDATE partner_skill SET skill_text='公共模板改名',effect_id='OTHER_EFFECT' WHERE partner_id=45 AND skill_type='NORMAL'");
        try{
            var request=f.rerollBody(check);var free=f.checks.reroll(f.game,check.getCheckId(),request,"first");long before=seq();
            assertEquals(json(free),json(f.checks.reroll(f.game,check.getCheckId(),request,"first")));assertEquals(before,seq());
            var drawn=f.checks.draw(f.game,check.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),free.getStateVersion(),free.getAuthorizationRound()),"first");
            var paidRequest=f.rerollBody(drawn);var paid=f.checks.reroll(f.game,check.getCheckId(),paidRequest,"first");before=seq();
            assertEquals(json(paid),json(f.checks.reroll(f.game,check.getCheckId(),paidRequest,"first")));assertEquals(before,seq());
            var events=rerollEvents();assertEquals(2,events.size());
            for(int i=0;i<2;i++){
                var payload=events.get(i).payload();assertEquals(i,n(payload,"socialSpent"));
                var skill=object(payload.get("skill"));assertEquals(Map.of("skill_effect_id",EngineAdmission.SWEETIE_REROLL,"skill_name","帮助"),PublicOperationProjector.pick(skill,"skill_effect_id","skill_name"));assertEquals("PARTNER",skill.get("sourceType"));assertEquals("SWEETIE_BELLE",object(skill.get("card")).get("partner_code"));
                var c=object(payload.get("check"));assertEquals(i+1,n(c,"authorization_round"));assertEquals("WAITING_DRAW",c.get("diceState"));assertFalse(c.containsKey("currentRoll"));
                assertFalse(json(payload).contains("source_effect_id"));assertFalse(json(payload).contains("skill_text"));
            }
        }finally{f.store.jdbc().update("UPDATE partner_skill SET skill_text=?,effect_id=? WHERE partner_id=45 AND skill_type='NORMAL'",original.get("skill_text"),original.get("effect_id"));}
    }
    @Test void deniedRerollDoesNotPublishAuthorizationOrChangeState(){
        var check=prepare();String before=businessFingerprint();long top=seq();assertThrows(BusinessException.class,()->f.reroll(check));assertEquals(top,seq());assertEquals(before,businessFingerprint());assertTrue(rerollEvents().isEmpty());
        f.sweetie(true);var free=f.reroll(check);var drawn=f.checks.draw(f.game,check.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),free.getStateVersion(),free.getAuthorizationRound()),"first");
        f.store.jdbc().update("UPDATE game_player SET current_social_points=0 WHERE id=?",f.first);before=businessFingerprint();top=seq();assertThrows(BusinessException.class,()->f.reroll(drawn));assertEquals(top,seq());assertEquals(before,businessFingerprint());assertEquals(1,rerollEvents().size());
    }
    @Test void publicRerollFailureRollsBackFreeAndPaidAndOriginalIdCanRetry(){
        f.sweetie(true);var check=prepare();
        for(int step=0;step<2;step++){
            var request=f.rerollBody(check);String before=businessFingerprint();long top=seq();String name="deny_reroll_public_"+f.game;
            f.store.jdbc().execute("ALTER TABLE game_public_operation ADD CONSTRAINT "+name+" CHECK(game_id<>"+f.game+" OR operation_seq<="+top+" OR operation_type<>'REROLL_AUTHORIZED')");
            try{var current=check;assertThrows(RuntimeException.class,()->f.checks.reroll(f.game,current.getCheckId(),request,"first"));}finally{f.store.jdbc().execute("ALTER TABLE game_public_operation DROP CONSTRAINT "+name);}
            assertEquals(top,seq());assertEquals(before,businessFingerprint());assertEquals(step,rerollEvents().size());
            var next=f.checks.reroll(f.game,check.getCheckId(),request,"first");assertEquals(step+1,rerollEvents().size());
            check=f.checks.draw(f.game,check.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),next.getStateVersion(),next.getAuthorizationRound()),"first");
        }
    }
    @Test void reopeningCannotChangeBusinessOrAttributeAndInvalidPreviewNeverBroadcastsRawInput(){
        prepare();long before=seq();
        assertEquals(ErrorCode.CHECK_ROLL_PENDING,assertThrows(BusinessException.class,()->operations.open(f.game,new PreviewRequest(UUID.randomUUID().toString(),"WORK",null,null,null,"MIND"),"first")).getErrorCode());
        assertEquals(ErrorCode.CHECK_ROLL_PENDING,assertThrows(BusinessException.class,()->operations.open(f.game,new PreviewRequest(UUID.randomUUID().toString(),"DRAW_PARTNER_OFFER",null,null,null,null),"first")).getErrorCode());
        assertEquals(ErrorCode.PARAM_INVALID,assertThrows(BusinessException.class,()->operations.open(f.game,new PreviewRequest(UUID.randomUUID().toString(),"WORK",null,null,null,"private-value"),"first")).getErrorCode());assertEquals(before,seq());
    }
    @Test void missingMiddleOperationExpiresCursorAndMissingTailIsExplicitSchemaError(){
        for(int i=0;i<3;i++)open();f.store.jdbc().update("DELETE FROM game_public_operation WHERE game_id=? AND operation_seq=2",f.game);
        assertEquals(ErrorCode.PUBLIC_CURSOR_EXPIRED,assertThrows(BusinessException.class,()->operations.page(f.game,f.game+":1",100,"first")).getErrorCode());assertEquals(3,operations.snapshot(f.game,"first").operationSeq());
        f.store.jdbc().update("DELETE FROM game_public_operation WHERE game_id=? AND operation_seq=3",f.game);assertEquals(ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED,assertThrows(BusinessException.class,()->operations.snapshot(f.game,"first")).getErrorCode());
    }
    @Test void rolledBackPreviewCannotBePolledAndReplayDoesNotAppend(){
        var req=request(UUID.randomUUID().toString());var observer=Executors.newSingleThreadExecutor();
        try{new org.springframework.transaction.support.TransactionTemplate(f.transactions).execute(status->{
            operations.open(f.game,req,"first");
            try{assertEquals(0,observer.submit(()->operations.snapshot(f.game,"second").operationSeq()).get(10,TimeUnit.SECONDS));}catch(Exception failure){throw new RuntimeException(failure);}
            status.setRollbackOnly();return null;
        });assertEquals(0,seq());var first=operations.open(f.game,req,"first");assertEquals(json(first),json(operations.open(f.game,req,"first")));assertEquals(1,seq());
        }finally{observer.shutdownNow();}
    }
    @Test void missedPollingIntervalsCanCatchUpWithoutSnapshotPerPage(){
        for(int i=0;i<9;i++)open();String cursor=f.game+":0";long expected=0;
        do{var page=operations.page(f.game,cursor,2,"second");for(var op:page.operations())assertEquals(++expected,op.operationSeq());cursor=page.nextCursor();if(!page.hasMore())break;}while(true);
        assertEquals(9,expected);assertEquals(operations.snapshot(f.game,"second").cursor(),cursor);
    }
    @Test void dedupCompletionFailureRollsBackPublicStateAndAllowsOriginalRequestRetry(){
        var req=new com.ariaplume.es.game.dto.GameActionRequest();req.setPlayerId(f.first);req.setStateVersion(f.version());req.setActionType("WORK");req.setRequestId(UUID.randomUUID().toString());req.setPayload(Map.of("attributeType","MAGIC","diceProtocol","SERVER_DICE_V1"));
        long version=f.version(),events=f.count("game_event_log"),dedup=f.count("game_request_dedup");var player=json(f.store.player(f.game,f.first));
        String name="public_dedup_"+f.game;f.store.jdbc().execute("ALTER TABLE game_request_dedup ADD CONSTRAINT "+name+" CHECK(game_id<>"+f.game+" OR status<>'COMPLETED')");
        try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,req,"first"));}finally{f.store.jdbc().execute("ALTER TABLE game_request_dedup DROP CONSTRAINT "+name);}
        assertEquals(0,seq());assertEquals(version,f.version());assertEquals(player,json(f.store.player(f.game,f.first)));assertEquals(events,f.count("game_event_log"));assertEquals(dedup,f.count("game_request_dedup"));assertNull(f.checks.get(f.game,"first"));
        var result=f.games.submitAction(f.game,req,"first");assertEquals(1,seq());assertEquals(json(result),json(f.games.submitAction(f.game,req,"first")));assertEquals(1,seq());
    }
    @Test void publicProjectionStripsNestedSecretsAndLegacyBatchRequestIdentity(){
        var projected=projector.result(Map.of("accessToken","private-root","playerViewState",Map.of("password","private-state"),"checkResult",Map.of("success",false,"accessToken","private-child"),"deckDraws",List.of(Map.of("drawBatchId","private-request:QUEST:7","deckType","ITEM","source","QUEST_REWARD","requestedCount",3,"actualCount",1,"shortage",true))));
        String text=json(projected);assertFalse(text.contains("private-"));assertFalse(text.contains("accessToken"));assertFalse(text.contains("playerViewState"));assertEquals(false,object(projected.get("checkResult")).get("success"));
        var draw=object(((List<?>)projected.get("deckDraws")).get(0));assertDoesNotThrow(()->UUID.fromString(s(draw,"drawBatchId")));assertEquals(3,n(draw,"requestedCount"));assertEquals(1,n(draw,"actualCount"));
    }
    @Test void unrelatedRewardsAndSystemMaintenanceDoNotBroadcast(){
        var tx=new org.springframework.transaction.support.TransactionTemplate(f.transactions);
        tx.execute(status->{f.store.one("SELECT id FROM game_session WHERE id=? FOR UPDATE",f.game);try(var scope=com.ariaplume.es.history.service.GameOperationEventScope.open(f.game,"unrelated","REWARD_TEST","PLAYER",null)){
            assertTrue(f.rewardSettlement.itemChoice(f.game,f.first,1,"QUEST_REWARD",1L)>0);operations.capture(f.game,f.first,"SYSTEM_ADVANCE","SYSTEM",null,null);f.events.flush(scope);return null;}});
        assertEquals(0,seq());assertNotNull(f.rewards.head(f.game));assertTrue(object(operations.snapshot(f.game,"first").view().get("flows")).isEmpty());
    }
    @Test void revokedMemberCannotReadPublicDataThroughHistoricalBusinessReplay(){
        var req=new com.ariaplume.es.game.dto.GameActionRequest();req.setPlayerId(f.first);req.setStateVersion(f.version());req.setActionType("WORK");req.setRequestId(UUID.randomUUID().toString());req.setPayload(Map.of("attributeType","MAGIC","diceProtocol","SERVER_DICE_V1"));f.games.submitAction(f.game,req,"first");long before=operations.snapshotInternal(f.game).operationSeq();
        f.store.jdbc().update("UPDATE room_member SET left_at=NOW() WHERE user_id=?",n(f.store.player(f.game,f.first),"user_id"));
        assertEquals(ErrorCode.AUTH_PERMISSION_DENIED,assertThrows(BusinessException.class,()->f.games.submitAction(f.game,req,"first")).getErrorCode());assertEquals(ErrorCode.AUTH_PERMISSION_DENIED,assertThrows(BusinessException.class,()->f.checks.get(f.game,"first")).getErrorCode());assertEquals(before,operations.snapshotInternal(f.game).operationSeq());
    }
    @Test void recruitTimeoutPublicResultContainsActualDrawAndPendingPortionCounts(){
        f.at("PARTNER_SUMMON",8);var c=f.act("DRAW_PARTNER_OFFER",Map.of("diceProtocol","SERVER_DICE_V1")).getPendingCheck();f.store.jdbc().update("UPDATE pending_game_check SET expires_at=? WHERE id=?",java.time.LocalDateTime.now().minusSeconds(1),c.getCheckId());f.checks.maintain(c.getCheckId(),false);
        var terminal=operations.page(f.game,null,100,"second").operations().stream().filter(o->o.operationType().equals("SYSTEM_TERMINAL")).findFirst().orElseThrow();
        var draws=(List<?>)terminal.payload().get("deckDraws");assertNotNull(draws);assertFalse(draws.isEmpty());var rewards=(List<?>)terminal.payload().get("pendingRewardsCreated");assertEquals(f.rewards.head(f.game)==null?0:1,rewards.size());
        if(!rewards.isEmpty())assertEquals(1,n(object(rewards.get(0)),"claimCount"));assertEquals(n(object(draws.get(0)),"actualCount"),n(f.store.one("SELECT COUNT(*) c FROM game_partner_card WHERE game_id=? AND card_status='OFFER'",f.game),"c"));
    }
    @Test void previewFlowSurvivesPreparationAndCloseDoesNotCancelPaidBusiness(){
        var opened=open();var c=prepare();assertEquals(opened.flowId(),flow().get("flowId"));operations.close(f.game,new CloseRequest(UUID.randomUUID().toString(),opened.flowId()),"first");assertEquals("WAITING_ROLL",f.pending.selectById(c.getCheckId()).getStatus());assertEquals(false,flow().get("displayOpen"));
        f.checks.confirm(f.game,c.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),c.getStateVersion(),0),"first");assertEquals("COMPLETED",f.pending.selectById(c.getCheckId()).getStatus());assertEquals(1,f.event("WORK_RESOLVED"));
    }
    @Test void skillBeforePreparationRejectedAndCurrentPointUsesPreviewAssociation(){
        var opened=open();f.store.jdbc().update("UPDATE game_player SET initial_character_id=105 WHERE id=?",f.first);assertThrows(BusinessException.class,()->f.act("USE_CHARACTER_SKILL",Map.of()));
        assertEquals(opened.flowId(),flow().get("flowId"));assertEquals("PREVIEW",flow().get("phase"));assertFalse(json(flow()).contains("currentRoll"));
        prepare();f.act("USE_CHARACTER_SKILL",Map.of());assertEquals(opened.flowId(),flow().get("flowId"));assertEquals(6,n(object(object(flow().get("check")).get("currentRoll")),"effectiveDice"));
    }
    @Test void failedCheckStillPublishesNormalResult(){
        var c=f.work();var result=f.finish(c,1);assertFalse(result.getCheckResult().getSuccess());
        var resolved=operations.page(f.game,null,100,"second").operations().stream().filter(o->"CHECK_RESOLVED".equals(o.operationType())).findFirst().orElseThrow();
        assertEquals(false,object(resolved.payload().get("checkResult")).get("success"));assertEquals(0,n(object(resolved.payload().get("workResult")),"rewardCoins"));
    }
    @Test void corruptPreparationCanBeCancelledWithoutSpectatorProjectionBlockingMaintenance(){
        var c=prepare();f.store.jdbc().update("UPDATE pending_game_check SET preparation_json='[]' WHERE id=?",c.getCheckId());
        f.checks.maintain(c.getCheckId(),true);assertEquals("CANCELLED",f.pending.selectById(c.getCheckId()).getStatus());
        var row=operations.page(f.game,null,100,"second").operations().stream().filter(o->"CHECK_CANCELLED".equals(o.operationType())).findFirst().orElseThrow();assertNotNull(row.payload().get("cancellationReason"));
        long done=seq();f.checks.maintain(c.getCheckId(),true);assertEquals(done,seq());
        saveAudit("cancelled-flow",Map.of("snapshot",operations.snapshot(f.game,"second"),"operations",operations.page(f.game,null,100,"second")));
    }
    @Test void timeoutAndOfflineFallbackPublishOnlyOneTerminalAndSurviveReplay(){
        var c=prepare();f.store.jdbc().update("UPDATE pending_game_check SET expires_at=? WHERE id=?",java.time.LocalDateTime.now().minusSeconds(1),c.getCheckId());
        f.checks.maintain(c.getCheckId(),false);long done=seq();f.checks.maintain(c.getCheckId(),false);assertEquals(done,seq());
        assertEquals(1,operations.page(f.game,null,100,"second").operations().stream().filter(o->"SYSTEM_TERMINAL".equals(o.operationType())).count());
        var terminalSnapshot=operations.snapshot(f.game,"second");assertNotNull(flow().get("result"));
        operations.close(f.game,new CloseRequest(UUID.randomUUID().toString(),s(flow(),"flowId")),"first");assertFalse(flow().containsKey("result"));
        saveAudit("system-terminal-then-close",Map.of("beforeClose",terminalSnapshot,"afterClose",operations.snapshot(f.game,"second"),"operations",operations.page(f.game,null,100,"second")));
        var next=prepare();f.store.jdbc().update("UPDATE game_player SET is_connected=0,disconnected_at=? WHERE id=?",java.time.LocalDateTime.now().minusSeconds(30),f.first);f.maintenance.advance(f.game);
        assertEquals("COMPLETED",f.pending.selectById(next.getCheckId()).getStatus());var snapshot=operations.snapshot(f.game,"second");assertEquals(false,object(object(snapshot.view().get("flows")).get(Long.toString(f.first))).get("displayOpen"));
    }
    @Test void realDatabaseFailureOnFinalPublicRecordRollsBackBusinessAndAllowsSameIdRetry(){
        var c=prepare();var req=new ServerDiceRequest(UUID.randomUUID().toString(),c.getStateVersion(),0);long before=seq(),v=f.version();var player=json(f.store.player(f.game,f.first));long events=f.count("game_event_log");
        String name="public_finish_"+f.game;f.store.jdbc().execute("ALTER TABLE game_public_operation ADD CONSTRAINT "+name+" CHECK(game_id<>"+f.game+" OR operation_type<>'CHECK_RESOLVED')");
        try{assertThrows(RuntimeException.class,()->f.checks.confirm(f.game,c.getCheckId(),req,"first"));}finally{f.store.jdbc().execute("ALTER TABLE game_public_operation DROP CONSTRAINT "+name);}
        assertEquals(before,seq());assertEquals(v,f.version());assertEquals(player,json(f.store.player(f.game,f.first)));assertEquals(events,f.count("game_event_log"));assertEquals("WAITING_ROLL",f.pending.selectById(c.getCheckId()).getStatus());
        var result=f.checks.confirm(f.game,c.getCheckId(),req,"first");long after=seq();assertEquals(json(result),json(f.checks.confirm(f.game,c.getCheckId(),req,"first")));assertEquals(after,seq());assertEquals(1,f.event("WORK_RESOLVED"));
    }
    @Test void concurrentOriginalActionRetriesOnlyPublishOnce()throws Exception{
        var req=new com.ariaplume.es.game.dto.GameActionRequest();req.setPlayerId(f.first);req.setStateVersion(f.version());req.setActionType("WORK");req.setRequestId(UUID.randomUUID().toString());req.setPayload(Map.of("attributeType","MAGIC","diceProtocol","SERVER_DICE_V1"));
        long before=seq();var pool=Executors.newFixedThreadPool(2);
        try{var a=pool.submit(()->f.games.submitAction(f.game,req,"first"));var b=pool.submit(()->f.games.submitAction(f.game,req,"first"));assertEquals(json(a.get(30,TimeUnit.SECONDS)),json(b.get(30,TimeUnit.SECONDS)));}finally{pool.shutdownNow();}
        assertEquals(before+1,seq());assertEquals(1,f.event("CHECK_DICE_GENERATED"));
    }
    @Test void differentNewGamesCanAppendWithoutEmptyRangeLockContention()throws Exception{
        org.mockito.Mockito.when(users.getCurrentUserId("original")).thenReturn(n(f.store.player(f.game,f.first),"user_id"));var secondGame=new EngineActiveDiceIntegrationTest();beans.autowireBean(secondGame);secondGame.users=users;secondGame.start();var pool=Executors.newFixedThreadPool(2);var go=new CountDownLatch(1);
        try{var jobs=new ArrayList<Future<?>>();for(var fixture:List.of(f,secondGame))jobs.add(pool.submit(()->{go.await();operations.open(fixture.game,request(UUID.randomUUID().toString()),fixture==f?"original":"first");return null;}));go.countDown();for(var job:jobs)job.get(30,TimeUnit.SECONDS);
        assertEquals(1,operations.snapshotInternal(f.game).operationSeq());assertEquals(1,operations.snapshotInternal(secondGame.game).operationSeq());}finally{pool.shutdownNow();}
    }
    @Test void revealedCardsArePublicButOtherPlayerCannotClaimAndRevealFailureRollsBack(){
        f.at("PARTNER_SUMMON",8);var c=f.act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck();var req=f.rollBody(c,6);
        var cards=json(f.store.rows("SELECT * FROM game_partner_card WHERE game_id=? ORDER BY id",f.game));long before=seq(),v=f.version();String name="public_reveal_"+f.game;
        f.store.jdbc().execute("ALTER TABLE game_public_operation ADD CONSTRAINT "+name+" CHECK(game_id<>"+f.game+" OR operation_type<>'CANDIDATES_REVEALED')");
        try{assertThrows(RuntimeException.class,()->f.checks.roll(f.game,c.getCheckId(),req,"first"));}finally{f.store.jdbc().execute("ALTER TABLE game_public_operation DROP CONSTRAINT "+name);}
        assertEquals(before,seq());assertEquals(v,f.version());assertEquals(cards,json(f.store.rows("SELECT * FROM game_partner_card WHERE game_id=? ORDER BY id",f.game)));assertNull(f.rewards.head(f.game));
        f.checks.roll(f.game,c.getCheckId(),req,"first");var head=f.rewards.head(f.game);assertNotNull(head);
        var snapshot=operations.snapshot(f.game,"second");var queue=(List<?>)object(object(snapshot.view().get("flows")).get(Long.toString(f.first))).get("rewards");var candidates=(List<?>)object(queue.get(0)).get("candidates");assertFalse(candidates.isEmpty());for(var card:candidates)assertNotNull(object(card).get("face"));
        long top=seq();assertThrows(BusinessException.class,()->f.rewards.resolve(f.game,f.second,Map.of("rewardId",n(head,"id"),"abandon",true)));assertEquals(top,seq());
        f.act("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",n(head,"id"),"abandon",true));
        assertTrue(((List<?>)flow().get("rewards")).isEmpty());assertEquals(1,operations.page(f.game,null,100,"second").operations().stream().filter(o->"REWARD_ABANDONED".equals(o.operationType())).count());
    }
    @Test void resultSnapshotKeepsActualIncomeButNewOpenStartsFreshPreview(){
        f.store.jdbc().update("UPDATE game_player SET coins=73 WHERE id=?",f.first);
        var result=f.finish(f.work(),6);long income=result.getWorkResult().getRewardCoins();assertTrue(income>0);
        var saved=object(flow().get("result"));assertEquals(income,n(object(((List<?>)saved.get("actualGains")).get(0)),"quantity"));assertFalse(json(saved).contains("coinsAfter"));
        var snapshot=operations.snapshot(f.game,"second");assertEquals(json(snapshot),json(operations.snapshot(f.game,"second")));assertEquals(json(saved),json(flow().get("result")));
        f.store.jdbc().update("UPDATE game_player SET initial_character_id=105 WHERE id=?",f.first);assertThrows(BusinessException.class,()->f.act("USE_CHARACTER_SKILL",Map.of()));
        String before=businessFingerprint();operations.open(f.game,request(UUID.randomUUID().toString()),"first");assertFreshPreview();assertEquals(before,businessFingerprint());
        assertEquals(73+income,n(f.store.player(f.game,f.first),"coins"));assertEquals(1,f.event("WORK_RESOLVED"));
    }
    @Test void closedWorkResultDoesNotPolluteNextPreviewOrSecondPaidCheck(){
        var first=prepare();var firstRequest=new ServerDiceRequest(UUID.randomUUID().toString(),first.getStateVersion(),0);
        var result=f.checks.confirm(f.game,first.getCheckId(),firstRequest,"first");assertEquals(json(result),json(f.checks.confirm(f.game,first.getCheckId(),firstRequest,"first")));
        String old=s(flow(),"flowId");assertNotNull(flow().get("result"));operations.close(f.game,new CloseRequest(UUID.randomUUID().toString(),old),"first");assertFalse(flow().containsKey("result"));
        var request=request(UUID.randomUUID().toString());String before=businessFingerprint();var opened=operations.open(f.game,request,"first");assertFreshPreview();assertNotEquals(old,opened.flowId());assertEquals(before,businessFingerprint());
        long top=seq();assertEquals(json(opened),json(operations.open(f.game,request,"first")));assertEquals(top,seq());
        assertFalse(operations.close(f.game,new CloseRequest(UUID.randomUUID().toString(),old),"first").changed());assertEquals(opened.flowId(),flow().get("flowId"));assertFreshPreview();
        long social=n(f.store.player(f.game,f.first),"current_social_points");var second=prepare();assertNotEquals(first.getCheckId(),second.getCheckId());assertEquals(social-2,n(f.store.player(f.game,f.first),"current_social_points"));assertEquals(opened.flowId(),flow().get("flowId"));
        var secondRequest=new ServerDiceRequest(UUID.randomUUID().toString(),second.getStateVersion(),0);var secondResult=f.checks.confirm(f.game,second.getCheckId(),secondRequest,"first");assertEquals(json(secondResult),json(f.checks.confirm(f.game,second.getCheckId(),secondRequest,"first")));
        assertEquals(2,f.event("WORK_RESOLVED"));assertEquals(2,f.event("CHECK_DICE_GENERATED"));assertEquals(2,f.count("pending_game_check"));assertEquals(4,n(f.store.player(f.game,f.first),"current_social_points"));
    }
    @Test void failedQuestGetsFreshPreviewBeforeIndependentRetry(){
        long q=f.accept("OFFICIAL_QUEST_013");f.at("SUGARCUBE_CORNER",8);var first=f.act("QUEST_SOCIAL_CHECK",Map.of("questId",q,"attributeType","SOCIAL")).getPendingCheck();assertFalse(f.finish(first,1).getCheckResult().getSuccess());
        assertEquals(false,object(object(flow().get("result")).get("checkResult")).get("success"));String old=s(flow(),"flowId");operations.close(f.game,new CloseRequest(UUID.randomUUID().toString(),old),"first");
        long instance=n(f.store.one("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=?",f.game,f.first,q),"id");String before=businessFingerprint();
        var request=new PreviewRequest(UUID.randomUUID().toString(),"QUEST_SOCIAL_CHECK",q,instance,null,"SOCIAL");var opened=operations.open(f.game,request,"first");assertFreshPreview();assertEquals(before,businessFingerprint());
        var second=f.act("QUEST_SOCIAL_CHECK",Map.of("questId",q,"playerQuestId",instance,"attributeType","SOCIAL")).getPendingCheck();assertNotEquals(first.getCheckId(),second.getCheckId());assertEquals(opened.flowId(),flow().get("flowId"));assertTrue(f.finish(second,6).getCheckResult().getSuccess());
        assertEquals("READY_TO_SUBMIT",s(f.store.one("SELECT status FROM player_quest WHERE id=?",instance),"status"));assertEquals(0,f.event("QUEST_COMPLETED"));
    }
    @Test void pendingRecruitRewardsResumeButResolvedRewardsDoNotPolluteNewPreview(){
        f.at("PARTNER_SUMMON",8);var check=f.act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck();f.finish(check,6);
        String candidates=json(flow().get("rewards")),old=s(flow(),"flowId");long reward=n(f.rewards.head(f.game),"id");operations.close(f.game,new CloseRequest(UUID.randomUUID().toString(),old),"first");
        var request=new PreviewRequest(UUID.randomUUID().toString(),"DRAW_PARTNER_OFFER",null,null,null,null);String before=businessFingerprint();var restored=operations.open(f.game,request,"first");
        assertEquals("RESULT",flow().get("phase"));assertEquals(check.getCheckId(),n(flow(),"checkId"));assertEquals(candidates,json(flow().get("rewards")));assertEquals(before,businessFingerprint());
        long top=seq();assertEquals(json(restored),json(operations.open(f.game,request,"first")));assertEquals(top,seq());
        assertEquals(ErrorCode.GAME_PHASE_BLOCKED,assertThrows(BusinessException.class,this::open).getErrorCode());assertEquals(top,seq());assertEquals(before,businessFingerprint());
        assertThrows(BusinessException.class,()->f.act("WORK",Map.of("attributeType","MAGIC")));assertEquals(before,businessFingerprint());
        f.act("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",reward,"abandon",true));assertEquals(1,((List<?>)flow().get("rewardOutcomes")).size());
        before=businessFingerprint();operations.open(f.game,new PreviewRequest(UUID.randomUUID().toString(),"DRAW_PARTNER_OFFER",null,null,null,null),"first");assertFreshPreview();assertEquals(before,businessFingerprint());
    }
    @Test void associatedQuestSubmitPublishesActualRewardOnlyOnceAndUnrelatedBusinessDoesNot(){
        long quest=f.accept("OFFICIAL_QUEST_013");f.at("SUGARCUBE_CORNER",8);
        var c=f.act("QUEST_SOCIAL_CHECK",Map.of("questId",quest,"attributeType","SOCIAL")).getPendingCheck();f.finish(c,6);
        long instance=n(f.store.one("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=?",f.game,f.first,quest),"id");
        long before=seq();var response=f.act("SUBMIT_QUEST",Map.of("playerQuestId",instance));assertNotNull(response.getQuestSettlement());
        var paid=operations.page(f.game,f.game+":"+before,100,"second").operations().stream().filter(o->"QUEST_REWARD_SETTLED".equals(o.operationType())).findFirst().orElseThrow();
        assertEquals(response.getQuestSettlement().prestigeGranted(),n(object(paid.payload().get("questSettlement")),"prestigeGranted"));
        assertEquals(json(paid.payload().get("actualGains")),json(object(flow().get("result")).get("actualGains")));
        assertFalse(((List<?>)paid.payload().get("actualGains")).isEmpty());
        long top=seq();assertThrows(BusinessException.class,()->f.act("SUBMIT_QUEST",Map.of("playerQuestId",instance)));assertEquals(top,seq());
    }
    @Test void workTriggeredTaskRewardRemainsAssociatedAfterAnotherTurn(){
        long q=f.accept("OFFICIAL_QUEST_050");var check=f.work();f.finish(check,6);
        String sourceFlow=s(flow(),"flowId");operations.close(f.game,new CloseRequest(UUID.randomUUID().toString(),sourceFlow),"first");open();assertFreshPreview();
        long instance=n(f.store.one("SELECT id FROM player_quest WHERE game_id=? AND quest_id=?",f.game,q),"id");f.act("END_TURN",Map.of());f.otherEnd();
        f.act("SUBMIT_QUEST",Map.of("playerQuestId",instance));
        var publicResult=operations.page(f.game,null,100,"second").operations().stream().filter(o->"QUEST_REWARD_SETTLED".equals(o.operationType())).findFirst().orElseThrow();
        assertEquals(1,n(object(publicResult.payload().get("questSettlement")),"prestigeGranted"));assertEquals("WORK",flow().get("actionType"));assertEquals(true,flow().get("displayOpen"));assertEquals(sourceFlow,flow().get("parentFlowId"));assertEquals(check.getCheckId(),n(flow(),"checkId"));
        var restored=object(flow().get("result"));assertEquals("SUBMIT_QUEST",restored.get("actionType"));assertEquals(instance,n(object(restored.get("questSettlement")),"playerQuestId"));
        assertNotNull(restored.get("workResult"));assertEquals(check.getCheckId(),n(object(restored.get("check")),"checkId"));
        assertEquals(json(publicResult.payload().get("actualGains")),json(restored.get("actualGains")));assertTrue(((List<?>)restored.get("actualGains")).stream().noneMatch(g->"WORK".equals(object(g).get("source"))));
        saveAudit("cross-turn-work-quest",Map.of("snapshot",operations.snapshot(f.game,"second"),"operations",operations.page(f.game,null,100,"second")));
    }
    @Test void recruitmentProgressLinksOnlyAffectedTaskAndCrossTurnSubmissionReplaysActualReward(){
        long quest=f.accept("OFFICIAL_QUEST_010");f.at("PARTNER_SUMMON",8);f.store.jdbc().update("UPDATE game_player SET prestige=10,coins=20 WHERE id=?",f.first);EngineTestDatabase.orderPartners(f.store,f.game,"BIG_MAC");
        var check=f.act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck();f.finish(check,6);var head=f.rewards.head(f.game);var card=objects(head.get("candidates_json")).stream().filter(p->n(p,"partnerId")==n(f.store.one("SELECT id FROM partner_config WHERE partner_code='BIG_MAC'"),"id")).findFirst().orElseThrow();
        f.act("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",n(head,"id"),"cardId",n(card,"cardId"),"conditionIndex",1));
        var q=f.store.one("SELECT id,status FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=?",f.game,f.first,quest);assertEquals("READY_TO_SUBMIT",q.get("status"));
        String source=s(flow(),"flowId");operations.close(f.game,new CloseRequest(UUID.randomUUID().toString(),source),"first");open();assertFreshPreview();f.act("END_TURN",Map.of());f.otherEnd();
        long before=seq();var request=new com.ariaplume.es.game.dto.GameActionRequest();request.setRequestId(UUID.randomUUID().toString());request.setPlayerId(f.first);request.setStateVersion(f.version());request.setActionType("SUBMIT_QUEST");request.setPayload(Map.of("playerQuestId",n(q,"id")));
        String beforeState=businessFingerprint(),publicState=json(f.store.one("SELECT * FROM game_public_state WHERE game_id=?",f.game));String constraint="deny_linked_submit_"+f.game;
        f.store.jdbc().execute("ALTER TABLE game_public_operation ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+f.game+" OR operation_type<>'QUEST_REWARD_SETTLED')");
        try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,request,"first"));}finally{f.store.jdbc().execute("ALTER TABLE game_public_operation DROP CONSTRAINT "+constraint);}
        assertEquals(beforeState,businessFingerprint());assertEquals(publicState,json(f.store.one("SELECT * FROM game_public_state WHERE game_id=?",f.game)));assertEquals(before,seq());
        var receipt=f.games.submitAction(f.game,request,"first");assertEquals(2,receipt.getQuestSettlement().prestigeGranted());long after=seq();assertEquals(json(receipt),json(f.games.submitAction(f.game,request,"first")));assertEquals(after,seq());
        var paid=operations.page(f.game,f.game+":"+before,100,"second").operations();assertEquals(1,paid.size());assertEquals("QUEST_REWARD_SETTLED",paid.get(0).operationType());assertEquals(2,n(object(((List<?>)paid.get(0).payload().get("actualGains")).get(0)),"quantity"));
        assertEquals(source,flow().get("parentFlowId"));assertEquals("DRAW_PARTNER_OFFER",flow().get("actionType"));assertEquals("SUBMIT_QUEST",object(flow().get("result")).get("actionType"));assertEquals(n(q,"id"),n(object(object(flow().get("result")).get("questSettlement")),"playerQuestId"));
        saveAudit("recruit-task-association-fixed",Map.of("playerQuestId",n(q,"id"),"submitReceipt",receipt,"snapshot",operations.snapshot(f.game,"second"),"operations",operations.page(f.game,null,100,"second")));
    }
    void saveAudit(String name,Object evidence){
        try{var directory=java.nio.file.Path.of("target/verification-public-completion-20261204/service");java.nio.file.Files.createDirectories(directory);String database;try(var connection=f.store.jdbc().getDataSource().getConnection()){database=connection.getMetaData().getURL().startsWith("jdbc:mysql:")?"mysql":"h2";}
            java.nio.file.Files.writeString(directory.resolve(name+"-"+database+"-"+UUID.randomUUID()+".json"),json(evidence),java.nio.charset.StandardCharsets.UTF_8,java.nio.file.StandardOpenOption.CREATE_NEW);
        }catch(Exception failure){throw new AssertionError(failure);}
    }
    @Test void recruitmentLinkIgnoresUnchangedTasksAndRollsBackWithPublicOrLedgerFailure(){
        long q=f.accept("OFFICIAL_QUEST_010"),unrelated=f.accept("OFFICIAL_QUEST_050");f.at("PARTNER_SUMMON",8);f.store.jdbc().update("UPDATE game_player SET prestige=10,coins=20 WHERE id=?",f.first);EngineTestDatabase.orderPartners(f.store,f.game,"BIG_MAC");
        f.finish(f.act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck(),6);var head=f.rewards.head(f.game);var card=objects(head.get("candidates_json")).stream().filter(p->n(p,"partnerId")==n(f.store.one("SELECT id FROM partner_config WHERE partner_code='BIG_MAC'"),"id")).findFirst().orElseThrow();
        var request=new com.ariaplume.es.game.dto.GameActionRequest();request.setRequestId(UUID.randomUUID().toString());request.setPlayerId(f.first);request.setStateVersion(f.version());request.setActionType("RECRUIT_PARTNER_FROM_OFFER");request.setPayload(Map.of("rewardId",n(head,"id"),"cardId",n(card,"cardId"),"conditionIndex",1));
        for(String table:List.of("game_public_operation","game_request_dedup")){
            String before=businessFingerprint(),state=json(f.store.one("SELECT * FROM game_public_state WHERE game_id=?",f.game));long top=seq();var partners=json(f.store.rows("SELECT * FROM player_partner WHERE game_id=?",f.game));var cards=json(f.store.rows("SELECT * FROM game_partner_card WHERE game_id=? ORDER BY id",f.game));String constraint="deny_link_"+f.game;
            String predicate=table.equals("game_public_operation")?"operation_type<>'REWARD_CLAIMED'":"request_id<>'"+request.getRequestId()+"' OR status<>'COMPLETED'";
            f.store.jdbc().execute("ALTER TABLE "+table+" ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+f.game+" OR "+predicate+")");
            try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,request,"first"));}finally{f.store.jdbc().execute("ALTER TABLE "+table+" DROP CONSTRAINT "+constraint);}
            assertEquals(before,businessFingerprint());assertEquals(top,seq());assertEquals(state,json(f.store.one("SELECT * FROM game_public_state WHERE game_id=?",f.game)));assertEquals(partners,json(f.store.rows("SELECT * FROM player_partner WHERE game_id=?",f.game)));assertEquals(cards,json(f.store.rows("SELECT * FROM game_partner_card WHERE game_id=? ORDER BY id",f.game)));
        }
        var receipt=f.games.submitAction(f.game,request,"first");long top=seq();assertEquals(json(receipt),json(f.games.submitAction(f.game,request,"first")));assertEquals(top,seq());
        long instance=n(f.store.one("SELECT id FROM player_quest WHERE game_id=? AND quest_id=?",f.game,q),"id");var db=object(f.store.one("SELECT state_json FROM game_public_state WHERE game_id=?",f.game).get("state_json"));var saved=object(object(db.get("flows")).get(s(flow(),"flowId")));assertEquals(List.of(instance),((List<?>)saved.get("_relatedQuestIds")).stream().map(x->((Number)x).longValue()).toList());
        assertEquals("IN_PROGRESS",f.store.one("SELECT status FROM player_quest WHERE game_id=? AND quest_id=?",f.game,unrelated).get("status"));
        var current=flow();var unlinked=new com.ariaplume.es.quest.vo.QuestUpdateVO(n(f.store.one("SELECT id FROM player_quest WHERE game_id=? AND quest_id=?",f.game,unrelated),"id"),unrelated,"隔离未推进任务",0,1,"IN_PROGRESS",0,0);
        var foreign=new com.ariaplume.es.quest.vo.QuestUpdateVO(f.store.insert("INSERT INTO player_quest(game_id,player_id,quest_id,status,progress) VALUES(?,?,?,'IN_PROGRESS',0)",f.game,f.second,q),q,"隔离他人任务",0,1,"IN_PROGRESS",0,0);
        new org.springframework.transaction.support.TransactionTemplate(f.transactions).executeWithoutResult(tx->{try(var scope=com.ariaplume.es.history.service.GameOperationEventScope.open(f.game,"no-consumed-event","RECRUIT_PARTNER_FROM_OFFER","PLAYER",n(f.store.player(f.game,f.first),"user_id"))){
            operations.bindCheck(f.game,f.first,n(current,"checkId"));scope.collect(new com.ariaplume.es.quest.vo.QuestTriggerResult(0,0,List.of(unlinked,foreign),List.of()));operations.capture(f.game,f.first,"ACTION_RESOLVED","PLAYER",null,Map.of("actionType","RECRUIT_PARTNER_FROM_OFFER"));
        }});
        assertEquals(json(current),json(flow()));assertEquals(top,seq());
    }
    @Test void relatedMultipleRewardsKeepFifoAndUnrelatedHeadIsNotCounted(){
        var check=prepare();f.checks.confirm(f.game,check.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),check.getStateVersion(),0),"first");
        new org.springframework.transaction.support.TransactionTemplate(f.transactions).executeWithoutResult(status->{
            f.store.one("SELECT id FROM game_session WHERE id=? FOR UPDATE",f.game);
            try(var scope=com.ariaplume.es.history.service.GameOperationEventScope.open(f.game,"fixture-rewards","REWARD_TEST","SYSTEM",null)){
                operations.bindCheck(f.game,f.first,check.getCheckId());f.rewardSettlement.itemChoice(f.game,f.first,1,"ISOLATED_LINKED",1L);f.rewardSettlement.itemChoice(f.game,f.first,1,"ISOLATED_LINKED",2L);f.events.flush(scope);
            }
        });
        var rewards=(List<?>)flow().get("rewards");assertEquals(2,rewards.size());assertEquals(1,n(object(rewards.get(0)),"claimCount"));assertTrue(n(object(rewards.get(0)),"queueSeq")<n(object(rewards.get(1)),"queueSeq"));
        String unchanged=businessFingerprint();open();assertEquals("RESULT",flow().get("phase"));assertEquals(json(rewards),json(flow().get("rewards")));assertEquals(unchanged,businessFingerprint());
        long head=n(object(rewards.get(0)),"rewardId");f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",head,"abandon",true));
        var rest=(List<?>)flow().get("rewards");assertEquals(1,rest.size());assertEquals(n(object(rewards.get(1)),"rewardId"),n(object(rest.get(0)),"rewardId"));assertEquals(1,((List<?>)flow().get("rewardOutcomes")).size());
        unchanged=businessFingerprint();open();assertEquals(json(rest),json(flow().get("rewards")));assertEquals(1,((List<?>)flow().get("rewardOutcomes")).size());assertEquals(n(object(rest.get(0)),"rewardId"),n(f.rewards.head(f.game),"id"));assertEquals(unchanged,businessFingerprint());
        saveAudit("fixture-reveal-without-following-settlement",Map.of("snapshot",operations.snapshot(f.game,"second"),"operations",operations.page(f.game,null,100,"second")));
    }
    @Test void unrelatedActionCaptureAndOrdinaryHeartbeatsAreSilent(){
        var tx=new org.springframework.transaction.support.TransactionTemplate(f.transactions);
        tx.execute(status->{for(String action:List.of("MOVE_ONE_STEP","USE_RAILWAY","SHOP_BUY","SHOP_SELL","SHOP_REFRESH","DISMISS_PARTNER"))operations.capture(f.game,f.first,"ACTION_RESOLVED","PLAYER",null,Map.of("actionType",action));return null;});
        assertEquals(0,seq());open();long top=seq();
        var req=new com.ariaplume.es.game.dto.PlayerConnectionRequest();req.setClientInstanceId(UUID.randomUUID().toString());
        var connected=f.games.updatePlayerConnection(f.game,f.first,true,req,"first");var identity=object(connected.getEngineState().get("connection"));req.setConnectionId(s(identity,"connectionId"));top=seq();
        f.games.updatePlayerConnection(f.game,f.first,true,req,"first");assertEquals(top,seq());
        assertEquals(2,n(queries.view(f.game,f.first).getEngineState(),"publicOperationVersion"));
    }
    @Test void realNormalMoveRailwayStaySilentAndOnlyActualPurchaseIsPublic(){
        f.at("START",8);long target=queries.movable(f.game,f.first).get(0).getCellId();assertNull(f.act("MOVE_ONE_STEP",Map.of("targetCellId",target)).getPendingCheck());assertEquals(0,seq());
        // 本例验证普通买卖；宝石出售会合法生成FIFO，奖励链由宝石专项验证，不随机混入这里。
        f.at("SHOP",8);f.store.jdbc().update("UPDATE game_player SET coins=100 WHERE id=?",f.first);long shelf=n(f.store.one("SELECT id FROM shop_shelf WHERE game_id=? AND item_id<>1030 ORDER BY slot_no LIMIT 1",f.game),"id");f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf));
        long item=n(f.store.one("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND location='HAND' ORDER BY id DESC LIMIT 1",f.game,f.first),"id");f.act("SHOP_SELL_ITEM",Map.of("playerItemId",item));f.act("SHOP_REFRESH",Map.of());assertEquals(1,seq());assertEquals("SHOP_ITEM_PURCHASED",operations.page(f.game,null,10,"first").operations().get(0).operationType());
        var edge=f.store.configs(f.game,com.ariaplume.es.game.engine.resource.ResourceKind.EDGE,true).stream().filter(e->"STATION_ROUTE".equals(s(e,"edge_type"))).findFirst().orElseThrow();
        f.store.jdbc().update("UPDATE game_player SET current_cell_id=?,current_speed_points=3,coins=3 WHERE id=?",n(edge,"from_cell_id"),f.first);
        f.act("USE_RAILWAY",Map.of("targetCellId",n(edge,"to_cell_id")));assertEquals(1,seq());assertTrue(f.event("ARRIVE_CELL")>=2);assertTrue(f.event("COINS_SPENT")>=2);
    }
    @Test void nightSkillUsesIndependentEventEvenWhenPreviewOpen(){
        f.store.jdbc().update("UPDATE game_player SET initial_character_id=109 WHERE id=?",f.first);var preview=open();long before=seq();f.act("USE_CHARACTER_SKILL",Map.of());assertEquals(before+1,seq());assertNull(operations.page(f.game,f.game+":"+before,10,"first").operations().get(0).flowId());assertEquals(preview.flowId(),flow().get("flowId"));
    }
    @Test void claimRecordsTrueInstanceAndUnrelatedPendingRewardIsNotAttached(){
        f.at("PARTNER_SUMMON",8);f.store.jdbc().update("UPDATE game_player SET prestige=20,coins=20 WHERE id=?",f.first);EngineTestDatabase.orderPartners(f.store,f.game,"BIG_MAC");
        var c=f.act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck();f.finish(c,6);var head=f.rewards.head(f.game);
        var cards=objects(head.get("candidates_json"));var mac=cards.stream().filter(card->n(card,"partnerId")==n(f.store.one("SELECT id FROM partner_config WHERE partner_code='BIG_MAC'"),"id")).findFirst().orElseThrow();
        f.act("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",n(head,"id"),"cardId",n(mac,"cardId"),"conditionIndex",1));
        var op=operations.page(f.game,null,100,"second").operations().stream().filter(o->"REWARD_CLAIMED".equals(o.operationType())).findFirst().orElseThrow();
        assertTrue(n(object(op.payload().get("selected")),"playerPartnerId")>0);assertEquals(1,n(object(((List<?>)op.payload().get("actualGains")).get(0)),"quantity"));assertNotNull(op.payload().get("payment"));
        assertTrue(((List<?>)flow().get("rewards")).isEmpty());assertEquals(1,((List<?>)flow().get("rewardOutcomes")).size());
    }
    @Test @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
    void mysqlMigrationAndProtectedRollbackRetainExistingHistory()throws Exception{
        String stateGuard=new String(new org.springframework.core.io.ClassPathResource("db/game_public_operation_rollback.sql").getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
        f.store.jdbc().execute(stateGuard.substring(stateGuard.indexOf("CREATE PROCEDURE"),stateGuard.indexOf("END$")+3));
        f.store.jdbc().update("INSERT INTO game_public_state(game_id,operation_seq,state_json) VALUES(?,0,?)",f.game,json(Map.of("flows",Map.of(),"current",Map.of())));
        try{assertThrows(RuntimeException.class,()->f.store.jdbc().execute("CALL rollback_empty_public_operation()"));assertEquals(0,seq());assertEquals(1,f.count("game_public_state"));}finally{f.store.jdbc().execute("DROP PROCEDURE rollback_empty_public_operation");}
        open();long before=seq();
        assertEquals(1,f.count("game_public_state"));
        assertEquals(0,n(f.store.one("SELECT COUNT(*) c FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='game_public_operation' AND column_name='view_after_json'"),"c"));
        assertEquals("json",s(f.store.one("SELECT DATA_TYPE kind FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='game_public_state' AND column_name='state_json'"),"kind").toLowerCase(Locale.ROOT));
        assertEquals("InnoDB",s(f.store.one("SELECT ENGINE kind FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='game_public_state'"),"kind"));
        String ddl=new String(new org.springframework.core.io.ClassPathResource("db/game_public_operation.sql").getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
        assertThrows(RuntimeException.class,()->applyDdl(f.store.jdbc(),ddl));
        String rollback=new String(new org.springframework.core.io.ClassPathResource("db/game_public_operation_rollback.sql").getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
        f.store.jdbc().execute(rollback.substring(rollback.indexOf("CREATE PROCEDURE"),rollback.indexOf("END$$")+3));
        try{assertThrows(RuntimeException.class,()->f.store.jdbc().execute("CALL rollback_empty_public_operation()"));assertEquals(before,seq());}finally{f.store.jdbc().execute("DROP PROCEDURE rollback_empty_public_operation");}
        // 新建的独立隔离库只验证空表回退，不删除已有测试历史。
        var isolated=new org.springframework.jdbc.core.JdbcTemplate(EngineTestDatabase.create());isolated.execute(rollback.substring(rollback.indexOf("CREATE PROCEDURE"),rollback.indexOf("END$$")+3));
        try{
            isolated.execute("CALL rollback_empty_public_operation()");isolated.execute("CALL rollback_empty_public_operation()");applyDdl(isolated,ddl);
            isolated.execute("DROP TABLE game_public_operation");isolated.execute("CALL rollback_empty_public_operation()");applyDdl(isolated,ddl);
        }finally{isolated.execute("DROP PROCEDURE rollback_empty_public_operation");}
        assertEquals(0L,isolated.queryForObject("SELECT COUNT(*) FROM game_public_operation",Long.class));
    }
    void applyDdl(org.springframework.jdbc.core.JdbcTemplate jdbc,String sql){for(String statement:sql.replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(statement);}
}
