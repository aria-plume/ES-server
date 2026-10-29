package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import com.ariaplume.es.game.engine.resource.EngineDecks;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.*;
import javax.sql.DataSource;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 隔离初始化仅确定真实商品顺序；开始注册后不写数据库，全部游玩、回合和重连走HTTP。
class EnginePotionHttpTest {
    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource potionHttpDataSource(){return source;}
        @Bean @Primary EngineDecks potionHttpDecks(EngineStore store,EngineFacts facts){return new EngineDecks(store,facts){
            @Override public void initialize(long game){super.initialize(game);store.jdbc().update("DELETE FROM shop_shelf WHERE game_id=?",game);store.jdbc().update("UPDATE game_item_card SET card_status='DECK',shop_shelf_id=NULL WHERE game_id=? AND card_status='SHELF'",game);int slot=0;for(long item:List.of(1017L,1017L,1013L)){long card=n(store.one("SELECT id FROM game_item_card WHERE game_id=? AND item_id=? AND card_status='DECK' ORDER BY id LIMIT 1",game,item),"id");long shelf=store.insert("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,90000102,?,?,?)",game,++slot,item,card);store.changed("UPDATE game_item_card SET card_status='SHELF',shop_shelf_id=? WHERE game_id=? AND id=?",shelf,game,card);}}
        };}
    }
    record Agent(String token,long user) { }
    ConfigurableApplicationContext context;String base;Agent a,b;long game,room,hero,lastHeartbeat;boolean live;int calls,works,heartbeats;
    final Map<Long,Long> players=new HashMap<>();final Map<Long,Map<String,Object>> leases=new HashMap<>();final Map<String,Object> evidence=new LinkedHashMap<>();
    @Test void buyUseOverlapRotateRestartAndExpireThroughRealHttp() throws Exception {
        Database.source=EngineTestDatabase.create();String kind;try(var c=Database.source.getConnection()){kind=c.getMetaData().getURL().startsWith("jdbc:mysql:")?"MYSQL_INNODB":"H2";}
        try {
            launch();a=register("药剂主测");b=register("药剂协测");room=n(map(call("POST","/api/v1/rooms",a,Map.of("roomName","药剂HTTP验收","maxPlayers",2))),"roomId");
            call("POST","/api/v1/rooms/"+room+"/join",b,Map.of());call("POST","/api/v1/rooms/"+room+"/ready",b,Map.of());call("POST","/api/v1/rooms/"+room+"/start-character-selection",a,Map.of());
            call("POST","/api/v1/rooms/"+room+"/select-character",a,Map.of("selectedCharacterId",105));call("POST","/api/v1/rooms/"+room+"/select-character",b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(game==0 && System.nanoTime()<until){var r=map(call("GET","/api/v1/rooms/"+room,a,null));if(r.get("currentGameId") instanceof Number id)game=id.longValue();else Thread.sleep(150);}assertTrue(game>0);
            for(var p:list(view().get("players")))players.put(n(p,"userId"),n(p,"playerId"));hero=players.get(a.user());live=true;heartbeat();ownTurn();
            assertEquals(EngineAdmission.BATCH,s(map(view().get("engineState")),"batchId"));assertEquals(0,n(own(),"coins"));move(90000104);
            for(int bounded=0;n(own(),"coins")<4 && bounded<80;bounded++){ownTurn();if(n(own(),"currentSocialPoints")<2){end();continue;}var attrs=map(own().get("effectiveAttributes"));String best=attrs.keySet().stream().max(Comparator.comparingLong(k->n(attrs,k))).orElseThrow().toUpperCase(Locale.ROOT);action("WORK",Map.of("attributeType",best));works++;}
            assertTrue(n(own(),"coins")>=4);move(90000101);move(90000102);long first=buyPotion();var before=own();var baseAttributes=map(before.get("effectiveAttributes"));
            var firstRequest=body("PLAY_ITEM",Map.of("playerItemId",first));var used=map(call("POST","/api/v1/games/"+game+"/actions",a,firstRequest));evidence.put("singleUse",used);evidence.put("firstRequest",firstRequest);
            assertEquals(n(before,"currentSocialPoints"),n(own(),"currentSocialPoints"));assertEquals(n(before,"currentSpeedPoints"),n(own(),"currentSpeedPoints"));assertBonus(baseAttributes,1);
            long start=n(effects().get(0),"startsPersonalTurn"),effect=n(effects().get(0),"effectId");assertEquals(start+1,n(effects().get(0),"expiresPersonalTurn"));
            end();assertBonus(baseAttributes,1);assertEquals(start,n(effects().get(0),"currentPersonalTurn"));ownTurn();assertEquals(n(baseAttributes,"social")+1,n(own(),"currentSocialPoints"));assertEquals(n(baseAttributes,"speed")+1,n(own(),"currentSpeedPoints"));
            long second=buyPotion();var secondUse=action("USE_ITEM",Map.of("playerItemId",second));evidence.put("overlap",secondUse);assertEquals(2,effects().size());assertBonus(baseAttributes,2);assertEquals(start+1,n(effects().get(0),"expiresPersonalTurn"));assertEquals(start+2,n(effects().get(1),"expiresPersonalTurn"));
            // 重试必须重放原单层响应，而不能把当前双层状态改写进去。
            assertEquals(json(used),json(call("POST","/api/v1/games/"+game+"/actions",a,firstRequest)));
            context.close();launch();evidence.put("restoredOverlap",view());assertEquals(2,effects().size());assertBonus(baseAttributes,2);
            Thread.sleep(5100);heartbeat();end();evidence.put("firstExpired",view());assertEquals(1,effects().size());assertNotEquals(effect,n(effects().get(0),"effectId"));assertBonus(baseAttributes,1);
            ownTurn();assertEquals(start+2,n(effects().get(0),"currentPersonalTurn"));assertEquals(n(baseAttributes,"social")+1,n(own(),"currentSocialPoints"));end();assertTrue(effects().isEmpty());assertBonus(baseAttributes,0);evidence.put("allExpired",view());
            context.close();launch();assertTrue(effects().isEmpty());evidence.put("restoredExpired",view());assertBonus(baseAttributes,0);
            evidence.putAll(Map.of("databaseKind",kind,"gameId",game,"requests",calls,"workAttempts",works,"heartbeatRequests",heartbeats,"priceEach",2,"directlyChangedEffectsOrTurns",false));assertTrue(heartbeats>=4);
            var path=Path.of("target/verification-item1017");Files.createDirectories(path);Files.writeString(path.resolve("http-"+kind.toLowerCase(Locale.ROOT)+".json"),json(evidence),StandardCharsets.UTF_8);System.out.println("药剂真实HTTP验收："+kind+"，请求="+calls+"，打工="+works+"，心跳="+heartbeats);
        }finally{live=false;if(context!=null)context.close();}
    }
    void assertBonus(Map<String,Object> original,int bonus) throws Exception{var current=map(own().get("effectiveAttributes"));for(String key:original.keySet())assertEquals(n(original,key)+bonus,n(current,key),key);}
    List<Map<String,Object>> effects() throws Exception{return list(own().get("activeItemEffects"));}
    long buyPotion() throws Exception{ownTurn();if(n(own(),"currentSocialPoints")<1){end();ownTurn();}var shop=map(call("GET","/api/v1/games/"+game+"/shop/current?playerId="+hero,a,null));var item=list(shop.get("items")).stream().filter(i->n(i,"itemId")==1017).findFirst().orElseThrow();assertEquals(2,n(item,"buyPrice"));var bought=action("SHOP_BUY_ITEM",Map.of("shelfSlotId",n(item,"shelfSlotId")));return n(map(map(bought.get("shopBuy")).get("boughtItem")),"playerItemId");}
    void launch(){context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");base="http://127.0.0.1:"+((WebServerApplicationContext)context).getWebServer().getPort();}
    Agent register(String name) throws Exception{String user="potionhttp_"+UUID.randomUUID().toString().replace("-","");call("POST","/api/v1/auth/register",null,Map.of("username",user,"password","TestOnly123","nickname",name));var r=map(call("POST","/api/v1/auth/login",null,Map.of("username",user,"password","TestOnly123")));return new Agent(s(r,"accessToken"),n(map(r.get("user")),"userId"));}
    Map<String,Object> view() throws Exception{return map(call("GET","/api/v1/games/"+game+"/player-view",a,null));}
    Map<String,Object> own() throws Exception{return list(view().get("players")).stream().filter(p->n(p,"userId")==a.user()).findFirst().orElseThrow();}
    Map<String,Object> body(String action,Map<String,Object> payload) throws Exception{return Map.of("requestId",UUID.randomUUID().toString(),"playerId",hero,"stateVersion",n(view(),"stateVersion"),"actionType",action,"payload",payload);}
    Map<String,Object> action(String action,Map<String,Object> payload) throws Exception{var result=map(call("POST","/api/v1/games/"+game+"/actions",a,body(action,payload)));if(result.get("pendingCheck") instanceof Map<?,?>){var check=map(result.get("pendingCheck"));call("POST","/api/v1/games/"+game+"/checks/"+n(check,"checkId")+"/roll",a,Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(check,"stateVersion"),"authorizationRound",n(check,"authorizationRound"),"dice",6));}return result;}
    void end() throws Exception{action("END_TURN",Map.of());}
    void ownTurn() throws Exception{var v=view();long current=n(map(v.get("engineState")),"currentPlayerId");if(current==hero)return;assertEquals(players.get(b.user()),current);call("POST","/api/v1/games/"+game+"/actions",b,Map.of("requestId",UUID.randomUUID().toString(),"playerId",current,"stateVersion",n(v,"stateVersion"),"actionType","END_TURN","payload",Map.of()));}
    void move(long target) throws Exception{ownTurn();if(n(own(),"currentSpeedPoints")<1){end();ownTurn();}action("MOVE_ONE_STEP",Map.of("targetCellId",target));}
    Object call(String method,String path,Agent agent,Object body) throws Exception{heartbeat();var r=exchange(method,path,agent,body);assertEquals(1,n(r,"code"),()->path+" 请求="+json(body)+" 响应="+json(r));return r.get("data");}
    void heartbeat() throws Exception{if(!live || System.nanoTime()-lastHeartbeat<Duration.ofSeconds(5).toNanos())return;lastHeartbeat=System.nanoTime();for(var agent:List.of(a,b)){var old=leases.get(agent.user());var body=old==null?Map.of("clientInstanceId",UUID.randomUUID().toString()):Map.of("clientInstanceId",s(old,"clientInstanceId"),"connectionId",s(old,"connectionId"));var r=exchange("POST","/api/v1/games/"+game+"/players/"+players.get(agent.user())+"/connection?connected=true",agent,body);assertEquals(1,n(r,"code"),json(r));leases.put(agent.user(),map(map(map(r.get("data")).get("engineState")).get("connection")));heartbeats++;}}
    Map<String,Object> exchange(String method,String path,Agent agent,Object body) throws Exception{var c=(java.net.HttpURLConnection)URI.create(base+path).toURL().openConnection(java.net.Proxy.NO_PROXY);c.setRequestMethod(method);c.setConnectTimeout(5000);c.setReadTimeout(20000);c.setRequestProperty("Content-Type","application/json");if(agent!=null)c.setRequestProperty("Authorization","Bearer "+agent.token());if(body!=null){c.setDoOutput(true);try(var out=c.getOutputStream()){out.write(json(body).getBytes(StandardCharsets.UTF_8));}}try(var in=c.getResponseCode()<400?c.getInputStream():c.getErrorStream()){calls++;return object(new String(in.readAllBytes(),StandardCharsets.UTF_8));}finally{c.disconnect();}}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object v){return (Map<String,Object>)v;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object v){return (List<Map<String,Object>>)v;}
}
