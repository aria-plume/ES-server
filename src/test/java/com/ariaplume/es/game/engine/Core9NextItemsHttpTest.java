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

// 仅开局确定三张实卡，注册后只使用HTTP，不直接写金币、位置或任务/效果状态。
class Core9NextItemsHttpTest {
    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource nextItemsHttpSource(){return source;}
        @Bean @Primary EngineDecks nextItemsOrder(EngineStore store,EngineFacts facts){return new EngineDecks(store,facts){@Override public void initialize(long game){super.initialize(game);EngineTestDatabase.shopFixture(store,game,List.of(1012L,1030L,1031L));}};}
    }
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final Map<String,Object> samples=new LinkedHashMap<>();
    @Test void 正常注册取卡免费刷新宝石逐件领取望远镜取消和重启恢复()throws Exception{
        Database.source=EngineTestDatabase.create();String kind;try(var conn=Database.source.getConnection()){kind=conn.getMetaData().getURL().startsWith("jdbc:mysql:")?"mysql":"h2";}
        try{
            launch();c.a=c.register("新卡主测");c.b=c.register("新卡协测");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","后八种道具HTTP","maxPlayers",2))),"roomId");c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var r=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(r.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();c.move(90000104);
            for(int i=0;n(c.own(),"coins")<5 && i<100;i++){c.ownTurn();if(n(c.own(),"currentSocialPoints")<2){c.end();continue;}var prepared=map(c.call("POST","/api/v1/games/"+c.game+"/actions",c.a,c.body("WORK",Map.of("attributeType","STRENGTH","diceProtocol","SERVER_DICE_V1"))));var p=map(prepared.get("pendingCheck"));c.call("POST","/api/v1/games/"+c.game+"/checks/"+n(p,"checkId")+"/confirm",c.a,Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(p,"stateVersion"),"authorizationRound",0));}
            assertTrue(n(c.own(),"coins")>=5);c.move(90000101);c.move(90000102);long mic=buy(1012),gem=buy(1030),telescope=buy(1031);
            samples.put("emptyPending",c.exchange("GET","/api/v1/games/"+c.game+"/checks/pending",c.a,null));samples.put("emptyReservations",c.exchange("GET","/api/v1/games/"+c.game+"/shop/current?playerId="+c.hero,c.a,null));
            var rejectedBody=c.body("USE_ITEM",Map.of("playerItemId",gem));long version=n(c.view(),"stateVersion");var rejected=c.exchange("POST","/api/v1/games/"+c.game+"/actions",c.a,rejectedBody);assertNotEquals(1,n(rejected,"code"));assertEquals("ACTION_NOT_AVAILABLE",rejected.get("errorCode"));assertEquals(version,n(c.view(),"stateVersion"));samples.put("gemUseRejected",Map.of("method","POST","path","/api/v1/games/"+c.game+"/actions","request",rejectedBody,"response",rejected));
            sample("useMicrophone","USE_ITEM",Map.of("playerItemId",mic));var opened=sample("useTelescope","USE_ITEM",Map.of("playerItemId",telescope));var head=map(map(map(opened.get("data")).get("playerViewState")).get("engineState"));var reward=map(head.get("pendingReward"));assertEquals("TELESCOPE",reward.get("kind"));sample("cancelTelescope","RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(reward,"rewardId"),"abandon",true));long social=n(c.own(),"currentSocialPoints");var refresh=sample("freeRefresh","SHOP_REFRESH",Map.of());assertEquals(0,n(map(map(refresh.get("data")).get("shopRefresh")),"socialCost"));assertEquals(social,n(c.own(),"currentSocialPoints"));
            if(social<1){c.end();c.ownTurn();}var body=c.body("SHOP_SELL_ITEM",Map.of("playerItemId",gem));var sold=exchange("sellGem",body);assertEquals(2,list(map(map(sold.get("data")).get("itemOperation")).get("pendingRewardsCreated")).size());assertEquals(json(sold),json(c.exchange("POST","/api/v1/games/"+c.game+"/actions",c.a,body)));
            reward=map(map(c.view().get("engineState")).get("pendingReward"));var choice=list(reward.get("candidates")).get(0);sample("claimFirstGemItem","RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(reward,"rewardId"),"cardId",n(choice,"cardId")));reward=map(map(c.view().get("engineState")).get("pendingReward"));assertNotNull(reward);sample("abandonSecondGemItem","RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(reward,"rewardId"),"abandon",true));assertNull(map(c.view().get("engineState")).get("pendingReward"));
            c.context.close();launch();c.leases.clear();c.lastHeartbeat=0;c.heartbeat();samples.put("restored",c.exchange("GET","/api/v1/games/"+c.game+"/player-view",c.a,null));assertNull(map(c.view().get("engineState")).get("pendingReward"));
            var dir=Path.of("target/core9-next-items-http");Files.createDirectories(dir);Files.writeString(dir.resolve("http-"+kind+".json"),json(Map.of("databaseKind",kind,"verification","ISOLATED_REAL_HTTP","directRuntimeWrites",false,"heartbeatRequests",c.heartbeats,"samples",samples)),StandardCharsets.UTF_8);
        }finally{c.live=false;if(c.context!=null)c.context.close();}
    }
    void launch(){c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.address=127.0.0.1","--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();}
    long buy(long item)throws Exception{c.ownTurn();if(n(c.own(),"currentSocialPoints")<1){c.end();c.ownTurn();}var shop=map(c.call("GET","/api/v1/games/"+c.game+"/shop/current?playerId="+c.hero,c.a,null));var shelf=list(shop.get("items")).stream().filter(i->n(i,"itemId")==item).findFirst().orElseThrow();return n(map(map(map(sample("buy"+item,"SHOP_BUY_ITEM",Map.of("shelfSlotId",n(shelf,"shelfSlotId"))).get("data")).get("shopBuy")).get("boughtItem")),"playerItemId");}
    Map<String,Object> sample(String name,String action,Map<String,Object> payload)throws Exception{return exchange(name,c.body(action,payload));}
    Map<String,Object> exchange(String name,Map<String,Object> body)throws Exception{c.heartbeat();String path="/api/v1/games/"+c.game+"/actions";var r=c.exchange("POST",path,c.a,body);assertEquals(1,n(r,"code"),json(r));samples.put(name,Map.of("method","POST","path",path,"request",body,"response",r));return r;}
    @SuppressWarnings("unchecked")static Map<String,Object> map(Object o){return (Map<String,Object>)o;}
    @SuppressWarnings("unchecked")static List<Map<String,Object>> list(Object o){return (List<Map<String,Object>>)o;}
}
