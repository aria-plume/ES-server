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

// 仅初始化确定任务板顺序；之后所有位置、个人回合、进度和领奖都由认证HTTP产生。
class EngineQuest014HttpTest {
    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource stayHttpDataSource(){return EngineTestDatabase.requireIsolated(source);}
        @Bean @Primary EngineDecks stayHttpDecks(EngineStore store,EngineFacts facts){return new EngineDecks(store,facts){@Override public void initialize(long game){super.initialize(game);store.jdbc().update("DELETE FROM player_quest_offer WHERE game_id=?",game);store.jdbc().update("UPDATE game_quest_deck SET status='DECK',deck_position=deck_position+10 WHERE game_id=?",game);int i=0;for(String code:List.of("OFFICIAL_QUEST_014","OFFICIAL_QUEST_006","OFFICIAL_QUEST_013"))store.jdbc().update("UPDATE game_quest_deck SET deck_position=? WHERE game_id=? AND quest_id=(SELECT source_id FROM game_copy_quest WHERE game_id=? AND logical_code=?)",i++,game,game,code);replenishQuests(game);}};}
    }
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final EngineActiveDiceHttpTest process=new EngineActiveDiceHttpTest();final Map<String,Object> evidence=new LinkedHashMap<>();boolean mysql;long quest,home,away;int restarts;
    @Test void realWholeTurnsResetAndRestartRecovery()throws Exception{
        Database.source=EngineTestDatabase.create();try(var connection=Database.source.getConnection()){mysql=connection.getMetaData().getURL().startsWith("jdbc:mysql:");}
        try{
            launch(false);c.a=c.register("停留主测");c.b=c.register("停留协测");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","014完整停留HTTP","maxPlayers",2))),"roomId");c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);
            for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();
            var layout=map(c.call("GET","/api/v1/games/"+c.game+"/map",c.a,null));var cells=list(layout.get("cells"));home=n(cells.stream().filter(p->((Collection<?>)p.get("interactionTags")).contains("CITY_HALL")).findFirst().orElseThrow(),"cellId");
            away=n(cells.stream().filter(p->((Collection<?>)p.get("interactionTags")).contains("SHOP")).filter(p->list(layout.get("edges")).stream().anyMatch(e->"NORMAL".equals(s(e,"edgeType")) && (n(e,"fromCellId")==home && n(e,"toCellId")==n(p,"cellId") || n(e,"toCellId")==home && n(e,"fromCellId")==n(p,"cellId")))).findFirst().orElseThrow(),"cellId");
            var offers=list(map(c.call("GET","/api/v1/games/"+c.game+"/quest-offers?playerId="+c.hero,c.a,null)).get("offers"));quest=n(offers.stream().filter(q->"OFFICIAL_QUEST_014".equals(s(q,"questCode"))).findFirst().orElseThrow(),"questId");
            evidence.put("acceptedAction",c.action("ACCEPT_QUEST",Map.of("questId",quest)));evidence.put("accepted",query(false));assertEquals("ACCEPTING_TURN",s(map(query(false).get("stayState")),"eligibilityReason"));end();assertEquals(0,n(query(false),"progress"));c.ownTurn();var middle=query(false);assertEquals(true,map(middle.get("stayState")).get("eligibleThisTurn"));restart();assertEquals(json(middle),json(query(false)));evidence.put("middleRestored",query(false));
            evidence.put("oneAction",end());assertEquals(1,n(query(false),"progress"));evidence.put("one",query(false));restart();assertEquals(1,n(query(false),"progress"));evidence.put("oneRestored",query(false));c.ownTurn();
            evidence.put("resetAction",c.action("MOVE_ONE_STEP",Map.of("targetCellId",away)));assertEquals(0,n(query(false),"progress"));c.action("MOVE_ONE_STEP",Map.of("targetCellId",home));var reset=query(false);assertEquals("LEFT_DURING_TURN",s(map(reset.get("stayState")),"eligibilityReason"));restart();assertEquals(json(reset),json(query(false)));evidence.put("resetRestored",query(false));end();assertEquals(0,n(query(false),"progress"));
            c.ownTurn();end();assertEquals(1,n(query(false),"progress"));evidence.put("recountedOne",query(false));c.ownTurn();evidence.put("completedAction",end());assertEquals(2,n(query(true),"progress"));assertEquals(2,n(c.own(),"prestige"));assertEquals(0,n(c.own(),"coins"));assertNull(map(c.view().get("engineState")).get("pendingReward"));restart();evidence.put("completedRestored",query(true));assertEquals(2,n(c.own(),"prestige"));Thread.sleep(5100);c.heartbeat();assertTrue(c.heartbeats>=8);
            evidence.put("databaseKind",mysql?"MYSQL_INNODB":"H2");evidence.put("requests",c.calls);evidence.put("heartbeatRequests",c.heartbeats);evidence.put("applicationRestarts",restarts);evidence.put("independentRestartJvms",process.processStarts);evidence.put("postInitializationDirectWrites",false);var folder=Path.of("target/verification-quest014");Files.createDirectories(folder);Files.writeString(folder.resolve(mysql?"http-mysql.json":"http-h2.json"),json(evidence),StandardCharsets.UTF_8);System.out.println("014真实HTTP："+(mysql?"MYSQL_INNODB":"H2")+" 请求="+c.calls+" 心跳="+c.heartbeats+" 重启="+restarts);
        }finally{c.live=false;stop();}
    }
    Map<String,Object> end()throws Exception{var body=c.body("END_TURN",Map.of());String path="/api/v1/games/"+c.game+"/actions";var first=map(c.call("POST",path,c.a,body));assertEquals(json(first),json(c.call("POST",path,c.a,body)));return first;}
    Map<String,Object> query(boolean complete)throws Exception{var response=map(c.call("GET","/api/v1/games/"+c.game+"/quests?playerId="+c.hero,c.a,null));var q=list(response.get(complete?"completedQuests":"quests")).stream().filter(v->n(v,"questId")==quest).findFirst().orElseThrow();assertEquals(1,list(q.get("objectives")).size());assertNotNull(q.get("stayState"));return q;}
    void launch(boolean restoring)throws Exception{if(mysql && restoring){process.mysql=true;EngineActiveDiceHttpTest.Database.source=Database.source;process.launch();c.base=process.c.base;}else{c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();}c.leases.clear();c.lastHeartbeat=0;}
    void restart()throws Exception{stop();restarts++;launch(true);}
    void stop()throws Exception{if(c.context!=null){c.context.close();c.context=null;}process.stop();}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object v){return (Map<String,Object>)v;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object v){return (List<Map<String,Object>>)v;}
}
