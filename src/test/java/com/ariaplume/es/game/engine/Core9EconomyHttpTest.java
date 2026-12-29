package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 只在隔离初始化中给现有可达测试格添加交换入口；注册后仅HTTP，不改资金/位置/进度。
class Core9EconomyHttpTest {
    @TestConfiguration static class Database {static DataSource source;@Bean @Primary DataSource economyHttpSource(){return source;}}
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final Map<String,Object> samples=new LinkedHashMap<>();
    @Test void 注册双人三金币正常移动双向兑换重放不足拒绝及重启恢复()throws Exception{
        Database.source=EngineTestDatabase.create();String kind;try(var connection=Database.source.getConnection()){kind=connection.getMetaData().getURL().startsWith("jdbc:mysql:")?"mysql":"h2";}
        assertEquals(1,new JdbcTemplate(Database.source).update("UPDATE map_cell SET interaction_tags=CONCAT(interaction_tags,',EXCHANGE') WHERE map_id=900001 AND cell_code='V23'"));
        try{launch();c.a=c.register("兑换主测");c.b=c.register("兑换协测");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","经济规则HTTP","maxPlayers",2))),"roomId");c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);for(var player:list(c.view().get("players")))c.players.put(n(player,"userId"),n(player,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();
            samples.put("initial",c.exchange("GET","/api/v1/games/"+c.game+"/player-view",c.a,null));assertTrue(list(c.view().get("players")).stream().allMatch(p->n(p,"coins")==3));
            c.ownTurn();c.move(90000103);var request=c.body("RESOURCE_EXCHANGE",Map.of("direction","COINS_TO_PRESTIGE","groups",1));var first=action("coinsToPrestige",request);var result=map(map(first.get("data")).get("resourceExchange"));assertEquals(-3,n(result,"coinsChange"));assertEquals(-2,n(result,"socialChange"));assertEquals(1,n(result,"prestigeChange"));assertEquals(0,n(c.own(),"coins"));assertEquals(json(first),json(c.exchange("POST","/api/v1/games/"+c.game+"/actions",c.a,request)));
            long version=n(c.view(),"stateVersion");var refusedBody=c.body("RESOURCE_EXCHANGE",Map.of("direction","COINS_TO_PRESTIGE","groups",2));var refused=c.exchange("POST","/api/v1/games/"+c.game+"/actions",c.a,refusedBody);assertEquals("RESOURCE_NOT_ENOUGH",refused.get("errorCode"));assertEquals(version,n(c.view(),"stateVersion"));samples.put("insufficient",Map.of("request",refusedBody,"response",refused));
            c.end();c.ownTurn();action("prestigeToCoins",c.body("RESOURCE_EXCHANGE",Map.of("direction","PRESTIGE_TO_COINS","groups",1)));assertEquals(3,n(c.own(),"coins"));assertEquals(0,n(c.own(),"prestige"));
            c.context.close();launch();c.leases.clear();c.lastHeartbeat=0;c.heartbeat();samples.put("restored",c.exchange("GET","/api/v1/games/"+c.game+"/player-view",c.a,null));assertTrue(list(c.view().get("players")).stream().allMatch(p->n(p,"coins")==3));var folder=Path.of("target/core9-economy-http");Files.createDirectories(folder);Files.writeString(folder.resolve("http-"+kind+".json"),json(Map.of("verification","ISOLATED_REAL_HTTP","databaseKind",kind,"directRuntimeWrites",false,"heartbeatRequests",c.heartbeats,"samples",samples)),StandardCharsets.UTF_8);
        }finally{c.live=false;if(c.context!=null)c.context.close();}
    }
    Map<String,Object> action(String key,Map<String,Object> request)throws Exception{String path="/api/v1/games/"+c.game+"/actions";var result=c.exchange("POST",path,c.a,request);assertEquals(1,n(result,"code"),json(result));samples.put(key,Map.of("method","POST","path",path,"request",request,"response",result));return result;}
    void launch(){c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.address=127.0.0.1","--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object value){return (Map<String,Object>)value;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object value){return (List<Map<String,Object>>)value;}
}
