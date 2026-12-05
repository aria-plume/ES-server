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

// 只在建局夹具固定初始商品；注册后的资源获取、移动、购买、出售及刷新全部使用HTTP。
class EnginePublicShopHttpTest {
    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource sharedShopHttpDataSource(){return EngineTestDatabase.requireIsolated(source);}
        @Bean @Primary EngineDecks sharedShopHttpDecks(EngineStore store,EngineFacts facts){return new EngineDecks(store,facts){@Override public List<Map<String,Object>> replenishPublicShop(long game){
            // 仅在初始化且首次铺货前确定测试牌序，真实抽取及实卡事件仍由领域入口完成。
            var scope=com.ariaplume.es.history.service.GameOperationEventScope.current();
            if(scope!=null && "INITIALIZE".equals(scope.actionType()) && store.rows("SELECT id FROM shop_shelf WHERE game_id=?",game).isEmpty()){
                var remaining=new ArrayList<>(store.rows("SELECT * FROM game_item_card WHERE game_id=? AND card_status='DECK' ORDER BY deck_position",game));var ordered=new ArrayList<Map<String,Object>>();
                for(long item:List.of(1013L,1003L,1017L)){var card=remaining.stream().filter(c->n(c,"item_id")==item).findFirst().orElseThrow();ordered.add(card);remaining.remove(card);}ordered.addAll(remaining);
                store.jdbc().update("UPDATE game_item_card SET deck_position=NULL WHERE game_id=? AND card_status='DECK'",game);for(int i=0;i<ordered.size();i++)store.changed("UPDATE game_item_card SET deck_position=? WHERE game_id=? AND id=?",i,game,n(ordered.get(i),"id"));
            }return super.replenishPublicShop(game);
        }};}
    }
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final EngineActiveDiceHttpTest process=new EngineActiveDiceHttpTest();List<Map<String,Object>> cells,edges;boolean mysql;
    @Test void twoEntrancesSharePurchaseSaleRefreshAndRestartThroughAuthenticatedHttp()throws Exception{
        Database.source=EngineTestDatabase.create();try(var connection=Database.source.getConnection()){mysql=connection.getMetaData().getURL().startsWith("jdbc:mysql:");}
        try{
            launch(false);c.a=c.register("公共商店主测");c.b=c.register("公共商店协测");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","公共商店HTTP","maxPlayers",2))),"roomId");c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long limit=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<limit){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();
            var map=map(c.call("GET","/api/v1/games/"+c.game+"/map",c.a,null));cells=list(map.get("cells"));edges=list(map.get("edges"));assertEquals(2,cells.stream().filter(p->((Collection<?>)p.get("interactionTags")).contains("SHOP")).count());var engine=map(c.view().get("engineState"));assertEquals(1,list(engine.get("shops")).size());assertEquals(3,list(map(engine.get("publicShop")).get("items")).size());var evidence=new LinkedHashMap<String,Object>();evidence.put("initialSharedShelf",engine.get("publicShop"));
            travel(cell("WEATHER_FACTORY"));for(int guard=0;n(c.own(),"coins")<6 && guard<20;guard++){social(2);c.action("WORK",Map.of("attributeType","STRENGTH"));}assertTrue(n(c.own(),"coins")>=6);travel(cell("CRYSTAL_MARKET"));social(1);var a=shop();long old=n(list(a.get("items")).get(0),"shelfSlotId");var body=c.body("SHOP_BUY_ITEM",Map.of("shelfSlotId",old));var bought=map(c.call("POST",actions(),c.a,body));assertEquals(json(bought),json(c.call("POST",actions(),c.a,body)));long item=n(map(map(bought.get("shopBuy")).get("boughtItem")),"playerItemId");var afterA=shop();long replacement=n(map(map(bought.get("shopBuy")).get("newShelfItem")),"shelfSlotId");assertTrue(list(afterA.get("items")).stream().anyMatch(i->n(i,"shelfSlotId")==replacement));evidence.put("boughtAtCrystalMarket",bought);
            travel(cell("PONYVILLE_SHOP"));var b=shop();assertNotEquals(n(a,"cellId"),n(b,"cellId"));assertEquals(json(afterA.get("items")),json(b.get("items")));assertEquals("GAME",s(b,"inventoryScope"));social(1);var sold=c.action("SHOP_SELL_ITEM",Map.of("playerItemId",item));assertEquals(json(b.get("items")),json(shop().get("items")));evidence.put("readAtSecondEntrance",b);evidence.put("soldWithoutRestock",sold);
            social(2);var refreshed=c.action("SHOP_REFRESH",Map.of());var current=shop();assertEquals(n(refreshed,"newStateVersion"),n(current,"stateVersion"));assertEquals(json(map(refreshed.get("shopRefresh")).get("items")),json(current.get("items")));assertTrue(list(current.get("items")).stream().noneMatch(i->n(i,"shelfSlotId")==old));evidence.put("refreshedAtSecondEntrance",refreshed);long stable=n(c.view(),"stateVersion");for(int i=0;i<3;i++)assertEquals(stable,n(shop(),"stateVersion"));assertEquals(stable,n(c.view(),"stateVersion"));stop();launch(true);var restored=shop();assertEquals(json(current.get("items")),json(restored.get("items")));assertEquals(n(current,"inventoryGameId"),n(restored,"inventoryGameId"));assertEquals(n(c.view(),"stateVersion"),n(restored,"stateVersion"));evidence.put("restoredPublicShelf",restored);
            travel(cell("CITY_HALL"));assertEquals(false,shop().get("accessAllowed"));long version=n(c.view(),"stateVersion");var rejected=c.exchange("POST",actions(),c.a,c.body("SHOP_BUY_ITEM",Map.of("shelfSlotId",n(list(shop().get("items")).get(0),"shelfSlotId"))));assertNotEquals(1,n(rejected,"code"));assertEquals(version,n(c.view(),"stateVersion"));evidence.put("nonShopRejected",rejected);Thread.sleep(5100);c.heartbeat();
            evidence.put("databaseKind",mysql?"MYSQL_INNODB":"H2");evidence.put("requests",c.calls);evidence.put("heartbeatRequests",c.heartbeats);evidence.put("independentRestartJvms",process.processStarts);evidence.put("postInitializationDirectWrites",false);var directory=Path.of("target/verification-shop9");Files.createDirectories(directory);Files.writeString(directory.resolve("http-"+(mysql?"mysql":"h2")+".json"),json(evidence),StandardCharsets.UTF_8);System.out.println("公共商店真实HTTP："+(mysql?"MYSQL_INNODB":"H2")+" 请求="+c.calls+" 心跳="+c.heartbeats);
        }finally{c.live=false;stop();}
    }
    String actions(){return "/api/v1/games/"+c.game+"/actions";}
    Map<String,Object> shop()throws Exception{return map(c.call("GET","/api/v1/games/"+c.game+"/shop/current?playerId="+c.hero,c.a,null));}
    void social(int amount)throws Exception{c.ownTurn();if(n(c.own(),"currentSocialPoints")<amount){c.end();c.ownTurn();}assertTrue(n(c.own(),"currentSocialPoints")>=amount);}
    long cell(String tag){return n(cells.stream().filter(p->((Collection<?>)p.get("interactionTags")).contains(tag)).findFirst().orElseThrow(),"cellId");}
    void travel(long target)throws Exception{c.ownTurn();long from=n(c.own(),"currentCellId");var previous=new HashMap<Long,Long>();var queue=new ArrayDeque<Long>();previous.put(from,from);queue.add(from);while(!queue.isEmpty() && !previous.containsKey(target)){long at=queue.remove();for(var edge:edges)if("NORMAL".equals(s(edge,"edgeType")) && (n(edge,"fromCellId")==at || n(edge,"toCellId")==at)){long to=n(edge,"fromCellId")==at?n(edge,"toCellId"):n(edge,"fromCellId");if(previous.putIfAbsent(to,at)==null)queue.add(to);}}assertTrue(previous.containsKey(target));var path=new ArrayList<Long>();for(long at=target;at!=from;at=previous.get(at))path.add(at);Collections.reverse(path);for(long next:path)c.move(next);}
    void launch(boolean restoring)throws Exception{if(mysql && restoring){process.mysql=true;EngineActiveDiceHttpTest.Database.source=Database.source;process.launch();c.base=process.c.base;}else{c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();}c.leases.clear();c.lastHeartbeat=0;}
    void stop()throws Exception{if(c.context!=null){c.context.close();c.context=null;}process.stop();}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object value){return (Map<String,Object>)value;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object value){return (List<Map<String,Object>>)value;}
}
