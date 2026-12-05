package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.shop.vo.CurrentShopResponse;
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

// 位置、资源等准备只在核验后的隔离库；权威购物、事件、幂等和回滚使用真实事务。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EnginePublicShopIntegrationTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource publicShopDataSource()throws Exception{return EngineTestDatabase.create();}}
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;@Autowired EngineDecks decks;@Autowired EngineQueries queries;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();long a,b;
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();a=cell("CRYSTAL_MARKET");b=cell("PONYVILLE_SHOP");store.jdbc().update("UPDATE game_player SET coins=100 WHERE id=?",f.first);}
    long cell(String tag){return n(store.configs(f.game,ResourceKind.CELL,true).stream().filter(c->tag(c,tag)).findFirst().orElseThrow(),"id");}
    void at(long cell){store.jdbc().update("UPDATE game_player SET current_cell_id=? WHERE id=?",cell,f.first);}
    CurrentShopResponse shop(){return f.games.getCurrentShop(f.game,f.first,"first");}
    List<Map<String,Object>> shelves(){return store.rows("SELECT * FROM shop_shelf WHERE game_id=? ORDER BY slot_no",f.game);}
    long shelf(){return n(shelves().get(0),"id");}
    String fingerprint(){var all=new LinkedHashMap<String,Object>();all.put("state",f.fingerprint());for(String table:List.of("shop_shelf","game_item_card","game_pending_reward","game_quest_discard"))all.put(table,store.rows("SELECT * FROM "+table+" WHERE game_id=? ORDER BY id",f.game));return json(all);}
    @Test void twoEntrancesInitializeOnlyOneDrawAndQueriesOrFreshServicesNeverRestock(){
        assertEquals(2,store.configs(f.game,ResourceKind.CELL,true).stream().filter(c->tag(c,"SHOP")).count());assertEquals(3,shelves().size());assertTrue(shelves().stream().allMatch(s->s.get("cell_id")==null));
        assertEquals(1,n(store.one("SELECT COUNT(*) c FROM game_event_log WHERE game_id=? AND event_type='DECK_DRAW_COMPLETED' AND action_type='INITIALIZE' AND metadata LIKE '%SHOP_REPLENISH%'",f.game),"c"));
        String before=fingerprint();at(a);var first=shop();at(b);var second=shop();assertEquals(json(first.getItems()),json(second.getItems()));assertEquals("GAME",first.getInventoryScope());assertEquals(f.game,first.getInventoryGameId());assertTrue(second.getAccessAllowed());
        at(a);before=fingerprint();for(int i=0;i<4;i++){assertEquals(n(store.one("SELECT state_version FROM game_session WHERE id=?",f.game),"state_version"),shop().getStateVersion());f.games.getPlayerView(f.game,"first");}assertEquals(before,fingerprint());assertEquals(json(shelves()),json(new EngineDecks(store,beans.getBean(EngineFacts.class)).shopRows(f.game,b)));
        var state=f.games.getPlayerView(f.game,"first").getEngineState();assertEquals(1,((List<?>)state.get("shops")).size());assertEquals(2,((List<?>)state.get("shopAccessPoints")).size());assertNotNull(state.get("publicShop"));
    }
    @Test void buyAtOneEntranceIsVisibleAtOtherAndReplacementMatchesAction(){
        at(a);long old=shelf();var response=f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",old));at(b);var current=shop();assertEquals(response.getNewStateVersion(),current.getStateVersion());assertEquals(3,current.getItems().size());assertTrue(current.getItems().stream().noneMatch(i->i.getShelfSlotId()==old));
        assertTrue(current.getItems().stream().anyMatch(i->i.getShelfSlotId().equals(response.getShopBuy().getNewShelfItem().getShelfSlotId())));String before=fingerprint();assertThrows(BusinessException.class,()->f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",old)));assertEquals(before,fingerprint());
    }
    @Test void nonShopAndCrossGameIdsDoNotSpendOrAcquire(){
        f.at("CITY_HALL");assertFalse(shop().getAccessAllowed());String before=fingerprint();assertThrows(BusinessException.class,()->f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf())));assertEquals(before,fingerprint());
        long other=f.initializer.expiredRoom(f.room());long foreign=n(store.one("SELECT id FROM shop_shelf WHERE game_id=? ORDER BY id LIMIT 1",other),"id");at(b);before=fingerprint();assertThrows(BusinessException.class,()->f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",foreign)));assertEquals(before,fingerprint());var otherStock=store.rows("SELECT * FROM shop_shelf WHERE game_id=? ORDER BY id",other);assertEquals(3,otherStock.size());f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf()));assertEquals(json(otherStock),json(store.rows("SELECT * FROM shop_shelf WHERE game_id=? ORDER BY id",other)));
    }
    @Test void refreshIsSharedCostsTwoAndRejectsEveryOldShelfId(){
        at(b);var old=shelves();long social=n(store.player(f.game,f.first),"current_social_points");var response=f.act("SHOP_REFRESH",Map.of());assertEquals(social-2,n(store.player(f.game,f.first),"current_social_points"));assertEquals(3,shelves().size());assertEquals(json(shop().getItems()),json(response.getShopRefresh().getItems()));
        assertTrue(old.stream().allMatch(row->"DISCARD".equals(s(store.one("SELECT card_status FROM game_item_card WHERE id=?",n(row,"item_card_id")),"card_status"))));for(var row:old){String before=fingerprint();assertThrows(BusinessException.class,()->f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",n(row,"id"))));assertEquals(before,fingerprint());}
    }
    @Test void fullBackpackAndPendingCheckBlockShoppingWithoutSideEffects(){
        at(a);f.scoped("FULL_BAG_FIXTURE",()->{for(var card:decks.lifecycle().draw(f.game,DeckKind.ITEM,3,f.first,"ISOLATED_GIFT"))f.rewards.acquireItem(f.game,f.first,n(card,"id"),n(card,"item_id"),"PENDING","ISOLATED_GIFT");});String before=fingerprint();assertThrows(BusinessException.class,()->f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf())));assertEquals(before,fingerprint());
    }
    @Test void shortageAndZeroKeepCostsAndDoNotCreateEmptyReward(){
        // 隔离实卡保留场景：其余卡均已离开牌库，不能作为正常补位来源。
        at(a);f.scoped("RESERVED_FIXTURE",()->store.jdbc().update("UPDATE game_item_card SET card_status='PENDING',owner_player_id=?,deck_position=NULL WHERE game_id=? AND card_status='DECK'",f.second,f.game));
        long social=n(store.player(f.game,f.first),"current_social_points");var response=f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf()));assertEquals(2,shelves().size());assertEquals(0,response.getDeckDraws().get(0).actualCount());assertEquals(1,response.getDeckDraws().get(0).requestedCount());assertEquals(social-1,n(store.player(f.game,f.first),"current_social_points"));assertNull(f.rewards.head(f.game));
        long item=n(store.one("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND location='HAND'",f.game,f.first),"id");long card=n(store.one("SELECT item_card_id FROM player_item WHERE id=?",item),"item_card_id");f.act("SHOP_SELL_ITEM",Map.of("playerItemId",item));assertEquals(2,shelves().size());assertEquals("DISCARD",s(store.one("SELECT card_status FROM game_item_card WHERE id=?",card),"card_status"));
        var next=f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf()));assertEquals(2,next.getDeckDraws().get(0).requestedCount());assertEquals(1,next.getDeckDraws().get(0).actualCount());assertTrue(next.getDeckDraws().get(0).shortage());assertTrue(shelves().stream().anyMatch(s->n(s,"item_card_id")==card));
    }
    @Test void zeroRefreshHasNoEmptyCandidateAndStillPaysTwo(){
        at(a);f.scoped("RESERVED_FIXTURE",()->{store.jdbc().update("DELETE FROM shop_shelf WHERE game_id=?",f.game);store.jdbc().update("UPDATE game_item_card SET card_status='PENDING',shop_shelf_id=NULL,owner_player_id=?,deck_position=NULL WHERE game_id=?",f.second,f.game);});
        long social=n(store.player(f.game,f.first),"current_social_points");var response=f.act("SHOP_REFRESH",Map.of());assertEquals(social-2,n(store.player(f.game,f.first),"current_social_points"));assertTrue(shelves().isEmpty());assertEquals(3,response.getDeckDraws().get(0).requestedCount());assertEquals(0,response.getDeckDraws().get(0).actualCount());assertNull(f.rewards.head(f.game));
    }
    @Test void crystalSpendingUsesActualAccessLocationNotPublicIdentity(){
        long quest=f.id("OFFICIAL_QUEST_052");f.accept(quest);at(a);int price=(int)n(store.config(f.game,ResourceKind.ITEM,n(shelves().get(0),"item_id")),"buy_price");f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf()));assertEquals(price,f.view(quest).getProgress());at(b);f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf()));assertEquals(price,f.view(quest).getProgress());
        var facts=store.rows("SELECT metadata FROM game_event_log WHERE game_id=? AND event_type='COINS_SPENT' AND action_type='SHOP_BUY_ITEM' ORDER BY id",f.game);assertEquals(a,n(object(facts.get(0).get("metadata")),"cellId"));assertEquals(b,n(object(facts.get(1).get("metadata")),"cellId"));
    }
    @Test void sameRequestConcurrentReplayAndOriginalVersionDoNotBuyTwice()throws Exception{
        at(a);var request=f.request("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf()));var pool=Executors.newFixedThreadPool(2);try{var one=pool.submit(()->f.games.submitAction(f.game,request,"first"));var two=pool.submit(()->f.games.submitAction(f.game,request,"first"));String saved=json(one.get(20,TimeUnit.SECONDS));assertEquals(saved,json(two.get(20,TimeUnit.SECONDS)));assertEquals(saved,json(f.games.submitAction(f.game,request,"first")));}finally{pool.shutdownNow();}assertEquals(1,f.rewards.itemCount(f.game,f.first));assertEquals(3,shelves().size());
    }
    @Test void competingDifferentRequestsOnlyOneAcquiresSameCard()throws Exception{
        at(a);long shelf=shelf();var one=f.request("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf));var two=f.request("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf));var pool=Executors.newFixedThreadPool(2);try{var result=pool.invokeAll(List.<Callable<Integer>>of(()->buyOnce(one),()->buyOnce(two)));assertEquals(1,result.get(0).get()+result.get(1).get());}finally{pool.shutdownNow();}assertEquals(1,f.rewards.itemCount(f.game,f.first));
    }
    int buyOnce(com.ariaplume.es.game.dto.GameActionRequest request){try{f.games.submitAction(f.game,request,"first");return 1;}catch(BusinessException e){assertEquals(ErrorCode.GAME_STATE_VERSION_EXPIRED,e.getErrorCode());return 0;}}
    @org.junit.jupiter.params.ParameterizedTest @org.junit.jupiter.params.provider.ValueSource(strings={"coins","current_social_points"}) void insufficientResourceRollsBackWholePurchase(String column){
        at(a);store.jdbc().update("UPDATE game_player SET "+column+"=0 WHERE id=?",f.first);String before=fingerprint();assertEquals(ErrorCode.RESOURCE_NOT_ENOUGH,assertThrows(BusinessException.class,()->f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf()))).getErrorCode());assertEquals(before,fingerprint());
    }
    @Test void missingPublicIndexBlocksInitializationWithoutPartialGame(){
        long room=f.room(),sessions=n(store.one("SELECT COUNT(*) c FROM game_session"),"c");store.jdbc().execute("ALTER TABLE shop_shelf DROP INDEX uk_public_shop_slot");try{assertEquals(ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED,assertThrows(BusinessException.class,()->f.initializer.expiredRoom(room)).getErrorCode());}finally{store.jdbc().execute("ALTER TABLE shop_shelf ADD UNIQUE KEY uk_public_shop_slot(game_id,public_slot_no)");}assertEquals(sessions,n(store.one("SELECT COUNT(*) c FROM game_session"),"c"));assertNull(store.one("SELECT current_game_id FROM room WHERE id=?",room).get("current_game_id"));
    }
    @Test void corruptedPhysicalBindingIsNotTreatedAsShortageOrSuccessfulPurchase(){
        at(a);long hidden=n(store.one("SELECT id FROM game_item_card WHERE game_id=? AND card_status='DECK' ORDER BY id LIMIT 1",f.game),"id");store.jdbc().update("UPDATE shop_shelf SET item_card_id=? WHERE id=?",hidden,shelf());String before=fingerprint();assertEquals(ErrorCode.GAME_SNAPSHOT_MISSING,assertThrows(BusinessException.class,this::shop).getErrorCode());assertEquals(ErrorCode.GAME_SNAPSHOT_MISSING,assertThrows(BusinessException.class,()->f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf()))).getErrorCode());assertEquals(before,fingerprint());
    }
    @Test void initializationEventFailureRollsBackDeckStockCopiesAndRoomThenRetries(){
        long room=f.room(),maximum=n(store.one("SELECT MAX(id) c FROM game_session"),"c"),count=n(store.one("SELECT COUNT(*) c FROM game_session"),"c");String constraint="fail_public_init_"+f.game;store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<="+maximum+" OR action_type<>'INITIALIZE' OR event_type<>'DECK_DRAW_COMPLETED')");try{assertThrows(RuntimeException.class,()->f.initializer.expiredRoom(room));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}assertEquals(count,n(store.one("SELECT COUNT(*) c FROM game_session"),"c"));for(String table:List.of("shop_shelf","game_item_card","game_copy_item","game_engine_state"))assertEquals(0,n(store.one("SELECT COUNT(*) c FROM "+table+" WHERE game_id>?",maximum),"c"));assertEquals("CHARACTER_SELECTING",s(store.one("SELECT status FROM room WHERE id=?",room),"status"));long game=f.initializer.expiredRoom(room);assertEquals(3,store.rows("SELECT id FROM shop_shelf WHERE game_id=?",game).size());
    }
    @Test void lateEventFailureRollsBackStockDeckResourcesQuestVersionAndIdempotency(){
        long quest=f.id("OFFICIAL_QUEST_052");f.accept(quest);at(a);var request=f.request("SHOP_BUY_ITEM",Map.of("shelfSlotId",shelf()));String before=fingerprint(),constraint="fail_public_shop_"+f.game;store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+f.game+" OR event_type<>'SHOP_OFFER_REVEALED')");try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,request,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}assertEquals(before,fingerprint());f.games.submitAction(f.game,request,"first");assertEquals(1,f.rewards.itemCount(f.game,f.first));assertTrue(f.view(quest).getProgress()>0);
    }
    @Test void coreEightKeepsSeparateShelvesAndFrozenManifest(){
        // 还原旧批次的双商店隔离夹具，不迁移已有库存或重新初始化实卡。
        var manifest=EngineAdmission.manifest(EngineAdmission.CORE_8);store.jdbc().update("UPDATE game_engine_state SET batch_id=?,admission_json=? WHERE game_id=?",EngineAdmission.CORE_8,json(manifest),f.game);store.jdbc().update("UPDATE shop_shelf SET cell_id=? WHERE game_id=?",a,f.game);f.scoped("LEGACY_FIXTURE",()->decks.replenishShop(f.game,b));assertEquals(6,shelves().size());at(a);var first=shop();at(b);var second=shop();assertNotEquals(json(first.getItems()),json(second.getItems()));assertNull(first.getInventoryScope());assertFalse(json(first).contains("inventoryScope"));String before=json(second.getItems());at(a);f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",first.getItems().get(0).getShelfSlotId()));at(b);assertEquals(before,json(shop().getItems()));assertEquals(object(json(manifest)),object(store.state(f.game).get("admission_json")));
    }
    @Test void oldCapabilitiesRetainedNewCapabilityRequired(){
        var latest=EngineAdmission.manifest();var old=EngineAdmission.manifest(EngineAdmission.CORE_8);for(String key:List.of("quests","items","partners","effects","actions","activeDice","completeStay","deckLifecycle"))assertEquals(old.get(key),latest.get(key));for(String batch:EngineAdmission.SUPPORTED_BATCHES)assertEquals(EngineAdmission.CORE_9.equals(batch),EngineAdmission.publicShop(Map.of("batch_id",batch,"admission_json",EngineAdmission.manifest(batch))));assertThrows(BusinessException.class,()->EngineAdmission.publicShop(Map.of("batch_id",EngineAdmission.BATCH,"admission_json",old)));
    }
    @Test void pendingRewardOrDiceCannotBeBypassedWithSharedShop(){
        at(a);f.scoped("PENDING_FIXTURE",()->f.rewards.itemChoice(f.game,f.first,1,"TEST",null));String before=fingerprint();assertEquals(ErrorCode.GAME_PHASE_BLOCKED,assertThrows(BusinessException.class,()->f.act("SHOP_REFRESH",Map.of())).getErrorCode());assertEquals(before,fingerprint());f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"abandon",true));f.at("WEATHER_FACTORY");f.act("WORK",Map.of("attributeType","STRENGTH"));before=fingerprint();assertEquals(ErrorCode.CHECK_ROLL_PENDING,assertThrows(BusinessException.class,()->f.act("SHOP_REFRESH",Map.of())).getErrorCode());assertEquals(before,fingerprint());
    }
    @Test void manyAccessPointsDoNotRequireManyPhysicalShelves(){
        var cells=store.rows("SELECT id,interaction_tags FROM map_cell WHERE map_id=900001 ORDER BY id LIMIT 5");try{for(var c:cells)store.jdbc().update("UPDATE map_cell SET interaction_tags=CONCAT(interaction_tags,',SHOP') WHERE id=?",n(c,"id"));long game=f.initializer.expiredRoom(f.room());assertEquals(3,store.rows("SELECT id FROM shop_shelf WHERE game_id=?",game).size());assertEquals(10,store.rows("SELECT id FROM game_item_card WHERE game_id=?",game).size());}finally{for(var c:cells)store.jdbc().update("UPDATE map_cell SET interaction_tags=? WHERE id=?",c.get("interaction_tags"),n(c,"id"));}
    }
}
