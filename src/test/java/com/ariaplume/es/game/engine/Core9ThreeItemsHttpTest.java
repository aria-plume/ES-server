package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.token.TokenProvider;
import com.ariaplume.es.game.engine.resource.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.test.annotation.DirtiesContext;
import javax.sql.DataSource;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"server.address=127.0.0.1","es.engine.map-id=1","app.security.token-secret=three-items-isolated-http-key-only","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class Core9ThreeItemsHttpTest {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.resource.EngineInventory inventory;

    @TestConfiguration static class Database {@Bean @Primary DataSource threeHttpSource()throws Exception{if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("仅隔离H2");return EngineTestDatabase.create();}}
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;@Autowired EngineInitializer initializer;@Autowired TokenProvider tokens;
    @LocalServerPort int port;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    final List<Object> samples=new ArrayList<>();String firstToken,secondToken;final HttpClient client=HttpClient.newHttpClient();
    @BeforeEach void start(){beans.autowireBean(f);f.game=initializer.expiredRoom(f.room());f.first=n(store.state(f.game),"current_player_id");f.second=n(store.one("SELECT id FROM game_player WHERE game_id=? AND id<>?",f.game,f.first),"id");store.jdbc().update("UPDATE game_player SET initial_character_id=105,current_social_points=20,current_speed_points=20 WHERE id=?",f.first);f.q42=f.id("OFFICIAL_QUEST_042");firstToken=tokens.generateAccessToken(n(store.player(f.game,f.first),"user_id"));secondToken=tokens.generateAccessToken(n(store.player(f.game,f.second),"user_id"));}
    @AfterEach void save(TestInfo info)throws Exception{var path=Path.of("D:/ES/target/core9-items-three-20261211/http");Files.createDirectories(path);Files.writeString(path.resolve(info.getTestMethod().orElseThrow().getName()+".json"),json(Map.of("environment","ISOLATED_H2_REAL_LOOPBACK_HTTP","setup","本地账号/选角房间、角色与资源/位置、从本局真实牌库准备实卡属于隔离夹具；开局/使用/转移/领取/幂等和状态查询为真实引擎及HTTP；不记录令牌","gameId",f.game,"samples",samples)),StandardCharsets.UTF_8);}
    String path(){return "/api/v1/games/"+f.game;}
    Map<String,Object> request(long player,String action,Map<String,Object> payload){return Map.of("requestId",UUID.randomUUID().toString(),"playerId",player,"stateVersion",n(store.one("SELECT state_version FROM game_session WHERE id=?",f.game),"state_version"),"actionType",action,"payload",payload);}
    Map<String,Object> exchange(String name,String method,String route,long player,Object body,boolean success)throws Exception{
        var builder=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+route)).timeout(Duration.ofSeconds(30)).header("Authorization","Bearer "+(player==f.first?firstToken:secondToken));
        if(body==null)builder.GET();else builder.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(json(body),StandardCharsets.UTF_8));
        var response=client.send(builder.build(),HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));var result=object(response.body());var sample=new LinkedHashMap<String,Object>();sample.put("name",name);sample.put("method",method);sample.put("path",route);sample.put("requestBody",body);sample.put("httpStatus",response.statusCode());sample.put("response",result);sample.put("rawResponseBody",response.body());samples.add(sample);assertEquals(200,response.statusCode());assertEquals(success?1:0,n(result,"code"),name+":"+json(result));return result;
    }
    Map<String,Object> action(String name,long player,String type,Map<String,Object> payload)throws Exception{return exchange(name,"POST",path()+"/actions",player,request(player,type,payload),true);}
    @Test void machineHandEffectAndActiveCapacityRejectionRawHttp()throws Exception{
        long machine=f.give(1006,f.first);f.give(1015,f.first);var body=request(f.first,"EQUIP_ITEM",Map.of("playerItemId",machine));var response=exchange("equipMachine","POST",path()+"/actions",f.first,body,true);assertEquals(json(response),json(exchange("equipReplay","POST",path()+"/actions",f.first,body,true)));long glasses=f.give(1025,f.first);f.give(1027,f.first);
        var inventory=object(exchange("handEffects","GET",path()+"/items?playerId="+f.first,f.first,null,true).get("data"));var item=((List<?>)inventory.get("items")).stream().map(EngineStore::object).filter(value->n(value,"playerItemId")==glasses).findFirst().orElseThrow();assertEquals("HAND",s(item,"location"));assertEquals("MACHINE",s(object(item.get("equipmentState")),"effectActivationSource"));
        var rejected=exchange("activeOverloadRejected","POST",path()+"/actions",f.first,request(f.first,"UNEQUIP_ITEM",Map.of("playerItemId",machine)),false);assertEquals("GAME_REWARD_CAPACITY",s(rejected,"errorCode"));exchange("afterRejection","GET",path()+"/player-view",f.first,null,true);
    }
    @Test void appleModesReplayAndSkipExpiryRawHttp()throws Exception{
        long self=f.give(1019,f.first),thrown=f.give(1019,f.first);store.jdbc().update("UPDATE game_player SET current_cell_id=? WHERE id=?",n(store.player(f.game,f.first),"current_cell_id"),f.second);action("selfOnly",f.first,"USE_ITEM",Map.of("playerItemId",self,"useMode","SELF"));
        var body=request(f.first,"USE_ITEM",Map.of("playerItemId",thrown,"useMode","THROW","targetPlayerId",f.second));var response=exchange("throwOnly","POST",path()+"/actions",f.first,body,true);assertEquals(json(response),json(exchange("throwReplay","POST",path()+"/actions",f.first,body,true)));var view=object(exchange("pendingSkip","GET",path()+"/player-view",f.second,null,true).get("data"));assertEquals(1,((List<?>)object(view.get("engineState")).get("applePieStates")).size());action("normalEndSkipsTargetOnce",f.first,"END_TURN",Map.of());var after=object(exchange("skipCleared","GET",path()+"/player-view",f.second,null,true).get("data"));assertTrue(((List<?>)object(after.get("engineState")).get("applePieStates")).isEmpty());assertEquals(f.first,n(store.state(f.game),"current_player_id"));
    }
    @Test void paperReadyTransferNewRuntimeAndClaimRawHttp()throws Exception{
        f.scoped("ISOLATED_OFFER",()->EngineTestDatabase.offerFixture(store,f.decks,f.game,f.q42));action("acceptOriginalTask",f.first,"ACCEPT_QUEST",Map.of("questId",f.q42));long potion=f.give(1017,f.first),paper=f.give(1022,f.second);f.at("TWILIGHT_CASTLE");store.jdbc().update("UPDATE game_player SET current_cell_id=? WHERE id=?",n(store.player(f.game,f.first),"current_cell_id"),f.second);action("originalTaskReady",f.first,"SUBMIT_QUEST_ITEM",Map.of("questId",f.q42,"playerItemId",potion));long old=f.instance(f.q42);action("ownerEnd",f.first,"END_TURN",Map.of());
        exchange("paperTargets","GET",path()+"/player-view",f.second,null,true);var body=request(f.second,"USE_ITEM",Map.of("playerItemId",paper,"targetPlayerId",f.first,"playerQuestId",old));var response=exchange("transferReadyTask","POST",path()+"/actions",f.second,body,true);assertEquals(json(response),json(exchange("transferReplay","POST",path()+"/actions",f.second,body,true)));var head=f.rewards.head(f.game);action("claimZeroProgressNewInstance",f.second,"RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",n(objects(head.get("candidates_json")).get(0),"cardId")));exchange("newTaskState","GET",path()+"/quests?playerId="+f.second,f.second,null,true);var received=store.one("SELECT * FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=?",f.game,f.second,f.q42);assertNotEquals(old,n(received,"id"));assertEquals(0,n(received,"progress"));assertEquals("TRANSFERRED",s(store.one("SELECT status FROM player_quest WHERE id=?",old),"status"));
    }
}
