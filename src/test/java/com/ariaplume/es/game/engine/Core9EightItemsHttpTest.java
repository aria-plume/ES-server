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

// 初始化仅确定真实牌序；注册后无数据库写入，取得、费用、效果和恢复均走HTTP。
class Core9EightItemsHttpTest {
    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource eightItemHttpSource(){return source;}
        @Bean @Primary EngineDecks orderedItems(EngineStore store,EngineFacts facts){return new EngineDecks(store,facts){
            @Override public void initialize(long game){super.initialize(game);EngineTestDatabase.shopFixture(store,game,List.of(1008L,1027L,1023L));
                var cards=new ArrayList<>(store.rows("SELECT id,item_id FROM game_item_card WHERE game_id=? AND card_status='DECK' ORDER BY id",game));
                // 一张蛋糕、一张纸杯蛋糕先补位；其余相同配置实卡仍保留，不复制或移除。
                var first=new ArrayList<Long>();for(long id:List.of(1016L,1004L))first.add(n(cards.stream().filter(c->n(c,"item_id")==id).findFirst().orElseThrow(),"id"));
                cards.sort(Comparator.comparingInt(c->{int i=first.indexOf(n(c,"id"));return i<0?2:i;}));store.jdbc().update("UPDATE game_item_card SET deck_position=NULL WHERE game_id=? AND card_status='DECK'",game);int i=0;for(var card:cards)store.changed("UPDATE game_item_card SET deck_position=? WHERE id=?",++i,n(card,"id"));
            }
        };}
    }
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final Map<String,Object> samples=new LinkedHashMap<>();
    @Test void 正常取得装备奖杯与食品出售奖励幂等重启及当回合到期()throws Exception{
        Database.source=EngineTestDatabase.create();String kind;try(var db=Database.source.getConnection()){kind=db.getMetaData().getURL().startsWith("jdbc:mysql:")?"mysql":"h2";}
        try{
            launch();c.a=c.register("道具主测");c.b=c.register("道具协测");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","八种道具隔离HTTP","maxPlayers",2))),"roomId");
            c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());
            c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var r=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(r.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);
            for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();c.move(90000104);
            for(int i=0;n(c.own(),"coins")<11 && i<100;i++){c.ownTurn();if(n(c.own(),"currentSocialPoints")<2){c.end();continue;}var prepared=map(c.call("POST","/api/v1/games/"+c.game+"/actions",c.a,c.body("WORK",Map.of("attributeType","STRENGTH","diceProtocol","SERVER_DICE_V1"))));var p=map(prepared.get("pendingCheck"));c.call("POST","/api/v1/games/"+c.game+"/checks/"+n(p,"checkId")+"/confirm",c.a,Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(p,"stateVersion"),"authorizationRound",0));}
            assertTrue(n(c.own(),"coins")>=11);c.move(90000101);c.move(90000102);long violin=buy(1008),phones=buy(1027);sample("equipViolin","EQUIP_ITEM",Map.of("playerItemId",violin));assertEquals(4,n(map(c.own().get("effectiveAttributes")),"mind"));sample("equipHeadphones","EQUIP_ITEM",Map.of("playerItemId",phones));assertEquals(6,n(map(c.own().get("effectiveAttributes")),"mind"));
            long trophy=buy(1023);if(n(c.own(),"currentSocialPoints")<1){c.end();c.ownTurn();}var body=c.body("SHOP_SELL_ITEM",Map.of("playerItemId",trophy));var sold=exchange("soldTrophy",body);assertEquals(2,n(map(map(sold.get("data")).get("itemSell")),"prestigeGranted"));assertEquals(2,n(c.own(),"prestige"));assertEquals(json(sold),json(c.exchange("POST","/api/v1/games/"+c.game+"/actions",c.a,body)));assertEquals(2,n(c.own(),"prestige"));
            c.end();c.ownTurn();long cake=buy(1016),social=n(c.own(),"currentSocialPoints"),speed=n(c.own(),"currentSpeedPoints");sample("useCake","USE_ITEM",Map.of("playerItemId",cake));assertEquals(social,n(c.own(),"currentSocialPoints"));assertEquals(speed,n(c.own(),"currentSpeedPoints"));assertEquals(8,n(map(c.own().get("effectiveAttributes")),"mind"));
            long cup=buy(1004);sample("useCupcake","USE_ITEM",Map.of("playerItemId",cup));assertEquals(0,n(c.own(),"currentSocialPoints"));assertEquals(6,n(map(c.own().get("effectiveAttributes")),"social"));
            c.context.close();launch();c.leases.clear();c.lastHeartbeat=0;c.heartbeat();var restored=c.exchange("GET","/api/v1/games/"+c.game+"/player-view",c.a,null);samples.put("restored",restored);assertEquals(8,n(map(c.own().get("effectiveAttributes")),"mind"));assertEquals(0,n(c.own(),"currentSocialPoints"));
            c.end();c.ownTurn();assertEquals(6,n(map(c.own().get("effectiveAttributes")),"mind"));assertEquals(2,n(c.own(),"currentSocialPoints"));samples.put("expired",c.exchange("GET","/api/v1/games/"+c.game+"/player-view",c.a,null));
            var dir=Path.of("target/core9-eight-items-http");Files.createDirectories(dir);Files.writeString(dir.resolve("http-"+kind+".json"),json(Map.of("databaseKind",kind,"verification","ISOLATED_REAL_HTTP","directRuntimeWrites",false,"heartbeatRequests",c.heartbeats,"samples",samples)),StandardCharsets.UTF_8);
        }finally{c.live=false;if(c.context!=null)c.context.close();}
    }
    void launch(){c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.address=127.0.0.1","--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();}
    long buy(long item)throws Exception{c.ownTurn();if(n(c.own(),"currentSocialPoints")<1){c.end();c.ownTurn();}var shop=map(c.call("GET","/api/v1/games/"+c.game+"/shop/current?playerId="+c.hero,c.a,null));var shelf=list(shop.get("items")).stream().filter(i->n(i,"itemId")==item).findFirst().orElseThrow();var r=sample("buy"+item,"SHOP_BUY_ITEM",Map.of("shelfSlotId",n(shelf,"shelfSlotId")));return n(map(map(map(r.get("data")).get("shopBuy")).get("boughtItem")),"playerItemId");}
    Map<String,Object> sample(String name,String action,Map<String,Object> payload)throws Exception{return exchange(name,c.body(action,payload));}
    Map<String,Object> exchange(String name,Map<String,Object> body)throws Exception{c.heartbeat();String path="/api/v1/games/"+c.game+"/actions";var r=c.exchange("POST",path,c.a,body);assertEquals(1,n(r,"code"),json(r));samples.put(name,Map.of("method","POST","path",path,"request",body,"response",r));return r;}
    @SuppressWarnings("unchecked")static Map<String,Object> map(Object o){return (Map<String,Object>)o;}
    @SuppressWarnings("unchecked")static List<Map<String,Object>> list(Object o){return (List<Map<String,Object>>)o;}
}
