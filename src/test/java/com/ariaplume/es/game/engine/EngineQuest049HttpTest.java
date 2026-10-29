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

// 只有隔离初始化确定任务牌序；此后进度、费用、回合和重连全部走认证HTTP。
class EngineQuest049HttpTest {
    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource quest049HttpSource(){return EngineTestDatabase.requireIsolated(source);}
        @Bean @Primary EngineDecks quest049HttpDecks(EngineStore store,EngineFacts facts){return new EngineDecks(store,facts){@Override public void initialize(long game){super.initialize(game);store.jdbc().update("DELETE FROM player_quest_offer WHERE game_id=?",game);store.jdbc().update("UPDATE game_quest_deck SET status='DECK',deck_position=deck_position+10 WHERE game_id=?",game);int position=0;for(String code:List.of("OFFICIAL_QUEST_049","OFFICIAL_QUEST_013","OFFICIAL_QUEST_016"))store.jdbc().update("UPDATE game_quest_deck SET deck_position=? WHERE game_id=? AND quest_id=(SELECT source_id FROM game_copy_quest WHERE game_id=? AND logical_code=?)",position++,game,game,code);replenishQuests(game);}};}
    }
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final EngineActiveDiceHttpTest process=new EngineActiveDiceHttpTest();final Map<String,Object> evidence=new LinkedHashMap<>();boolean mysql;long quest;int restarts;
    @Test void threeAttributeObjectivesThroughPhysicalStyleDiceAndRealRestart() throws Exception {
        Database.source=EngineTestDatabase.create();try(var connection=Database.source.getConnection()){mysql=connection.getMetaData().getURL().startsWith("jdbc:mysql:");}
        try {
            launch(false);c.a=c.register("谜案主测");c.b=c.register("谜案协测");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","049多目标HTTP","maxPlayers",2))),"roomId");c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);
            for(var player:list(c.view().get("players")))c.players.put(n(player,"userId"),n(player,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();assertEquals(0,n(c.own(),"coins"));
            var offers=list(map(c.call("GET","/api/v1/games/"+c.game+"/quest-offers?playerId="+c.hero,c.a,null)).get("offers"));quest=n(offers.stream().filter(q->"OFFICIAL_QUEST_049".equals(s(q,"questCode"))).findFirst().orElseThrow(),"questId");c.action("ACCEPT_QUEST",Map.of("questId",quest));evidence.put("zero",query(false));c.move(90000107);c.move(90000120);social();var pending=prepare("SPEED");evidence.put("pending",pending);
            restart();var restored=map(c.call("GET","/api/v1/games/"+c.game+"/checks/pending",c.a,null));assertEquals(n(pending,"checkId"),n(restored,"checkId"));assertEquals(pending.get("preparation"),restored.get("preparation"));assertEquals(pending.get("expiresAt"),restored.get("expiresAt"));evidence.put("restoredPending",restored);evidence.put("one",confirm(restored,6));assertEquals(1,n(query(false),"progress"));
            long version=n(c.view(),"stateVersion"),social=n(c.own(),"currentSocialPoints");var denied=c.exchange("POST","/api/v1/games/"+c.game+"/actions",c.a,c.body("QUEST_SOCIAL_CHECK",Map.of("questId",quest,"attributeType","SPEED")));assertEquals("ACTION_NOT_AVAILABLE",s(denied,"errorCode"));assertEquals(version,n(c.view(),"stateVersion"));assertEquals(social,n(c.own(),"currentSocialPoints"));
            social();evidence.put("failedMagic",confirm(prepare("MAGIC"),1));assertEquals(1,n(query(false),"progress"));social();evidence.put("two",confirm(prepare("SOCIAL"),6));assertEquals(2,n(query(false),"progress"));restart();evidence.put("restoredTwo",query(false));assertEquals(2,n(query(false),"progress"));social();evidence.put("three",confirm(prepare("MAGIC"),6));assertEquals(3,n(query(true),"progress"));assertEquals(3,n(c.own(),"coins"));assertEquals(2,n(c.own(),"prestige"));restart();evidence.put("restoredCompleted",query(true));assertEquals(3,n(query(true),"progress"));assertEquals(3,n(c.own(),"coins"));assertEquals(2,n(c.own(),"prestige"));Thread.sleep(5100);c.heartbeat();assertTrue(c.heartbeats>=6);
            evidence.put("databaseKind",mysql?"MYSQL_INNODB":"H2");evidence.put("requests",c.calls);evidence.put("heartbeatRequests",c.heartbeats);evidence.put("applicationRestarts",restarts);evidence.put("independentRestartJvms",process.processStarts);evidence.put("postInitializationDirectWrites",false);var path=Path.of("target/verification-quest049");Files.createDirectories(path);Files.writeString(path.resolve(mysql?"http-mysql.json":"http-h2.json"),json(evidence),StandardCharsets.UTF_8);System.out.println("049真实HTTP："+(mysql?"MYSQL_INNODB":"H2")+" 请求="+c.calls+" 心跳="+c.heartbeats+" 重启="+restarts);
        }finally{c.live=false;stop();}
    }
    void social() throws Exception{c.ownTurn();if(n(c.own(),"currentSocialPoints")<1){c.end();c.ownTurn();}}
    Map<String,Object> prepare(String attr) throws Exception{var result=map(c.call("POST","/api/v1/games/"+c.game+"/actions",c.a,c.body("QUEST_SOCIAL_CHECK",Map.of("questId",quest,"attributeType",attr))));return map(result.get("pendingCheck"));}
    Map<String,Object> confirm(Map<String,Object> pending,int dice) throws Exception{var body=Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(pending,"stateVersion"),"authorizationRound",n(pending,"authorizationRound"),"dice",dice);String path="/api/v1/games/"+c.game+"/checks/"+n(pending,"checkId")+"/roll";var result=map(c.call("POST",path,c.a,body));assertEquals(dice==6,map(result.get("checkResult")).get("success"));var updates=list(result.get("questUpdates"));assertEquals(1,updates.size());assertEquals(3,list(updates.get(0).get("objectives")).size());assertEquals(json(result),json(c.call("POST",path,c.a,body)));return result;}
    Map<String,Object> query(boolean completed) throws Exception{var list=map(c.call("GET","/api/v1/games/"+c.game+"/quests?playerId="+c.hero,c.a,null));var q=list(list.get(completed?"completedQuests":"quests")).stream().filter(v->n(v,"questId")==quest).findFirst().orElseThrow();assertEquals(3,list(q.get("objectives")).size());assertEquals(3,list(q.get("checkAttributes")).size());return q;}
    void launch(boolean restoring) throws Exception{if(mysql && restoring){process.mysql=true;EngineActiveDiceHttpTest.Database.source=Database.source;process.launch();c.base=process.c.base;}else{c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();}c.leases.clear();c.lastHeartbeat=0;}
    void restart() throws Exception{stop();restarts++;launch(true);}
    void stop() throws Exception{if(c.context!=null){c.context.close();c.context=null;}process.stop();}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object value){return (Map<String,Object>)value;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object value){return (List<Map<String,Object>>)value;}
}
