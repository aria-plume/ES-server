package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.reward.EngineRewards;
import com.ariaplume.es.game.service.GameService;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import javax.sql.DataSource;
import java.util.*;
import java.util.concurrent.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

// 真实服务、SQL、事务和幂等账本；资源及位置的准备只发生在隔离夹具，不代表HTTP闭环。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EngineQuest052IntegrationTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource quest052DataSource() throws Exception { return EngineTestDatabase.create(); }
    }
    @Autowired EngineStore store;
    @Autowired EngineInitializer initializer;
    @Autowired GameService games;
    @Autowired EngineQuests quests;
    @Autowired EngineQueries queries;
    @Autowired EngineDecks decks;
    @Autowired EngineRewards rewards;
    @Autowired EngineFacts facts;
    @Autowired QuestRewardItemEventService events;
    @Autowired PlatformTransactionManager transactions;
    @MockitoBean CurrentUserProvider users;
    long game,first,second,quest,instance;

    @BeforeEach void start() {
        long room=room();game=initializer.expiredRoom(room);first=n(store.state(game),"current_player_id");
        second=n(store.one("SELECT id FROM game_player WHERE game_id=? AND id<>?",game,first),"id");
        when(users.getCurrentUserId("first")).thenReturn(n(store.player(game,first),"user_id"));
        when(users.getCurrentUserId("second")).thenReturn(n(store.player(game,second),"user_id"));
        store.jdbc().update("UPDATE game_player SET initial_character_id=CASE WHEN id=? THEN 105 ELSE 109 END WHERE game_id=?",first,game);
        quest=n(store.one("SELECT source_id FROM game_copy_quest WHERE game_id=? AND logical_code='OFFICIAL_QUEST_052'",game),"source_id");
        store.jdbc().update("UPDATE game_player SET coins=30,current_social_points=20,current_speed_points=20 WHERE game_id=?",game);
    }
    long room() {
        long a=store.insert("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','甲')","q052_"+UUID.randomUUID());
        long b=store.insert("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','乙')","q052_"+UUID.randomUUID());
        long room=store.insert("INSERT INTO room(room_name,owner_user_id,status,character_selection_deadline) VALUES('052隔离',?,'CHARACTER_SELECTING',?)",a,java.time.LocalDateTime.now().minusSeconds(1));
        store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,1,'OWNER','READY',105)",room,a);
        store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,2,'MEMBER','READY',109)",room,b);
        return room;
    }
    void accept() {
        scope("ISOLATED_OFFER",()->EngineTestDatabase.offerFixture(store,decks,game,quest));
        act("ACCEPT_QUEST",Map.of("questId",quest));instance=n(store.one("SELECT id FROM player_quest WHERE game_id=? AND quest_id=?",game,quest),"id");
    }
    void market(){store.jdbc().update("UPDATE game_player SET current_cell_id=90000102 WHERE id=?",first);}
    GameActionRequest request(String action,Map<String,Object> payload) {var r=new GameActionRequest();r.setRequestId(UUID.randomUUID().toString());r.setPlayerId(first);r.setStateVersion(n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version"));r.setActionType(action);r.setPayload(payload);return r;}
    com.ariaplume.es.game.vo.GameActionResponse act(String action,Map<String,Object> payload){return games.submitAction(game,request(action,payload),"first");}
    long shelf(int price) {
        return n(store.rows("SELECT * FROM shop_shelf WHERE game_id=? ORDER BY id",game).stream().filter(s->n(store.config(game,ResourceKind.ITEM,n(s,"item_id")),"buy_price")==price).findFirst().orElseThrow(),"id");
    }
    void prepareShelf(int... prices) {
        // 仅隔离测试确定性摆放现有真实牌，不改变正式标价或玩家任务进度。
        store.jdbc().update("DELETE FROM shop_shelf WHERE game_id=?",game);
        store.jdbc().update("UPDATE game_item_card SET card_status='DECK',deck_position=NULL,owner_player_id=NULL,shop_shelf_id=NULL,player_item_id=NULL WHERE game_id=? AND card_status IN('DECK','SHELF')",game);
        for(int i=0;i<prices.length;i++) {
            final int price=prices[i];var card=store.rows("SELECT * FROM game_item_card WHERE game_id=? AND card_status='DECK' ORDER BY id",game).stream().filter(c->n(store.config(game,ResourceKind.ITEM,n(c,"item_id")),"buy_price")==price).findFirst().orElseThrow();
            long shelf=store.insert("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,?,?,?,?)",game,EngineAdmission.publicShop(store.state(game))?null:90000102L,i+1,n(card,"item_id"),n(card,"id"));
            store.changed("UPDATE game_item_card SET card_status='SHELF',shop_shelf_id=? WHERE id=?",shelf,n(card,"id"));
        }
        var remaining=store.rows("SELECT id FROM game_item_card WHERE game_id=? AND card_status='DECK' ORDER BY id",game);
        for(int i=0;i<remaining.size();i++)store.changed("UPDATE game_item_card SET deck_position=? WHERE id=?",i,n(remaining.get(i),"id"));
    }
    com.ariaplume.es.game.vo.GameActionResponse buy(int price){return act("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf(price)));}
    QuestUpdateVO snapshot(){return quests.snapshot(game,first,instance);}
    com.ariaplume.es.game.vo.GameActionResponse claim(){assertEquals("READY_TO_SUBMIT",snapshot().getStatus());return act("SUBMIT_QUEST",Map.of("playerQuestId",instance));}
    void scope(String action,Runnable run) {new TransactionTemplate(transactions).executeWithoutResult(tx->{try(var scope=GameOperationEventScope.open(game,UUID.randomUUID().toString(),action,"PLAYER",n(store.player(game,first),"user_id"))){run.run();events.flush(scope);}});}
    long count(String table){return n(store.one("SELECT COUNT(*) c FROM "+table+" WHERE game_id=?",game),"c");}

    @Test void actualTwoTwoOneCompletesOnceWithPendingRewardAndFinalQuery() {
        accept();market();prepareShelf(2,2,1);
        assertEquals(2,buy(2).getQuestUpdates().get(0).getProgress());
        var partial=snapshot().getObjectives().get(0);assertEquals("金币",partial.unit());assertEquals(5,partial.requiredValue());assertFalse(partial.completed());
        assertEquals(4,buy(2).getQuestUpdates().get(0).getProgress());
        var response=buy(1);assertEquals("READY_TO_SUBMIT",snapshot().getStatus());response=claim();assertEquals("COMPLETED",snapshot().getStatus());assertEquals(5,snapshot().getProgress());
        assertEquals(3,n(store.player(game,first),"prestige"));assertEquals(25,n(store.player(game,first),"coins"));
        assertEquals(3,rewards.itemCount(game,first));assertNotNull(rewards.head(game));
        assertFalse((Boolean)queries.rewardView(game,first).get("canExecute"));assertTrue((Boolean)queries.rewardView(game,first).get("canAbandon"));
        assertTrue(response.getQuestUpdates().get(0).getObjectives().get(0).completed());
        long before=count("game_event_log");var queried=games.getPlayerQuests(game,first,"first");
        assertTrue(queried.getQuests().isEmpty());assertEquals(json(snapshot()),json(queried.getCompletedQuests().get(0)));assertEquals(before,count("game_event_log"));
        var head=rewards.head(game);act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"abandon",true));assertNull(rewards.head(game));
        assertEquals(0,n(store.one("SELECT COUNT(*) c FROM game_quest_deck WHERE game_id=? AND quest_id=? AND status<>'DISCARD'",game,quest),"c"));
    }
    @Test void singleOvershootUsesActualSpendButCapsDisplayAndClaimPublishesOnce() {
        accept();market();prepareShelf(2,2,1);
        scope("SHOP_BUY_ITEM",()->facts.resource(game,first,"COINS",-4,"SHOP_BUY",identity()));
        var response=buy(2);claim();assertEquals(5,snapshot().getProgress());assertEquals(3,n(store.player(game,first),"prestige"));
        assertEquals(1,rewards.itemCount(game,first));var head=rewards.head(game);
        act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",n(objects(head.get("candidates_json")).get(0),"cardId")));
        assertEquals(2,rewards.itemCount(game,first));buy(1);assertEquals(3,n(store.player(game,first),"prestige"));
        assertEquals(1,store.rows("SELECT id FROM game_event_log WHERE game_id=? AND event_type='QUEST_COMPLETED'",game).size());
        assertTrue(response.getQuestUpdates().get(0).getObjectives().get(0).completed());
    }
    @Test void crossTurnsAndLocationConditionsDoNotClearProgress() {
        accept();market();prepareShelf(2,2,1);buy(2);
        act("MOVE_ONE_STEP",Map.of("targetCellId",90000101L));assertEquals(2,snapshot().getProgress());assertFalse(snapshot().getConditions().get(0).satisfied());
        act("END_TURN",Map.of());var other=request("END_TURN",Map.of());other.setPlayerId(second);games.submitAction(game,other,"second");
        assertEquals(first,n(store.state(game),"current_player_id"));act("MOVE_ONE_STEP",Map.of("targetCellId",90000102L));buy(2);buy(1);claim();assertEquals("COMPLETED",snapshot().getStatus());
    }
    @Test void preAcceptPlayerAndOtherSourcesAreExcluded() {
        market();prepareShelf(2,2,1);buy(2);store.jdbc().update("UPDATE game_player SET current_cell_id=90000101 WHERE id=?",first);accept();market();
        scope("SHOP_BUY_ITEM",()->facts.resource(game,second,"COINS",-2,"SHOP_BUY",identity()));
        for(String source:List.of("SHOP_SELL","RAILWAY","QUEST_PAY","PARTNER_RECRUIT","SHOP_REFRESH"))scope("SHOP_BUY_ITEM",()->facts.resource(game,first,"COINS",-1,source,identity()));
        scope("SHOP_BUY_ITEM",()->facts.resource(game,first,"COINS",2,"SHOP_BUY",identity()));
        scope("SHOP_BUY_ITEM",()->facts.resource(game,first,"COINS",0,"SHOP_BUY",identity()));assertEquals(0,snapshot().getProgress());
        var cell=store.config(game,ResourceKind.CELL,90000102);var alternate=store.config(game,ResourceKind.CELL,90000108);
        // 公共地图语义下只改本测试的隔离模板，退出时恢复全部标签。
        try{
            store.jdbc().update("UPDATE map_cell SET interaction_tags='SHOP' WHERE id=90000102");
            store.jdbc().update("UPDATE map_cell SET interaction_tags='SHOP,CRYSTAL_MARKET' WHERE id=90000108");
            buy(2);assertEquals(0,snapshot().getProgress());
        }finally{
            store.jdbc().update("UPDATE map_cell SET interaction_tags=? WHERE id=90000102",cell.get("interaction_tags"));
            store.jdbc().update("UPDATE map_cell SET interaction_tags=? WHERE id=90000108",alternate.get("interaction_tags"));
        }
    }
    @Test void earlierBufferedSpendCannotCountForQuestAcceptedLaterInSameOperation() {
        scope("ISOLATED_OFFER",()->EngineTestDatabase.offerFixture(store,decks,game,quest));
        market();var cell=store.config(game,ResourceKind.CELL,90000102);
        try{
            store.jdbc().update("UPDATE map_cell SET interaction_tags='SHOP,CRYSTAL_MARKET,CITY_HALL' WHERE id=90000102");
            scope("SHOP_BUY_ITEM",()->{facts.resource(game,first,"COINS",-2,"SHOP_BUY",identity());quests.accept(game,first,quest);});
            instance=n(store.one("SELECT id FROM player_quest WHERE game_id=? AND quest_id=?",game,quest),"id");assertEquals(0,snapshot().getProgress());
            prepareShelf(2,2,1);buy(2);assertEquals(2,snapshot().getProgress());
        }finally{store.jdbc().update("UPDATE map_cell SET interaction_tags=? WHERE id=90000102",cell.get("interaction_tags"));}
    }
    @Test void actualZeroPricePurchaseDoesNotCountAndInsufficientCoinsLeavesNoFacts() {
        accept();market();var item=store.config(game,ResourceKind.ITEM,1013);item.put("buy_price",0);
        store.jdbc().update("UPDATE game_copy_item SET config_json=? WHERE game_id=? AND source_id=1013",json(item),game);prepareShelf(0,2,1);
        buy(0);assertEquals(0,snapshot().getProgress());assertEquals(30,n(store.player(game,first),"coins"));assertEquals(1,rewards.itemCount(game,first));
        assertTrue(store.rows("SELECT id FROM game_event_log WHERE game_id=? AND event_type='COINS_SPENT'",game).isEmpty());
        store.jdbc().update("UPDATE game_player SET coins=0 WHERE id=?",first);long eventCount=count("game_event_log");
        assertEquals(ErrorCode.RESOURCE_NOT_ENOUGH,assertThrows(BusinessException.class,()->buy(2)).getErrorCode());assertEquals(eventCount,count("game_event_log"));assertEquals(1,rewards.itemCount(game,first));
    }
    @Test void wrongTargetAmountOrObjectTypeIsNotSilentlyAccepted() {
        accept();market();prepareShelf(2,2,1);var original=quests.goal(game,quest);
        for(var mutation:List.of(Map.<String,Object>of("target_count",1),Map.<String,Object>of("object_type","SHOP_ITEM"),Map.<String,Object>of("target_count","five"))) {
            var bad=new LinkedHashMap<>(original);bad.putAll(mutation);store.jdbc().update("UPDATE game_copy_quest_objective SET config_json=? WHERE game_id=? AND source_id=?",json(bad),game,-quest);
            assertEquals(ErrorCode.QUEST_EVENT_CONFIG_MISSING,assertThrows(BusinessException.class,()->buy(2)).getErrorCode());assertEquals(30,n(store.player(game,first),"coins"));
        }
    }
    Map<String,Object> identity(){return Map.of("shelfSlotId",1L,"gameItemCardId",1L,"itemId",1003L);}
    @Test void eventLocationSnapshotAndConsumptionDedup() {
        accept();market();
        scope("SHOP_BUY_ITEM",()->{facts.resource(game,first,"COINS",-2,"SHOP_BUY",identity());store.changed("UPDATE game_player SET current_cell_id=90000101 WHERE id=?",first);});
        assertEquals(2,snapshot().getProgress());
        var row=store.one("SELECT * FROM game_event_log WHERE game_id=? AND event_type='COINS_SPENT'",game);
        GameEventLog event=event(n(row,"id"),-2,object(row.get("metadata")));scope("TEST",()->assertTrue(quests.consume(event).getQuestUpdates().isEmpty()));
        assertEquals(2,snapshot().getProgress());
    }
    GameEventLog event(long id,Integer amount,Map<String,Object> data){var e=new GameEventLog();e.setId(id);e.setGameId(game);e.setPlayerId(first);e.setActionType("SHOP_BUY_ITEM");e.setEventType("COINS_SPENT");e.setObjectType("RESOURCE");e.setChangeType("COINS");e.setChangeAmount(amount);e.setResultType("SUCCESS");e.setMetadata(json(data));return e;}
    @Test void invalidAmountsAndMissingIdentityNeverBecomeAbsoluteConsumption() {
        accept();market();var data=new LinkedHashMap<String,Object>(identity());data.putAll(Map.of("source","SHOP_BUY","cellTags","SHOP,CRYSTAL_MARKET","personalTurnNo",1,"beforeValue",30,"afterValue",28));
        for(Integer amount:List.of(0,2))scope("TEST",()->assertTrue(quests.consume(event(Long.MAX_VALUE,amount,data)).getQuestUpdates().isEmpty()));
        var error=assertThrows(BusinessException.class,()->scope("TEST",()->quests.consume(event(Long.MAX_VALUE,null,data))));assertEquals(ErrorCode.QUEST_EVENT_CONFIG_MISSING,error.getErrorCode());
        data.remove("gameItemCardId");assertThrows(BusinessException.class,()->scope("TEST",()->quests.consume(event(Long.MAX_VALUE,-2,data))));assertEquals(0,snapshot().getProgress());
    }
    @Test void everyRequiredGoalFieldIsCheckedAndFailedPurchaseRollsBack() {
        accept();market();prepareShelf(2,2,1);var original=quests.goal(game,quest);
        for(String key:List.of("objective_no","quest_id","event_type","object_type","resource","source","required_result_type","action_type","amount_sign","required_cell_tag","progress_mode","target_count","unit","objective_key","settlement_phase","required_cell_tags","required_identity_fields")) {
            var bad=new LinkedHashMap<>(original);bad.remove(key);store.jdbc().update("UPDATE game_copy_quest_objective SET config_json=? WHERE game_id=? AND source_id=?",json(bad),game,-quest);
            var req=request("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf(2)));long version=req.getStateVersion(),events=count("game_event_log");
            var error=assertThrows(BusinessException.class,()->games.submitAction(game,req,"first"),key);assertEquals(ErrorCode.QUEST_EVENT_CONFIG_MISSING,error.getErrorCode());
            assertEquals(30,n(store.player(game,first),"coins"));assertEquals(0,rewards.itemCount(game,first));assertEquals(events,count("game_event_log"));assertEquals(version,n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version"));
            assertTrue(store.rows("SELECT id FROM game_request_dedup WHERE game_id=? AND request_id=?",game,req.getRequestId()).isEmpty());
        }
        store.jdbc().update("DELETE FROM game_copy_quest_objective WHERE game_id=? AND source_id=?",game,-quest);
        assertEquals(ErrorCode.QUEST_EVENT_CONFIG_MISSING,assertThrows(BusinessException.class,()->buy(2)).getErrorCode());
    }
    @Test void concurrentRetryReplaysOriginalDespiteNewVersionWithoutExtraSpendOrReward() throws Exception {
        accept();market();prepareShelf(2,2,1);buy(2);buy(2);var req=request("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf(1)));
        var pool=Executors.newFixedThreadPool(2);com.ariaplume.es.game.vo.GameActionResponse original;
        try {var a=pool.submit(()->games.submitAction(game,req,"first"));var b=pool.submit(()->games.submitAction(game,req,"first"));original=a.get(20,TimeUnit.SECONDS);assertEquals(json(original),json(b.get(20,TimeUnit.SECONDS)));}finally{pool.shutdownNow();}
        claim();long eventCount=count("game_event_log");assertEquals(json(original),json(games.submitAction(game,req,"first")));assertEquals(eventCount,count("game_event_log"));
        assertEquals(3,n(store.player(game,first),"prestige"));assertEquals(25,n(store.player(game,first),"coins"));assertEquals(1,count("game_pending_reward"));
        req.setStateVersion(req.getStateVersion()+1);assertEquals(ErrorCode.REQUEST_ID_CONFLICT,assertThrows(BusinessException.class,()->games.submitAction(game,req,"first")).getErrorCode());
    }
    @Test void concurrentDifferentPurchasesCannotOverspendOrDoubleFinish() throws Exception {
        accept();market();prepareShelf(2,2,1);var shelves=store.rows("SELECT id FROM shop_shelf WHERE game_id=? ORDER BY id",game);
        var r1=request("SHOP_BUY_ITEM",Map.of("shelfSlotId",n(shelves.get(0),"id")));var r2=request("SHOP_BUY_ITEM",Map.of("shelfSlotId",n(shelves.get(1),"id")));
        var pool=Executors.newFixedThreadPool(2);try {var calls=pool.invokeAll(List.<Callable<Boolean>>of(()->tryBuy(r1),()->tryBuy(r2)));assertEquals(1,(calls.get(0).get()?1:0)+(calls.get(1).get()?1:0));}finally{pool.shutdownNow();}
        assertEquals(2,snapshot().getProgress());assertEquals(28,n(store.player(game,first),"coins"));
    }
    boolean tryBuy(GameActionRequest request){try{games.submitAction(game,request,"first");return true;}catch(BusinessException e){assertEquals(ErrorCode.GAME_STATE_VERSION_EXPIRED,e.getErrorCode());return false;}}
    @Test void lateCompletionEventFailureRollsBackEntirePurchaseRewardDeckAndLedger() {
        accept();market();prepareShelf(2,2,1);buy(2);buy(2);
        var req=request("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf(1)));var before=databaseSnapshot();String constraint="q052_fail_"+game;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+game+" OR event_type<>'QUEST_TARGETS_ACHIEVED')");
        try{assertThrows(RuntimeException.class,()->games.submitAction(game,req,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(before,databaseSnapshot());assertTrue(store.rows("SELECT id FROM game_request_dedup WHERE game_id=? AND request_id=?",game,req.getRequestId()).isEmpty());
        games.submitAction(game,req,"first");claim();assertEquals("COMPLETED",snapshot().getStatus());
    }
    String databaseSnapshot(){var data=new TreeMap<String,Object>();for(String table:List.of("game_player","game_session","game_item_card","player_item","shop_shelf","player_quest","game_quest_runtime","game_pending_reward","game_event_log","game_quest_deck","game_quest_discard"))data.put(table,store.rows("SELECT * FROM "+table+" WHERE "+(table.equals("game_session")?"id":"game_id")+"=? ORDER BY "+(table.equals("game_quest_runtime")?"player_quest_id":"id"),game).stream().map(r->{var m=new TreeMap<String,Object>();r.forEach((k,v)->m.put(k,v instanceof java.sql.Clob?text(v):v));return m;}).toList());
        data.put("objectives",store.rows("SELECT * FROM player_quest_objective_progress WHERE player_quest_id=? ORDER BY objective_id",instance));
        data.put("consumption",store.rows("SELECT * FROM quest_event_consumption WHERE player_quest_id=? ORDER BY event_id",instance));return json(data);}
    @Test void bigMacRewardIsSeparateAndOrdinaryVictoryWaitsForRewardThenEnd() {
        accept();market();prepareShelf(2,2,1);
        long partner=n(store.one("SELECT source_id FROM game_copy_partner WHERE game_id=? AND logical_code='BIG_MAC'",game),"source_id");
        store.insert("INSERT INTO player_partner(game_id,player_id,partner_id,status) VALUES(?,?,?,'ACTIVE')",game,first,partner);
        store.jdbc().update("UPDATE game_player SET prestige=17 WHERE id=?",first);buy(2);buy(2);buy(1);var response=claim();
        assertEquals(27,n(store.player(game,first),"coins"));assertEquals(20,n(store.player(game,first),"prestige"));assertEquals("RUNNING",s(store.one("SELECT status FROM game_session WHERE id=?",game),"status"));
        assertEquals(2,response.getQuestUpdates().get(0).getRewardCoins());assertEquals(1,store.rows("SELECT id FROM game_event_log WHERE game_id=? AND event_type='COINS_GAINED'",game).size());
        assertThrows(BusinessException.class,()->act("END_TURN",Map.of()));var head=rewards.head(game);act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"abandon",true));
        assertEquals("RUNNING",s(store.one("SELECT status FROM game_session WHERE id=?",game),"status"));act("END_TURN",Map.of());assertEquals("FINISHED",s(store.one("SELECT status FROM game_session WHERE id=?",game),"status"));
    }
    @Test void abandonedQuestStopsConsumingAndNeverReturnsToDeck() {
        accept();market();prepareShelf(2,2,1);buy(2);store.jdbc().update("UPDATE game_player SET prestige=1 WHERE id=?",first);
        act("ABANDON_QUEST",Map.of("questId",quest));buy(2);assertEquals("FAILED",snapshot().getStatus());assertEquals(2,snapshot().getProgress());assertEquals(0,n(store.player(game,first),"prestige"));
        assertEquals("DISCARD",s(store.one("SELECT status FROM game_quest_deck WHERE game_id=? AND quest_id=?",game,quest),"status"));
        assertThrows(BusinessException.class,()->act("ACCEPT_QUEST",Map.of("questId",quest)));
    }
    @Test void noItemDeckDoesNotFabricatePendingOrAcquired() {
        accept();market();prepareShelf(2,2,1);buy(2);buy(2);
        store.jdbc().update("UPDATE game_item_card SET card_status='PENDING' WHERE game_id=? AND card_status='DECK'",game);
        buy(1);claim();assertEquals("COMPLETED",snapshot().getStatus());assertNull(rewards.head(game));assertEquals(0,snapshot().getRewardItemCount());
        assertEquals(3,rewards.itemCount(game,first));assertEquals(3,n(store.player(game,first),"prestige"));
    }
    @Test void frozenCopiesSurvivePublicConfigurationChangesAndRejectUnknownBatch() {
        accept();market();prepareShelf(2,2,1);var original=store.one("SELECT * FROM quest_config WHERE id=?",quest);
        store.jdbc().update("UPDATE quest_config SET target_count=42,reward_prestige=99 WHERE id=?",quest);
        try{buy(2);buy(2);buy(1);claim();assertEquals(5,snapshot().getProgress());assertEquals(3,n(store.player(game,first),"prestige"));}
        finally{store.jdbc().update("UPDATE quest_config SET target_count=?,reward_prestige=? WHERE id=?",n(original,"target_count"),n(original,"reward_prestige"),quest);}
        var manifest=EngineAdmission.manifest();manifest.put("batchId","UNKNOWN");store.jdbc().update("UPDATE game_engine_state SET batch_id='UNKNOWN',admission_json=? WHERE game_id=?",json(manifest),game);
        assertEquals(ErrorCode.GAME_ENGINE_INCOMPATIBLE,assertThrows(BusinessException.class,()->store.state(game)).getErrorCode());
    }
    @Test void existingCoreOneRunsWithoutGainingNewQuestOrRebuildingItsResources() {
        // 构造升级前的旧局夹具：移除新卡副本和牌，固化原批次；程序不得补回。
        EngineTestDatabase.retainQuestBatch(store,game,EngineAdmission.CORE_1);
        store.jdbc().update("DELETE FROM player_quest_offer WHERE game_id=? AND quest_id=?",game,quest);store.jdbc().update("DELETE FROM game_quest_deck WHERE game_id=? AND quest_id=?",game,quest);
        store.jdbc().update("DELETE FROM game_copy_quest_objective WHERE game_id=? AND parent_copy_id IN(SELECT id FROM game_copy_quest WHERE game_id=? AND source_id=?)",game,game,quest);
        store.jdbc().update("UPDATE game_copy_quest SET admitted=0 WHERE game_id=? AND source_id=?",game,quest);
        // 旧CORE_1夹具不含后续药剂批次的新实卡，升级程序不能补回。
        store.jdbc().update("DELETE FROM shop_shelf WHERE game_id=? AND item_id=1017",game);
        store.jdbc().update("DELETE FROM game_item_card WHERE game_id=? AND item_id=1017",game);
        store.jdbc().update("UPDATE game_copy_item SET admitted=0 WHERE game_id=? AND source_id=1017",game);
        String manifest=json(EngineAdmission.manifest(EngineAdmission.CORE_1));store.jdbc().update("UPDATE game_engine_state SET batch_id='CORE_1',admission_json=? WHERE game_id=?",manifest,game);
        String persistedManifest=text(store.state(game).get("admission_json"));
        long copies=count("game_copy_quest"),deck=count("game_quest_deck");act("MOVE_ONE_STEP",Map.of("targetCellId",90000102L));
        assertEquals(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,assertThrows(BusinessException.class,()->act("ACCEPT_QUEST",Map.of("questId",quest))).getErrorCode());
        assertEquals(copies,count("game_copy_quest"));assertEquals(deck,count("game_quest_deck"));assertEquals(persistedManifest,text(store.state(game).get("admission_json")));
    }
    @Test void missingMarketOrInvalidPublicRulePreventsHalfCreatedGame() {
        long room=room(),gamesBefore=n(store.one("SELECT COUNT(*) c FROM game_session"),"c");
        store.jdbc().update("UPDATE map_cell SET interaction_tags='SHOP' WHERE map_id=900001 AND cell_code='V22'");
        try{assertEquals(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,assertThrows(BusinessException.class,()->initializer.expiredRoom(room)).getErrorCode());}
        finally{store.jdbc().update("UPDATE map_cell SET interaction_tags='SHOP,CRYSTAL_MARKET' WHERE map_id=900001 AND cell_code='V22'");}
        assertEquals(gamesBefore,n(store.one("SELECT COUNT(*) c FROM game_session"),"c"));
        store.jdbc().update("UPDATE quest_config SET target_count=1 WHERE id=?",quest);
        try{assertEquals(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,assertThrows(BusinessException.class,()->initializer.expiredRoom(room)).getErrorCode());}
        finally{store.jdbc().update("UPDATE quest_config SET target_count=5 WHERE id=?",quest);}
        assertEquals(gamesBefore,n(store.one("SELECT COUNT(*) c FROM game_session"),"c"));
    }
}
