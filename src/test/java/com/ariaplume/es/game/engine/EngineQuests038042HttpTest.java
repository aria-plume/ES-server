package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import com.ariaplume.es.game.engine.resource.EngineDecks;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.annotation.*;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 只在隔离开局初始化时固定真实牌序；之后全部通过带认证和心跳的HTTP游玩。
class EngineQuests038042HttpTest {
    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource ordinaryHttpDataSource(){return source;}
        @Bean @Primary EngineDecks ordinaryHttpDecks(EngineStore store,EngineFacts facts){return new EngineDecks(store,facts){
            @Override public void initialize(long game){
                super.initialize(game);
                store.jdbc().update("DELETE FROM player_quest_offer WHERE game_id=?",game);store.jdbc().update("UPDATE game_quest_deck SET status='DECK',deck_position=deck_position+10 WHERE game_id=?",game);
                int index=0;for(String code:List.of("OFFICIAL_QUEST_038","OFFICIAL_QUEST_042","OFFICIAL_QUEST_013"))store.jdbc().update("UPDATE game_quest_deck SET deck_position=? WHERE game_id=? AND quest_id=(SELECT source_id FROM game_copy_quest WHERE game_id=? AND logical_code=?)",index++,game,game,code);replenishQuests(game);
                store.jdbc().update("DELETE FROM shop_shelf WHERE game_id=?",game);store.jdbc().update("UPDATE game_item_card SET card_status='DECK',shop_shelf_id=NULL WHERE game_id=? AND card_status='SHELF'",game);
                int slot=0;for(long item:List.of(1017L,1017L,1013L)){long card=n(store.one("SELECT id FROM game_item_card WHERE game_id=? AND item_id=? AND card_status='DECK' ORDER BY id LIMIT 1",game,item),"id");long shelf=store.insert("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,90000102,?,?,?)",game,++slot,item,card);store.changed("UPDATE game_item_card SET card_status='SHELF',shop_shelf_id=? WHERE game_id=? AND id=?",shelf,game,card);}
            }
        };}
    }
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final EngineActiveDiceHttpTest process=new EngineActiveDiceHttpTest();
    final Map<String,Object> evidence=new LinkedHashMap<>();boolean mysql;int restarts;
    @Test void completeBothOrdinaryQuestsThroughRealHttpAndRestorePersistedProgress() throws Exception {
        Database.source=EngineTestDatabase.create();try(var connection=Database.source.getConnection()){mysql=connection.getMetaData().getURL().startsWith("jdbc:mysql:");}
        try {
            launch(false);c.a=c.register("保姆主测");c.b=c.register("研究协测");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","038042闭环","maxPlayers",2))),"roomId");c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);
            for(var player:list(c.view().get("players")))c.players.put(n(player,"userId"),n(player,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();assertEquals(0,n(c.own(),"coins"));assertEquals(EngineAdmission.BATCH,s(map(c.view().get("engineState")),"batchId"));
            long q38=accept("OFFICIAL_QUEST_038"),q42=accept("OFFICIAL_QUEST_042");c.move(90000107);social(1);
            evidence.put("partial038",check(q38,"MAGIC",6));assertEquals(1,n(quest(q38,false),"progress"));assertEquals(0,n(c.own(),"coins"));
            restart();evidence.put("restoredPartial038",quest(q38,false));assertEquals(1,n(quest(q38,false),"progress"));social(1);evidence.put("failed038",check(q38,"SPEED",1));assertEquals(1,n(quest(q38,false),"progress"));
            social(1);check(q38,"MAGIC",6);assertEquals(2,n(quest(q38,false),"progress"));social(1);evidence.put("completed038",check(q38,"CHARM",6));assertEquals(3,n(quest(q38,true),"progress"));assertEquals(3,n(c.own(),"coins"));assertEquals(1,n(c.own(),"prestige"));
            c.move(90000101);c.move(90000104);social(2);c.action("WORK",Map.of("attributeType","MAGIC"));assertEquals(5,n(c.own(),"coins"));c.move(90000101);c.move(90000102);long item=c.buyPotion();assertEquals(3,n(c.own(),"coins"));c.move(90000101);c.move(90000104);c.move(90000113);
            long social=n(c.own(),"currentSocialPoints");var request=c.body("SUBMIT_QUEST_ITEM",Map.of("questId",q42,"playerItemId",item));var submitted=map(c.call("POST","/api/v1/games/"+c.game+"/actions",c.a,request));evidence.put("submitted042",submitted);assertEquals(social,n(c.own(),"currentSocialPoints"));assertEquals(6,n(c.own(),"coins"));assertEquals(3,n(c.own(),"prestige"));assertTrue(list(c.own().get("activeItemEffects")).isEmpty());assertEquals(json(submitted),json(c.call("POST","/api/v1/games/"+c.game+"/actions",c.a,request)));
            restart();var restored=map(c.call("GET",query(),c.a,null));evidence.put("restoredCompleted",restored);assertEquals(2,list(restored.get("completedQuests")).size());assertTrue(list(restored.get("quests")).isEmpty());assertEquals(6,n(c.own(),"coins"));assertEquals(3,n(c.own(),"prestige"));Thread.sleep(5100);c.heartbeat();assertTrue(c.heartbeats>=4);
            evidence.put("databaseKind",mysql?"MYSQL_INNODB":"H2");evidence.put("requests",c.calls);evidence.put("heartbeatRequests",c.heartbeats);evidence.put("applicationRestarts",restarts);evidence.put("independentRestartJvms",process.processStarts);evidence.put("postInitializationDirectWrites",false);evidence.put("potionPrice",2);var path=Path.of("target/verification-quests038042");Files.createDirectories(path);Files.writeString(path.resolve(mysql?"http-mysql.json":"http-h2.json"),json(evidence),StandardCharsets.UTF_8);
            System.out.println("038042真实HTTP："+(mysql?"MYSQL_INNODB":"H2")+" 请求="+c.calls+" 心跳="+c.heartbeats+" 重启="+restarts);
        }finally{c.live=false;stop();}
    }
    long accept(String code) throws Exception{social(1);var offers=list(map(c.call("GET","/api/v1/games/"+c.game+"/quest-offers?playerId="+c.hero,c.a,null)).get("offers"));long id=n(offers.stream().filter(q->code.equals(s(q,"questCode"))).findFirst().orElseThrow(),"questId");c.action("ACCEPT_QUEST",Map.of("questId",id));return id;}
    Map<String,Object> check(long quest,String attribute,int dice) throws Exception{var prepared=map(c.call("POST","/api/v1/games/"+c.game+"/actions",c.a,c.body("QUEST_SOCIAL_CHECK",Map.of("questId",quest,"attributeType",attribute))));var pending=map(prepared.get("pendingCheck"));assertEquals("WAITING_ROLL",s(pending,"status"));evidence.putIfAbsent("prepared038",prepared);var body=Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(pending,"stateVersion"),"authorizationRound",n(pending,"authorizationRound"),"dice",dice);String path="/api/v1/games/"+c.game+"/checks/"+n(pending,"checkId")+"/roll";var result=map(c.call("POST",path,c.a,body));assertEquals(dice!=1,map(result.get("checkResult")).get("success"));assertEquals(json(result),json(c.call("POST",path,c.a,body)));return result;}
    String query(){return "/api/v1/games/"+c.game+"/quests?playerId="+c.hero;}
    Map<String,Object> quest(long id,boolean completed) throws Exception{return list(map(c.call("GET",query(),c.a,null)).get(completed?"completedQuests":"quests")).stream().filter(q->n(q,"questId")==id).findFirst().orElseThrow();}
    void social(int minimum) throws Exception{c.ownTurn();if(n(c.own(),"currentSocialPoints")<minimum){c.end();c.ownTurn();}assertTrue(n(c.own(),"currentSocialPoints")>=minimum);}
    void launch(boolean restoring) throws Exception{if(mysql && restoring){process.mysql=true;EngineActiveDiceHttpTest.Database.source=Database.source;process.launch();c.base=process.c.base;}else{c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();}c.leases.clear();c.lastHeartbeat=0;}
    void restart() throws Exception{stop();restarts++;launch(true);}
    void stop() throws Exception{if(c.context!=null){c.context.close();c.context=null;}process.stop();}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object value){return (Map<String,Object>)value;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object value){return (List<Map<String,Object>>)value;}
}
