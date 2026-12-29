package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.ReviewSupport;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.engine.map.EngineMapRules;
import com.ariaplume.es.rule.check.dto.ServerDiceRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.security.SecureRandom;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

// UNREVIEWED_LOCAL：三项交叉修复；角色/反派/位置/货架稀疏为前置夹具，动作和结算不伪造。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.map-id=1","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class BossCrossFixStage1Test {
    @TestConfiguration static class Database {@Bean @Primary DataSource isolated()throws Exception{if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("本批只允许纯H2");return EngineTestDatabase.create();}}
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;@Autowired BossReviewService boss;@Autowired ReviewSupport grants;@Autowired EngineMapRules maps;@Autowired EngineItemState items;
    @Autowired com.ariaplume.es.game.engine.check.EngineServerDice dice;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    Map<Long,String> auth=new LinkedHashMap<>();long third;Map<String,Object> evidence;
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;long room=f.room();long user=store.insert("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'isolated-unused','丙')","bossfix"+UUID.randomUUID());store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,3,'MEMBER','READY',110)",room,user);f.game=f.initializer.expiredRoom(room);f.first=n(store.state(f.game),"current_player_id");var others=store.rows("SELECT id FROM game_player WHERE game_id=? AND id<>? ORDER BY turn_order",f.game,f.first);f.second=n(others.get(0),"id");third=n(others.get(1),"id");auth.put(f.first,"first");auth.put(f.second,"second");auth.put(third,"third");auth.forEach((p,name)->when(users.getCurrentUserId(name)).thenReturn(n(store.player(f.game,p),"user_id")));store.jdbc().update("UPDATE game_player SET initial_character_id=105,current_social_points=20,current_speed_points=20 WHERE game_id=?",f.game);ReflectionTestUtils.setField(dice,"random",new SecureRandom(){@Override public int nextInt(int bound){return 5;}});evidence=new LinkedHashMap<>(Map.of("reviewStatus","UNREVIEWED_LOCAL","evidenceType","ISOLATED_H2_ORIGINAL_ACTIONS_NOT_HTTP","gameId",f.game,"realRunning",s(store.one("SELECT status FROM game_session WHERE id=?",f.game),"status")));}
    @AfterEach void record(TestInfo info)throws Exception{var dir=Path.of("D:/ES/target/boss-crossfix-stage1-20261216/evidence");Files.createDirectories(dir);Files.writeString(dir.resolve(info.getTestMethod().orElseThrow().getName()+".json"),json(evidence),StandardCharsets.UTF_8);}
    void villain(String code,long owner,Map<String,Object> extra){var row=store.one("SELECT * FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS' AND source_key='STATE'",f.game);var d=object(row.get("payload_json"));var a=new LinkedHashMap<String,Object>(Map.of("code",code,"owner",owner,"configuration",object(d.get("definitions")).get(code),"progress",Map.of()));a.putAll(extra);d.put("active",a);store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=?",json(d),n(row,"id"));}
    long template(ResourceKind kind,String key,String code){return n(store.configs(f.game,kind,true).stream().filter(c->code.equals(s(c,key))).findFirst().orElseThrow(),"id");}
    void give(long player,String code){f.scoped("ISOLATED_PARTNER_FIXTURE",()->grants.grantPartner(f.game,player,template(ResourceKind.PARTNER,"partner_code",code),"ISOLATED_FIXTURE"));}
    com.ariaplume.es.game.vo.GameActionResponse act(long player,String action,Map<String,Object> payload){var request=f.request(action,payload);request.setPlayerId(player);return f.games.submitAction(f.game,request,auth.get(player));}
    void end(){long current=n(store.state(f.game),"current_player_id");act(current,"END_TURN",Map.of());}
    void confirm(long player){var c=f.checks.get(f.game,auth.get(player));assertNotNull(c);if(Boolean.TRUE.equals(c.getCanDraw()))f.checks.draw(f.game,c.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),c.getStateVersion(),c.getAuthorizationRound()),auth.get(player));c=f.checks.get(f.game,auth.get(player));f.checks.confirm(f.game,c.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),c.getStateVersion(),c.getAuthorizationRound()),auth.get(player));}
    void resolve(long player,boolean abandon){var head=f.rewards.head(f.game);act(player,"RESOLVE_TURN_START_EFFECT",abandon?Map.of("rewardId",n(head,"id"),"abandon",true):Map.of("rewardId",n(head,"id"),"cardId",n(objects(head.get("candidates_json")).get(0),"cardId")));}
    @Test void hiddenHarmonyOccupiesOneRealCardSkipsInvestigationAndArrivesOnce(){
        give(f.first,"TWILIGHT_SPARKLE");end();end();end();
        long cell=store.configs(f.game,ResourceKind.CELL,true).stream().filter(c->tag(c,"INVESTIGATION") && !tag(c,"MAZE") && s(c,"cell_name")!=null && !s(c,"cell_name").isBlank()).mapToLong(c->n(c,"id")).filter(id->store.configs(f.game,ResourceKind.EDGE,true).stream().anyMatch(e->n(e,"passable")==1 && "NORMAL".equals(s(e,"edge_type")) && (n(e,"from_cell_id")==id || n(e,"to_cell_id")==id))).findFirst().orElseThrow();
        store.changed("UPDATE game_player SET current_cell_id=?,current_speed_points=10 WHERE id=?",cell,f.first);villain("DISCORD",f.first,Map.of());
        long real=n(store.one("SELECT id FROM game_item_card WHERE game_id=? AND item_id=1036",f.game),"id");
        f.act("BOSS_HIDE",Map.of("cellId",cell));assertEquals("BOSS_HIDDEN",s(store.one("SELECT card_status FROM game_item_card WHERE id=?",real),"card_status"));assertFalse(json(boss.view(f.game,f.second)).contains("hideCell"));assertNotNull(boss.reason(f.game,f.first,"BOSS_HIDE"));
        give(f.first,"FLUTTERSHY");end();end();end();confirm(f.first);assertTrue(boss.view(f.game,f.first).containsKey("convertedDiscord"));assertEquals("BOSS_HIDDEN",s(store.one("SELECT card_status FROM game_item_card WHERE id=?",real),"card_status"));
        var prepared=f.act("INVESTIGATE",Map.of("attributeType","MAGIC")).getPendingCheck();evidence.put("investigationPrepared",Map.of("attributeValue",prepared.getAttributeValue(),"difficulty",prepared.getDifficulty()));confirm(f.first);var completed=store.one("SELECT attribute_value,difficulty,final_value,success FROM pending_game_check WHERE id=?",prepared.getCheckId());evidence.put("investigationCompleted",completed);assertEquals(1,n(completed,"success"),json(completed));var choices=objects(f.rewards.head(f.game).get("candidates_json"));assertTrue(choices.stream().noneMatch(c->"INV_ITEM_HARMONY_SOURCE".equals(s(c,"cardCode"))));resolve(f.first,true);
        long from=n(store.player(f.game,f.first),"current_cell_id");var edge=maps.edges(f.game,f.first,false).stream().filter(e->"NORMAL".equals(s(e,"edge_type"))).findFirst().orElseThrow();long away=n(edge,"from_cell_id")==from?n(edge,"to_cell_id"):n(edge,"from_cell_id");
        f.act("MOVE_ONE_STEP",Map.of("targetCellId",away));var back=f.request("MOVE_ONE_STEP",Map.of("targetCellId",cell));var result=f.games.submitAction(f.game,back,"first");assertEquals(json(result),json(f.games.submitAction(f.game,back,"first")));
        assertEquals(1,n(store.one("SELECT COUNT(*) c FROM player_item WHERE game_id=? AND item_id=1036 AND location='HAND'",f.game),"c"));assertEquals(real,n(store.one("SELECT item_card_id FROM player_item WHERE game_id=? AND item_id=1036 AND location='HAND'",f.game),"item_card_id"));assertThrows(BusinessException.class,()->f.act("BOSS_HIDE",Map.of("cellId",cell)));f.act("MOVE_ONE_STEP",Map.of("targetCellId",away));f.act("MOVE_ONE_STEP",Map.of("targetCellId",cell));assertEquals(1,n(store.one("SELECT COUNT(*) c FROM player_item WHERE game_id=? AND item_id=1036",f.game),"c"));
        evidence.putAll(Map.of("realHarmonyCardId",real,"hiddenExcludedFromInvestigation",true,"convertedReservationPreserved",true,"arrivalReplayAndRearrivalAwardCount",1,"cannotHideAgain",true));
    }
    @Test void royalExchangeAcquisitionAndActivationDefeatOnceAtFinalOwners(){
        villain("QUEEN_CHRYSALIS",third,Map.of());give(f.second,"PRINCESS_CADANCE");give(third,"SHINING_ARMOR");give(f.first,"BIG_MAC");
        long own=n(store.one("SELECT id FROM player_partner WHERE game_id=? AND player_id=?",f.game,f.first),"id"),royal=n(store.one("SELECT id FROM player_partner WHERE game_id=? AND player_id=?",f.game,third),"id");
        assertTrue(boss.owns(f.game,third,"QUEEN_CHRYSALIS"));f.act("BOSS_EXCHANGE",Map.of("playerPartnerId",own,"targetPlayerPartnerId",royal));assertTrue(boss.owns(f.game,third,"QUEEN_CHRYSALIS"));assertEquals(0,f.count("BOSS_DEFEATED"));
        resolve(third,false);assertTrue(boss.owns(f.game,third,"QUEEN_CHRYSALIS"));var head=f.rewards.head(f.game);var claim=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",n(objects(head.get("candidates_json")).get(0),"cardId")));var result=f.games.submitAction(f.game,claim,"first");assertFalse(boss.owns(f.game,third,"QUEEN_CHRYSALIS"));assertEquals(1,f.count("BOSS_DEFEATED"));assertEquals(json(result),json(f.games.submitAction(f.game,claim,"first")));
        for(long p:List.of(f.first,f.second)){var reward=f.rewards.head(f.game);assertEquals(p,n(reward,"player_id"));act(p,"RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(reward,"id"),"cardId",2));assertEquals(8,n(store.player(f.game,p),"prestige"));}end();assertEquals(1,f.count("BOSS_DEFEATED"));
        evidence.putAll(Map.of("differentGoodPlayersOwnBothRoyals",true,"notDefeatedDuringExchange",true,"defeatCountAfterReplayAndActivation",1,"eachRoyalOwnerPrestige",8));
    }
    @Test void sombraRefreshKeepsOriginalSlotRejectsEmptyAndCannotReserve(){
        f.at("SHOP");var shelf=f.decks.shopRows(f.game,null);var heart=shelf.get(0);long card=n(heart,"item_card_id"),slot=n(heart,"id");villain("KING_SOMBRA",f.first,Map.of("heartCard",card));long telescope=f.give(1031,f.first);f.act("USE_ITEM",Map.of("playerItemId",telescope));assertTrue(objects(f.rewards.head(f.game).get("candidates_json")).stream().noneMatch(c->n(c,"cardId")==card));resolve(f.first,true);
        long social=n(store.player(f.game,f.first),"current_social_points");var request=f.request("SHOP_REFRESH",Map.of());var refreshed=f.games.submitAction(f.game,request,"first");assertEquals(json(refreshed),json(f.games.submitAction(f.game,request,"first")));assertEquals(json(heart),json(f.decks.shopRows(f.game,null).stream().filter(s->n(s,"id")==slot).findFirst().orElseThrow()));assertEquals(social-2,n(store.player(f.game,f.first),"current_social_points"));
        f.scoped("ISOLATED_SPARSE_SHELF",()->{for(var s:f.decks.shopRows(f.game,null))if(n(s,"id")!=slot){f.decks.lifecycle().discard(f.game,DeckKind.ITEM,n(s,"item_card_id"),"SHELF",f.first,"ISOLATED_FIXTURE",Map.of());store.changed("DELETE FROM shop_shelf WHERE id=?",n(s,"id"));}});
        long mic=f.give(1012,f.first);f.act("USE_ITEM",Map.of("playerItemId",mic));long before=n(store.player(f.game,f.first),"current_social_points");int credits=items.freeRefreshes(f.game,f.first);String version=json(store.one("SELECT state_version FROM game_session WHERE id=?",f.game));assertFalse(f.games.getAvailableActions(f.game,f.first,"first").stream().filter(a->a.getActionType().equals("SHOP_REFRESH")).findFirst().orElseThrow().getAvailable());assertThrows(BusinessException.class,()->f.act("SHOP_REFRESH",Map.of()));assertEquals(before,n(store.player(f.game,f.first),"current_social_points"));assertEquals(credits,items.freeRefreshes(f.game,f.first));assertEquals(version,json(store.one("SELECT state_version FROM game_session WHERE id=?",f.game)));
        store.changed("UPDATE game_player SET current_cell_id=? WHERE id=?",n(store.player(f.game,f.first),"current_cell_id"),f.second);end();act(f.second,"SHOP_REFRESH",Map.of());assertTrue(store.rows("SELECT id FROM shop_shelf WHERE id=?",slot).isEmpty());
        evidence.putAll(Map.of("heartCardId",card,"originalShelfSlotId",slot,"ownerRefreshPreservesExactRow",true,"ownerCannotReserve",true,"emptyRefreshCostsAndCreditsUnchanged",true,"otherPlayerRefreshUnchanged",true));
    }
}
