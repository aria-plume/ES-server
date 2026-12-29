package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import com.ariaplume.es.game.engine.resource.EngineDecks;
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

// 正式地图、真实认证 HTTP；只在开局固定合法牌序，不直接改玩家资源、位置或任务进度。
class EnginePublicMapHttpTest {
    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource publicMapHttpDataSource(){return EngineTestDatabase.requireIsolated(source);}
        @Bean @Primary EngineDecks publicMapHttpDecks(EngineStore store,EngineFacts facts){return new EngineDecks(store,facts){
            @Override public void initialize(long game){
                super.initialize(game);
                EngineTestDatabase.orderPartners(store,game,"SWEETIE_BELLE");
            }
            @Override public List<Map<String,Object>> replenishQuests(long game){
                var scope=com.ariaplume.es.history.service.GameOperationEventScope.current();
                if(scope!=null && "INITIALIZE".equals(scope.actionType()) && store.rows("SELECT id FROM player_quest_offer WHERE game_id=?",game).isEmpty()){
                    var cards=new ArrayList<>(store.rows("SELECT d.id,q.logical_code FROM game_quest_deck d JOIN game_copy_quest q ON q.game_id=d.game_id AND q.source_id=d.quest_id WHERE d.game_id=? AND d.status='DECK' ORDER BY d.deck_position",game));
                    var codes=List.of("OFFICIAL_QUEST_052","OFFICIAL_QUEST_038","OFFICIAL_QUEST_014");
                    cards.sort(Comparator.comparingInt(c->{int i=codes.indexOf(s(c,"logical_code"));return i<0?codes.size():i;}));
                    store.jdbc().update("UPDATE game_quest_deck SET deck_position=NULL WHERE game_id=? AND status='DECK'",game);
                    for(int i=0;i<cards.size();i++)store.changed("UPDATE game_quest_deck SET deck_position=? WHERE game_id=? AND id=?",i,game,n(cards.get(i),"id"));
                }
                return super.replenishQuests(game);
            }
            @Override public List<Map<String,Object>> replenishPublicShop(long game){
                var scope=com.ariaplume.es.history.service.GameOperationEventScope.current();
                if(scope!=null && "INITIALIZE".equals(scope.actionType()) && store.rows("SELECT id FROM shop_shelf WHERE game_id=?",game).isEmpty()){
                    var cards=new ArrayList<>(store.rows("SELECT id,item_id FROM game_item_card WHERE game_id=? AND card_status='DECK' ORDER BY deck_position",game));var ordered=new ArrayList<Map<String,Object>>();
                    for(long item:List.of(1013L,1003L,1018L)){var card=cards.stream().filter(c->n(c,"item_id")==item).findFirst().orElseThrow();ordered.add(card);cards.remove(card);}ordered.addAll(cards);
                    store.jdbc().update("UPDATE game_item_card SET deck_position=NULL WHERE game_id=? AND card_status='DECK'",game);
                    for(int i=0;i<ordered.size();i++)store.changed("UPDATE game_item_card SET deck_position=? WHERE game_id=? AND id=?",i,game,n(ordered.get(i),"id"));
                }
                return super.replenishPublicShop(game);
            }
        };}
    }
    final EnginePotionHttpTest c=new EnginePotionHttpTest();
    final Map<String,Object> evidence=new LinkedHashMap<>();
    List<Map<String,Object>> cells,edges;boolean mysql;Process child;int starts;
    @Test void formalMapNormalRailwayPaidRailwayShopQuestAndRestartThroughHttp()throws Exception{
        Database.source=EngineTestDatabase.create();try(var connection=Database.source.getConnection()){mysql=connection.getMetaData().getURL().startsWith("jdbc:mysql:");}
        var jdbc=new JdbcTemplate(Database.source);String templates=templates(jdbc);
        try{
            launch();c.a=c.register("公共地图主测");c.b=c.register("公共地图协测");
            c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","公共地图HTTP","maxPlayers",2))),"roomId");
            c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());
            c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());
            c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long limit=System.nanoTime()+Duration.ofSeconds(45).toNanos();
            while(c.game==0 && System.nanoTime()<limit){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}
            assertTrue(c.game>0);for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();
            var publicMap=map(c.call("GET","/api/v1/games/"+c.game+"/map",c.a,null));assertEquals(1,n(publicMap,"mapId"));assertEquals("CORE_9_PUBLIC_SHOP",s(map(c.view().get("engineState")),"batchId"));
            cells=list(publicMap.get("cells"));edges=list(publicMap.get("edges"));assertEquals(138,cells.size());assertEquals(385,edges.size());
            assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM game_copy_cell WHERE game_id=?",Integer.class,c.game));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM game_copy_edge WHERE game_id=?",Integer.class,c.game));
            var offer=list(map(c.call("GET","/api/v1/games/"+c.game+"/quest-offers?playerId="+c.hero,c.a,null)).get("offers")).stream().filter(q->"OFFICIAL_QUEST_052".equals(s(q,"questCode"))).findFirst().orElseThrow();
            c.action("ACCEPT_QUEST",Map.of("questId",n(offer,"questId")));
            travel(cell("TWILIGHT_CASTLE"));while(n(c.own(),"coins")<8){social(2);c.action("WORK",Map.of("attributeType","MAGIC"));}
            travel(cell("WEATHER_FACTORY"));for(int i=0;n(c.own(),"coins")<18 && i<20;i++){social(2);c.action("WORK",Map.of("attributeType","STRENGTH"));}assertTrue(n(c.own(),"coins")>=18);
            var rail=edges.stream().filter(e->"STATION_ROUTE".equals(s(e,"edgeType")) && Boolean.TRUE.equals(e.get("passable"))).findFirst().orElseThrow();
            travel(n(rail,"fromCellId"));speed();long coins=n(c.own(),"coins"),points=n(c.own(),"currentSpeedPoints"),version=n(c.view(),"stateVersion");
            var forbidden=c.body("MOVE_ONE_STEP",Map.of("targetCellId",n(rail,"toCellId")));assertNotEquals(1,n(c.exchange("POST",actions(),c.a,forbidden),"code"));assertEquals(coins,n(c.own(),"coins"));
            var body=c.body("USE_RAILWAY",Map.of("targetCellId",n(rail,"toCellId")));var moved=map(c.call("POST",actions(),c.a,body));
            assertEquals(coins-1,n(c.own(),"coins"));assertEquals(points-1,n(c.own(),"currentSpeedPoints"));assertEquals(version+1,n(moved,"newStateVersion"));
            assertEquals(json(moved),json(c.call("POST",actions(),c.a,body)));evidence.put("paidRailwayForward",moved);
            speed();coins=n(c.own(),"coins");points=n(c.own(),"currentSpeedPoints");var paid=c.action("USE_RAILWAY",Map.of("targetCellId",n(rail,"fromCellId")));
            assertEquals(coins-1,n(c.own(),"coins"));assertEquals(points-1,n(c.own(),"currentSpeedPoints"));evidence.put("dedicatedRailway",paid);
            travel(cell("CRYSTAL_MARKET"));var shop=shop();evidence.put("sharedShelfBefore",shop);
            long firstItem=0;
            for(int price:List.of(2,2,1)){
                social(1);
                if(firstItem!=0 && price==1)c.action("DISCARD_ITEM",Map.of("playerItemId",firstItem));
                var item=list(shop().get("items")).stream().filter(s->n(s,"buyPrice")==price).findFirst().orElseThrow();var bought=c.action("SHOP_BUY_ITEM",Map.of("shelfSlotId",n(item,"shelfSlotId")));
                if(firstItem==0)firstItem=n(map(map(bought.get("shopBuy")).get("boughtItem")),"playerItemId");
                evidence.put("purchase"+evidence.size(),bought);
            }
            var ready=list(map(c.call("GET","/api/v1/games/"+c.game+"/quests?playerId="+c.hero,c.a,null)).get("quests")).stream().filter(q->"READY_TO_SUBMIT".equals(s(q,"status"))).findFirst().orElseThrow();evidence.put("submitted052",c.action("SUBMIT_QUEST",Map.of("playerQuestId",n(ready,"playerQuestId"))));assertEquals(3,n(c.own(),"prestige"));var pending=map(c.view().get("engineState")).get("pendingReward");evidence.put("pendingAfterCompletion",pending);
            if(pending instanceof Map<?,?> r)c.action("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(map(r),"rewardId"),"abandon",true));
            var completed=c.call("GET","/api/v1/games/"+c.game+"/quests?playerId="+c.hero,c.a,null);evidence.put("completedQuest",completed);
            var stable=shop();stop();launch();assertEquals(json(stable.get("items")),json(shop().get("items")));assertEquals(1,n(map(c.call("GET","/api/v1/games/"+c.game+"/map",c.a,null)),"mapId"));
            var restored=map(c.call("GET","/api/v1/me/active-session",c.a,null));assertEquals("IN_GAME",s(restored,"phase"));assertEquals(c.game,n(restored,"gameId"));evidence.put("restoredSession",restored);
            c.heartbeat();assertEquals(templates,templates(jdbc));assertTrue(c.heartbeats>0);
            evidence.put("databaseKind",mysql?"MYSQL_INNODB":"H2");evidence.put("independentJvmStarts",starts);evidence.put("productionDefaultsVerified",mysql);evidence.put("httpRequests",c.calls);evidence.put("heartbeatRequests",c.heartbeats);evidence.put("postInitializationDirectWrites",false);
            Files.createDirectories(Path.of("target/verification-map-restore"));Files.writeString(Path.of("target/verification-map-restore/http-"+(mysql?"mysql":"h2")+".json"),json(evidence),StandardCharsets.UTF_8);
        }finally{c.live=false;stop();}
    }
    void social(int needed)throws Exception{c.ownTurn();if(n(c.own(),"currentSocialPoints")<needed){c.end();c.ownTurn();}assertTrue(n(c.own(),"currentSocialPoints")>=needed);}
    void speed()throws Exception{c.ownTurn();if(n(c.own(),"currentSpeedPoints")<1){c.end();c.ownTurn();}}
    String actions(){return "/api/v1/games/"+c.game+"/actions";}
    Map<String,Object> shop()throws Exception{return map(c.call("GET","/api/v1/games/"+c.game+"/shop/current?playerId="+c.hero,c.a,null));}
    long cell(String tag){return n(cells.stream().filter(v->((Collection<?>)v.get("interactionTags")).contains(tag)).findFirst().orElseThrow(),"cellId");}
    void travel(long target)throws Exception{
        c.ownTurn();long from=n(c.own(),"currentCellId");var previous=new HashMap<Long,Long>();var queue=new ArrayDeque<Long>();previous.put(from,from);queue.add(from);
        while(!queue.isEmpty() && !previous.containsKey(target)){
            long at=queue.remove();for(var e:edges)if(Boolean.TRUE.equals(e.get("passable")) && !"EVERFREE".equalsIgnoreCase(Objects.toString(e.get("requiredAbility"),"").trim()) && (n(e,"fromCellId")==at || n(e,"toCellId")==at)){
                long to=n(e,"fromCellId")==at?n(e,"toCellId"):n(e,"fromCellId");if(previous.putIfAbsent(to,at)==null)queue.add(to);
            }
        }
        assertTrue(previous.containsKey(target),"保留旧条件下不可达的目标："+target);var path=new ArrayList<Long>();for(long at=target;at!=from;at=previous.get(at))path.add(at);Collections.reverse(path);
        for(long next:path){speed();long current=n(c.own(),"currentCellId");var edge=edges.stream().filter(e->n(e,"fromCellId")==current && n(e,"toCellId")==next || n(e,"toCellId")==current && n(e,"fromCellId")==next).findFirst().orElseThrow();c.action("STATION_ROUTE".equals(s(edge,"edgeType"))?"USE_RAILWAY":"MOVE_ONE_STEP",Map.of("targetCellId",next));}
    }
    void launch()throws Exception{
        if(!mysql){c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.address=127.0.0.1","--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.engine.map-id=1","--es.engine.batch=CORE_9_PUBLIC_SHOP","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();}
        else{
            var directory=Path.of("target/verification-map-restore");Files.createDirectories(directory);var log=directory.resolve("default-process-"+(++starts)+".log");var args=Files.createTempFile(directory,"default-args-",".txt");String cp=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));
            Files.writeString(args,"-Dfile.encoding=UTF-8\n-Djava.net.preferIPv4Stack=true\n-Djdk.net.unixdomain.tmpdir=D:/ES/target\n-classpath\n\""+cp.replace("\\","\\\\").replace("\"","\\\"")+"\"\n"+EnginePublicMapHttpProcess.class.getName()+"\n",StandardCharsets.UTF_8);
            var builder=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java.exe").toString(),"@"+args.toAbsolutePath()).redirectErrorStream(true).redirectOutput(log.toFile());try(var conn=Database.source.getConnection()){builder.environment().put("ES_PUBLIC_MAP_CHILD_URL",conn.getMetaData().getURL());}child=builder.start();
            long until=System.nanoTime()+Duration.ofSeconds(90).toNanos();boolean ready=false;
            while(System.nanoTime()<until && !ready){if(Files.exists(log))for(String line:Files.readAllLines(log,StandardCharsets.UTF_8))if(line.startsWith("PUBLIC_MAP_CHILD_PORT=")){c.base="http://127.0.0.1:"+Integer.parseInt(line.substring("PUBLIC_MAP_CHILD_PORT=".length()));ready=true;}if(!child.isAlive())throw new IllegalStateException("公共地图隔离子进程退出，日志="+log);if(!ready)Thread.sleep(100);}assertTrue(ready,"公共地图隔离子进程启动超时");
        }
        c.leases.clear();c.lastHeartbeat=0;
    }
    void stop()throws Exception{if(c.context!=null){c.context.close();c.context=null;}if(child!=null){child.destroy();if(!child.waitFor(20,java.util.concurrent.TimeUnit.SECONDS)){child.destroyForcibly();assertTrue(child.waitFor(10,java.util.concurrent.TimeUnit.SECONDS));}child=null;}}
    String templates(JdbcTemplate jdbc){var data=new LinkedHashMap<String,Object>();for(var k:com.ariaplume.es.game.engine.resource.ResourceKind.values())data.put(k.name(),jdbc.queryForList("SELECT * FROM "+k.template+" ORDER BY "+(k==com.ariaplume.es.game.engine.resource.ResourceKind.PARTNER_ATTRIBUTE?"partner_id":"id")));return json(data);}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object value){return (Map<String,Object>)value;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object value){return (List<Map<String,Object>>)value;}
}
