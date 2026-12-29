package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.map.*;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.rule.check.dto.RequestCheckReroll;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

// 只使用正式配置的隔离副本；故障通过真实数据库约束注入，绝不访问运行库。
@SpringBootTest(properties={"es.engine.map-id=1","es.engine.batch=CORE_9_PUBLIC_SHOP","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EngineRailwayForestIntegrationTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource movementDataSource()throws Exception{return EngineTestDatabase.create();}}
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired EngineQueries queries;
    @Autowired EngineMapRules maps;
    @Autowired PendingGameCheckMapper pending;
    @Autowired com.ariaplume.es.game.engine.check.EngineCheckContext context;
    @Autowired com.ariaplume.es.game.engine.check.EnginePendingVersions versions;
    @Autowired com.ariaplume.es.game.engine.turn.EngineMaintenance maintenance;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();}
    long cell(String code){return n(store.one("SELECT id FROM map_cell WHERE map_id=1 AND cell_code=?",code),"id");}
    void at(String code){store.jdbc().update("UPDATE game_player SET current_cell_id=?,current_speed_points=20,coins=8 WHERE id=?",cell(code),f.first);}
    long speed(){return n(store.player(f.game,f.first),"current_speed_points");}
    long coins(){return n(store.player(f.game,f.first),"coins");}
    PendingCheckVO forest(){return f.act("MOVE_ONE_STEP",Map.of("targetCellId",cell("B20"))).getPendingCheck();}
    void concurrent(Runnable work)throws Exception{var pool=Executors.newFixedThreadPool(2);try{var a=pool.submit(work);var b=pool.submit(work);a.get(30,TimeUnit.SECONDS);b.get(30,TimeUnit.SECONDS);}finally{pool.shutdownNow();}}
    void failureConstraint(String name,String type){store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+name+" CHECK(game_id<>"+f.game+" OR event_type<>'"+type+"')");}
    void drop(String name){store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+name);}

    @Test void railwayOnlyDirectAndThreeHopsPayExactlyThree(){
        at("A15");long before=f.count("ARRIVE_CELL");
        assertFalse(queries.movable(f.game,f.first).stream().anyMatch(x->x.getCellId()==cell("F4")));
        var targets=queries.movable(f.game,f.first,"USE_RAILWAY");assertTrue(targets.stream().anyMatch(x->x.getCellId()==cell("F4")));
        targets.forEach(x->{assertEquals(1,x.getCostCoins());assertEquals(1,x.getCostSpeed());assertFalse(x.getRequiresRoll());});
        String unchanged=f.fingerprint();assertThrows(BusinessException.class,()->f.act("MOVE_ONE_STEP",Map.of("targetCellId",cell("F4"))));assertEquals(unchanged,f.fingerprint());
        for(String target:List.of("F4","E8","D1")){var response=f.act("USE_RAILWAY",Map.of("targetCellId",cell(target)));assertEquals(1,response.getMovement().getCostCoins());assertEquals(coins(),response.getMovement().getCoinsAfter().longValue());assertEquals("MOVED",response.getMovement().getMovementOutcome());}
        assertEquals(5,coins());assertEquals(17,speed());assertEquals(before+3,f.count("ARRIVE_CELL"));
        assertEquals(0,n(store.one("SELECT COUNT(*) c FROM player_effect_state WHERE game_id=? AND special_effect_id='EGG_WHITE_FREE_RAILWAY_2'",f.game),"c"));
    }
    @Test void railwayAllThirteenConnectionsBidirectionalAndNoFreeCharacter(){
        var config=store.config(f.game,ResourceKind.CHARACTER,105);config.put("skill_effect_id","EGG_WHITE_FREE_RAILWAY_2");
        store.jdbc().update("UPDATE game_copy_character SET config_json=? WHERE game_id=? AND source_id=105",json(config),f.game);
        var edges=store.configs(f.game,ResourceKind.EDGE,true).stream().filter(e->"STATION_ROUTE".equals(s(e,"edge_type"))).toList();assertEquals(13,edges.size());
        for(var e:edges)for(boolean reverse:List.of(false,true)){
            long from=n(e,reverse?"to_cell_id":"from_cell_id"),target=n(e,reverse?"from_cell_id":"to_cell_id");
            store.jdbc().update("UPDATE game_player SET current_cell_id=?,current_speed_points=2,coins=2 WHERE id=?",from,f.first);
            assertTrue(queries.movable(f.game,f.first,"USE_RAILWAY").stream().anyMatch(x->x.getCellId()==target));
            f.act("USE_RAILWAY",Map.of("targetCellId",target));assertEquals(1,coins());assertEquals(1,speed());
        }
        assertEquals(0,n(store.one("SELECT COUNT(*) c FROM player_effect_state WHERE game_id=?",f.game),"c"));
    }
    @Test void illegalRailwayNonStationFarStationAndResourceFailureAreAtomic(){
        for(String from:List.of("A10","A15")){at(from);String before=f.fingerprint();assertThrows(BusinessException.class,()->f.act("USE_RAILWAY",Map.of("targetCellId",cell("D1"))));assertEquals(before,f.fingerprint());}
        at("A15");for(String col:List.of("coins","current_speed_points")){store.jdbc().update("UPDATE game_player SET "+col+"=0 WHERE id=?",f.first);String before=f.fingerprint();assertTrue(queries.movable(f.game,f.first,"USE_RAILWAY").isEmpty());assertThrows(BusinessException.class,()->f.act("USE_RAILWAY",Map.of("targetCellId",cell("F4"))));assertEquals(before,f.fingerprint());at("A15");}
        assertEquals(ErrorCode.PARAM_INVALID,assertThrows(BusinessException.class,()->queries.movable(f.game,f.first,"PATH")).getErrorCode());
    }
    @Test void railwayResponseUsesFinalRewardBalanceButFareRemainsOne(){
        long quest=f.id("OFFICIAL_QUEST_015");var cfg=store.config(f.game,ResourceKind.QUEST,quest);
        // 只为服务层响应时序构造隔离目标，不写公共模板，也不开放新的正式任务。
        cfg.put("required_cell_tag","CANTERLOT_TRAIN_STATION");cfg.put("reward_coins",2);cfg.put("reward_prestige",0);cfg.put("required_attribute_type",null);cfg.put("required_attribute_value",null);
        store.jdbc().update("UPDATE game_copy_quest SET config_json=? WHERE game_id=? AND source_id=?",json(cfg),f.game,quest);
        f.accept(quest);at("A15");var result=f.act("USE_RAILWAY",Map.of("targetCellId",cell("F4")));
        assertEquals("READY_TO_SUBMIT",f.view(quest).getStatus());assertEquals(7,coins());assertFalse(result.getQuestUpdates().isEmpty());f.claim(quest);assertEquals(9,coins());
        assertEquals(1,result.getMovement().getCostCoins());assertEquals(7,result.getMovement().getCoinsAfter().longValue());
    }
    @Test void entersForestDirectlyAndExitUsesPending(){
        var crossing=store.configs(f.game,ResourceKind.EDGE,true).stream().filter(e->n(e,"passable")==1 && !"STATION_ROUTE".equals(s(e,"edge_type")) && tag(store.config(f.game,ResourceKind.CELL,n(e,"from_cell_id")),"MAZE")!=tag(store.config(f.game,ResourceKind.CELL,n(e,"to_cell_id")),"MAZE")).findFirst().orElseThrow();
        long a=n(crossing,"from_cell_id"),b=n(crossing,"to_cell_id");if(tag(store.config(f.game,ResourceKind.CELL,a),"MAZE")){long t=a;a=b;b=t;}
        store.jdbc().update("UPDATE game_player SET current_cell_id=? WHERE id=?",a,f.first);
        assertNotNull(f.act("MOVE_ONE_STEP",Map.of("targetCellId",b)).getMovement());
        var prepared=f.act("MOVE_ONE_STEP",Map.of("targetCellId",a));assertNull(prepared.getMovement());assertEquals("FOREST_MOVE",prepared.getPendingCheck().getBusinessType());
        assertEquals(a,f.finish(prepared.getPendingCheck(),3).getMovement().getActualTargetCellId());
    }
    @ParameterizedTest @ValueSource(strings={"B16","B19","B22"})
    void allBuildingsUseMazeNotEverfree(String code){
        at(code);assertTrue(maps.forest(f.game,f.first));assertFalse(tag(store.config(f.game,ResourceKind.CELL,cell(code)),"EVERFREE"));
        var next=queries.movable(f.game,f.first).get(0);assertTrue(next.getRequiresRoll());
        var p=f.act("MOVE_ONE_STEP",Map.of("targetCellId",next.getCellId())).getPendingCheck();assertEquals("FOREST_MOVE",p.getBusinessType());assertEquals(19,speed());assertEquals(cell(code),n(store.player(f.game,f.first),"current_cell_id"));
    }
    @ParameterizedTest @ValueSource(ints={1,2,3,4,5,6})
    void directionDiceUsesActualDestinationWithoutAttributeLog(int dice){
        at("B19");long arrival=f.count("ARRIVE_CELL"),logs=n(store.one("SELECT COUNT(*) c FROM game_check_log WHERE game_id=?",f.game),"c");
        var p=forest();assertNull(p.getAttributeType());assertNull(p.getAttributeValue());assertNull(p.getDifficulty());assertEquals(19,speed());
        var result=f.finish(p,dice);long expected=dice==1?cell("B11"):dice==6?cell("B29"):cell("B20");
        assertEquals(expected,result.getMovement().getActualTargetCellId());assertEquals(cell("B20"),result.getMovement().getRequestedTargetCellId());assertNull(result.getCheckResult());assertEquals(dice,result.getEffectiveDice());
        assertEquals(19,speed());assertEquals(arrival+1,f.count("ARRIVE_CELL"));assertEquals(logs,n(store.one("SELECT COUNT(*) c FROM game_check_log WHERE game_id=?",f.game),"c"));assertEquals(0,f.count("CHECK_RESOLVED"));
    }
    @ParameterizedTest @ValueSource(strings={"NO_CELL","NO_ROAD","ROAD_CLOSED","GAP","REQUIRED_ITEM_MISSING","CELL_BLOCKED"})
    void illegalDeviationStaysAndChargesOnce(String reason){
        at("B19");long from=cell("B19"),left=cell("B11");var p=forest();String sql=null;Object old=null;long edge=0;
        if(Set.of("NO_ROAD","ROAD_CLOSED","GAP","REQUIRED_ITEM_MISSING").contains(reason)){edge=n(store.one("SELECT id FROM map_edge WHERE map_id=1 AND ((from_cell_id=? AND to_cell_id=?) OR (from_cell_id=? AND to_cell_id=?))",from,left,left,from),"id");}
        if("NO_CELL".equals(reason)){sql="UPDATE map_cell SET q=? WHERE id="+left;old=store.one("SELECT q FROM map_cell WHERE id=?",left).get("q");store.jdbc().update(sql,999);}
        if("NO_ROAD".equals(reason)){sql="UPDATE map_edge SET to_cell_id=? WHERE id="+edge;old=store.one("SELECT to_cell_id FROM map_edge WHERE id=?",edge).get("to_cell_id");store.jdbc().update(sql,cell("A10"));}
        if(Set.of("ROAD_CLOSED","GAP").contains(reason)){sql="UPDATE map_edge SET passable=? WHERE id="+edge;old=1;store.jdbc().update(sql,0);}
        if("REQUIRED_ITEM_MISSING".equals(reason)){sql="UPDATE map_edge SET required_item_id=? WHERE id="+edge;old=null;store.jdbc().update(sql,1003);}
        if("CELL_BLOCKED".equals(reason))store.insert("INSERT INTO game_map_effect_state(game_id,map_id,source_player_id,target_cell_id,special_effect_id,status,start_round,start_turn_seq) VALUES(?,1,?,?,'SOMBRA_STORM_BLOCK_CELL','ACTIVE',1,1)",f.game,f.second,left);
        long arrivals=f.count("ARRIVE_CELL");
        try{var result=f.finish(p,1);assertEquals("STAYED",result.getMovement().getMovementOutcome());assertEquals(from,result.getMovement().getActualTargetCellId());assertEquals("GAP".equals(reason)?"ROAD_CLOSED":reason,result.getMovement().getStayReason());assertEquals(19,speed());assertEquals(arrivals,f.count("ARRIVE_CELL"));}
        finally{if(sql!=null)store.jdbc().update(sql,old);}
    }
    @Test void pendingWithZeroSpeedStillConfirmsAndOtherActionsRemainBlocked(){
        at("B19");store.jdbc().update("UPDATE game_player SET current_speed_points=1 WHERE id=?",f.first);var p=forest();assertEquals(0,speed());
        assertTrue(queries.movable(f.game,f.first).isEmpty());assertTrue(queries.movable(f.game,f.first,"USE_RAILWAY").isEmpty());
        assertEquals(ErrorCode.CHECK_ROLL_PENDING,assertThrows(BusinessException.class,()->f.act("END_TURN",Map.of())).getErrorCode());
        f.finish(p,3);assertEquals(0,speed());
    }
    @Test void fixedSixConsumedOnceAndFreePaidRerollDoNotRechargeMovement(){
        f.partner("SWEETIE_BELLE");at("B19");var original=store.rows("SELECT * FROM game_runtime_effect WHERE game_id=?",f.game);var p=f.act("MOVE_ONE_STEP",Map.of("targetCellId",cell("B20"),"diceProtocol","SERVER_DICE_V1")).getPendingCheck();f.act("USE_CHARACTER_SKILL",Map.of());p=f.checks.get(f.game,"first");assertEquals(6,n(p.getCurrentRoll(),"effectiveDice"));
        var request=new RequestCheckReroll(UUID.randomUUID().toString(),p.getStateVersion(),0);
        var free=f.checks.reroll(f.game,p.getCheckId(),request,"first");assertEquals(json(free),json(f.checks.reroll(f.game,p.getCheckId(),request,"first")));
        var drawn=f.checks.draw(f.game,p.getCheckId(),new com.ariaplume.es.rule.check.dto.ServerDiceRequest(UUID.randomUUID().toString(),free.getStateVersion(),1),"first");long social=n(store.player(f.game,f.first),"current_social_points");var paid=f.checks.reroll(f.game,p.getCheckId(),new RequestCheckReroll(UUID.randomUUID().toString(),drawn.getStateVersion(),1),"first");assertEquals(social-1,n(store.player(f.game,f.first),"current_social_points"));assertEquals(19,speed());
        var latest=f.checks.draw(f.game,p.getCheckId(),new com.ariaplume.es.rule.check.dto.ServerDiceRequest(UUID.randomUUID().toString(),paid.getStateVersion(),2),"first");assertNull(latest.getCurrentRoll().get("fixedEffectSource"));var body=new com.ariaplume.es.rule.check.dto.ServerDiceRequest(UUID.randomUUID().toString(),latest.getStateVersion(),2);var result=f.checks.confirm(f.game,p.getCheckId(),body,"first");assertEquals((int)n(latest.getCurrentRoll(),"rawDice"),result.getEffectiveDice());assertEquals(json(result),json(f.checks.confirm(f.game,p.getCheckId(),body,"first")));
        assertEquals(19,speed());assertEquals(original.size(),store.rows("SELECT * FROM game_runtime_effect WHERE game_id=?",f.game).size());assertEquals(1,f.count("FOREST_DIRECTION_ROLLED"));
    }
    @Test void noIntermediatePayloadOrIllegalPreparationCanConsumeAnything(){
        at("B19");for(var payload:List.of(Map.<String,Object>of("targetCellId",cell("B20"),"dice",6),Map.<String,Object>of("targetCellId",cell("A10")),Map.<String,Object>of("targetCellId",100039.5),Map.<String,Object>of("targetCellId",0))){String before=f.fingerprint();assertThrows(BusinessException.class,()->f.act("MOVE_ONE_STEP",payload));assertEquals(before,f.fingerprint());}
    }
    @Test void prepareAndFinalEventFailureRollbackAndRetry(){
        at("B19");var body=f.request("MOVE_ONE_STEP",Map.of("targetCellId",cell("B20")));String before=f.fingerprint(),name="forest_prepare_"+f.game;
        failureConstraint(name,"FOREST_MOVE_PREPARED");try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,body,"first"));}finally{drop(name);}assertEquals(before,f.fingerprint());
        var p=f.games.submitAction(f.game,body,"first").getPendingCheck();assertEquals(json(p),json(f.games.submitAction(f.game,body,"first").getPendingCheck()));
        var roll=f.rollBody(p,3);before=f.fingerprint();name="forest_final_"+f.game;failureConstraint(name,"FOREST_MOVE_RESOLVED");try{assertThrows(RuntimeException.class,()->f.checks.roll(f.game,p.getCheckId(),roll,"first"));}finally{drop(name);}assertEquals(before,f.fingerprint());
        f.checks.roll(f.game,p.getCheckId(),roll,"first");assertEquals(cell("B20"),n(store.player(f.game,f.first),"current_cell_id"));assertEquals(19,speed());
    }
    @Test void concurrentPrepareConfirmAndRailwayRetriesPublishOnce()throws Exception{
        at("A15");var rail=f.request("USE_RAILWAY",Map.of("targetCellId",cell("F4")));concurrent(()->f.games.submitAction(f.game,rail,"first"));assertEquals(7,coins());assertEquals(19,speed());
        at("B19");var prepare=f.request("MOVE_ONE_STEP",Map.of("targetCellId",cell("B20")));concurrent(()->f.games.submitAction(f.game,prepare,"first"));var p=f.checks.get(f.game,"first");var roll=f.rollBody(p,3);concurrent(()->f.checks.roll(f.game,p.getCheckId(),roll,"first"));assertEquals(19,speed());assertEquals(1,f.count("FOREST_MOVE_RESOLVED"));
    }
    @Test void requestConflictsAndLatestAuthorizationAreEnforced(){
        at("B19");f.partner("SWEETIE_BELLE");var p=forest();var old=f.rollBody(p,3);var free=f.checks.reroll(f.game,p.getCheckId(),new RequestCheckReroll(UUID.randomUUID().toString(),p.getStateVersion(),0),"first");
        assertThrows(BusinessException.class,()->f.checks.roll(f.game,p.getCheckId(),old,"first"));
        var body=f.rollBody(free,3);f.checks.roll(f.game,p.getCheckId(),body,"first");body.setDice(4);assertEquals(ErrorCode.REQUEST_ID_CONFLICT,assertThrows(BusinessException.class,()->f.checks.roll(f.game,p.getCheckId(),body,"first")).getErrorCode());
    }
    @Test void heartbeatVersionSyncAndTimeoutKeepDirectionSnapshot(){
        at("B19");var p=forest();String snapshot=pending.selectById(p.getCheckId()).getPreparationJson();
        f.scoped("VERSION_TEST",()->versions.increment(f.game,-1));var current=f.checks.get(f.game,"first");assertEquals(p.getStateVersion()+1,current.getStateVersion());assertEquals(snapshot,pending.selectById(p.getCheckId()).getPreparationJson());
        store.jdbc().update("UPDATE pending_game_check SET expires_at=? WHERE id=?",LocalDateTime.now().minusSeconds(1),p.getCheckId());f.checks.maintain(p.getCheckId(),false);
        assertEquals("COMPLETED",pending.selectById(p.getCheckId()).getStatus());assertTrue(pending.selectById(p.getCheckId()).getFallbackUsed());assertEquals(19,speed());assertEquals(1,f.count("FOREST_MOVE_RESOLVED"));f.checks.maintain(p.getCheckId(),false);assertEquals(1,f.count("FOREST_MOVE_RESOLVED"));
    }
    @Test void damageScanDoesNotMisclassifyDirectionAndGetIsReadOnly(){
        at("B19");var p=forest();assertNull(context.damage(pending.selectById(p.getCheckId())));assertTrue(pending.selectDamagedPage(0L,100).stream().noneMatch(x->x.getId().equals(p.getCheckId())));
        String before=f.fingerprint();f.checks.get(f.game,"first");queries.view(f.game,f.first);assertEquals(before,f.fingerprint());
    }
    @Test void legacyBatchManifestAndHistoricalReplyAreNotRewritten(){
        at("A15");String manifest=text(store.state(f.game).get("admission_json"));var r=f.request("USE_RAILWAY",Map.of("targetCellId",cell("F4")));var paid=f.games.submitAction(f.game,r,"first");
        assertEquals(json(paid),json(f.games.submitAction(f.game,r,"first")));assertEquals(manifest,text(store.state(f.game).get("admission_json")));

    }
    @Test void historicalFreeRailwayReceiptKeepsMissingNewFieldsAndNeverChargesAgain(){
        at("A15");var request=f.request("USE_RAILWAY",Map.of("targetCellId",cell("F4")));var first=f.games.submitAction(f.game,request,"first");
        var historical=object(json(first));var moved=object(historical.get("movement"));for(String key:List.of("costCoins","coinsAfter","movementOutcome","stayReason"))moved.remove(key);historical.put("movement",moved);
        store.jdbc().update("UPDATE game_request_dedup SET response_json=? WHERE game_id=? AND player_id=? AND request_id=?",json(historical),f.game,f.first,request.getRequestId());
        long version=f.version(),balance=coins();var replay=object(json(f.games.submitAction(f.game,request,"first")));
        assertEquals(historical,replay);assertEquals(balance,coins());assertEquals(version,f.version());
    }
    @Test void requestedForestDestinationCannotAdvanceArrivalQuestButActualOneCan(){
        f.partner("PRINCESS_LUNA");long quest=f.id("OFFICIAL_QUEST_018");f.accept(quest);at("B21");
        assertEquals("TREE_OF_HARMONY",s(store.config(f.game,ResourceKind.QUEST,quest),"required_cell_tag"));
        var p=f.act("MOVE_ONE_STEP",Map.of("targetCellId",cell("B22"))).getPendingCheck();f.finish(p,1);assertEquals(0,f.view(quest).getProgress());
        at("B21");p=f.act("MOVE_ONE_STEP",Map.of("targetCellId",cell("B22"))).getPendingCheck();var completed=f.finish(p,3);
        assertEquals("READY_TO_SUBMIT",f.view(quest).getStatus());assertFalse(completed.getQuestUpdates().isEmpty());
    }
    @Test void noActualPositionChangeDoesNotResetStayOrOtherTaskProgress(){
        long stay=f.id("OFFICIAL_QUEST_014");f.accept(stay);f.cycle();f.cycle();assertEquals(1,f.view(stay).getProgress());long arrivals=f.count("ARRIVE_CELL"),reset=f.count("QUEST_PROGRESS_RESET");
        long here=n(store.player(f.game,f.first),"current_cell_id");f.scoped("NO_MOVE",()->assertFalse(f.facts.position(f.game,f.first,here,"FOREST_MOVE",Map.of())));
        assertEquals(1,f.view(stay).getProgress());assertEquals(arrivals,f.count("ARRIVE_CELL"));assertEquals(reset,f.count("QUEST_PROGRESS_RESET"));
    }
    @Test void paidRerollEventFailureRollsBackFeeChainExpiryAndLedger(){
        at("B19");f.partner("SWEETIE_BELLE");var p=forest();var free=f.checks.reroll(f.game,p.getCheckId(),new RequestCheckReroll(UUID.randomUUID().toString(),p.getStateVersion(),0),"first");
        var request=new RequestCheckReroll(UUID.randomUUID().toString(),free.getStateVersion(),1);String before=f.fingerprint(),clock=json(store.clock(f.game,f.first));
        String name="forest_reroll_"+f.game;store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+name+" CHECK(operation_id<>'"+request.requestId()+"' OR event_type<>'CHECK_REROLL_AUTHORIZED')");try{assertThrows(RuntimeException.class,()->f.checks.reroll(f.game,p.getCheckId(),request,"first"));}finally{drop(name);}
        assertEquals(before,f.fingerprint());assertEquals(clock,json(store.clock(f.game,f.first)));var paid=f.checks.reroll(f.game,p.getCheckId(),request,"first");assertEquals(2,paid.getAuthorizationRound());
    }
    @Test void offlineMaintenanceCompletesDirectionAndUsesOriginalTurnEndingPolicy(){
        at("B19");var p=forest();store.jdbc().update("UPDATE game_player SET is_connected=0,disconnected_at=? WHERE game_id=? AND id=?",LocalDateTime.now().minusSeconds(30),f.game,f.first);
        maintenance.advance(f.game);assertEquals("COMPLETED",pending.selectById(p.getCheckId()).getStatus());assertTrue(pending.selectById(p.getCheckId()).getFallbackUsed());assertEquals(1,f.count("FOREST_MOVE_RESOLVED"));assertNotEquals(f.first,n(store.state(f.game),"current_player_id"));
    }
    @Test void timeoutAndFinalConfirmationCompeteWithoutDuplicateDirectionSettlement()throws Exception{
        at("B19");var p=forest();store.jdbc().update("UPDATE pending_game_check SET expires_at=? WHERE id=?",LocalDateTime.now().minusSeconds(1),p.getCheckId());var roll=f.rollBody(p,3);var pool=Executors.newFixedThreadPool(2);
        try{var timeout=pool.submit(()->f.checks.maintain(p.getCheckId(),false));var client=pool.submit(()->{try{f.checks.roll(f.game,p.getCheckId(),roll,"first");}catch(BusinessException e){assertTrue(Set.of(ErrorCode.CHECK_ALREADY_COMPLETED,ErrorCode.GAME_STATE_VERSION_EXPIRED).contains(e.getErrorCode()));}});timeout.get(30,TimeUnit.SECONDS);client.get(30,TimeUnit.SECONDS);}finally{pool.shutdownNow();}
        assertEquals("COMPLETED",pending.selectById(p.getCheckId()).getStatus());assertEquals(1,f.count("FOREST_MOVE_RESOLVED"));assertEquals(19,speed());
    }
}
