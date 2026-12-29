package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.check.*;
import com.ariaplume.es.rule.check.dto.*;
import com.ariaplume.es.rule.check.vo.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 使用已核验的隔离数据源；故障由真实数据库约束触发，不用 mock 代替事务证据。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EngineServerDiceIntegrationTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource diceDatabase()throws Exception{return EngineTestDatabase.create();}}
    @Autowired AutowireCapableBeanFactory beans;
    @MockitoBean CurrentUserProvider users;
    final EngineActiveDiceIntegrationTest f=new EngineActiveDiceIntegrationTest();
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();}
    PendingCheckVO prepare(String action,Map<String,Object> payload){var data=new LinkedHashMap<>(payload);data.put("diceProtocol",EngineServerDice.PROTOCOL);return f.act(action,data).getPendingCheck();}
    PendingCheckVO work(){f.at("WEATHER_FACTORY",8);return prepare("WORK",Map.of("attributeType","MAGIC"));}
    ServerDiceRequest body(PendingCheckVO c){return new ServerDiceRequest(UUID.randomUUID().toString(),c.getStateVersion(),c.getAuthorizationRound());}
    CheckRollResponse confirm(PendingCheckVO c){return f.checks.confirm(f.game,c.getCheckId(),body(c),"first");}
    PendingCheckVO draw(PendingCheckVO c){return f.checks.draw(f.game,c.getCheckId(),body(c),"first");}
    int raw(PendingCheckVO c){return (int)n(c.getCurrentRoll(),"rawDice");}
    int point(PendingCheckVO c){return (int)n(c.getCurrentRoll(),"effectiveDice");}
    String fingerprint(){return json(List.of(f.store.rows("SELECT * FROM game_player WHERE game_id=? ORDER BY id",f.game),f.store.rows("SELECT * FROM pending_game_check WHERE game_id=? ORDER BY id",f.game),f.store.rows("SELECT * FROM game_event_log WHERE game_id=? ORDER BY id",f.game),f.store.rows("SELECT * FROM game_request_dedup WHERE game_id=? ORDER BY id",f.game),f.version()));}
    void hong(){f.store.jdbc().update("UPDATE game_player SET initial_character_id=105 WHERE id=?",f.first);f.act("USE_CHARACTER_SKILL",Map.of());}
    @Test void readPreviewAndReopenArePureAndAnyAttributeIsExplicit(){
        f.at("MANEHATTAN",8);String before=fingerprint();
        var preview=f.checks.preview(f.game,"WORK",null,null,null,null,"first");
        assertEquals(true,preview.get("requiresAttributeSelection"));assertEquals(false,preview.get("canStart"));assertEquals("ATTRIBUTE_REQUIRED",preview.get("unavailableReasonCode"));assertNull(preview.get("attributeType"));
        assertEquals(6,((List<?>)preview.get("attributeOptions")).size());assertEquals(before,fingerprint());assertNull(f.checks.get(f.game,"first"));
    }
    @Test void prepareDrawsOnceAndConfirmationOnlyUsesSavedPoint(){
        var c=work();assertEquals(EngineServerDice.PROTOCOL,c.getDiceProtocol());assertEquals("ROLLED",c.getDiceState());assertTrue(raw(c)>=1 && raw(c)<=6);assertEquals(0,f.event("CHECK_RESOLVED"));assertEquals(0,f.event("WORK_RESOLVED"));
        String before=fingerprint();assertEquals(json(c),json(f.checks.get(f.game,"first")));assertEquals(before,fingerprint());
        long version=f.version();var same=draw(c);assertEquals(json(c.getCurrentRoll()),json(same.getCurrentRoll()));assertEquals(version,f.version());assertEquals(1,f.event("CHECK_DICE_GENERATED"));
        var req=body(c);var result=f.checks.confirm(f.game,c.getCheckId(),req,"first");assertEquals(raw(c),result.getSubmittedDice());assertEquals(point(c),result.getEffectiveDice());assertNotNull(result.getWorkResult());assertEquals(1,f.event("WORK_RESOLVED"));
        assertEquals(json(result),json(f.checks.confirm(f.game,c.getCheckId(),req,"first")));assertThrows(BusinessException.class,()->confirm(result.getPendingCheck()));assertEquals(1,f.event("CHECK_RESOLVED"));
    }
    @Test void oldRollCannotBypassNewProtocolAndLegacyStillWorks(){
        var c=work();String before=fingerprint();assertEquals(ErrorCode.CHECK_PROTOCOL_MISMATCH,assertThrows(BusinessException.class,()->f.finish(c,6)).getErrorCode());assertEquals(before,fingerprint());confirm(c);
        var old=f.work();assertEquals("CLIENT_DICE_V1",old.getDiceProtocol());assertEquals(ErrorCode.CHECK_PROTOCOL_MISMATCH,assertThrows(BusinessException.class,()->confirm(old)).getErrorCode());assertNotNull(f.finish(old,6).getWorkResult());
    }
    @Test void freePaidRerollsInvalidatePointAndPreserveSnapshotAndBaseFee(){
        f.sweetie(true);var c=work();var saved=f.pending.selectById(c.getCheckId());long social=n(f.store.player(f.game,f.first),"current_social_points");
        for(int round=1;round<=2;round++){
            var next=f.reroll(c);assertEquals("WAITING_DRAW",next.getDiceState());assertNull(next.getCurrentRoll());assertFalse(next.getCanConfirm());assertFalse(next.getCanReroll());
            assertEquals(ErrorCode.CHECK_DICE_NOT_GENERATED,assertThrows(BusinessException.class,()->confirm(next)).getErrorCode());
            c=draw(next);assertEquals(round,c.getAuthorizationRound());assertEquals(saved.getAttributeValue(),f.pending.selectById(c.getCheckId()).getAttributeValue());assertEquals(next.getExpiresAt(),c.getExpiresAt());
        }
        confirm(c);assertEquals(social-1,n(f.store.player(f.game,f.first),"current_social_points"));assertEquals(3,f.event("CHECK_DICE_GENERATED"));assertEquals(1,f.event("CHECK_RESOLVED"));
        assertEquals(1,n(f.store.one("SELECT COUNT(*) c FROM game_event_log WHERE game_id=? AND event_type='SOCIAL_SPENT' AND metadata LIKE '%WORK_COST%'",f.game),"c"));
    }
    @Test void hongBeforePreparationRejectedThenChangesCurrentPoint(){
        f.at("WEATHER_FACTORY",8);assertThrows(BusinessException.class,()->hong());var fixed=prepare("WORK",Map.of("attributeType","MAGIC"));hong();fixed=f.checks.get(f.game,"first");assertEquals(6,point(fixed));assertEquals("CHARACTER_HONG_FANG_SET_DICE_6",s(fixed.getCurrentRoll(),"fixedEffectSource"));confirm(fixed);
    }
    @Test void hongChangesCurrentPointAndSuccessfulRerollDoesNotInherit(){
        f.sweetie(true);var c=work();var expiry=c.getExpiresAt();hong();var fresh=f.checks.get(f.game,"first");assertEquals(raw(c),raw(fresh));assertEquals(6,point(fresh));assertEquals(expiry,fresh.getExpiresAt());assertTrue(fresh.getCanConfirm());
        var next=draw(f.reroll(fresh));assertEquals(raw(next),point(next));assertNull(next.getCurrentRoll().get("fixedEffectSource"));confirm(next);assertEquals(1,f.event("CHECK_RESOLVED"));
    }
    @Test void unrelatedImplementedSkillPreservesFrozenPointAndVersions(){
        var c=work();f.store.jdbc().update("UPDATE game_player SET initial_character_id=109 WHERE id=?",f.first);String before=json(c.getCurrentRoll());
        f.act("USE_CHARACTER_SKILL",Map.of());var latest=f.checks.get(f.game,"first");assertEquals(before,json(latest.getCurrentRoll()));assertEquals(f.version(),latest.getStateVersion());assertEquals(c.getExpiresAt(),latest.getExpiresAt());confirm(latest);
    }
    @Test void rejectedPreparationAndGeneratedEventFailureLeaveNoCostPointOrLedger(){
        f.at("WEATHER_FACTORY",0);String before=fingerprint();assertThrows(BusinessException.class,()->prepare("WORK",Map.of("attributeType","MAGIC")));assertEquals(before,fingerprint());
        f.at("WEATHER_FACTORY",8);var request=new com.ariaplume.es.game.dto.GameActionRequest();request.setRequestId(UUID.randomUUID().toString());request.setPlayerId(f.first);request.setStateVersion(f.version());request.setActionType("WORK");request.setPayload(Map.of("attributeType","MAGIC","diceProtocol",EngineServerDice.PROTOCOL));
        String name="deny_draw_"+f.game;f.store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+name+" CHECK(game_id<>"+f.game+" OR event_type<>'CHECK_DICE_GENERATED')");before=fingerprint();
        try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,request,"first"));assertEquals(before,fingerprint());}finally{f.store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+name);}
        var c=f.games.submitAction(f.game,request,"first").getPendingCheck();assertNotNull(c.getCurrentRoll());assertEquals(1,f.event("CHECK_DICE_GENERATED"));
    }
    @Test void authorizationFailureKeepsPointAndExpiryAndVersions(){
        var c=work();String before=fingerprint();assertThrows(BusinessException.class,()->f.reroll(c));assertEquals(before,fingerprint());assertNotNull(f.checks.get(f.game,"first").getCurrentRoll());
    }
    @Test void timeoutUsesExistingPointAndMissingPointGeneratesExactlyOnce(){
        f.sweetie(true);var c=work();int dice=raw(c);f.store.jdbc().update("UPDATE pending_game_check SET expires_at=? WHERE id=?",LocalDateTime.now().minusSeconds(1),c.getCheckId());f.checks.maintain(c.getCheckId(),false);assertEquals(dice,f.pending.selectById(c.getCheckId()).getSubmittedDice());assertEquals(1,f.event("CHECK_DICE_GENERATED"));
        var next=f.reroll(work());f.store.jdbc().update("UPDATE pending_game_check SET expires_at=? WHERE id=?",LocalDateTime.now().minusSeconds(1),next.getCheckId());f.checks.maintain(next.getCheckId(),false);f.checks.maintain(next.getCheckId(),false);assertEquals("COMPLETED",f.pending.selectById(next.getCheckId()).getStatus());assertEquals(3,f.event("CHECK_DICE_GENERATED"));
    }
    @Test void offlineFallbackUsesSavedDiceWithoutRerolling(){
        var c=work();int dice=raw(c);f.store.jdbc().update("UPDATE game_player SET is_connected=0,disconnected_at=? WHERE id=?",LocalDateTime.now().minusSeconds(30),f.first);f.maintenance.advance(f.game);assertEquals(dice,f.pending.selectById(c.getCheckId()).getSubmittedDice());assertEquals(1,f.event("CHECK_DICE_GENERATED"));assertEquals(1,f.event("WORK_RESOLVED"));
    }
    @Test void concurrentConfirmTimeoutAndRerollNeverDoubleResolve()throws Exception{
        f.sweetie(true);var c=work();var request=body(c);var pool=Executors.newFixedThreadPool(3);var go=new CountDownLatch(1);
        try{var tasks=List.<Runnable>of(()->f.checks.confirm(f.game,c.getCheckId(),request,"first"),()->f.reroll(c),()->f.checks.maintain(c.getCheckId(),false));var futures=new ArrayList<Future<?>>();
            for(var task:tasks)futures.add(pool.submit(()->{go.await();try{task.run();}catch(BusinessException conflict){assertTrue(Set.of(ErrorCode.GAME_STATE_VERSION_EXPIRED,ErrorCode.CHECK_ALREADY_COMPLETED,ErrorCode.CHECK_AUTHORIZATION_EXPIRED).contains(conflict.getErrorCode()));}return null;}));go.countDown();for(var task:futures)task.get(30,TimeUnit.SECONDS);
        }finally{pool.shutdownNow();}
        var active=f.checks.get(f.game,"first");if(active!=null){if(active.getCurrentRoll()==null)active=draw(active);confirm(active);}assertEquals(1,f.event("WORK_RESOLVED"));assertEquals(1,f.event("CHECK_RESOLVED"));
    }
    @Test void oldRoundNewIdAndChangedFingerprintCannotConfirmOrRandomize(){
        f.sweetie(true);var c=work();var request=body(c);var first=f.checks.draw(f.game,c.getCheckId(),request,"first");var free=f.reroll(c);String before=fingerprint();
        assertEquals(json(first),json(f.checks.draw(f.game,c.getCheckId(),request,"first")));assertEquals(before,fingerprint());
        assertEquals(ErrorCode.REQUEST_ID_CONFLICT,assertThrows(BusinessException.class,()->f.checks.draw(f.game,c.getCheckId(),new ServerDiceRequest(request.requestId(),free.getStateVersion(),free.getAuthorizationRound()),"first")).getErrorCode());
        assertThrows(BusinessException.class,()->f.checks.confirm(f.game,c.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),free.getStateVersion(),0),"first"));assertEquals(before,fingerprint());
    }
    @Test void taskAndRecruitOnlySettleAfterConfirmAndTaskStillRequiresSubmit(){
        long q=f.accept("OFFICIAL_QUEST_013");f.at("SUGARCUBE_CORNER",8);var c=prepare("QUEST_SOCIAL_CHECK",Map.of("questId",q,"attributeType","SOCIAL"));hong();c=f.checks.get(f.game,"first");assertEquals(0,f.event("CHECK_RESOLVED"));var result=confirm(c);assertTrue(result.getCheckResult().getSuccess());assertEquals("READY_TO_SUBMIT",s(f.store.one("SELECT status FROM player_quest WHERE game_id=? AND quest_id=?",f.game,q),"status"));assertEquals(0,f.event("QUEST_COMPLETED"));
        f.at("PARTNER_SUMMON",8);c=prepare("DRAW_PARTNER_OFFER",Map.of());assertNull(f.rewards.head(f.game));result=confirm(c);assertNotNull(result.getPartnerOfferId());assertNotNull(f.rewards.head(f.game));assertEquals(0,n(f.store.one("SELECT COUNT(*) c FROM player_partner WHERE game_id=?",f.game),"c"));
    }
    @Test void forestFixedSixIsDirectionWithoutAttributeAndChargesOnlyOnce(){
        long from=n(f.store.one("SELECT id FROM map_cell WHERE map_id=1 AND cell_code='B19'"),"id"),target=n(f.store.one("SELECT id FROM map_cell WHERE map_id=1 AND cell_code='B20'"),"id");
        f.store.jdbc().update("UPDATE game_player SET current_cell_id=?,current_speed_points=4 WHERE id=?",from,f.first);var c=prepare("MOVE_ONE_STEP",Map.of("targetCellId",target));hong();c=f.checks.get(f.game,"first");assertNull(c.getAttributeType());assertNull(c.getDifficulty());assertEquals(6,point(c));assertEquals(3,n(f.store.player(f.game,f.first),"current_speed_points"));
        var result=confirm(c);assertNull(result.getCheckResult());assertNotNull(result.getMovement());assertEquals(6,result.getEffectiveDice());assertEquals(3,n(f.store.player(f.game,f.first),"current_speed_points"));assertEquals(1,f.event("FOREST_MOVE_RESOLVED"));assertEquals(0,f.event("CHECK_RESOLVED"));
    }
    @Test void confirmEventFailureRollsBackAndSameRequestCanRetry(){
        var c=work();var request=body(c);String before=fingerprint();String name="deny_finish_"+f.game;
        f.store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+name+" CHECK(game_id<>"+f.game+" OR event_type<>'WORK_RESOLVED')");
        try{assertThrows(RuntimeException.class,()->f.checks.confirm(f.game,c.getCheckId(),request,"first"));assertEquals(before,fingerprint());}finally{f.store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+name);}
        var result=f.checks.confirm(f.game,c.getCheckId(),request,"first");assertEquals(raw(c),result.getSubmittedDice());assertEquals(1,f.event("WORK_RESOLVED"));assertEquals(1,f.event("CHECK_DICE_GENERATED"));
    }
    @Test void concurrentDrawWithNewIdsOnlyGeneratesOnePointAndStaleClientCanRecover()throws Exception{
        f.sweetie(true);var free=f.reroll(work());var a=body(free);var b=body(free);var pool=Executors.newFixedThreadPool(2);
        try{var tasks=List.of(pool.submit(()->drawOrStale(free,a)),pool.submit(()->drawOrStale(free,b)));for(var task:tasks)task.get(30,TimeUnit.SECONDS);}finally{pool.shutdownNow();}
        var fresh=f.checks.get(f.game,"first");assertNotNull(fresh.getCurrentRoll());assertEquals(2,f.event("CHECK_DICE_GENERATED"));String point=json(fresh.getCurrentRoll());assertEquals(point,json(draw(fresh).getCurrentRoll()));confirm(fresh);
    }
    void drawOrStale(PendingCheckVO c,ServerDiceRequest request){try{f.checks.draw(f.game,c.getCheckId(),request,"first");}catch(BusinessException stale){assertEquals(ErrorCode.GAME_STATE_VERSION_EXPIRED,stale.getErrorCode());}}
    @Test void afterDrawHongOnlyChangesCurrentBusiness(){
        var c=work();hong();var latest=f.checks.get(f.game,"first");assertEquals(raw(c),raw(latest));assertEquals(6,point(latest));confirm(latest);
        var next=work();assertEquals(raw(next),point(next));assertNull(next.getCurrentRoll().get("fixedEffectSource"));assertThrows(BusinessException.class,()->hong());confirm(next);
    }
    @Test void forgedPlayerCannotDrawConfirmOrReadOthersPending(){
        var c=work();String before=fingerprint();assertEquals(ErrorCode.AUTH_PERMISSION_DENIED,assertThrows(BusinessException.class,()->f.checks.draw(f.game,c.getCheckId(),body(c),"second")).getErrorCode());assertEquals(ErrorCode.AUTH_PERMISSION_DENIED,assertThrows(BusinessException.class,()->f.checks.confirm(f.game,c.getCheckId(),body(c),"second")).getErrorCode());assertNull(f.checks.get(f.game,"second"));assertEquals(before,fingerprint());
    }
    @Test void lateHeartbeatKeepsPointSnapshotAndExpiry(){
        var c=work();var request=new com.ariaplume.es.game.dto.PlayerConnectionRequest();request.setClientInstanceId(UUID.randomUUID().toString());f.games.updatePlayerConnection(f.game,f.first,true,request,"first");var fresh=f.checks.get(f.game,"first");assertEquals(json(c.getCurrentRoll()),json(fresh.getCurrentRoll()));assertEquals(c.getExpiresAt(),fresh.getExpiresAt());assertEquals(c.getAttributeValue(),fresh.getAttributeValue());confirm(fresh);
    }
    @Test void multiAttributeQuestPreviewUsesReadOnlyQueries(){
        long q=f.accept("OFFICIAL_QUEST_049");f.at("CANTERLOT_TRAIN_STATION",8);String before=fingerprint();
        var preview=f.checks.preview(f.game,"QUEST_SOCIAL_CHECK",q,null,null,null,"first");assertEquals(3,((List<?>)preview.get("attributeOptions")).size());assertEquals(false,preview.get("canStart"));assertEquals(before,fingerprint());
    }
}
