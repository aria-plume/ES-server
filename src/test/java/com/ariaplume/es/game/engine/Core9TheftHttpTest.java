package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import com.ariaplume.es.game.engine.check.EngineServerDice;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import javax.sql.DataSource;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.EnginePotionHttpTest.*;
import static org.junit.jupiter.api.Assertions.*;

// 原始HTTP取样；只在明确隔离库准备心灵/位置/真实甜贝儿场景，不冒充正常游玩获得这些状态。
class Core9TheftHttpTest {
    @TestConfiguration static class Database {static DataSource source;@Bean @Primary DataSource theftHttpData(){return source;}}
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final AtomicInteger point=new AtomicInteger(6);final List<Map<String,Object>> samples=new ArrayList<>();
    void launch(){c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.address=127.0.0.1","--server.port=0","--es.engine.map-id=1","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();ReflectionTestUtils.setField(c.context.getBean(EngineServerDice.class),"random",new SecureRandom(){@Override public int nextInt(int bound){return point.get()-1;}});}
    Map<String,Object> sample(String name,String method,String path,EnginePotionHttpTest.Agent agent,Object body,boolean success)throws Exception{
        c.heartbeat();var http=(java.net.HttpURLConnection)java.net.URI.create(c.base+path).toURL().openConnection(java.net.Proxy.NO_PROXY);http.setRequestMethod(method);http.setConnectTimeout(5000);http.setReadTimeout(20000);http.setRequestProperty("Content-Type","application/json");http.setRequestProperty("Authorization","Bearer "+agent.token());if(body!=null){http.setDoOutput(true);try(var output=http.getOutputStream()){output.write(json(body).getBytes(StandardCharsets.UTF_8));}}
        int status=http.getResponseCode();String raw;try(var input=status<400?http.getInputStream():http.getErrorStream()){raw=new String(input.readAllBytes(),StandardCharsets.UTF_8);}finally{http.disconnect();}c.calls++;var response=object(raw);assertEquals(success?1:0,n(response,"code"),name+":"+json(response));var record=new LinkedHashMap<String,Object>();record.put("name",name);record.put("method",method);record.put("path",path);record.put("requestBody",body);record.put("httpStatus",status);record.put("response",response);record.put("rawResponseBody",raw);samples.add(record);return response.get("data") instanceof Map<?,?>?map(response.get("data")):Map.of();
    }
    String base(){return "/api/v1/games/"+c.game;}
    Map<String,Object> pending(EnginePotionHttpTest.Agent who)throws Exception{return map(c.call("GET",base()+"/checks/pending",who,null));}
    Map<String,Object> control(String name,String action,EnginePotionHttpTest.Agent who,boolean success)throws Exception{var check=pending(who);return sample(name,"POST",base()+"/checks/"+n(check,"checkId")+"/"+action,who,Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(check,"stateVersion"),"authorizationRound",n(check,"authorizationRound")),success);}
    @Test void 双人投骰独立确认重投重启和商店选领通过真实HTTP()throws Exception{
        if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null && !System.getenv("ES_ENGINE_V2_MYSQL_URL").isBlank())throw new IllegalStateException("本批HTTP只允许单一隔离H2");Database.source=EngineTestDatabase.create();try(var identity=Database.source.getConnection()){assertTrue(identity.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}try{
            launch();c.a=c.register("偷窃隔离甲");c.b=c.register("偷窃隔离乙");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","新偷窃隔离HTTP","maxPlayers",2))),"roomId");c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",101));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",105));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();
            var store=c.context.getBean(EngineStore.class);long defender=c.players.get(c.b.user());long cell=n(store.configs(c.game,com.ariaplume.es.game.engine.resource.ResourceKind.CELL,true).stream().filter(x->tag(x,"WEATHER_FACTORY")).findFirst().orElseThrow(),"id");store.jdbc().update("UPDATE game_player SET current_cell_id=? WHERE game_id=?",cell,c.game);store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'THEFT_HTTP_FIXTURE','THEFT_HTTP_FIXTURE','STATE',0,?,?,'ACTIVE')",c.game,c.hero,json(Map.of("mind",-4)),n(store.clock(c.game,c.hero),"personal_turn_no"));
            long sweetie=n(store.one("SELECT source_id FROM game_copy_partner WHERE game_id=? AND logical_code='SWEETIE_BELLE'",c.game),"source_id");var card=store.one("SELECT id FROM game_partner_card WHERE game_id=? AND partner_id=? AND card_status='DECK'",c.game,sweetie);long pp=store.insert("INSERT INTO player_partner(game_id,player_id,partner_id,partner_card_id,status) VALUES(?,?,?,?,'ACTIVE')",c.game,c.hero,sweetie,n(card,"id"));store.changed("UPDATE game_partner_card SET card_status='PLAYER',owner_player_id=?,player_partner_id=?,deck_position=NULL WHERE id=?",c.hero,pp,n(card,"id"));store.changed("INSERT INTO game_partner_activation(player_partner_id,game_id,player_id,effective_personal_turn) VALUES(?,?,?,?)",pp,c.game,c.hero,n(store.clock(c.game,c.hero),"personal_turn_no"));
            sample("qualification","GET",base()+"/player-view",c.a,null,true);var request=c.body("STEAL",Map.of("targetType","PLAYER_COINS","targetPlayerId",defender,"attributeType","SPEED"));var prepared=sample("duelPrepared","POST",base()+"/actions",c.a,request,true);assertEquals("WAITING_DRAW",s(map(prepared.get("pendingCheck")),"diceState"));control("attackerEarlyDrawRejected","draw",c.a,false);point.set(1);control("defenderDraw","draw",c.b,true);point.set(6);control("attackerDraw","draw",c.a,true);control("defenderConfirmed","confirm",c.b,true);sample("chanceAfterOpponentLocked","POST",base()+"/actions",c.a,c.body("USE_CHARACTER_SKILL",Map.of()),true);
            c.context.close();launch();c.lastHeartbeat=0;var restored=sample("restoredPending","GET",base()+"/checks/pending",c.a,null,true);assertTrue((boolean)map(map(restored.get("theft")).get("defender")).get("confirmed"));control("freeReroll","reroll",c.a,true);control("drawAfterReroll","draw",c.a,true);var settled=control("duelFinal","confirm",c.a,true);
            assertEquals(3,n(map(map(map(settled.get("theft")).get("result")).get("actualGains")),"coins"));sample("duelReplay","POST",base()+"/actions",c.a,request,true);c.end();c.ownTurn();store=c.context.getBean(EngineStore.class);cell=n(store.configs(c.game,com.ariaplume.es.game.engine.resource.ResourceKind.CELL,true).stream().filter(x->tag(x,"SHOP")).findFirst().orElseThrow(),"id");store.changed("UPDATE game_player SET current_cell_id=? WHERE id=?",cell,c.hero);
            sample("shopPrepared","POST",base()+"/actions",c.a,c.body("STEAL",Map.of("targetType","SHOP","attributeType","MAGIC")),true);control("shopResolved","confirm",c.a,true);sample("selectionSnapshot","GET",base()+"/public-operations/snapshot",c.a,null,true);var head=map(map(c.view().get("engineState")).get("pendingReward"));sample("selectOneRealShelfCard","POST",base()+"/actions",c.a,c.body("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"rewardId"),"cardId",n(list(head.get("candidates")).get(0),"cardId"))),true);head=map(map(c.view().get("engineState")).get("pendingReward"));sample("claimSelectedCard","POST",base()+"/actions",c.a,c.body("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"rewardId"),"cardId",n(list(head.get("candidates")).get(0),"cardId"))),true);sample("orderedPublicOperations","GET",base()+"/public-operations?limit=100",c.a,null,true);
            var path=Path.of("../http-samples.json");Files.writeString(path,json(Map.of("environment","ISOLATED_H2_REAL_HTTP","setup","隔离夹具设置低心灵、位置和真实ACTIVE甜贝儿；无运行库、未扩正式卡池；随机源固定仅用于复现","rawHttpSamples",samples,"heartbeatRequests",c.heartbeats)),StandardCharsets.UTF_8);assertTrue(c.heartbeats>=2);
        }finally{c.live=false;if(c.context!=null)c.context.close();}
    }
}
