package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import com.ariaplume.es.game.engine.resource.EngineDecks;
import com.ariaplume.es.game.engine.resource.ResourceKind;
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

// 只在隔离初始化内确定任务牌序与真实货架；开局后不访问数据库，游玩完全使用HTTP。
class EngineQuest052HttpTest {
    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource quest052HttpDataSource(){return source;}
        @Bean @Primary EngineDecks quest052DeterministicDecks(EngineStore store,EngineFacts facts) {
            return new EngineDecks(store,facts) {
                @Override public void initialize(long game) {
                    super.initialize(game);
                    store.jdbc().update("UPDATE game_quest_deck SET status='DECK' WHERE game_id=? AND status='OFFER'",game);
                    store.jdbc().update("DELETE FROM player_quest_offer WHERE game_id=?",game);
                    long quest=n(store.one("SELECT source_id FROM game_copy_quest WHERE game_id=? AND logical_code='OFFICIAL_QUEST_052'",game),"source_id");
                    store.jdbc().update("UPDATE game_quest_deck SET deck_position=-1 WHERE game_id=? AND quest_id=?",game,quest);replenishQuests(game);
                    store.jdbc().update("DELETE FROM shop_shelf WHERE game_id=?",game);
                    store.jdbc().update("UPDATE game_item_card SET card_status='DECK',shop_shelf_id=NULL WHERE game_id=? AND card_status='SHELF'",game);
                    int slot=0;
                    for(long item:List.of(1013L,1013L,1003L)) {
                        long card=n(store.one("SELECT id FROM game_item_card WHERE game_id=? AND item_id=? AND card_status='DECK' ORDER BY id LIMIT 1",game,item),"id");
                        long shelf=store.insert("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,90000102,?,?,?)",game,++slot,item,card);
                        store.changed("UPDATE game_item_card SET card_status='SHELF',shop_shelf_id=? WHERE game_id=? AND id=? AND card_status='DECK'",shelf,game,card);
                    }
                }
            };
        }
    }
    record Agent(String token,long user) { }
    ConfigurableApplicationContext context;String base;long game,room,hero;Agent a,b;int calls,works,heartbeats;
    long lastHeartbeat;boolean heartbeatEnabled;
    final Map<Long,Map<String,Object>> leases=new HashMap<>();
    final Map<String,Object> evidence=new LinkedHashMap<>();
    final Map<Long,Long> playerByUser=new HashMap<>();
    final List<Integer> spends=new ArrayList<>();
    @Test void registeredPlayersEarnMoveBuyCompleteAndRestoreRealPendingReward() throws Exception {
        Database.source=EngineTestDatabase.create();String kind;
        try(var c=Database.source.getConnection()){kind=c.getMetaData().getURL().startsWith("jdbc:mysql:")?"MYSQL_INNODB":"H2";}
        try {
            launch();a=register("水晶主测");b=register("水晶协测");
            room=n(map(call("POST","/api/v1/rooms",a,Map.of("roomName","052真实接口验收","maxPlayers",2))),"roomId");
            call("POST","/api/v1/rooms/"+room+"/join",b,Map.of());call("POST","/api/v1/rooms/"+room+"/ready",b,Map.of());
            call("POST","/api/v1/rooms/"+room+"/start-character-selection",a,Map.of());
            call("POST","/api/v1/rooms/"+room+"/select-character",a,Map.of("selectedCharacterId",105));call("POST","/api/v1/rooms/"+room+"/select-character",b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();
            while(game==0 && System.nanoTime()<until){var r=map(call("GET","/api/v1/rooms/"+room,a,null));if(r.get("currentGameId") instanceof Number id)game=id.longValue();else Thread.sleep(150);}
            assertTrue(game>0,"服务端选角到期未自动开局");
            var view=view();for(var p:list(view.get("players")))playerByUser.put(n(p,"userId"),n(p,"playerId"));hero=playerByUser.get(a.user());heartbeatEnabled=true;heartbeat();
            assertEquals(EngineAdmission.BATCH,s(map(view.get("engineState")),"batchId"));
            ownTurn();var offers=list(map(call("GET","/api/v1/games/"+game+"/quest-offers?playerId="+hero,a,null)).get("offers"));
            var q=offers.stream().filter(o->"OFFICIAL_QUEST_052".equals(s(o,"questCode"))).findFirst().orElseThrow();long quest=n(q,"questId");
            action("ACCEPT_QUEST",Map.of("questId",quest));assertEquals(0,n(own(),"coins"));
            // 从零金币出发，按普通道路移动到天气工厂，用现有自动打工判定赚够六金币。
            move(90000104);
            for(int bounded=0;n(own(),"coins")<6 && bounded<80;bounded++) {
                ownTurn();if(n(own(),"currentSocialPoints")<2){end();continue;}
                var attrs=map(own().get("effectiveAttributes"));String best=attrs.keySet().stream().max(Comparator.comparingLong(k->n(attrs,k))).orElseThrow().toUpperCase(Locale.ROOT);
                action("WORK",Map.of("attributeType",best));works++;
            }
            assertTrue(n(own(),"coins")>=6,"正常打工未获得购买所需金币");
            move(90000101);move(90000102);
            for(int price:List.of(2,2,1)) {
                ownTurn();if(n(own(),"currentSocialPoints")<1){end();ownTurn();}
                var shop=map(call("GET","/api/v1/games/"+game+"/shop/current?playerId="+hero,a,null));
                var item=list(shop.get("items")).stream().filter(i->n(i,"buyPrice")==price).findFirst().orElseThrow();
                var body=body("SHOP_BUY_ITEM",Map.of("shelfSlotId",n(item,"shelfSlotId")));
                var response=map(call("POST","/api/v1/games/"+game+"/actions",a,body));
                assertEquals(json(response),json(call("POST","/api/v1/games/"+game+"/actions",a,body)));spends.add(price);
                if(spends.size()==1) {
                    evidence.put("partialAction",response);evidence.put("partialQuery",query());assertEquals(2,n(list(response.get("questUpdates")).get(0),"progress"));
                    // 快速本地接口也必须实际跨过一个心跳周期，不能只以首次建连冒充持续心跳。
                    Thread.sleep(5100);heartbeat();
                }
                if(spends.size()==3)evidence.put("completedAction",response);
            }
            assertEquals(3,n(own(),"prestige"));assertEquals(3,inventory().size());
            var pending=map(map(view().get("engineState")).get("pendingReward"));assertNotNull(pending);assertFalse((Boolean)pending.get("canExecute"));assertTrue((Boolean)pending.get("canAbandon"));
            evidence.put("fullBagPending",pending);long reward=n(pending,"rewardId"),version=n(view(),"stateVersion");
            context.close();launch();var restored=map(map(view().get("engineState")).get("pendingReward"));assertEquals(reward,n(restored,"rewardId"));assertEquals(version,n(view(),"stateVersion"));
            evidence.put("completedQueryAfterRestart",query());assertEquals(5,n(list(query().get("completedQuests")).get(0),"progress"));
            action("DISCARD_ITEM",Map.of("playerItemId",n(inventory().get(0),"playerItemId")));
            var claim=action("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",reward,"cardId",n(list(restored.get("candidates")).get(0),"cardId")));
            evidence.put("claim",claim);assertNull(map(view().get("engineState")).get("pendingReward"));assertEquals(3,inventory().size());
            assertEquals(3,n(own(),"prestige"));assertEquals("RUNNING",s(view(),"gameStatus"));end();
            evidence.putAll(Map.of("databaseKind",kind,"gameId",game,"roomId",room,"requests",calls,"heartbeatRequests",heartbeats,"workAttempts",works,"actualPurchaseAmounts",spends,"restartRestored",true,"runtimeProgressOrCoinsUpdatedDirectly",false));
            Path dir=Path.of("target/verification-quest052");Files.createDirectories(dir);Files.writeString(dir.resolve("http-"+kind.toLowerCase(Locale.ROOT)+".json"),json(evidence),StandardCharsets.UTF_8);
            assertTrue(heartbeats>2);System.out.println("052真实HTTP验收："+kind+"，请求="+calls+"，打工="+works+"，消费="+spends+"，心跳="+heartbeats);
        }finally{heartbeatEnabled=false;if(context!=null)context.close();}
    }
    void launch(){context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");base="http://127.0.0.1:"+((WebServerApplicationContext)context).getWebServer().getPort();}
    Agent register(String name) throws Exception {String user="q052http_"+UUID.randomUUID().toString().replace("-","");call("POST","/api/v1/auth/register",null,Map.of("username",user,"password","TestOnly123","nickname",name));var r=map(call("POST","/api/v1/auth/login",null,Map.of("username",user,"password","TestOnly123")));return new Agent(s(r,"accessToken"),n(map(r.get("user")),"userId"));}
    Map<String,Object> view() throws Exception{return map(call("GET","/api/v1/games/"+game+"/player-view",a,null));}
    Map<String,Object> own() throws Exception{return list(view().get("players")).stream().filter(p->n(p,"playerId")==hero).findFirst().orElseThrow();}
    Map<String,Object> query() throws Exception{return map(call("GET","/api/v1/games/"+game+"/quests?playerId="+hero,a,null));}
    List<Map<String,Object>> inventory() throws Exception{return list(map(call("GET","/api/v1/games/"+game+"/items?playerId="+hero,a,null)).get("items"));}
    Map<String,Object> body(String action,Map<String,Object> payload) throws Exception {return Map.of("requestId",UUID.randomUUID().toString(),"playerId",hero,"stateVersion",n(view(),"stateVersion"),"actionType",action,"payload",payload);}
    Map<String,Object> action(String action,Map<String,Object> payload) throws Exception{var result=map(call("POST","/api/v1/games/"+game+"/actions",a,body(action,payload)));if(result.get("pendingCheck") instanceof Map<?,?>){var check=map(result.get("pendingCheck"));call("POST","/api/v1/games/"+game+"/checks/"+n(check,"checkId")+"/roll",a,Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(check,"stateVersion"),"authorizationRound",n(check,"authorizationRound"),"dice",6));}return result;}
    void ownTurn() throws Exception {var v=view();long current=n(map(v.get("engineState")),"currentPlayerId");if(current==hero)return;assertEquals(playerByUser.get(b.user()),current);call("POST","/api/v1/games/"+game+"/actions",b,Map.of("requestId",UUID.randomUUID().toString(),"playerId",current,"stateVersion",n(v,"stateVersion"),"actionType","END_TURN","payload",Map.of()));assertEquals(hero,n(map(view().get("engineState")),"currentPlayerId"));}
    void end() throws Exception{action("END_TURN",Map.of());}
    void move(long target) throws Exception {ownTurn();if(n(own(),"currentSpeedPoints")==0){end();ownTurn();}action("MOVE_ONE_STEP",Map.of("targetCellId",target));}
    Object call(String method,String path,Agent agent,Object body) throws Exception{heartbeat();var r=exchange(method,path,agent,body);assertEquals(1,n(r,"code"),()->path+" 请求="+json(body)+" 响应="+json(r));return r.get("data");}
    void heartbeat() throws Exception {if(!heartbeatEnabled || System.nanoTime()-lastHeartbeat<Duration.ofSeconds(5).toNanos())return;lastHeartbeat=System.nanoTime();for(var agent:List.of(a,b)){var old=leases.get(agent.user());var body=old==null?Map.of("clientInstanceId",UUID.randomUUID().toString()):Map.of("clientInstanceId",s(old,"clientInstanceId"),"connectionId",s(old,"connectionId"));var r=exchange("POST","/api/v1/games/"+game+"/players/"+playerByUser.get(agent.user())+"/connection?connected=true",agent,body);assertEquals(1,n(r,"code"),json(r));leases.put(agent.user(),map(map(map(r.get("data")).get("engineState")).get("connection")));heartbeats++;}}
    Map<String,Object> exchange(String method,String path,Agent agent,Object body) throws Exception {var c=(java.net.HttpURLConnection)URI.create(base+path).toURL().openConnection(java.net.Proxy.NO_PROXY);c.setRequestMethod(method);c.setConnectTimeout(5000);c.setReadTimeout(20000);c.setRequestProperty("Content-Type","application/json");if(agent!=null)c.setRequestProperty("Authorization","Bearer "+agent.token());if(body!=null){c.setDoOutput(true);try(var out=c.getOutputStream()){out.write(json(body).getBytes(StandardCharsets.UTF_8));}}try(var in=c.getResponseCode()<400?c.getInputStream():c.getErrorStream()){calls++;return object(new String(in.readAllBytes(),StandardCharsets.UTF_8));}finally{c.disconnect();}}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object v){return (Map<String,Object>)v;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object v){return (List<Map<String,Object>>)v;}
}
